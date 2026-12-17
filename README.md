# WestConnect Android (native)

Kotlin + Jetpack Compose. It talks to the same Supabase database as the website, so posts are shared.

## Getting the APK

- Every push to `main` builds a debug APK and attaches it to the release `latest`.
- Download: https://github.com/amkderb/westconnect-android/releases/latest/download/westconnect.apk
- Open it on the phone, allow installing from this source.

## What is in this slice

- Sign in with name and password, or name and passcode.
- The five boards, newest posts first.
- Post to the board you are on.
- Banned accounts and wrong passwords say so.

## Files

- `app/src/main/java/com/ace/westconnect/Wc.kt` the network calls and data classes
- `app/src/main/java/com/ace/westconnect/MainActivity.kt` the whole UI
- `.github/workflows/build.yml` build and release
