# Lenden for Android

Lenden is a personal expense and debt ledger. Sign in with the same owner email and password you use on the [Lenden website](https://lenden.tmadhu.me). You can change your password on the website. The resizable Lenden home-screen widget shows a summary and opens Quick Entry when you tap **+ Expense**.

## Local builds

Use Android Studio with JDK 17, Gradle 9.3.1, Android SDK 36 and Android Build Tools 36.0.0. The app runs on Android 7.0 and later. No local API key is needed.

- Build a debug APK with `gradle :app:assembleDebug`.
- Run the local tests with `gradle :app:testDebugUnitTest`.

## Signed APKs

Run **Signed Android APK** in GitHub Actions with a version such as 2.0.3 to build an artifact for testing. A pushed version tag such as `v2.0.4` also publishes the verified APK to GitHub Releases. The website's [APK download](https://github.com/madhu734/Lendenappp/releases/latest/download/Lenden.apk) follows the latest release automatically.

The workflow uses the repository secrets `LENDEN_SIGNING_KEY` and `LENDEN_SIGNING_PASSWORD`. Keep the same private key for updates. Android requires a one-time reinstall when moving from the historical repository debug APK to the signed release. The ledger lives in PocketBase and is available again after sign-in.
