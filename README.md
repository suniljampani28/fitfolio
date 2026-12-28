# Fitfolio

Fitfolio is a local-first Android fitness and training journal built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It combines workout planning and logging, body-composition tracking, training analytics, reminders, and optional Health Connect metrics.

> Project status: active development. A successful CI build is necessary but not sufficient for a production release. See the release checklist below.

## Current capabilities

- Training plans based on weekly frequency, goal, experience, and weak-area focus.
- Workout check-in, exercise/set logging, saved drafts, completion history, and last-lift suggestions.
- Body-composition reports and trend history.
- Weekly training volume, muscle-group set counts, completion, streak, and estimated 1RM analytics.
- Optional read-only Health Connect integration for steps, calories, heart rate, sleep, and exercise duration. Garmin data is available only when Garmin Connect has synced it into Health Connect.
- Local reminders and JSON backup/restore.

## Architecture today

The app is currently a single Android application module. Compose screens and state holders call feature-specific stores directly. Most structured user data is stored as JSON in SharedPreferences; this is simple and local, but it is not the intended long-term persistence layer for growing workout history.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for current boundaries, data handling, known risks, and the migration plan. The project should move incrementally toward Compose UI → ViewModel/StateFlow → domain use cases → repositories → Room/Health Connect. Do not remove or replace existing stores until a tested migration preserves existing installations.

## Requirements

- Android Studio compatible with the Android Gradle Plugin and Gradle versions declared in this repository.
- JDK 25 (the Gradle wrapper/toolchain configuration in this repository uses Java 25).
- Android SDK platform 36 and the SDK build tools required by the Android Gradle Plugin.
- An Android device or emulator running API 28 or newer.

## Build and test

On Windows PowerShell:

```powershell
.gradlew.bat testDebugUnitTest
.gradlew.bat assembleDebug
```

On macOS/Linux:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is generated under `app/build/outputs/apk/debug/`.

## Local data and privacy

- Fitfolio does not require an account or remote backend.
- Workout, profile, body, and settings data are stored locally by the app.
- Health Connect access is read-only and permission-gated. Fitfolio does not connect directly to Garmin's cloud API.
- JSON backups include the app's supported SharedPreferences data. They do not include app-private image files or other binary attachments.
- Never commit `keystore.properties`, signing keys, passwords, personal health exports, or real user backups.

Before public distribution, provide a privacy policy and complete the applicable Google Play Health Connect declarations and Data safety disclosures. Clearly explain the data read, purpose, retention, export, and deletion behavior.

## Release checklist

A release is not production-ready until all applicable checks are complete:

- [ ] Debug and release builds pass on CI with the exact committed Gradle/JDK/SDK toolchain.
- [ ] Unit tests cover plan rules, analytics, backup validation, and data migrations.
- [ ] Instrumented tests cover first launch, onboarding, workout logging, restore, and Health Connect permission denial/grant flows.
- [ ] Manual QA passes on supported Android versions and at least one physical device.
- [ ] Existing-install upgrade and backup/restore are tested with real legacy backup fixtures.
- [ ] Release signing is configured using secrets outside the repository; no debug-key release is distributed.
- [ ] Health Connect permissions, rationale, privacy policy, and Play Console declarations are reviewed.
- [ ] Accessibility, screen sizes, TalkBack labels, localization, and notification behavior are reviewed.
- [ ] Crash reporting and a support/contact process are configured if required by the distribution plan.
- [ ] Versioning, release notes, rollback plan, and data recovery instructions are documented.

## Contributing

Use feature branches and pull requests. Do not commit directly to `main`. Run unit tests before submitting changes and include test evidence in the PR.
