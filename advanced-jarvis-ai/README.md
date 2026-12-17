# Advanced JARVIS AI — Android

An Android-native Kotlin/Jetpack Compose voice assistant with a blue sci-fi HUD, Gemini AI chat, Android speech recognition/text-to-speech, Picovoice Porcupine wake-word detection, and GitHub Actions APK builds.

## Important before building

This repository contains the complete app source and CI workflow, but **does not include a ready-to-install APK**. You must supply your own Gemini API key, Picovoice AccessKey, and custom Android wake-word model. These are account-specific and should never be committed to GitHub.

The wake-word service uses Porcupine locally on-device. Create a custom `Jarvis` keyword for Android in [Picovoice Console](https://console.picovoice.ai/), download its `.ppn` file, and place it at:

`app/src/main/assets/jarvis_android.ppn`

The repository includes a text placeholder in that folder. Replace it with the actual binary model. Porcupine requires a valid AccessKey.

## Requirements

- Android Studio with JDK 17 support
- Android SDK Platform 36 and Build Tools 36
- Android phone running Android 8.0+ (API 26+), microphone and internet access
- Gemini API key from [Google AI Studio](https://aistudio.google.com/apikey)
- Picovoice AccessKey and Android `.ppn` model from [Picovoice Console](https://console.picovoice.ai/)

## Setup on Android Studio

1. Download and extract this project ZIP.
2. Open the `advanced-jarvis-ai` folder in Android Studio.
3. Allow Gradle sync and install any requested SDK components.
4. Create the `jarvis_android.ppn` file as described above.
5. Connect your Android phone with USB debugging enabled, or use a supported emulator.
6. Run the `app` configuration. Grant microphone and notification permissions.
7. Open Settings in JARVIS and enter your Gemini API key and Picovoice AccessKey. Tap Save.
8. Tap **ACTIVATE JARVIS**. Say “Jarvis” to trigger speech capture. Or tap TALK to start speech recognition manually.

## Build APK locally

In Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

Or from the project root with Gradle installed:

```bash
gradle :app:assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

Install using Android Studio, or:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Build APK with GitHub Actions

1. Create a new empty GitHub repository.
2. Upload/push all project files to the `main` branch.
3. Open the repository's **Actions** tab.
4. Run **Build Advanced JARVIS APK** (or push a commit to trigger it).
5. Open the completed workflow run and download `advanced-jarvis-debug-apk` from **Artifacts**.
6. Extract the artifact ZIP to get `app-debug.apk`.

The workflow builds a debug APK. It does not sign a Play Store release. For release distribution, create a private signing key and configure GitHub Actions secrets; never commit a keystore or passwords.

## Gemini configuration

The app calls Gemini's `generateContent` REST endpoint using `gemini-2.5-flash`. The API key is entered inside the app and stored in app-private SharedPreferences on the phone. This is convenient for a personal prototype, but an API key embedded in a distributed client can be extracted. For public distribution, move Gemini requests behind your own authenticated backend and apply quotas/rate limits.

## Wake-word and Android background limits

Porcupine wake-word detection is on-device. Android requires microphone permission and a foreground service notification for ongoing microphone use. Start the service while the app is visible; Android versions and phone manufacturers may restrict background microphone use or stop services under battery optimization. The current app starts speech recognition after a wake event when the activity is active; if the app is backgrounded, Android may prevent the follow-up speech recognizer from starting. Tap the app to continue. This is not a system-level always-on assistant and cannot bypass Android privacy indicators or OS restrictions.

## Current scope

- Gemini AI text answers
- Manual voice input using Android SpeechRecognizer
- Spoken replies using Android TextToSpeech
- Custom “Jarvis” wake-word detection using Porcupine
- Futuristic blue HUD UI
- Foreground service notification
- GitHub Actions debug APK artifact

Phone actions such as sending messages, reading notifications, changing settings, or controlling other apps are intentionally not claimed as implemented. Add those integrations separately with Android permissions and explicit user consent.

## Security

- Never paste API keys into source files or commit them.
- Rotate any key accidentally exposed in Git history.
- Restrict Gemini API usage and monitor quota in Google AI Studio/Cloud.
- The app uses HTTPS for Gemini requests.

## Official references

- [Gemini API — Generate content](https://ai.google.dev/api/generate-content)
- [Picovoice Porcupine Android quick start](https://picovoice.ai/docs/quick-start/porcupine-android/)
- [Android foreground services](https://developer.android.com/develop/background-work/services/foreground-services)
