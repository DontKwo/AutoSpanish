# Developer Guide

Build, test, lint, and package AutoSpanish from source across Windows, macOS, and Linux.

## Prerequisites

- **Java Development Kit (JDK) 17+**
- **Android SDK** (`compileSdk 37`, `targetSdk 35`, `minSdk 26`) via Android Studio or command-line tools
- **[Astral `uv`](UV_INSTALLATION.md)** (for strict repository linting)

---

### Windows

First-time toolchain setup:

```powershell
$R = (Get-Location).Path; $T = "$R\.toolchain"
New-Item -ItemType Directory -Force "$T\sdk\licenses" | Out-Null
Invoke-WebRequest "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse" -OutFile "$T\jdk17.zip"
Expand-Archive "$T\jdk17.zip" -DestinationPath $T; Remove-Item "$T\jdk17.zip"
Set-Content "$T\sdk\licenses\android-sdk-license" -Encoding ascii -Value "`n8933bad161af4178b1185d1a37fbf41ea5269c55`nd56f5187479451eabf01fb78af6dfcb131a6481e`n24333f8a63b6825ea9c5514f83c2829b004d1fee"
Set-Content "$R\local.properties" -Encoding ascii -Value ("sdk.dir=" + ("$T\sdk" -replace '\\','/'))
```

Without a local toolchain, open a PR and let CI build it.

```powershell
$env:JAVA_HOME = (Get-ChildItem .toolchain -Directory -Filter "jdk-17*" | Select-Object -First 1).FullName
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat testFullDebugUnitTest testFossDebugUnitTest --console=plain
.\gradlew.bat assembleFullDebug assembleFossDebug
```

---

### macOS

```bash
chmod +x ./gradlew
./gradlew test
./gradlew assembleDebug
```

---

### Linux

```bash
chmod +x ./gradlew
./gradlew test
./gradlew assembleDebug
```

---

## Building Signed Release APKs

Signed release builds require environment variables `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` matching a local `.jks` keystore (never commit keystore files or credentials).

```bash
./gradlew assembleRelease
```

## Verification & Strict Linting

```bash
./gradlew testFullDebugUnitTest testFossDebugUnitTest --console=plain
uv run --no-project python ../ai-dev-tools/scripts/ai_linter.py . --level strict --full
uv run --no-project python ../ai-dev-tools/scripts/link_checker.py .
```

## Related Documentation

- [Project Overview](../README.md)
- [Developer uv Installation Guide](UV_INSTALLATION.md)
- [Android APK Installation Guide](APK_INSTALLATION.md)
- [AI Agent Reference](../AGENTS.md)
- [Third-Party Notices](../THIRD_PARTY_NOTICES.md)
- [Security Policy](../SECURITY.md)
