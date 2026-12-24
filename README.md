# Arena AI for Android

A native Android client for [Arena.ai](https://arena.ai), written in Kotlin and Jetpack Compose Material 3. It is an app UI and data layer — **not a WebView or a website wrapper**.

## Included screens

- **Chat** — streamed multi-model chat, model picker, markdown/code rendering, stop response, and persistent conversation history.
- **Battle** — the same prompt sent to two models with side-by-side streamed responses.
- **Create** — Android app/website starting-project generation with copy/share, plus image generation with a demo-preview fallback.
- **Explore** — ready-to-start agents and a leaderboard surface.
- **Library** — searchable Room-backed history with rename, delete, and resume.
- **Settings** — view/edit/clear the Arena API key, test the connection, change the API base URL, and adjust temperature.

The app uses `https://api.arena.ai/v1` with the OpenAI-compatible chat/completions and models endpoints. Streaming responses use SSE. Image generation uses the OpenAI-compatible images endpoint when the workspace supports it.

## Build the APK with GitHub Actions

The included workflow builds the debug APK in GitHub's cloud environment when this branch is pushed or when the workflow is started manually.

1. Commit and push the project to GitHub.
2. Open **Actions** in the repository and run **Build Arena AI Android APK** (or wait for the push trigger).
3. After the build finishes, open the workflow run and download the **`arena-ai-debug-apk`** artifact.
4. Extract the artifact and install `app-debug.apk` on your Android device.

The workflow uses JDK 17 and Android SDK 34. It does not include your API key unless you explicitly configure a GitHub repository secret named `ARENA_API_KEY`; the workflow then writes it to the ignored `local.properties` file for that build. For security, do not embed a private key in an APK you distribute—users can enter their own key in **Settings** instead.

## Build the APK locally

### Prerequisites

- JDK 17
- Android SDK Platform 34
- Android Studio (recommended) or a local Gradle 8.9 installation

### Android Studio

1. Open this project folder in Android Studio.
2. Let Gradle sync and install/select Android SDK 34 when prompted.
3. Choose **Run** or build **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

### Command line

From the project root:

```bash
./gradlew assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install it on an Android 7.0+ device with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> This sandbox does not contain a JDK or Android SDK, and access to Google's Android SDK/Maven repositories is blocked. The APK has therefore not been compiled here. The project and wrapper are included for a normal Android Studio/JDK 17 environment.

## Arena API key

The app supports two ways to supply a key:

1. **In the app:** open **Settings**, paste the key, and tap **Save key**. Use **Test connection** to verify it. **Clear / demo** switches to offline demo mode.
2. **Build-time fallback:** add this to the git-ignored project-root `local.properties` file:

   ```properties
   ARENA_API_KEY=your_arena_api_key
   ```

   `app/build.gradle.kts` injects it as `BuildConfig.ARENA_API_KEY`. The in-app value takes precedence, and an explicitly cleared key remains cleared.

`local.properties` is excluded by `.gitignore`. Do not commit it or share an APK built with an embedded private key. For a public release, build without the fallback and let each user enter their own key in Settings. As with any Android `BuildConfig` value, an embedded key can be recovered from the APK.

You can create a workspace key through [platform.arena.ai](https://platform.arena.ai). Live requests use your workspace balance and model policies.

## Demo mode

With no API key, chat, battles, project templates, and image previews still work locally. Demo responses are explicitly labelled and streamed so the native UI can be evaluated without a backend. They are not represented as live model responses.

## Project notes

- Room stores conversations and messages on the device; DataStore stores settings.
- The leaderboard is a small preview surface, not a live ranking API.
- Project generation returns a starting code artifact. Review and complete generated code before using it in a production app.
- Image/model availability depends on the models and endpoints enabled for the Arena workspace.

## Main source folders

```text
app/src/main/java/ai/arena/app/
├── data/          # Room, DataStore, Arena API and demo repositories
├── model/         # Models, agents and leaderboard data
├── ui/            # Compose theme, components, navigation and screens
└── viewmodel/     # Shared app state and streaming workflows
```
