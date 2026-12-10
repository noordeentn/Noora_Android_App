# NOORA Android + AI Backend (v0.2)

## What is included
- Native Android app (Kotlin + Jetpack Compose)
- Tap-to-talk speech recognition using Android's installed speech service
- Text-to-speech response with selectable language tags
- Express backend that calls the OpenAI Responses API
- API key stays on the backend, not inside the Android APK

## Run the backend locally
1. Install Node.js 20 or newer.
2. In `backend/`, run `npm install`.
3. Set `OPENAI_API_KEY` as an environment variable. Do not commit `.env` or share your key.
4. Run `npm start`.
5. Deploy behind HTTPS before connecting a real phone over the internet.

For local Android emulator testing only, use `http://10.0.2.2:8080/chat` and temporarily allow cleartext traffic in the Android manifest. Do not ship an HTTP endpoint. For a physical phone, use the HTTPS URL of your deployed backend.

## Connect the Android app
In `MainActivity.kt`, replace `https://YOUR_BACKEND_HOST/chat` with your deployed HTTPS endpoint, for example `https://api.example.com/chat`.
The Android app sends `{ "message": "...", "language": "ta-IN" }` and expects `{ "reply": "..." }`.

## Build Android
1. Open the project root in Android Studio.
2. Use JDK 17 and Android SDK 35.
3. Sync Gradle and run `app` on an Android 8.0+ device.
4. Grant microphone permission.

## Important current limits
This is an integration starter, not the finished NOORA product. It does NOT yet:
- run a persistent "Hey Noora" hotword listener;
- identify the owner by voice biometrics;
- read Gmail or WhatsApp;
- control arbitrary apps or settings;
- lock/unlock the phone;
- work offline as a general AI.

Those require separate Android services/permissions, account OAuth, explicit consent, secure backend deployment, and device/OEM-specific testing. Android does not permit a third-party app to bypass the lock screen with voice alone. The app currently starts listening only when the user taps the microphone.

## Security
- Never put an OpenAI API key in Android source code or APK.
- Use HTTPS, authentication, rate limiting, and request quotas before public deployment.
- Add user confirmation before sending emails/messages, purchases, or destructive actions.
- Add privacy controls to disable microphone use and delete conversation history.
