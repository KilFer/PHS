# PHS — Pebble Health Sync

Android companion app for Pebble smartwatches. Receives health data logged by the watch (minute-by-minute movement and heart rate) via PebbleKit DataLogging, runs it through a local processing pipeline to detect sleep and activity sessions, and syncs the results to a personal dashboard API.

## Features

- **Background data collection** — foreground service with PebbleKit DataLogging; persists across reboots
- **Sleep detection** — Kraepelin algorithm ported from JS: detects sleep, restful sleep, naps, and ongoing (open) sessions
- **Activity detection** — identifies active sessions from VMC/step data with HR zone breakdown
- **Local-first storage** — Room database; data survives offline periods
- **Automatic sync** — WorkManager uploads sessions and daily summaries to the dashboard API; retries on network failure
- **Today screen** — Compose UI showing today's sleep score, active minutes, steps, and session list
- **Sessions screen** — recent session history with type, duration, and heart rate

## Architecture

```
Pebble watch
     │  PebbleKit DataLogging
     ▼
PebbleService (foreground)
     │  MinuteRecord / EventRecord (binary LE structs)
     ▼
RawMinuteDao ──────────────────────────────► Room DB (phs.db)
     │                                            │
     ▼                                            │
ProcessingEngine (pure object)              DAOs (read)
  ├── SleepDetector                              │
  ├── ActivityDetector                           ▼
  ├── HRZoneCalculator              TodayViewModel / SessionsViewModel
  └── HealthScoreCalculator                      │
     │                                           ▼
     ▼                                     Compose UI
HealthSessionDao / DailySummaryDao
     │
     ▼
SyncWorker (WorkManager)
     │  POST /api/phs/sessions
     │  POST /api/phs/daily
     ▼
Dashboard API (dashboard.belaza.me)
```

## Tech Stack

| Component | Library / Version |
|-----------|-------------------|
| Language | Kotlin 2.1.0 |
| UI | Jetpack Compose (BOM 2025.05), Material 3 |
| Database | Room 2.7.1 |
| DI | Hilt 2.55 |
| Background work | WorkManager 2.10.0 |
| HTTP | Retrofit 2.11.0 + OkHttp 4.12.0 |
| Secret storage | androidx.security-crypto 1.1.0-alpha06 |
| Build | AGP 8.7.0, KSP 2.1.0-1.0.29 |
| Min SDK | 34 (Android 14) |
| Target SDK | 36 |

## Project Structure

```
android/app/src/main/java/eu/belaza/phs/
├── PHSApp.kt                        Application class (@HiltAndroidApp)
├── MainActivity.kt                  Entry point, nav host
├── pebble/
│   ├── PebbleConstants.kt           Watch app UUID
│   ├── PebbleDataReceiver.kt        DataLogging receiver, routes by payload size % record size
│   ├── PebbleService.kt             Foreground service, orchestrates receive → process → sync
│   ├── BootReceiver.kt              Restarts service after device reboot
│   └── dto/
│       ├── MinuteRecord.kt          12-byte LE struct (ts, vmc, steps, hr, orientation)
│       └── EventRecord.kt           14-byte LE struct (ts, eventType, sessionType)
├── data/local/
│   ├── AppDatabase.kt               Room DB v2 with MIGRATION_1_2
│   ├── entity/
│   │   ├── RawMinuteEntity.kt       Raw per-minute data from watch
│   │   ├── HealthSessionEntity.kt   Processed session (sleep/activity/nap)
│   │   └── DailySummaryEntity.kt    Per-day aggregated summary
│   └── dao/
│       ├── RawMinuteDao.kt
│       ├── HealthSessionDao.kt
│       └── DailySummaryDao.kt
├── processing/
│   ├── Models.kt                    MinuteData, DetectedSession data classes
│   ├── ProcessingEngine.kt          Orchestrator; pure object, no DI
│   ├── SleepDetector.kt             Kraepelin sleep detection algorithm
│   ├── ActivityDetector.kt          Activity session detection
│   ├── HRZoneCalculator.kt          HR zone breakdown (zones 1–5)
│   └── HealthScoreCalculator.kt     Daily score computation
├── sync/
│   ├── DashboardApi.kt              Retrofit interface
│   ├── SyncWorker.kt                @HiltWorker, batched POST, retry on IOException
│   └── dto/
│       ├── SessionDto.kt            Snake_case JSON DTO for sessions
│       └── DailySummaryDto.kt       Snake_case JSON DTO for daily summaries
├── di/
│   └── AppModule.kt                 Hilt module (DB, DAOs, OkHttp, Retrofit)
└── ui/
    ├── today/
    │   ├── TodayViewModel.kt        Today's summary from Room
    │   └── TodayScreen.kt           Sleep score, active minutes, steps, session cards
    └── sessions/
        ├── SessionsViewModel.kt     Recent sessions from Room
        └── SessionsScreen.kt        Session history list
```

