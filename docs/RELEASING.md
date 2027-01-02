# Releasing PixelBuddy

Releases are published on [GitHub Releases](https://github.com/nobuddyorg/PixelBuddy/releases) by
`.github/workflows/release.yml`, started by hand on GitHub (**Run workflow**) or by pushing a tag `vX.Y.Z`. Each
release has exactly one APK named `PixelBuddy-vX.Y.Z.apk`, its R8 mapping `PixelBuddy-vX.Y.Z-mapping.txt`, a
`SHA256SUMS` file for both and (for the public repository) a build-provenance attestation. The run also keeps a
signed App Bundle `PixelBuddy-vX.Y.Z.aab` for Google Play (#75) as a workflow artifact for 30 days; it is not
attached to the release.

## How the workflow works

| Job | Runs | Secrets |
|---|---|---|
| **build** | Format check, lint, unit and screenshot tests, coverage, unsigned release APK (`github` flavor) and App Bundle (`play` flavor), both with R8 + resource shrinking, APK size budget | none |
| **smoke** | Signs the unsigned APK with a throwaway key, installs it on an emulator, makes it home, presses Home and opens the settings; fails on a crash (`scripts/release-smoke.sh`, #246). **sign** waits for it | none |
| **sign** | `apksigner` with APK signature scheme v2 + v3 and verification of both schemes, `SHA256SUMS`; `jarsigner` for the App Bundle | keystore, in the protected `release` environment |
| **publish** | Checksum check, the mapping's checksum added, build-provenance attestation, GitHub Release with generated notes (and, when started by hand, the tag) | none (`GITHUB_TOKEN` only) |

Gradle and all third-party build code run without access to the keystore; the signing job runs no project code.

R8 renames classes and methods in the APK, so a shared crash report shows shortened names. The release's mapping turns
them back (#244); save the report as `crash.txt` and run:

```sh
$ANDROID_HOME/cmdline-tools/latest/bin/retrace PixelBuddy-vX.Y.Z-mapping.txt crash.txt
```

Releases before the mapping was attached have none; for those, only a rebuild of the tag can help, unverified.

Version numbers come from the tag: `versionName = X.Y.Z`, `versionCode = X·1,000,000 + Y·1,000 + Z`
(X ≤ 2099, Y and Z < 1000). Tags that don't match `vX.Y.Z` (leading zeros included) fail the build job, and so does
a version started by hand whose tag exists already, a version not higher than the latest release's, and a commit
that isn't on `main` (#170).

## One-time setup (maintainers)

### 1. Create the signing key

```sh
keytool -genkeypair -keystore pixelbuddy-release.keystore -storetype PKCS12 \
  -alias pixelbuddy -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=PixelBuddy"
```

> **Back up the keystore and both passwords offline** (e.g. a password manager plus an encrypted copy). Every
> future update must be signed with the same key. If it is lost, installed apps can't be updated and users have to
> uninstall first. Never commit the keystore; `.gitignore` excludes `*.jks` and `*.keystore`.

### 2. Create the protected `release` environment

Repository **Settings → Environments → New environment** `release`:

- **Required reviewers:** add yourself, so every release waits for approval before the key is used. Not optional
  (#170): anyone who can push a `v*` tag could otherwise have the key sign a build.
- **Deployment branches and tags:** "Selected branches and tags", add the tag rule `v*` and the branch rule `main`
  (a release started by hand runs on `main`). "No restriction" works too.
- **Environment secrets:**

  | Secret | Value |
  |---|---|
  | `KEYSTORE_BASE64` | `base64 -w0 pixelbuddy-release.keystore` (macOS: `base64 -i pixelbuddy-release.keystore`) |
  | `KEYSTORE_PASSWORD` | keystore password |
  | `KEY_ALIAS` | `pixelbuddy` |
  | `KEY_PASSWORD` | key password (for PKCS12 the same as the keystore password) |

Also limit who may create release tags: **Settings → Rules → Rulesets → New tag ruleset**, target `v*`, restrict
creations, updates and deletions to the maintainers (bypass list). The workflow itself refuses a tag on a commit that
isn't on `main`, and a version that isn't higher than the latest release's (it couldn't update it).

### 3. Note the certificate fingerprint

Publish the SHA-256 fingerprint of the signing certificate in the README so users can check it:

```sh
keytool -list -v -keystore pixelbuddy-release.keystore -alias pixelbuddy | grep SHA256
```

## Making a release

1. Make sure `main` is green.
2. Refresh the baseline and startup profiles if the app changed since they were last committed (#167): the release
   workflow builds without a device, so it ships the profiles in `app/src/main/generated/baselineProfiles/`. Take
   `baseline-prof.txt` and `startup-prof.txt` from the `startup` artifact of the latest CI run on `main` (its
   *Compare the baseline profile* step shows how far they are from the committed ones), put both there and merge that
   like any change. On an emulator or phone, `./gradlew :app:generateBaselineProfile` writes them in place. The
   baseline profile is compiled ahead of time on install from Google Play, and from GitHub Releases only in Android's
   background dexopt, often overnight. The startup profile helps from the first start on: R8 puts the classes home's
   start needs first in `classes.dex`. It holds only the start (`BaselineProfileGenerator.startup`), as one with more
   can make the start slower; the startup benchmark's start without any profile shows what it brings. R8 keeps the
   other classes in `classes.dex` too, after the startup ones (`gradle.properties`): its default, a `classes.dex` of the
   startup classes alone and a `classes2.dex` for the rest, repeats in each what both refer to, about 260 KB more APK.
3. The settings file (#249): if `core/data/src/test/resources/settings/schema-v1.txt` grew since the newest file in
   `settings/released/`, add one for the last release, written by that release on a phone:
   1. Install the release's APK from GitHub Releases on a phone or emulator (not a debug build: only a file a
      released build wrote shows what users have).
   2. Set up as much as possible: two cartridges, one with every part (look, apps, limits, rest), one of them loaded,
      groups, hidden apps, own names, own icons and pictures, a focus, time limits, the weather.
   3. Settings → *Back up & move* → *Export settings*. The export is a `.zip`; unpack its `pixelbuddy-settings.json`
      (`unzip -p PixelBuddy-settings-*.zip pixelbuddy-settings.json > vX.Y.Z.json`).
   4. The repository is public and the export names the phone's apps and the weather's place, so replace them:
      `scripts/anonymize-settings.py pixelbuddy-settings.json core/data/src/test/resources/settings/released/vX.Y.Z.json`.
      It changes only app names (to `com.example.appN`) and the place (to Berlin); every key and the layout stay.
      Commit that file and change nothing else in it. `SettingsFormatTest` reads every `.json` in that folder; run
      `./gradlew :core:data:testDebugUnitTest --tests '*SettingsFormatTest*'`.
   5. Point the "released" profile in `feature/home/src/test/.../HomeFlowProfiles.kt` at the new file, so home's flows
      run with it (#295), and run `./gradlew :feature:home:testDebugUnitTest --tests '*HomeFlowsTest*'`.

   `released/v1.15.0.json` is such an export, from a phone. `released/v1.14.0.json` is not: it was written by the
   v1.14.0 tag's own serializer in a test, as no phone with v1.14.0 was at hand. Both stay.

   And if this release adds data an older build would silently drop in a way that changes what it does (a new
   cartridge part, say), raise `SettingsSchema.CURRENT_VERSION` with an identity step first: older builds then refuse
   the file with "That file is from a newer PixelBuddy" instead of losing it.
4. Start it, either way:
   - **On GitHub, no clone needed:** Actions → Release → **Run workflow**, branch `main`, version `1.2.3`. The
     release creates the tag `v1.2.3` on the commit it built.
   - **With git:**

     ```sh
     git tag -a v1.2.3 -m "PixelBuddy v1.2.3"
     git push origin v1.2.3
     ```

5. Approve the `sign` job when GitHub asks, if the `release` environment has required reviewers.
6. Check the release page: one APK, its mapping, `SHA256SUMS`, generated notes. Stable releases are never marked as
   pre-release.
7. Install the APK on the test device over the previous release to confirm the update path.
8. For Google Play: download `play-bundle-v1.2.3` from the run's artifacts and upload the `.aab` in Play Console.
   The release key is the Play *upload key*; Google holds the app signing key (Play App Signing), so Play and GitHub
   installs have different signatures and can't update each other. The store listing, Play Console's forms:
   [PLAY.md](PLAY.md).

## Build flavors

The app has two flavors in the `store` dimension (`build-logic/.../AndroidApplicationConventionPlugin.kt`):

| Flavor | Built as | Differences |
|---|---|---|
| `github` (default) | the APK on GitHub Releases | "Buy me a coffee" opens buymeacoffee.com/nobuddy in the browser; no Google Play code. Has the lock service, so a gesture can lock the screen (#16), open the power menu or take a screenshot (#382) |
| `play` | the App Bundle for Google Play | Coffees through Google Play Billing (#77): adds the library and `com.android.vending.BILLING`. No lock service ([PLAY.md](PLAY.md#accessibility-api-declaration)) |

Both share the package name and version code. CI, the emulator tests and the benchmarks use `github`; `play` is
built, unit-tested and linted too.

### Coffees in Play Console (once)

The Play build sells two consumable one-time products. Without them its coffee page says Google Play has none.

1. Play Console → **Settings → Payments profile**: link one (the link is permanent).
2. **Monetize with Play → Products → One-time products → Create**, twice:

   | Product ID | Name (en-US / de-DE) | Suggested price |
   |---|---|---|
   | `coffee_small` | Small coffee / Kleiner Kaffee | 1.99 € |
   | `coffee_large` | Large coffee / Großer Kaffee | 4.99 € |

   Activate both. The IDs are in `PlayCoffeeShop.COFFEE_IDS`; the names show in the app as Play has them.
3. Purchases are consumed right away, so a coffee can be bought again. Test them with a license tester
   (Settings → License testing) on the internal track; testers aren't charged.
4. Data safety form: PixelBuddy keeps no purchase data and sends none anywhere; Google Play handles the payment
   (`PRIVACY.md`). The whole form: [PLAY.md](PLAY.md#data-safety).

## APK size budget

`.github/apk-size-budget` holds the maximum release APK size in bytes; CI and the release workflow fail above it,
and CI shows the size in the job summary. It was the measured size plus about 20 % headroom: 3,340,000 bytes from
2,781,900 for the complete MVP (#15). The features after the MVP (#81 to #110: moving sky, notification access,
gestures, launch pause, rename, settings in sections with a search, advanced settings) brought the release APK to
3,396,932 bytes, almost all of it code (`classes.dex` is stored uncompressed for faster loading). The budget is now
3,500,000 bytes, the "under 3.5 MB" the README promises. Time limits (#97) and focus mode (#95) took it to
3,525,308 bytes. Keeping only the English and German resources (`localeFilters` in `app/build.gradle.kts`) then
dropped the libraries' strings in about 85 other languages and brought it down to 3,240,400 bytes. The fixes and
features up to #182 brought it to 3,505,985 bytes; leaving out three of the four identical copies of the Apache licence
that AndroidX libraries bring took it back to 3,494,745. The week in skies (#199) and the pixel pet's small finds
(#200) took it to 3,550,713, almost all of it code again, so the budget became 3,600,000 bytes. The fixes up to #213
brought it to 3,591,665; the less-retro choices (#214: the phone's font, original icons in their shapes and themed,
your own background picture made retro, "How retro?", the clock styles, smooth battery and weather) took it to
3,647,469, again almost all code, so the budget became 3,700,000 bytes. The fixes and the media look up to #219 brought
it to 3,683,833; cartridges with the complete look, the space around the cartridge and the triple tap (#221) took it to
3,700,749, so the budget is now 3,800,000 bytes ("under 3.8 MB" in the README). Release builds then left out
DataStore's unused native library and the AndroidX `META-INF/*.version` files, and let R8 remove Kotlin's parameter
null checks (`-processkotlinnullchecks remove` in `app/proguard-rules.pro`): 3,595,283 bytes (#222). That option
acted on every library in the APK too, so R8's default is back (#245); with the fixes up to #252 the APK is
3,662,855 bytes. The fixes, the flow tests and the wash for the pixel pet (#301) brought it to 3,786,956 bytes; tucking
it in and brushing its teeth (#302) added only 1,592 bytes of content but took the APK to 3,803,540: the three
uncompressed native libraries (`lib/*/libandroidx.graphics.path.so`) are stored page-aligned, and the padding before
them moves by up to a page each as `classes.dex` grows, about 15 KB of it here. So the budget is now 3,900,000 bytes
("under 3.9 MB" in the README), with room for that padding. The retro worlds over the sky (#303) are drawn in code,
about 25 KB of `classes.dex` each: the framework with the first two took the APK to 3,854,020 bytes, the noir city and
the haunted mansion to 3,903,520. For all eleven worlds the budget became 4,200,000 bytes ("under 4.2 MB" in the
README). Thirteen pet kinds (#323, #325), two more worlds (#327, #328) and the world of the day (#329) took the
signed APK to about 4,165,000 bytes; for the rare surprises in every world and the gesture that calls one up (#332),
drawn in code like the worlds, the budget is now 4,400,000 bytes ("under 4.4 MB" in the README). The startup profile
took the unsigned APK from 4,203,848 to 4,269,384 bytes: R8 optimizes less across the line between the start's classes
and the others. With the world picker's previews (#337), sharing a cartridge (#336) and the pet's plays with its
finds the APK came to about 4,410,000 bytes; the budget is now 5,000,000 bytes ("under 5 MB" in the README), room for
more of the same without a raise each time. Raise the budget only on purpose, in its own commit with the reason.
