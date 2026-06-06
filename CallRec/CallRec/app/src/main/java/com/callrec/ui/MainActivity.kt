package com.callrec.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.callrec.databinding.ActivityMainBinding
import com.callrec.utils.PermissionHelper
import com.callrec.utils.PrefManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefManager
    private lateinit var gsc: GoogleSignInClient

    // ── Permission launcher ──────────────────────────────────────────────────
    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            Toast.makeText(this, "✓ All permissions granted", Toast.LENGTH_SHORT).show()
            refreshUI()
        } else {
            showPermDialog()
        }
    }

    // ── Google Sign-In launcher ──────────────────────────────────────────────
    private val signInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        GoogleSignIn.getSignedInAccountFromIntent(result.data)
            .addOnSuccessListener { acc ->
                Toast.makeText(this, "✓ Signed in as ${acc.email}", Toast.LENGTH_SHORT).show()
                refreshUI()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Sign-in failed. Try again.", Toast.LENGTH_SHORT).show()
            }
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PrefManager(this)
        setupGoogleSignIn()
        setupListeners()
        refreshUI()
    }

    override fun onResume() {
        super.onResume()
        refreshUI()
    }

    // ── Setup ────────────────────────────────────────────────────────────────

    private fun setupGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
            .build()
        gsc = GoogleSignIn.getClient(this, gso)
    }

    private fun setupListeners() {

        binding.switchRecord.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                when {
                    !PermissionHelper.allGranted(this) -> {
                        binding.switchRecord.isChecked = false
                        permLauncher.launch(PermissionHelper.missing(this))
                    }
                    GoogleSignIn.getLastSignedInAccount(this) == null -> {
                        binding.switchRecord.isChecked = false
                        Toast.makeText(
                            this,
                            "Connect Google Drive first",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    else -> {
                        prefs.isRecordingEnabled = true
                        Toast.makeText(this, "✓ Recording enabled", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                prefs.isRecordingEnabled = false
            }
            refreshUI()
        }

        binding.switchWifi.setOnCheckedChangeListener { _, checked ->
            prefs.wifiOnly = checked
        }

        binding.btnDrive.setOnClickListener {
            if (GoogleSignIn.getLastSignedInAccount(this) != null) {
                signOut()
            } else {
                signInLauncher.launch(gsc.signInIntent)
            }
        }

        binding.btnGrantPerms.setOnClickListener {
            permLauncher.launch(PermissionHelper.missing(this))
        }
    }

    // ── UI ───────────────────────────────────────────────────────────────────

    private fun refreshUI() {
        val account    = GoogleSignIn.getLastSignedInAccount(this)
        val permsOk    = PermissionHelper.allGranted(this)
        val recEnabled = prefs.isRecordingEnabled

        // Status badge
        binding.tvStatus.text = if (recEnabled) "● ACTIVE" else "○ INACTIVE"
        binding.tvStatus.setTextColor(
            getColor(if (recEnabled) android.R.color.holo_green_dark
                     else android.R.color.darker_gray)
        )

        // Permission warning
        binding.cardPerms.visibility = if (permsOk) View.GONE else View.VISIBLE

        // Toggle
        binding.switchRecord.isChecked = recEnabled

        // Drive account
        if (account != null) {
            binding.tvAccount.text  = account.email
            binding.btnDrive.text   = "Disconnect"
        } else {
            binding.tvAccount.text  = "Not connected"
            binding.btnDrive.text   = "Connect Google Drive"
        }

        // Stats
        binding.tvRecorded.text = prefs.totalRecorded.toString()
        binding.tvUploaded.text = prefs.totalUploaded.toString()

        // Wi-Fi
        binding.switchWifi.isChecked = prefs.wifiOnly
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun showPermDialog() {
        AlertDialog.Builder(this)
            .setTitle("Permissions Required")
            .setMessage(
                "Call recording needs:\n\n" +
                "• Record Audio\n" +
                "• Phone State\n" +
                "• Call Log\n" +
                "• Storage (Android 9 and below)\n\n" +
                "Tap 'Open Settings' to grant them."
            )
            .setPositiveButton("Open Settings") { _, _ -> PermissionHelper.openSettings(this) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun signOut() {
        AlertDialog.Builder(this)
            .setTitle("Disconnect Google Account")
            .setMessage("Recordings won't upload until you reconnect.")
            .setPositiveButton("Disconnect") { _, _ ->
                gsc.signOut().addOnCompleteListener {
                    prefs.isRecordingEnabled = false
                    refreshUI()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
