package com.callrec.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.callrec.R
import com.callrec.utils.PrefManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.extensions.android.http.AndroidHttp
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File as DriveFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class DriveUploadService(
    private val ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    companion object {
        private const val TAG        = "DriveUploadService"
        private const val KEY_PATH   = "file_path"
        private const val CHANNEL_ID = "upload_channel"
        private const val FOLDER     = "CallRecordings"

        fun enqueue(context: Context, filePath: String) {
            val prefs = PrefManager(context)
            val networkType = if (prefs.wifiOnly)
                NetworkType.UNMETERED else NetworkType.CONNECTED

            val req = OneTimeWorkRequestBuilder<DriveUploadService>()
                .setInputData(workDataOf(KEY_PATH to filePath))
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(networkType)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueue(req)
            Log.d(TAG, "Upload enqueued: $filePath")
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val path = inputData.getString(KEY_PATH)
            ?: return@withContext Result.failure()

        val file = File(path)
        if (!file.exists()) {
            Log.e(TAG, "File missing: $path")
            return@withContext Result.failure()
        }

        return@withContext try {
            showProgress(file.name)
            val drive    = buildDrive() ?: return@withContext Result.retry()
            val folderId = getOrCreateFolder(drive)
            upload(drive, file, folderId)
            file.delete()
            PrefManager(ctx).incrementUploaded()
            Log.d(TAG, "Uploaded & deleted: ${file.name}")
            cancelProgress()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Upload error: ${e.message}", e)
            cancelProgress()
            Result.retry()
        }
    }

    private fun buildDrive(): Drive? {
        val account = GoogleSignIn.getLastSignedInAccount(ctx) ?: return null
        val cred = GoogleAccountCredential
            .usingOAuth2(ctx, listOf(DriveScopes.DRIVE_FILE))
            .apply { selectedAccount = account.account }

        return Drive.Builder(
            AndroidHttp.newCompatibleTransport(),
            GsonFactory.getDefaultInstance(),
            cred
        ).setApplicationName("CallRec").build()
    }

    private fun getOrCreateFolder(drive: Drive): String {
        val result = drive.files().list()
            .setQ("mimeType='application/vnd.google-apps.folder' and name='$FOLDER' and trashed=false")
            .setFields("files(id)")
            .execute()

        if (result.files.isNotEmpty()) return result.files[0].id

        return drive.files().create(
            DriveFile().apply {
                name     = FOLDER
                mimeType = "application/vnd.google-apps.folder"
            }
        ).setFields("id").execute().id
    }

    private fun upload(drive: Drive, file: File, folderId: String) {
        drive.files().create(
            DriveFile().apply {
                name    = file.name
                parents = listOf(folderId)
            },
            com.google.api.client.http.FileContent("audio/mp4", file)
        ).setFields("id").execute()
    }

    private fun showProgress(name: String) {
        createChannel()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(2001,
            NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setContentTitle("Uploading to Drive")
                .setContentText(name)
                .setSmallIcon(R.drawable.ic_cloud_upload)
                .setProgress(0, 0, true)
                .setOngoing(true)
                .build()
        )
    }

    private fun cancelProgress() {
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(2001)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Drive Uploads", NotificationManager.IMPORTANCE_LOW
            )
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }
}
