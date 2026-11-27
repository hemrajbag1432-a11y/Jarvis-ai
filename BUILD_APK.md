# Building the Baby AI Installable Android APK

## Prerequisites
- **Android Studio** (Ladybug or newer) or **JDK 17+** with Android SDK Platform 36 installed.
- A **Gemini API key** configured in `.env` (or AI Studio **Settings > Secrets**).

## 1. Configure Your Gemini API Key Securely
Create a `.env` file in the project root (next to `build.gradle.kts`, gitignored by default) containing:
```properties
GEMINI_API_KEY=your_actual_gemini_api_key_here
```
The Secrets Gradle Plugin injects `GEMINI_API_KEY` into `BuildConfig.GEMINI_API_KEY` at compile time without hardcoding any secret in Kotlin source files.

## 2. Build a Debug APK (Fastest for Phone Testing)
### Option A: Command Line
```bash
./gradlew assembleDebug
```
The installable APK is generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```
To install directly to a USB/wireless ADB-connected Android phone:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Option B: Android Studio
1. Open the project folder in Android Studio and let Gradle sync complete.
2. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
3. Click **locate** in the completion notification to open `app-debug.apk`, then copy and install it on your Android phone (enable *Install unknown apps* if prompted).

## 3. Build a Signed Release APK
1. Generate an upload keystore if you do not already have one:
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export keystore credentials and run:
   ```bash
   export KEYSTORE_PATH="./my-upload-key.jks"
   export STORE_PASSWORD="your_store_password"
   export KEY_PASSWORD="your_key_password"
   ./gradlew assembleRelease
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`.
