# Android APK Installation Guide

Install `AutoSpanish` directly on an Android phone or tablet (Android 8 through Android 15, including Pixel and Samsung Galaxy One UI).

---

## Step 1: Download the Official APK

1. Open [DontKwo/AutoSpanish Releases](https://github.com/DontKwo/AutoSpanish/releases/latest) on your phone's browser.
2. Tap `AutoSpanish-Android.apk` to download it (or choose the de-Googled build below).
3. If your browser asks *"File might be harmful. Download anyway?"*, confirm the URL shows `github.com/DontKwo/AutoSpanish` and tap **Download anyway**.

## Build without Google ML Kit

Download [AutoSpanish-Android-FOSS.apk](https://github.com/DontKwo/AutoSpanish/releases/latest/download/AutoSpanish-Android-FOSS.apk) (~18 MB) if you want zero Google libraries, no Play Services components, and no camera permission. It includes the full offline dictionary, Smart Review, flashcards, Learn mode, exports, and optional MyMemory lookup, without camera OCR or downloadable offline phrase models.

---

## Step 2: Samsung Galaxy Only (Disable Auto Blocker Temporarily)

Samsung phones running **One UI 6 or newer** turn on **Auto Blocker** by default, which overrides standard sideload permissions and blocks APK installs:

1. Open **Settings** -> **Security and privacy**.
2. Tap **Auto Blocker**.
3. Toggle **Auto Blocker** to **Off** temporarily (you will turn it back on after installation finishes).

---

## Step 3: Allow "Install Unknown Apps" for Your Browser or File Manager

Android grants APK installation permission per opener app (for example **Chrome**, **Firefox**, **Samsung Internet**, **Files by Google**, or **Samsung My Files**):

- **Pixel / Stock Android (Android 8-15)**:
  1. Open **Settings** -> **Apps** -> **Special app access** -> **Install unknown apps**.
  2. Tap your browser (or file manager) and turn on **Allow from this source**.
- **Samsung Galaxy**:
  1. Open **Settings** -> **Security and privacy** -> **More security settings** -> **Install unknown apps**.
  2. Tap your browser (or **My Files**) and turn on **Allow from this source**.

---

## Step 4: Install & Handle Google Play Protect Warnings

1. Tap the completed `AutoSpanish-Android.apk` notification or open it in **Files** / **My Files** -> **Downloads**.
2. Tap **Install**.
3. If **Google Play Protect** displays a warning dialog (*"Unsafe app blocked"* or *"Play Protect doesn't recognize this app's developer"*):
   - Tap **More details** (or the small arrow next to the warning).
   - Tap **Install anyway** at your own discretion.
4. If Play Protect blocks installation without an **Install anyway** button:
   - Open **Google Play Store** -> tap your **Profile icon** (top right) -> **Play Protect** -> **Settings gear** (top right).
   - Temporarily switch **Scan apps with Play Protect** to **Off**, install the APK, and immediately return to turn **Scan apps with Play Protect** back **On**.

---

## Step 5: Android 13-15 "Restricted Settings" (If Needed Later)

On Android 13, 14, and 15, sideloaded apps may show *"For your security, this setting is currently unavailable"* for sensitive permissions:

1. Trigger the permission request inside `AutoSpanish` once so Android registers the request.
2. Open **Settings** -> **Apps** -> **See all apps** -> **`AutoSpanish`**.
3. Tap the **three-dot menu** in the top-right corner -> **Allow restricted settings** -> confirm with your PIN, pattern, or fingerprint.
4. Grant the requested permission inside App Info -> **Permissions**.

---

## Step 6: Re-Enable Device Protections

After `AutoSpanish` finishes installing:

1. Turn **Allow from this source** back **Off** for your browser or file manager.
2. Confirm **Google Play Protect** scanning is **On**.
3. On Samsung Galaxy devices, turn **Auto Blocker** back **On**.

---

## Verifying a Download

Both `AutoSpanish-Android.apk` (standard build) and `AutoSpanish-Android-FOSS.apk` (de-Googled build with no Google ML Kit, camera OCR, or Play Services) are signed with the same release key so updates install cleanly over previous `0.1.x` releases. Each release includes a `SHA256SUMS.txt` checksum file and a matching signing certificate SHA-256 of `81:C0:CC:9A:98:F5:AA:76:DE:D9:E8:7A:EC:37:7E:EE:53:F0:DC:7A:C2:31:9C:69:6C:DD:FD:64:AD:24:7D:7D`. Add `https://github.com/DontKwo/AutoSpanish` in Obtainium to track and install signed releases directly.

### Windows
Run `Get-FileHash .\AutoSpanish-Android.apk -Algorithm SHA256` in PowerShell and compare the result with the matching line in `SHA256SUMS.txt`.

### macOS
Run `shasum -a 256 AutoSpanish-Android.apk` in Terminal and compare.

### Linux
Run `sha256sum -c SHA256SUMS.txt --ignore-missing` in the download folder.

## Safety & Authenticity Warning

- **Security Prompts Are Expected**: Your phone will likely tell you the app is unrecognized, unverified, or potentially unsafe because this `.apk` is distributed directly from GitHub outside the Google Play Store.
- **Official `main` Releases Only**: Only `.apk` files published on the official [DontKwo/AutoSpanish Releases](https://github.com/DontKwo/AutoSpanish/releases/latest) page (`main` branch) are maintained by the author.
- **Fork Warning**: Never download forked `.apk` releases unless you are completely sure they do not contain malware. Only official `main` releases have no malware to the best of the author's knowledge, and I still make no promises.
- **Your Discretion & Zero Liability**: Bypassing Android security prompts is strictly at your own discretion. This software is provided "AS IS" with zero warranty or liability.

---

## Related Documentation

- [Project Overview](../README.md)
- [User Guide](USER_GUIDE.md)
- [Frequently Asked Questions](FAQ.md)
- [Developer Guide](DEVELOPMENT.md)
- [Security Policy](../SECURITY.md)
- [MIT License](../LICENSE)
