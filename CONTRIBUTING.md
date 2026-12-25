# Contributing to PixelBuddy

## No outside contributions

PixelBuddy is a personal hobby project. I don't accept pull requests, issues or feature requests from outside the
project; they are closed without review. That keeps the project small enough to finish and maintain in spare time.

The one exception is security: please report vulnerabilities privately as described in [SECURITY.md](SECURITY.md),
not as a public issue.

You are welcome to fork it. The [MIT License](LICENSE) lets you use, change and redistribute the code in your own
fork without asking. There is no support for forks; use your own `applicationId` and signing key (see
[docs/RELEASING.md](docs/RELEASING.md)) so your builds install next to the official ones.

The rest of this guide describes how the project itself is worked on and applies to a fork just as well: every
change is one focused pull request with green CI, following [docs/PLAN.md](docs/PLAN.md).

## Setup

- JDK 17 or newer (CI uses 21).
- Android SDK with platform `android-37.2` (`sdkmanager "platforms;android-37.2"`). Android Studio installs it on
  first sync; otherwise point `ANDROID_HOME` or `local.properties` (`sdk.dir=...`) at your SDK.

## Commands

| What | Command |
|---|---|
| Everything CI runs | `./gradlew spotlessCheck ciCheck -Proborazzi.test.compare=true && scripts/check-screenshots.sh` (build, lint of both flavours, unit and screenshot tests, coverage, unused libraries, the Play bundle; the release workflow runs the same, #171), plus `python3 -m unittest discover -s scripts`, `scripts/check-dead-code.py` and `scripts/check-listing.py fastlane/metadata/android` |
| Debug APK | `./gradlew :app:assembleGithubDebug` (installs next to a release build as `…pixelbuddy.debug`); `assemblePlayDebug` for the Google Play build (#77) |
| Unit tests | `./gradlew testDebugUnitTest :core:pixel-engine:test :core:search:test` |
| Lint | `./gradlew :app:lintGithubDebug :app:lintPlayDebug` (covers all modules) |
| Format | `./gradlew spotlessApply` |
| Coverage report | `./gradlew :koverHtmlReportUnit` → `build/reports/kover/htmlUnit/index.html` |
| Screenshot tests | `./gradlew verifyRoborazziDebug`; after an intended UI change `./gradlew recordRoborazziDebug`. `ScreenSizesTest` shows home on the most common screen sizes, a foldable and a tablet (#184) |
| Pixel engine golden images | `./gradlew :core:pixel-engine:test`; after an intended change add `-Dpixelengine.record=true` and review `core/pixel-engine/src/test/resources/golden` |
| Emulator smoke and layout tests (CI: API 29 at 360 × 800 dp, 33 at 411 × 914 dp, 37 at 384 × 832 dp, the most common screens, #184) | `./gradlew :app:connectedGithubDebugAndroidTest` with an emulator or phone connected; to try a screen size first `adb shell wm size 720x1600` and `adb shell wm density 320` (undo with `reset`). Home's screenshots land in `app/build/outputs/connected_android_test_additional_output` |
| Baseline profile | Committed in `app/src/main/generated/baselineProfiles` and shipped by both flavours (#167). Regenerate with `./gradlew :app:generateBaselineProfile` (API 33+ emulator or phone; add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR` on an emulator), or take it from CI's `startup` artifact; see [docs/RELEASING.md](docs/RELEASING.md) |
| Startup benchmark (CI budget: `.github/startup-budget-ratio`, PixelBuddy's cold start relative to the system Settings app's on the same emulator, the highest ratio of the first CI runs (0.42, 0.51) plus 25 %) | `./gradlew :baseline-profile:connectedBenchmarkReleaseAndroidTest`, `scripts/reference-startup.sh build/reference-startup.txt`, then `scripts/check-startup.py baseline-profile/build/outputs/connected_android_test_additional_output build/reference-startup.txt` |
| Frame timing (#55: scrolling all apps, dragging the rail, typing a search, opening an app's menu; #81: idle home and dragging the rail with the moving sky on, animations switched on for these two; #261: scrolling, the rail and the search again on 300 synthetic apps, the tests named `…ManyApps`, which only the benchmark build has; CI budget per test in `.github/frame-budget.json`, about 1.4 times the highest value CI had measured by December 2026, null to only report, the 90th percentile of CPU time per frame scaled by the Settings startup) | Runs with the startup benchmark; `scripts/check-frames.py baseline-profile/build/outputs/connected_android_test_additional_output build/reference-startup.txt`. On a phone: `./gradlew :baseline-profile:connectedBenchmarkReleaseAndroidTest` and read `frameOverrunMs` (negative is good: time to spare per frame) |
| Memory (#56: heap and anonymous RSS while home starts and shows every app; #261: the same with 300 synthetic apps, `homeMemoryManyApps`; CI limits in kB per test in `.github/memory-budget.json`, null to only report) | Runs with the startup benchmark; `scripts/check-memory.py baseline-profile/build/outputs/connected_android_test_additional_output` |
| Monkey test (#295: random taps, swipes and keys as the home app, once with nearly everything on and once from a fresh install; nightly and by hand in CI's *Monkey* workflow, with a seed and an event count) | Emulator like CI's (API 33, Pixel 6 profile, animations off), `./gradlew :app:assembleGithubDebug :app:assembleGithubDebugAndroidTest`, then `scripts/monkey.sh -s <seed> -n <events> -p seeded\|fresh\|both`; outputs in `build/monkey` |
| Memory leaks | Debug builds include LeakCanary (a "Leaks" app appears next to the debug build) and the emulator tests fail on a leak; release builds don't include it |
| Unused code | `scripts/check-dead-code.py`, about a second: Kotlin declarations whose name stands nowhere else. `git config core.hooksPath .githooks`, once per clone, runs it before each commit |
| Unused libraries | `./gradlew buildHealth` (part of `ciCheck`) → `build/reports/dependency-analysis/build-health-report.txt` |
| CI check scripts (benchmarks, store listing, aapt2 checksums) | `python3 -m unittest discover -s scripts` |
| Store listing limits (#75: Google Play's title, short and full description) | `scripts/check-listing.py fastlane/metadata/android` |
| Mutation tests (nightly in CI; it fails below the mutation score and line coverage in each module's `pitest {}`, #174) | `./gradlew :core:pixel-engine:pitest :core:search:pitest` → `core/<module>/build/reports/pitest/index.html` |
| README screenshots (#71: real apps on an emulator with the Play Store image) | Actions → *README screenshots* → run on a branch; it commits `docs/screenshots/`. Locally on an emulator: `./gradlew :app:connectedGithubDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.nobuddyorg.pixelbuddy.ReadmeScreenshots -Pandroid.testInstrumentationRunnerArguments.readmeScreenshots=true`, then `adb pull /data/local/tmp/readme-screenshots` |

Reference screenshots are recorded on Linux, like CI. Rendering on macOS or Windows can differ slightly; if
`verifyRoborazziDebug` fails locally without a UI change, rely on CI. CI compares every screenshot in one run
(`-Proborazzi.test.compare=true`, then `scripts/check-screenshots.sh`, #247), so its reports artifact holds a
`*_compare.png` for each picture that changed. Each screenshot test captures one picture, so a local
`verifyRoborazziDebug` reports every difference too.

## Code style

- Kotlin, formatted by ktlint (`ktlint_official`) through Spotless. Run `spotlessApply` before committing.
- Kotlin warnings and Android Lint warnings fail the build. Fix them instead of suppressing; if a suppression is
  really needed, keep it as narrow as possible and add a comment explaining why.
- `:core:pixel-engine` and `:core:search` are pure Kotlin/JVM with explicit API mode: no Android imports there.
- All user-visible text goes into string resources, in **English and German** (`values/` and `values-de/`).
  Lint fails on hard-coded text and missing translations.
- No DI framework, no navigation library, no Room (see the plan).
- Keep the permission list in [PRIVACY.md](PRIVACY.md) in sync with the manifest.
- Gesture code: a gesture detector is not added, removed or re-keyed by state the gesture itself changes; it stays
  attached and reads the condition when a gesture starts (through `rememberUpdatedState`). Taking a pointer-input
  modifier off home ends every touch on home: in 1.15.0 a drag along the rail stopped at its first letter, because
  that letter opened the list of all apps and took home's sideways swipes off (#295).

## Words

The same thing has one name in each language (#279), in the app, the README and the store listing:

- German: "Telefon", never "Handy" or "Gerät"; "Startbildschirm", not "Home"; "Aussehen", not "Look"; durations as
  "25 Min." and "2 Std.", everywhere, and "du" with imperatives ("Erlaube …", not "Erlauben").
- English: US spelling ("favorites", "color", "gray", "center", "behavior", "license", "canceled", "kilometers");
  the settings search keeps the UK spelling among its keywords ("favourites", "colour"), nowhere else. "Home" is
  PixelBuddy's screen in running text ("on home"), "Home screen" as a title.
- One name per thing, in both languages: "Focus mode"/"Fokusmodus" for the mode, never "a focus"/"ein Fokus" as a
  noun; "Wait before opening"/"Wartezeit vor dem Öffnen" for the moment before a chosen app opens, so "pause" is
  left to focus mode and the music controls; "Last used app"/"Zuletzt genutzte App" for the extra row on home
  ("Last used"/"Zuletzt genutzt" as its marker); "button"/"Schaltfläche" for an on-screen button.
- Durations go through `shortDuration` in `:core:design-system` ("25 min", "1 h 30 min"; "25 Min.", "1 Std. 30 Min."),
  never a string set of their own.

## Tests

- New logic comes with unit tests; Android behaviour with Robolectric tests; UI with Compose UI tests and, for
  visual changes, Roborazzi screenshots.
- What a user does across screens, from the settings to home and back, is a flow test in `app` (`AppFlows.kt`, #295):
  the app's own wiring, home and the settings as Android starts them, and what home then shows.
- Interaction tests that touch gestures or what home shows (the favorites, the list of all apps, the search) run
  under `HomeFlowsTest`'s profiles too: default settings, a settings file from a released version, everything on, and
  right to left at a large font (`HomeFlowProfiles.kt`); add a flow there rather than one more test with the defaults.
  The most important of them also run on CI's emulators with real touches through Android's input pipeline, under
  settings like the v1.15.0 phone's (`HomeFlowsOnDeviceTest`): Compose's test input skips that pipeline.
- A monkey test sends thousands of random taps, swipes and keys to the debug build as the home app on an emulator
  (`scripts/monkey.sh`, #295): once with nearly everything on (seeded by `MonkeySeed` in `app/src/androidTest`) and
  once from a fresh install, in the setup. It fails on a crash or an ANR of PixelBuddy and on a monkey that doesn't
  finish, naming the seed and the first lines of the stack. It also fails on a memory leak LeakCanary finds, except
  the libraries' own bugs in `KNOWN_LEAKS` (`scripts/check-monkey.py`). It runs nightly, by hand (Actions → *Monkey*,
  with a seed and an event count) and on pull requests that change it; the artifact has the monkey's output and the
  logcat. The same seed on an emulator like CI's sends the same events:
  `scripts/monkey.sh -s <seed> -n <events> -p <pass>`.
- Merged line coverage must stay at 80 % or more (`:koverVerifyUnit`); the pixel engine and search at 90 % or
  more (`:core:pixel-engine:koverVerify`, `:core:search:koverVerify`).
- **Never commit brand icon files** (trademarks). Try the neon outlines on real app icons locally and share
  comparisons only in the issue or pull request; tests and fixtures use synthetic icons (`Synth.kt`). Screenshots of
  PixelBuddy showing installed apps, like the README's (`docs/screenshots/`), are fine.

## Dependencies

- Versions live in `gradle/libs.versions.toml`. Add new libraries only when needed, and prefer AndroidX and
  platform APIs. A library or a declaration that nothing uses fails CI: remove it. If one is needed all the same, exclude
  it in the root `build.gradle.kts` or in `scripts/check-dead-code.py`, with the reason.
- Gradle verifies every dependency against `gradle/verification-metadata.xml`. After adding or updating one:

  ```sh
  scripts/write-verification-metadata.sh
  ```

  Review the diff: only the expected artifacts should change. Gradle only records the `aapt2` jar of your OS: when AGP
  changes, run `scripts/aapt2-checksums.py gradle/verification-metadata.xml` to add the other platforms' from Google
  Maven (CI fails without them, #168).
- Dependabot opens weekly update PRs. For Gradle updates, a workflow regenerates the checksums and pushes them to
  the Dependabot branch; review that commit like any other change.

## Pull requests

- Branch from `main`, keep the PR focused on one issue, and link it (`Closes #123`).
- Fill in the PR template. Describe what you tested, on which device or emulator if relevant.
- CI must be green: formatting, lint, unit and screenshot tests, coverage and CodeQL.
- Commits: short imperative subject line (`Add alphabet rail drag handling`), details in the body when useful.
