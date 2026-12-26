# Loupe — agent notes

Personal Android gallery (spec: `docs/SPEC.md`). Repo: PUBLIC,
github.com/skltn-ez/Loupe, branch `main`, remote `origin` set.

## Rules

- Device install: only after lint + FULL unit test run are green; only
  `adb install -r`; NEVER `adb uninstall`, `pm clear` or anything that wipes app
  data; if install fails, log it and continue.
- Release signing from day one: signingConfig reads LOUPE_STORE_FILE,
  LOUPE_STORE_PASSWORD, LOUPE_KEY_ALIAS, LOUPE_KEY_PASSWORD from
  ~/.gradle/gradle.properties (already set up, outside the repo). If missing, the
  release build FAILS with a clear message; never fall back to the debug key.
  Never install debug builds on the phone. Never print the passwords.
- applicationId is com.sira.loupe forever. Never change it.
- Bump `versionCode` by 1 for every tagged phase and keep `versionName` in
  step (phase 4 = versionCode 2 / "0.4").
- Repo is public: secrets never in the repo. Run the git grep check before every
  push.
- Toolchain pinned in gradle/libs.versions.toml (Gradle, AGP, Kotlin,
  compileSdk/targetSdk, libraries). Agents must NOT upgrade them on their own.
- One commit per task; `git add` specific paths, never `git add -A`; never rewrite
  history or force-push.
- Logic touching dates, durations, counts or storage gets unit tests. Flaky tests
  are fixed at the root (fakes, fake clocks), never with longer timeouts.
- `.gitignore` must include: `*.jks`, `*.keystore`, `key.properties`,
  `local.properties`, `/build`, `/app/build`, `.gradle/`, `.idea/`, `*.apk`.
- Before EVERY push run `git grep -i -n "password\|storepass\|\.jks"` and confirm
  nothing secret is tracked.

## Pinned toolchain (gradle/libs.versions.toml)

| Tool | Version |
|---|---|
| Gradle | 8.14.3 |
| Android Gradle Plugin | 8.11.1 |
| Kotlin | 2.2.0 |
| compileSdk / targetSdk | 36 |
| minSdk | 33 |
| build-tools | 36.0.0 |
| Compose BOM | 2026.06.01 |
| androidx.activity:activity-compose | 1.10.1 |
| androidx.lifecycle (viewmodel-compose) | 2.8.7 |
| androidx.navigation:navigation-compose | 2.9.2 |
| io.coil-kt.coil3:coil-compose / coil-video | 3.2.0 |
| androidx.room:room-ktx | 2.7.2 |
| org.jetbrains.kotlinx:kotlinx-coroutines(-android) | 1.10.2 |
| ML Kit text / Devanagari / barcode (Play services) | 19.0.2 / 16.0.2 / 18.3.1 |
| junit | 4.13.2 |
