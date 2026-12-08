# Cartoon Motion Studio (Android)

**Cartoon Motion Studio** is a native Kotlin & Jetpack Compose 2D cartoon animation studio for Android. Create expressive storytelling cartoons with layered rigged characters, custom backgrounds, multi-track timelines, dialogue speech bubbles, local project persistence, JSON import/export, and real 720p / 1080p 30 FPS MP4 video export ready for CapCut or VN.

## Core Features

- **4 Original Rigged 2D Cartoon Characters** (*Leo*, *Maya*, *Bobo*, *Zara*) with articulated movable body parts (head, eyes, eyelids, mouth, left/right arms & hands, left/right legs, torso) + custom PNG/WEBP character upload.
- **Interactive Stage Canvas**: Tap to select, drag to move, 4 corner handles to resize, top handle to rotate, flip horizontally, bring forward/backward, duplicate, and delete.
- **14 Procedural Animations + Eye & Hand Overrides**: Idle, Walk, Run, Jump, Sit, Stand Up, Talk, Hand Wave, Hand Gesture, Blink Eyes, Look Left, Look Right, Head Nod, Head Shake, Stop, plus Open/Close Eyes and independent Left/Right Hand poses.
- **11 Cartoon Backgrounds + Custom Uploads**: Bedroom, Living Room, School, Classroom, Street, Park, Garden, Office, City, Studio, and Cafe — plus JPG/PNG/WEBP upload with zoom, pan, crop, fit, brightness, and opacity controls.
- **Timeline & Dialogue Editor**: Multi-character timeline tracks, Play/Pause/Stop/Reset, speed control, scene duration control, and conversation speech bubbles.
- **HD MP4 Video Export**: Hardware-backed `MediaCodec` H.264 + `MediaMuxer` rendering at **720p HD (1280x720)** or **1080p Full HD (1920x1080)** at **30 FPS**, saved directly to `Movies/Cartoon Motion Studio` and shareable to CapCut, VN, or device storage.
- **Local Save + JSON Import/Export**: Room SQLite database persistence with auto-save, rename, duplicate, delete, and portable `.cms.json` project export/import.

---

## How to Build & Download the Android APK via GitHub Actions

1. **Push this repository to GitHub** (`main` or `master` branch):
   ```bash
   git init
   git add .
   git commit -m "Initial commit: Cartoon Motion Studio"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
   git push -u origin main
   ```
2. **Wait for the GitHub Actions workflow**:
   - Open your repository on GitHub and click the **Actions** tab.
   - Select **Build Cartoon Motion Studio Android APK** (defined in `.github/workflows/build-apk.yml`).
   - You can also trigger a build manually anytime via **Run workflow**.
3. **Download the APK**:
   - Once the workflow job finishes with a green checkmark, scroll down to the **Artifacts** section at the bottom of the workflow run page.
   - Click **`Cartoon-Motion-Studio-Debug-APK`** to download the ZIP file containing `app-debug.apk`.
4. **Install on your Android Phone**:
   - Unzip the downloaded file on your Android phone (or transfer `app-debug.apk` to your phone).
   - Tap `app-debug.apk` in your phone's **Files** app.
   - If prompted, enable **Install unknown apps** for your browser or Files app, then tap **Install**.

---

## Local Build & GitHub Actions SDK Setup

- **Architecture**: Native Kotlin + Jetpack Compose Android project (Gradle `9.3.1`, Android Gradle Plugin `9.1.1`, `compileSdk 36.1`, `targetSdk 36`, `minSdk 24`).
- **GitHub Actions CI**: `.github/workflows/build-apk.yml` uses `ubuntu-latest`, **JDK 21 (Temurin)**, and **`android-actions/setup-android@v4`** with `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`, `platforms;android-36`, `platforms;android-36.1`, and `build-tools;36.0.0`, sets `ANDROID_HOME` and `ANDROID_SDK_ROOT`, and accepts SDK licenses automatically.

```bash
./gradlew assembleDebug
```

The generated APK will be located at:
`app/build/outputs/apk/debug/app-debug.apk`
