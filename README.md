# SLORA

SLORA is an Android AI assistant powered by Google Gemini. It chats, reads text, PDF and image files, speaks and listens, and can optionally run a small set of phone actions through Android's Accessibility API.

- Package: `com.slora.ai`
- Min Android: 8.0 (API 26). Target: API 35.
- Kotlin, Jetpack Compose, MVVM
- Room for chats and memory, DataStore for settings, Android Keystore for the API key

## Build the APK with GitHub Actions

The workflow `.github/workflows/android-build.yml` runs on **Actions → Android APK build → Run workflow**, on pushes to `main`, and on version tags (`v*`). It runs unit tests, builds the debug APK, uploads it as an artifact, and on a `v*` tag publishes it as a GitHub Release.

To release: `git tag v1.0.0 && git push origin v1.0.0`.

The APK is a debug build. A signed release build needs a keystore stored in GitHub Secrets, which is not set up yet.

## Build locally (optional)

```bash
gradle wrapper --gradle-version 8.10.2
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

## Gemini API key

Open SLORA → menu → **Settings** → paste your key → **Save key**. The key is encrypted with an AES-256-GCM key held in the Android Keystore. It is never written in plain text, never backed up, and never placed in the repository or the APK.

Model IDs are in `app/src/main/java/com/slora/ai/network/GeminiModels.kt`. Check them against https://ai.google.dev/gemini-api/docs/models before release.

## Voice

- **Push to talk (default):** hold the circle and speak. Bengali, Hindi, and English are supported.
- **Live (beta):** a WebSocket session to the Gemini Live API. Not yet verified on hardware.
- **Wake phrase "Hey SLORA":** optional, off by default, works only while the chat screen is open.

## Phone control (optional, off by default)

Turn on **Phone control** in the drawer, then enable **SLORA Phone Control** in Android Accessibility settings. Android requires you to do this yourself. Sensitive taps ask for confirmation. Passwords, PINs, one-time codes, and banking items are refused. The service never grants permissions and never runs shell commands.

## Privacy

Chats, settings, and memory stay on the device. Text, attachments, and voice audio sent to Gemini are processed by Google under the terms of the API you use. There is no analytics or telemetry.

## Build status

Build trigger: push to `main` (this commit). Check the latest run under **Actions**.
