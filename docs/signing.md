# Release signing

Every APK that Foxikku publishes is signed with one key. Android rejects an APK that is
not signed, and it also rejects an update that has a different key. Keep the key.

## The key

| Item | Value |
| --- | --- |
| Keystore | `keystore/foxikku.jks` (not in git) |
| Passwords and alias | `keystore/keystore.properties` (not in git) |
| Alias | `foxikku` |
| Type | PKCS12, RSA 4096, valid 30 years |
| Certificate SHA-256 | `f3b89a754815c4b590352426faeec88eb5242dfff429c257f4e23e12c58bb8ed` |
| Certificate SHA-1 | `c9372003df743242e8d66884219e74594e7489a4` |

Check a key or an APK against the table:

```bash
keytool -list -v -keystore keystore/foxikku.jks | grep SHA256
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs Foxikku-v0.4.4-arm64-v8a.apk
```

On Windows use the jar, because there is no `apksigner` script:

```bash
java -jar "$ANDROID_HOME/build-tools/36.0.0/lib/apksigner.jar" verify --print-certs Foxikku-v0.4.4-arm64-v8a.apk
```

A release with another certificate is wrong. Do not publish it.

## Where the key lives

1. This machine: `keystore/foxikku.jks` and `keystore/keystore.properties`.
2. The GitHub Actions secrets of `FellInLoveWithMyBed/Foxikku`: `SIGNING_KEY` (base64 of
   the keystore), `KEY_STORE_PASSWORD`, `ALIAS`, `KEY_PASSWORD`.
3. A backup outside this repo.

If you lose all three, you cannot update the app on a phone that has it installed. The
only way out is a new application id.

## Backup

Copy `keystore/` to a USB drive and to an encrypted disk, and keep the passwords in a
password manager. One copy on one machine is not a backup.

To put a key back on a new machine:

```bash
mkdir -p keystore
cp <backup>/foxikku.jks keystore/foxikku.jks
cp <backup>/keystore.properties keystore/keystore.properties
```

## How the build signs

`app/build.gradle.kts` reads the key from `keystore/keystore.properties`, or from the env
vars `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. CI uses the env
vars. No key means an unsigned APK, so a signed build also needs `-Prequire-signing`:

```bash
./gradlew :app:assembleRelease -Penable-updater -Prequire-signing
```

With `-Prequire-signing` the build stops at once when the key is missing or the file does
not exist.

## Versions

- The tag sets `versionName`: CI passes the tag name in `FOXIKKU_VERSION`. `v0.5.0` gives
  `0.5.0`.
- The commit count sets `versionCode`. It only grows, so Android accepts the update.

## Make a release

```bash
scripts/release.sh 0.5.0
```

The script checks the tree and the CI of the commit, builds and checks the 5 APKs, then
makes the tag. CI builds the same commit, checks all 5 APKs again, and publishes a
pre-release with the checksums.

## Check signing without a release

Run the `CI` workflow from the Actions tab, tick "Build and check a signed release, but
publish nothing", and run it on any branch. It builds, checks and publishes nothing.
