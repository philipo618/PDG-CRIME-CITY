# PDG Racing — Debug APK Build & Verification Report

**Build Target:** Debug APK ONLY (`:app:assembleDebug`)  
**Package ID:** `com.aistudio.pdgracing.xmkqvr`  
**Version:** `1.0.0` (`versionCode = 1`)  
**Timestamp (UTC):** `2026-12-13T21:46Z`  
**Git Commit SHA:** Unavailable in cloud container (`workspace has no .git directory`)

---

## 1. Gradle Tasks Executed Locally

| Task | Outcome | Summary |
| :--- | :--- | :--- |
| `./gradlew --no-daemon --console=plain :app:testDebugUnitTest` | **PASSED** | `23` unit tests run (`9` gameplay, `5` career/assets, `9` physics/collision/customization/migration), `0` skipped, `0` failures, `0` errors |
| `./gradlew --no-daemon --console=plain :app:lintDebug` | **PASSED** | `0` errors, `35` warnings (all dependency/AGP version notices, `DiscouragedApi` landscape lock, `ObsoleteSdkInt`, and launcher icon warnings; `0` Kotlin/Compose errors) |
| `./gradlew --no-daemon --console=plain :app:assembleDebug` | **PASSED** | Full `app-debug.apk` built cleanly (`BUILD SUCCESSFUL`) |

---

## 2. Debug APK Artifact Metadata & Integrity Verification

| Check | Command | Verified Output |
| :--- | :--- | :--- |
| **Output Path** | `ls -lh app/build/outputs/apk/debug/app-debug.apk` | `app/build/outputs/apk/debug/app-debug.apk` |
| **Exact Byte Size** | `wc -c` | `84,201,132` bytes (~`81 MiB` / `80.3 MiB`) |
| **SHA-256 Digest** | `sha256sum` | `a7ef3dac0124f2a3242db83693b4ac1a88f1da9d85fbcf94bc94ef086a61b53d` |
| **GLB Baseline Check** | `sha256sum -c docs/ASSET_SHA256_BASELINE.txt` | `14/14 OK` (all original `.glb` files byte-identical) |
| **ZIP Archive Integrity** | `unzip -tq` | `No errors detected in compressed data of app/build/outputs/apk/debug/app-debug.apk.` |
| **Signature Verification** | `apksigner verify --verbose --print-certs` | `Verifies` (APK Signature Scheme v2: `true`, Signer #1: `CN=Android Debug, O=Android, C=US`, SHA-256: `f4f07044aac5291b79ba2b6238c9e25cb32761c554c1327b969b34e2bcc131bb`) |
| **Manifest / SDK Badging** | `aapt2 dump badging` | `package: name='com.aistudio.pdgracing.xmkqvr'`, `minSdkVersion:'26'`, `targetSdkVersion:'36'`, `compileSdkVersion:'36'`, `application-label:'PDG Racing'`, `application-debuggable` |

---

## 3. GitHub Actions Workflow Verification

- `.github/workflows/android-debug.yml` repaired with `android-actions/setup-android@v4` (`platforms;android-36`, `build-tools;36.0.0`, `platform-tools`), dynamic `sdkmanager` verification, Node 24-ready actions (`checkout@v7`, `setup-java@v5`, `setup-gradle@v6`, `upload-artifact@v6`), self-healing `debug.keystore` fallback, full Gradle test/lint/debug APK build, APK signature & badging checks, and `PDG-Racing-Debug-APK` artifact upload.
- **Execution Note:** Authored and mirrored locally in the container; **not yet executed on a live remote GitHub Actions runner** until pushed to `main`.

---

## 4. Truthful Verification Boundary

- **Verified locally in container:** Full compilation, KSP codegen, unit tests (`23/23`), Android Lint (`0` errors), Debug APK assembly, ZIP integrity, APK v2 signature, manifest badging, and `14/14` GLB asset SHA-256 invariance.
- **NOT verified in container:** Live rendering on an Android GPU/SurfaceView, touch feel, accelerometer tilt response, `AudioTrack` speaker output, and remote GitHub-hosted runner execution.
