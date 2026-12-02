# BankFlow — Smart Offline SMS Personal Finance (Android)

## Build APK Automatically on GitHub Actions (No Android Studio Needed)
1. Upload all files from this ZIP to the root of your GitHub repository (including `.github/workflows/build-apk.yml`, `gradle.properties`, `settings.gradle.kts`, `build.gradle.kts`, and `app/`).
2. Open the **Actions** tab in your GitHub repository.
3. Click **Build BankFlow Android APK** (it starts automatically on push, or click **Run workflow**).
4. Once green, scroll down to **Artifacts** and download **BankFlow-debug-apk** to get `app-debug.apk`.

## Build Locally with Android Studio / CLI
```bash
gradle testDebugUnitTest assembleDebug
# APK output: app/build/outputs/apk/debug/app-debug.apk
```
