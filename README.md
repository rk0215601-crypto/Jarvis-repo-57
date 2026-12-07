# Jarvis Android

A Kotlin + Jetpack Compose Android voice assistant.

## Project details
- Package: `com.jarvis.assistant`
- Minimum Android: API 23
- Compile / target SDK: 35
- Java: 17
- UI: Jetpack Compose + Material 3

## Current capabilities
- Gemini text chat using an API key entered in the app's Settings
- Gemini Live voice-to-voice session with microphone audio input and spoken audio output
- Hindi speech-recognition intent and Hindi Android text-to-speech reply path
- On-device chat history and local memory
- App launching and a limited set of explicit phone navigation/settings commands

Live Voice is foreground-only and starts only after the user selects Voice mode and grants microphone permission. It requires an internet connection and a Gemini API key. Test audio input, speaker output, interruption, and stopping on a physical device; model availability can change.

## Build
Open this repository in Android Studio and sync Gradle, then build the debug APK.

Or run the GitHub Actions workflow named **Build Jarvis APK** manually. The workflow uploads a debug APK artifact when the build succeeds.

## Security
Never commit a Gemini API key, GitHub token, or other secret. The Gemini key is stored in the app's private preferences on the device. For a publicly distributed app, consider a protected backend rather than embedding user credentials in client-side requests.
