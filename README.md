# Winkgram

Native Android Telegram client built with Kotlin, Jetpack Compose and the official Telegram TDLib.

> Status: project bootstrap. The UI shell and CI are being established; Telegram networking is not considered operational until the official TDLib JNI binaries and generated Java bindings are built and packaged for each ABI.

## Build

Requires JDK 17, Android SDK 36 and Gradle 8.13.

```bash
gradle assembleDebug
gradle testDebugUnitTest
gradle lintDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Telegram API credentials

Set `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` as local Gradle properties or environment variables. Never commit credentials. GitHub Actions reads repository secrets with the same names. These values identify the Telegram application and are not embedded as plaintext in source files.

## TDLib

Winkgram uses the official TDLib Java/JNI interface. Follow the Android build instructions in [TDLib](https://github.com/tdlib/td/tree/master/example/android) to build and package `libtdjni.so` and the generated `org.drinkless.tdlib` Java API for `arm64-v8a`, `armeabi-v7a` and `x86_64`. Until those official artifacts are included, the application reports that the TDLib runtime is unavailable rather than simulating Telegram responses.

## Security

Local TDLib database encryption is enabled by a user-provided key. Authentication codes and passwords must never be written to logs. Keep signing keys and Telegram credentials in GitHub Actions Secrets.

## License

Project source: MIT. TDLib and all third-party dependencies retain their own licenses; see `THIRD_PARTY_NOTICES.md`.
