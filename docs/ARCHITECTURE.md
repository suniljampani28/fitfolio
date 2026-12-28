# Architecture and engineering plan

## Current implementation

Fitfolio is a single-module, local-first Android app using Kotlin and Jetpack Compose.

- **Presentation:** Compose screens, a small number of screen-level state holders, and simple tab state in `MainActivity`.
- **Persistence:** feature-specific stores use SharedPreferences JSON (`gym`, `bca`, `settings`, `profile`). Gym photos from earlier versions may exist under app-private files.
- **Health data:** Health Connect read permissions and aggregate queries are implemented in the workout feature. Garmin data is indirect: Garmin Connect → Health Connect → Fitfolio.
- **Tests:** JVM unit tests cover core plan-engine and analytics behavior.

This is a useful foundation, but not yet a complete production architecture. Stores are coupled to Android Context, screen state is not consistently exposed through ViewModels, and SharedPreferences JSON is not a robust long-term store for a growing time-series workout history.

## Data safety principles

1. Never clear, replace, or migrate a user's live data without validating the complete source first.
2. Keep backward compatibility for existing SharedPreferences keys and backup files.
3. Make migrations idempotent and versioned; retain a recoverable pre-migration backup until verification succeeds.
4. Treat health metrics as sensitive personal data. Request only the minimum Health Connect permissions, explain why each is needed, and never upload them without explicit consent.
5. Do not claim direct Garmin integration. The current integration reads records Garmin Connect has already written to Health Connect.
6. Do not infer readiness, injury status, or medical advice from wearable metrics. Any training guidance must be clearly framed as non-medical.

## Incremental target architecture

```text
Compose UI
  └── ViewModel (StateFlow<UiState>, user intents)
        └── Domain use cases (training rules, analytics, validation)
              └── Repository interfaces
                    ├── Room (workouts, sets, body reports, profile metadata)
                    ├── DataStore (small preferences)
                    └── Health Connect data source (permission-gated, read-only)
```

Introduce this by feature, not as a rewrite. First extract repository interfaces around the existing stores, then add Room with explicit entities/DAOs and a one-time migration from the existing JSON format. Keep old reads available until migration verification and tests pass. Do not delete legacy keys immediately.

## Engineering workstreams

### P0 — reliability and data protection
- Version and validate backup files before restore.
- Bound backup input size and reject malformed/unsupported values.
- Add rollback behavior for restore failures and test old backup compatibility.
- Fix empty Health Connect state detection for all supported metrics.
- Add CI for unit tests and debug APK assembly.
- Add project setup, architecture, privacy, and release documentation.

### P1 — maintainability
- Extract repositories and ViewModels with immutable UI state and StateFlow.
- Move business rules out of Composables.
- Add Room schema, DAOs, indexes, and tested legacy migration.
- Add DataStore for small user preferences if/when it provides a clear benefit.
- Add navigation and dependency injection only when the resulting complexity is justified.

### P2 — fitness product quality
- Validate workout inputs and units consistently.
- Add exercise substitution and muscle-volume explainability.
- Add robust PR and progression calculations with tests.
- Improve Health Connect freshness, source attribution, permission-revocation handling, and date/time-zone behavior.
- Add optional recovery context only as descriptive information, not medical diagnosis.

### P3 — release readiness
- Compose UI and instrumentation tests on critical user journeys.
- Accessibility and responsive-layout audit.
- Release signing, Play Console declarations, privacy policy, crash/diagnostic strategy, and staged rollout plan.
- Validate backup/restore and upgrade behavior on physical devices.

## Release gates

A green CI build is only an engineering gate, not proof of production readiness. Before a public release, verify on real devices and real upgrade paths: backup restore, interrupted restore recovery, permission denial/revocation, Health Connect unavailable, time-zone changes, process death during a workout, notification behavior, and app upgrade from the currently published version.

## Known limitations to resolve before claiming production readiness

- Current primary persistence is SharedPreferences JSON, not Room.
- Backup excludes app-private photos/binary files.
- Health Connect refresh is user-triggered; freshness and source timestamps are not yet displayed.
- Current test suite is primarily JVM unit tests; end-to-end Android flows need instrumentation coverage.
- No verified Play release signing, privacy policy, store declarations, crash reporting, or physical-device QA evidence is present in the repository.
