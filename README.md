# BisaFile Manager

Native Android file manager built with Kotlin and Jetpack Compose. Minimum Android 8.0 (API 26).

## MVP features
- Choose a folder using Android Storage Access Framework (SAF).
- Persist user-granted folder access.
- Browse folders and files.
- Create folders, rename and delete items.
- Show file type, size and modified time.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9:
`gradle :app:assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

This is an early MVP, not a production release. ZIP/archive support, copy/move, search, multi-select, task queue, previews and physical-device testing remain to be implemented.

## Website deployment
The GitHub Pages workflow uses a unique artifact name per run and attempt to avoid ambiguous Pages artifacts during deployment.
