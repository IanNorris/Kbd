# GitHub APK builds

[Android APK](../.github/workflows/android.yml) runs `./test.sh` and `./build.sh` with JDK 17, Android platform 35, and build-tools 35.0.0. It uses the built-in vocabulary.

- Pull requests to `main` run the tests and verify an APK built with a disposable key.
- Pushes to `main` and manual runs on `main` upload a directly downloadable `Kbd.apk` under **Artifacts** on the workflow run. If both signing secrets are unset, these non-release runs use a disposable key. Android cannot update one disposable build in place with a subsequent build.
- To publish, run **Android APK** on `main` with **Publish a GitHub Release for the app version on main** selected, or push a `vX.Y.Z` tag for a commit on `main` with the corresponding manifest version. The manual run creates the version tag at the built commit if needed. An existing tag must point to that commit. The GitHub Release exposes `Kbd.apk` at `/releases/latest/download/Kbd.apk`. Anonymous downloads require the repository to be public.

## Signing

Use a dedicated PKCS#12 keystore with one key under the alias `kbd`. In the `apk-signing` GitHub Actions environment, set `KBD_KEYSTORE_BASE64` to the base64-encoded keystore and `KBD_KEYSTORE_PASSWORD` to its password. Restrict the environment to the `main` branch and `v*` tags. Only maintainers should create release tags.

Use the same keystore for successive release APKs so Android can update them in place. Increase `android:versionCode` and `android:versionName` in `app/AndroidManifest.xml` before publishing a new version. Keep a secure backup of the signing key and password.
