# Winkgram

Native Android Telegram client built with Kotlin, Jetpack Compose, Material 3 and the official Telegram TDLib Java/JNI interface.

## Build a Debug APK

The reproducible debug workflow builds TDLib from the official upstream source, packages its generated Java API and Android native libraries, and then builds the APK.

- Open [Actions → Android Debug APK](https://github.com/fakeskyline/winkgram/actions/workflows/android-debug.yml).
- Select **Run workflow** or push to `main`.
- Wait for the `winkgram-debug-apk` artifact.
- Download the artifact ZIP and extract `app-debug.apk`.

The workflow uses the pinned upstream TDLib commit recorded in `scripts/build-tdlib-android.sh`.

## Build locally

Requirements: JDK 17, Android SDK 36, Docker with Buildx, Git, and Gradle 8.13.

```bash
export TELEGRAM_API_ID=your_api_id
export TELEGRAM_API_HASH=your_api_hash
bash scripts/build-tdlib-android.sh
gradle --no-daemon assembleDebug
gradle --no-daemon testDebugUnitTest
gradle --no-daemon lintDebug
```

The APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Telegram API credentials

Set `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` as local environment variables or repository Actions Secrets. Never commit these values. They identify the Telegram application and are packaged into the client build as required by Telegram's API.

## TDLib

Winkgram builds the official TDLib Java/JNI interface using the upstream Android Dockerfile from [tdlib/td](https://github.com/tdlib/td/tree/master/example/android). The generated Java API and `libtdjni.so` libraries are copied into the Android source set during CI. The build checks for `arm64-v8a`, `armeabi-v7a`, and `x86_64` before Gradle is allowed to continue.

The Android authentication bridge uses TDLib authorization states, and chat/message requests are sent through the official TDLib client. Unsupported message types are not represented as fake Telegram content.

## Security

- TDLib database encryption key is generated locally and wrapped by Android Keystore.
- Authentication codes and passwords are not logged.
- Signing keys and Telegram API credentials belong in GitHub Actions Secrets.
- No advertising SDK or analytics tracker is included.

## Licenses

Winkgram is an independent client and is not affiliated with Telegram. TDLib is distributed under the Boost Software License 1.0. See `THIRD_PARTY_NOTICES.md` and the upstream license. Third-party dependencies retain their respective licenses.
