# Runtime

A standalone, local-first Android app-usage tracker, formerly Runtime Insights. It uses Android's Usage Access permission to collect app sessions in an on-device Room database and presents daily totals, most-used apps, and usage-pattern insights. It is not a launcher and does not need to be set as the home app.

## Privacy

Runtime contains no telemetry SDK, automatic data uploader, or data-publishing endpoint. Its manifest explicitly removes Internet and network-state permissions, including permissions supplied by dependencies. Usage analysis and background collection run on-device.

Import and export are manual JSON operations through Android's document picker; Runtime does not upload those files itself. Android system backup remains enabled, as before, and may back up app data according to the device's backup settings. Choosing a cloud document provider for a manual export is also under the user's control.

The Android application ID remains `com.fadileledath.runtimeinsights` so the name change does not create a different app or abandon existing on-device history. Updating an installed copy still requires the same signing key. This repository does not contain signing keys, device databases, personal exports, or build artifacts.

## Build

Requires JDK 17 or newer and an Android SDK with platform 35. Set `ANDROID_HOME` to the SDK location or configure an untracked `local.properties` file.

Run `./gradlew assembleDebug` on Linux/macOS, or `gradlew.bat assembleDebug` on Windows. Install the resulting `app/build/outputs/apk/debug/app-debug.apk`, open **Runtime**, and grant Usage Access in Android Settings.

Android may delay background collection; opening the app always triggers a collection pass.

## Using the app

- **Overview** shows today's time or the last seven calendar days, a daily trend, and the most-used apps. Tap an app to open its full session history.
- **Apps** searches all recorded apps and sorts them by total time or name. App details start with typical session length and weekly trends; turn on **Session patterns** for the statistical charts.
- **Settings** manages Usage Access, manual imports/exports, and an optional break from displaying insights. History continues collecting during a break.

Refresh keeps the current overview visible while collection runs in the background. App labels and icons load away from the UI thread, icons are cached across screens, and app analysis cancels stale requests. Daily totals split sessions at local midnight, including daylight-saving boundaries.

## Checks

Run `./gradlew testDebugUnitTest lintDebug assembleDebug` for calculation tests, static checks, and an APK build. Run `python3 -m unittest discover -s tests -v` for the offline/privacy regression checks. Set `RUNTIME_MERGED_MANIFEST` to a merged build manifest path to additionally verify that dependency merging did not grant network permissions.

With an Android emulator or device connected, run `./gradlew connectedDebugAndroidTest` for database range queries, app navigation, search, and insight-break behavior.