## Data Flow Detail

### Receiving data from the watch

The Pebble app logs data in two record types via DataLogging:

- **MinuteRecord** (12 bytes, LE): one record per minute — timestamp, VMC (motion count), steps, heart rate BPM, orientation
- **EventRecord** (14 bytes, LE): session boundary markers — timestamp, event type (start/end/daily marker), session type (sleep/activity)

`PebbleDataReceiver` routes incoming payloads by `data.size % SIZE`: payloads whose size is a multiple of 12 (but not 14) go to the minute handler; multiples of 14 go to the event handler.

### Processing

`ProcessingEngine.process(rawMinutes)` is a pure function — no database access, deterministic output:

1. **SleepDetector** — sliding-window VMC score; commits sleep sessions when consecutive wake minutes exceed threshold; detects restful sleep (deep phases); relabels naps based on time-of-day
2. **ActivityDetector** — identifies active sessions from step/VMC data
3. **HRZoneCalculator** — splits session minutes into 5 HR zones
4. **HealthScoreCalculator** — computes daily sleep and activity scores

Returns `ProcessingResult(sessions, dailySummaries)` which `PebbleService` persists to Room.

A `DAILY_MARKER` event triggers reprocessing of the full day's raw minutes to produce the final daily summary.

### Sync

`SyncWorker` (WorkManager, `KEEP` deduplication) reads unsynced sessions and daily summaries, POSTs them to the dashboard API, and marks them synced on success. `IOException` → retry; 4xx → permanent failure.

API key is stored in `EncryptedSharedPreferences` and injected into every request via an OkHttp interceptor.

## Setup

### Prerequisites

- Android Studio Hedgehog or later (AGP 8.7.0)
- Java 17
- A Pebble watch with the PHS watchapp installed (separate repository)
- Access to the dashboard API with a valid API key

### Build

```bash
cd android
./gradlew assembleDebug
```

### Configuration

The dashboard API key must be set in `EncryptedSharedPreferences` under the key `phs_api_key`. In the current MVP this is written programmatically on first launch (settings screen not yet implemented).

### Run tests

```bash
cd android
./gradlew test
```

All unit tests run on the JVM — no emulator needed.

## Known Limitations

- **PebbleKit stub** — the AAR in `android/app/libs/` is a minimal stub that satisfies the JVM compiler and allows unit tests to pass. It does not contain real PebbleKit binaries. A device build requires the real PebbleKit AAR (not redistributable; extracted from the official Pebble Android app).
- **No settings UI** — the API key must be injected manually in the current MVP.
- **No app-side Pebble watchapp** — the companion requires a matching watchapp installed on the Pebble (separate project).

## Database Schema

Room database version 2. Schema:

**`raw_minutes`** — raw per-minute records from the watch (ts, vmc, steps, heartRateBpm, orientation, processedAt)

**`health_sessions`** — detected sessions (id, type, startTs, endTs, durationMin, steps, hrAvg/Min/Max, zone1–5Min, ongoing, syncedAt)

Session types: `sleep`, `restful_sleep`, `nap`, `restful_nap`, `activity`

**`daily_summaries`** — per-day aggregates (date, steps, activeMin, hrAvg, sleepMin, restfulSleepMin, sleepScore, vmc, syncedAt)

## API Contract

All requests include the `X-PHS-API-Key` header.

```
POST /api/phs/sessions
Content-Type: application/json

[{ "id", "type", "start_ts", "end_ts", "duration_min", "steps",
   "hr_avg", "hr_min", "hr_max",
   "zone1_min" … "zone5_min", "ongoing" }]

POST /api/phs/daily
Content-Type: application/json

[{ "date", "steps", "active_min", "hr_avg",
   "sleep_min", "restful_sleep_min", "sleep_score", "vmc" }]
```

## License

Private project.
