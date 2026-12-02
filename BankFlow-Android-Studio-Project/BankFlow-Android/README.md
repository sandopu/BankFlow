# BankFlow — Smart Offline SMS Personal Finance (Android)

## Architecture
- **UI**: Kotlin + Jetpack Compose + Material 3 (Light & Dark Themes)
- **Pattern**: MVVM with `StateFlow` and Kotlin Coroutines
- **Offline Persistence**: Room Database (`TransactionEntity`, `BankAccountEntity`, `CategoryEntity`, `MerchantRuleEntity`, `SmsProcessingRecordEntity`, `UserPreferenceEntity`) + DataStore Preferences
- **SMS Pipeline**: `SmsBroadcastReceiver` -> `WorkManager` (`SmsProcessingWorker`) -> `BankSmsParser` -> `CategoryClassifier` -> `TransactionNotificationManager`
- **Quick Confirmation Flow**:
  - **CONFIRM** action handled silently via `NotificationActionReceiver`
  - **OTHER** action launches lightweight dialog-themed `QuickCategoryPickerActivity` dynamically backed by Room `CategoryDao`

## Build & Install APK
1. Extract `BankFlow-Android-Studio-Project.zip` and open the folder in **Android Studio Ladybug (2024.2+)** with JDK 17.
2. Sync Gradle dependencies.
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build installable APK:
   ```bash
   ./gradlew assembleDebug
   # Output: app/build/outputs/apk/debug/app-debug.apk
   ```
5. For personal sideloaded release APK (compliant with Google Play SMS permission restrictions):
   ```bash
   ./gradlew assembleRelease
   ```

## Privacy & Security Guarantees
- Zero cloud servers, zero external analytics, 100% on-device offline parsing.
- OTPs, PINs, CVVs, and full account numbers are never persisted.
