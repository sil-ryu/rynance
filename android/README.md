# Rynance — Android client

Native Android app for Rynance (Kotlin, Jetpack Compose + Material 3, single activity).
It talks to the Next.js backend in `../backend` using the contract in `../docs/API.md`.

## Requirements

- Android Studio (a recent stable release that supports AGP 9.4)
- Android SDK Platform **37** (compileSdk/targetSdk 37, minSdk 26)
- JDK 17+ (Android Studio's bundled JBR is fine)

Versions: AGP 9.4.1 · Gradle 9.8.1 (wrapper) · Kotlin 2.4.21 · Compose BOM 2026.09.00.
AGP 9 compiles Kotlin itself ("built-in Kotlin"), so `org.jetbrains.kotlin.android` is not applied in `app/`.

## Open & run

1. Android Studio → **Open** → select this `android/` folder.
2. Let Studio install SDK Platform 37 if it asks (and accept the licenses yourself).
   It writes `local.properties` with your `sdk.dir`.
3. Start the backend: `cd ../backend && npm run dev` (listens on port 3000).
4. Run the `app` configuration on an emulator or device.

Command line (after the SDK is installed):

```bash
./gradlew :app:assembleDebug        # build
./gradlew :app:testDebugUnitTest    # JVM unit tests (Money, countdowns, allocation math, rules…)
./gradlew :app:installDebug         # install on a connected device/emulator
```

## Backend address: emulator vs. phone

| Where the app runs | Base URL |
|---|---|
| Android emulator | `http://10.0.2.2:3000/api/v1/` (default for debug builds, `BuildConfig.API_BASE_URL`) |
| Physical phone on the same Wi-Fi | `http://<your PC's LAN IP>:3000/api/v1/`, e.g. `http://192.168.1.20:3000/api/v1/` |

Change it at runtime: on the sign-in screen tap **Server → Change** (or **Codex → Server** once signed in).
You can type just `192.168.1.20:3000`; the app adds `http://` and `/api/v1/`. **Test connection** calls `GET /health`.
For a phone, make sure the backend listens on all interfaces (e.g. `next dev -H 0.0.0.0`) and the Windows firewall allows port 3000.

Cleartext HTTP is allowed **only in debug builds** (`app/src/debug/res/xml/network_security_config.xml`).
Release builds require HTTPS; set the release `API_BASE_URL` in `app/build.gradle.kts`.

## Security gate (biometrics)

Creating or releasing a vault unlock, and saving Codex changes (settings, bank link, server address), require
`BiometricPrompt` (strong biometric or device PIN/pattern; weak biometric or credential on Android 9–10).
A fresh emulator has no screen lock: **debug builds skip the gate with a snackbar notice**; release builds refuse
until a screen lock is set. To test the real prompt on an emulator, set a PIN and enroll a fingerprint in
Settings → Security, then use the emulator's *Extended controls → Fingerprint*.

## Background sync

`SyncWorker` (WorkManager, every 12 h, network required) calls `POST /bank/sync` and posts a notification when
income was allocated, and at most once a day when the daily safe spend is low. On Android 13+ the app asks for the
notification permission after sign-in.

## Code map

```
com.rynance.app
├── RynanceApp / AppContainer   manual DI (OkHttp, Retrofit, DataStore, repositories)
├── MainActivity                FragmentActivity (needed by BiometricPrompt), hosts Compose
├── data/remote                 Retrofit API, DTOs (dto/), interceptors, ApiResult + ErrorMapper
├── data/repo                   Auth / Finance / Settings repositories
├── data/prefs                  DataStore: token, server override, worker state
├── domain/model                Money (TRY minor units), TimeFormat, AllocationMath, rules, IBAN
├── ui/navigation               auth gate + bottom navigation
├── ui/<feature>                auth, sanctum, vault, forge, purse, oracle, codex (Screen + ViewModel)
├── ui/components, ui/theme     Zen × Cyberpunk × Medieval design system
├── ui/security                 BiometricPrompt gate
└── work                        SyncWorker, notifications
```

Money is always `Long` minor units (kuruş) end to end; formatting (`₺22.500,00`) happens only in the UI.
