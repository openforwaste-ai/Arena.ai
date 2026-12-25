# Arena AI Web App for Android

A simple full-screen Android app that opens [arena.ai](https://arena.ai) in a WebView. The web page provides the Arena interface; this app does not embed an API key or require a separate AI backend.

## Features

- Full-screen WebView
- JavaScript and DOM storage enabled for the Arena web app
- Android back button navigates WebView history
- Arena reloads safely after recreation without restoring incompatible WebView state
- Keyboard insets keep the bottom input visible while typing
- Arena column launcher icon
- Comprehensive ad/tracker blocking using a pre-sorted binary index of 91,976 domains
- Cached host filtering and reduced redundant layout work for smoother WebView transitions
- **Settings → Themes** with Current web, System, Light, Dark, and Custom options
- Circular, theme-matched settings pill in a dedicated header that does not cover Arena content
- Custom colour picker with presets, RGB sliders, and hex input; the choice is saved on the device
- Current web is the safe default and removes theme overrides; Arena page theming is best-effort because the external site controls its own styles
- **Settings → Tools → Attachment converter** for common MP4/GIF conversion, compression, full-duration parts, and saving outputs to a chosen folder
- The converter does not upload automatically and cannot guarantee every file format; unsupported files/codecs are reported in its status screen
- Conversion uses a community-maintained FFmpegKit package; codec support and output size depend on the input and device

## Build the APK with GitHub Actions

The included workflow builds the debug APK in GitHub's cloud environment when this branch is pushed or when the workflow is started manually.

1. Commit and push the project to GitHub.
2. Open **Actions** in the repository and run **Build Arena AI Android APK**.
3. After the build finishes, open the workflow run and download the **`arena-ai-debug-apk`** artifact.
4. Extract the artifact and install `app-debug.apk` on your Android device.

The workflow uses JDK 17 and Android SDK 34. It does not read or inject any API key or GitHub secret.

## Build locally

### Prerequisites

- JDK 17
- Android SDK Platform 34
- Android Studio or a local Gradle 8.9 installation

Open the project in Android Studio and run it, or run:

```bash
./gradlew assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Notes

- An internet connection is required.
- Arena web may require an account and may have its own usage limits. This wrapper does not provide free unlimited AI usage.
- This is intentionally a WebView wrapper, not a native Arena API client.
- The ad blocker uses a StevenBlack/hosts-derived domain list, stored as a pre-sorted 64-bit hash index to avoid parsing and sorting it at runtime. It allows Arena's own domains. It is comprehensive network filtering, but no WebView blocker can guarantee removal of every ad or match Brave exactly.
