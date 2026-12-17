# PDG Racing — GitHub Actions CI/CD Repair Report

**Repository:** `philipo618/PDG`  
**Branch:** `main`  
**Workflow File:** `.github/workflows/android-debug.yml`  
**Failed Workflow Run Addressed:** `49168884846` (Job `151254771349`)  
**Target Artifact:** Debug APK ONLY (`PDG-Racing-Debug-APK` → `app/build/outputs/apk/debug/app-debug.apk`)

---

## 1. Failure History & Confirmed Root Causes

1. **Prior Failure (Run `49165484654`):**
   - `android-actions/setup-android@v3` attempted to install the deprecated Android SDK `tools` package (`Failed to find package 'tools'`).
2. **Latest Failure (Run `49168884846`, Job `151254771349`):**
   - After upgrading to `android-actions/setup-android@v4`, `.github/workflows/android-debug.yml` used a multiline YAML block scalar (`packages: |`) for `platforms;android-36`, `build-tools;36.0.0`, and `platform-tools`.
   - `android-actions/setup-android@v4` expects a **single-line space-separated string** for `packages` and failed to parse the multiline value into separate SDK packages.
3. **Additional Pipeline Robustness Issues Found & Fixed During Full Workflow Audit:**
   - Replaced `find ... | head -n 1 || true` in `sdkmanager` discovery with a pure bash path loop (`for candidate in ...`) so no `|| true` suppresses failures or hits `SIGPIPE`.
   - Added explicit `$SDK_ROOT/platform-tools` presence check and executable checks for `$BUILD_TOOLS_DIR/apksigner` and `$BUILD_TOOLS_DIR/aapt2`.
   - Replaced `echo "$BADGING" | head -n 12` and `echo "$BADGING" | grep -q ...` with bash here-strings (`<<< "$BADGING"`) and `set -euo pipefail` so `grep -q` early exit never triggers a `SIGPIPE` (`141`) failure under GitHub Actions' `bash -eo pipefail` runner shell.
   - Added `app/build/test-results/testDebugUnitTest/` alongside `app/build/reports/tests/testDebugUnitTest/` in `actions/upload-artifact@v6` so both HTML and JUnit XML test reports are uploaded.

---

## 2. Exact Configuration Changes (`.github/workflows/android-debug.yml`)

- **`Set up Android SDK`:**
  ```yaml
  - name: Set up Android SDK
    uses: android-actions/setup-android@v4
    with:
      accept-android-sdk-licenses: 'true'
      packages: 'platforms;android-36 build-tools;36.0.0 platform-tools'
  ```
- Verified against `app/build.gradle.kts` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`, `debugConfig` signing via `${rootDir}/debug.keystore`), `gradle/wrapper/gradle-wrapper.properties` (`9.3.1`), and `gradle/libs.versions.toml` (`AGP 9.1.1`, `Kotlin 2.2.21`).
- Preserved `actions/checkout@v7`, `actions/setup-java@v5` (`temurin`, `21`), `gradle/actions/setup-gradle@v6`, `actions/upload-artifact@v6`, Debug-only build/upload scope, and all Kotlin/game/asset/signing files untouched.

---

## 3. Git Commit & Remote GitHub Actions Execution Status

- **Committed to `main`:** **No** — this container workspace has no `.git` repository (`fatal: not a git repository`) and no GitHub CLI (`gh`) or write token to push commits or trigger remote workflows.
- **Commit SHA:** Not available in container (`workspace is not a Git checkout`).
- **New Workflow Run URL:** Not available until committed and pushed to `philipo618/PDG` (`main`).

---

## 4. Actual Local Verification Results (Container Environment)

| Check | Outcome | Evidence |
| :--- | :--- | :--- |
| **Workflow Syntax & Structural Audit** | **PASSED** | `packages: 'platforms;android-36 build-tools;36.0.0 platform-tools'`, zero tabs, zero `|| true`, zero `tools` package |
| **Android SDK Components on Disk** | **PASSED** | `/opt/android/sdk/platforms/android-36`, `/opt/android/sdk/build-tools/36.0.0`, `/opt/android/sdk/platform-tools` verified |
| **Unit Tests (`./gradlew --no-daemon --stacktrace clean :app:testDebugUnitTest`)** | **PASSED (14 / 14)** | `PdgCareerAndAssetsUnitTest` (`5/5`), `PdgGameplayUnitTest` (`9/9`) — `0` skipped, `0` failures, `0` errors |
| **Android Debug Lint (`:app:lintDebug`)** | **PASSED (0 Errors)** | `0` errors, `35` warnings |
| **Debug APK Assembly (`:app:assembleDebug`)** | **PASSED** | Built `app/build/outputs/apk/debug/app-debug.apk` (`82,939,376` bytes, SHA-256 `296f0d6d182c0cf4ca38e53d3ea4921edd7caf61b1a2c0708ef8912d633ed049`) |
| **APK Verification (`unzip`, `apksigner`, `aapt2`, `sha256sum`)** | **PASSED** | ZIP OK; APK Signature Scheme v2 verified (`CN=Android Debug, O=Android, C=US`); package `com.aistudio.pdgracing.xmkqvr`, `minSdkVersion:'26'`, `targetSdkVersion:'36'`, `application-debuggable`; generated `app-debug.apk.sha256` & `build-info.txt` |
| **Artifact Paths Verified on Disk** | **PASSED** | `app-debug.apk`, `app-debug.apk.sha256`, `build-info.txt`, `lint-results-debug.html`, `lint-results-debug.xml`, `app/build/reports/tests/testDebugUnitTest/`, `app/build/test-results/testDebugUnitTest/` |
| **Original 14 `.glb` Integrity (`sha256sum -c docs/ASSET_SHA256_BASELINE.txt`)** | **PASSED (14 / 14)** | All 14 binaries untouched |
| **Live GitHub Actions Runner (`ubuntu-latest`)** | **NOT EXECUTED** | Blocked by offline/non-git container environment; must be verified on GitHub after pushing `.github/workflows/android-debug.yml` to `main`. |
