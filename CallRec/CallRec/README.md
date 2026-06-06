# 📞 Call Recorder

Automatically records all phone calls and backs them up to Google Drive. Deletes local copies after upload.

---

## ▶ Quick Start — Build APK in Android Studio

### Step 1 — Open the project
- Open Android Studio
- File → Open → select this `CallRec` folder
- Wait for Gradle sync (1–2 min)

### Step 2 — Add google-services.json
- Go to https://console.cloud.google.com
- Create project → Enable Google Drive API
- Create OAuth 2.0 Android Client ID:
  - Package name: `com.callrec`
  - SHA-1: run `.\gradlew signingReport` in Android Studio terminal
- Download `google-services.json`
- Place it in the `app/` folder (next to `build.gradle`)

### Step 3 — Build APK
- Top menu: **Build → Build Bundle(s) / APK(s) → Build APK(s)**
- Click **"locate"** in the popup that appears
- Copy the APK to your phone and install it

---

## ▶ Alternative — GitHub Actions (no Android Studio needed)

1. Push this project to a GitHub repository
2. Go to **Actions** tab
3. The APK builds automatically
4. Download it from the **Artifacts** section

---

## 📱 How to Use

1. Open the app
2. Tap **Connect Google Drive** and sign in
3. Toggle **Record All Calls** ON
4. Grant all permissions when asked
5. Make or receive any call — it records automatically
6. After the call ends, the file uploads to Drive and is deleted locally

---

## 📁 Files saved to Drive

Recordings are saved in a folder called `CallRecordings` in your Google Drive.

File naming format:
```
CALL_IN_+919876543210_20240615_143022.m4a
CALL_OUT_+911234567890_20240615_150100.m4a
```

---

## ⚠️ Notes

- Works best on Pixel, Samsung, Xiaomi devices
- On Android 10+, recording both voices depends on the device manufacturer
- Always check local laws before recording calls
