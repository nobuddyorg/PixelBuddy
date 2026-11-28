# Releasing PixelBuddy

Releases are published on [GitHub Releases](https://github.com/nobuddyorg/PixelBuddy/releases) by
`.github/workflows/release.yml`, started by hand on GitHub (**Run workflow**) or by pushing a tag `vX.Y.Z`. Each
release has exactly one APK named `PixelBuddy-vX.Y.Z.apk`, a `SHA256SUMS` file and (for the public repository) a
build-provenance attestation. The run also keeps a signed App Bundle `PixelBuddy-vX.Y.Z.aab` for Google Play (#75) as
a workflow artifact for 30 days; it is not attached to the release.

## How the workflow works

| Job | Runs | Secrets |
|---|---|---|
| **build** | Format check, lint, unit and screenshot tests, coverage, unsigned release APK and App Bundle (R8 + resource shrinking), APK size budget | none |
| **sign** | `apksigner` with APK signature scheme v2 + v3 and verification of both schemes, `SHA256SUMS`; `jarsigner` for the App Bundle | keystore, in the protected `release` environment |
| **publish** | Checksum check, build-provenance attestation, GitHub Release with generated notes (and, when started by hand, the tag) | none (`GITHUB_TOKEN` only) |

Gradle and all third-party build code run without access to the keystore; the signing job runs no project code.

Version numbers come from the tag: `versionName = X.Y.Z`, `versionCode = X·1,000,000 + Y·1,000 + Z`
(X ≤ 2099, Y and Z < 1000). Tags that don't match `vX.Y.Z` fail the build job, and so does a version started by
hand whose tag exists already.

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

- **Required reviewers (optional):** add yourself, so every release waits for approval before the key is used.
- **Deployment branches and tags:** "Selected branches and tags", add the tag rule `v*` and the branch rule `main`
  (a release started by hand runs on `main`). "No restriction" works too.
- **Environment secrets:**

  | Secret | Value |
  |---|---|
  | `KEYSTORE_BASE64` | `base64 -w0 pixelbuddy-release.keystore` (macOS: `base64 -i pixelbuddy-release.keystore`) |
  | `KEYSTORE_PASSWORD` | keystore password |
  | `KEY_ALIAS` | `pixelbuddy` |
  | `KEY_PASSWORD` | key password (for PKCS12 the same as the keystore password) |

### 3. Note the certificate fingerprint

Publish the SHA-256 fingerprint of the signing certificate in the README so users can check it:

```sh
keytool -list -v -keystore pixelbuddy-release.keystore -alias pixelbuddy | grep SHA256
```

## Making a release

1. Make sure `main` is green.
2. Start it, either way:
   - **On GitHub, no clone needed:** Actions → Release → **Run workflow**, branch `main`, version `1.2.3`. The
     release creates the tag `v1.2.3` on the commit it built.
   - **With git:**

     ```sh
     git tag -a v1.2.3 -m "PixelBuddy v1.2.3"
     git push origin v1.2.3
     ```

3. Approve the `sign` job when GitHub asks, if the `release` environment has required reviewers.
4. Check the release page: one APK, `SHA256SUMS`, generated notes. Stable releases are never marked as pre-release.
5. Install the APK on the test device over the previous release to confirm the update path.
6. For Google Play: download `play-bundle-v1.2.3` from the run's artifacts and upload the `.aab` in Play Console.
   The release key is the Play *upload key*; Google holds the app signing key (Play App Signing), so Play and GitHub
   installs have different signatures and can't update each other.

## APK size budget

`.github/apk-size-budget` holds the maximum release APK size in bytes; CI and the release workflow fail above it,
and CI shows the size in the job summary. It is the measured size plus about 20 % headroom: 3,340,000 bytes from
2,781,900 for the complete MVP (#15). Raise it only on purpose, in its own commit with the reason.

## Developer verification: signing key proof

For Android developer verification (#18), the GitHub release key has to be registered for
`io.github.nobuddyorg.pixelbuddy` next to Play's app signing key. In Play Console: **Android developer verification →
Package names → io.github.nobuddyorg.pixelbuddy → Add key**, enter the release certificate's SHA-256 (see the README),
then **Verify → Upload APK** and copy the snippet. The key exists only in the `release` environment, so the proof APK
is built by `.github/workflows/key-proof.yml`: Actions → Signing key proof → **Run workflow** on `main`, paste the
snippet. Download `key-proof-apk` from the run and upload `PixelBuddy-key-proof.apk` in Play Console. The proof APK
contains `assets/adi-registration.properties` and is never published as a release.
