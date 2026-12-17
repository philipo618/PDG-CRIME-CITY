# PDG Racing — Build Compatibility Matrix

This matrix documents the verified toolchain, SDK versions, dependencies, and signing compatibility for **PDG Racing** (`philipo618/PDG`, branch `main`).

## Verified Toolchain & SDK Matrix

| Component | Configured Version | Verification Result | Notes |
| :--- | :--- | :--- | :--- |
| **Android Gradle Plugin (AGP)** | `9.1.1` | Verified | Built-in Kotlin support (`org.jetbrains.kotlin.android` intentionally omitted) |
| **Gradle Wrapper** | `9.3.1` | Verified | Executed via `./gradlew --no-daemon --console=plain` |
| **JDK** | `21.0.13.1` (`21`) | Verified | `JavaVersion.VERSION_21` / `JvmTarget.JVM_21` |
| **Kotlin** | `2.2.21` | Verified | Aligned with `kotlin-compose` and `kotlin-serialization` |
| **KSP** | `2.3.6` | Verified | Compiles Room KSP annotations (`room.compiler`) cleanly |
| **compileSdk / targetSdk** | `36` / `36` | Verified | Installed platform `android-36`, Build-Tools `36.0.0` |
| **minSdk** | `26` | Verified | Confirmed in `aapt2 dump badging` (`minSdkVersion:'26'`) |
| **applicationId** | `com.aistudio.pdgracing.xmkqvr` | Preserved | Confirmed in `aapt2 dump badging` |
| **Google Filament** | `1.68.4` | Verified | `filament-android`, `filament-utils-android`, `gltfio-android` |
| **Room** | `2.7.1` (Schema `v3`) | Verified | `room-runtime`, `room-ktx`, `room-compiler` via KSP + `MIGRATION_2_3` |
| **DataStore Preferences** | `1.1.7` | Verified | `androidx.datastore:datastore-preferences` (includes `WeatherMode`) |
| **Jetpack Compose BOM** | `2025.05.00` | Verified | Material 3 + `material-icons-extended` + Navigation Compose `2.9.0` |

## Debug Keystore & GitHub Actions CI Compatibility

- `app/build.gradle.kts` preserves `debugConfig` signing (`debug.keystore`, `storePassword = "android"`, `keyAlias = "androiddebugkey"`, `keyPassword = "android"`).
- `debug.keystore` and `debug.keystore.base64` remain unmodified (`CN=Android Debug, O=Android, C=US`, SHA-1 `23:68:9C:89:25:85:D9:C7:9F:F1:12:F1:D6:97:D6:B9:91:7A:BF:92:3`).
- `.github/workflows/android-debug.yml` uses `actions/checkout@v7`, `actions/setup-java@v5`, `android-actions/setup-android@v4` (`platforms;android-36`, `build-tools;36.0.0`, `platform-tools`), `gradle/actions/setup-gradle@v6`, and `actions/upload-artifact@v6` — removing all deprecated `tools` references.

## Native ABIs Included in Debug APK

Confirmed via `aapt2 dump badging`:
- `arm64-v8a`
- `armeabi-v7a`
- `x86`
- `x86_64`

## Uncompressed Binary Extensions (`androidResources.noCompress`)

- `glb`, `ktx`, `filamat` — preserved in `app/build.gradle.kts`.
