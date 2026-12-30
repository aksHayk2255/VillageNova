# VillageNova Android – Direct APK Installation Guide

**Version:** `1.0.0` (`versionCode: 1`)  
**Package ID:** `com.villagenova.app`  
**Minimum Android Version:** Android 8.0 (API 26) or higher  
**Distribution Channel:** Direct Signed Release APK (GitHub Releases / Download Page)

---

## 1. Download the APK

Download the signed release APK from the official GitHub Releases page:

- **GitHub Releases:** `https://github.com/aksHayk2255/VillageNova/releases/latest`
- **APK File Name:** `VillageNova-v1.0.0-release.apk`

---

## 2. Verify the SHA-256 Checksum (Recommended)

Before installing, verify the downloaded APK matches the published SHA-256 checksum in the release notes (`VillageNova-v1.0.0-release.apk.sha256`):

- **Windows (PowerShell):**
  ```powershell
  Get-FileHash .\VillageNova-v1.0.0-release.apk -Algorithm SHA256
  ```
- **macOS:**
  ```bash
  shasum -a 256 VillageNova-v1.0.0-release.apk
  ```
- **Linux / Termux (Android):**
  ```bash
  sha256sum VillageNova-v1.0.0-release.apk
  ```

---

## 3. Install on Your Android Phone

1. Tap the downloaded `VillageNova-v1.0.0-release.apk` file from your browser downloads or **Files** app.
2. If Android prompts **"For your security, your phone currently isn't allowed to install unknown apps from this source"**:
   - Tap **Settings** in the prompt.
   - Enable **Allow from this source** for your browser or file manager.
   - Navigate back and tap **Install**.
3. Wait for installation to finish and tap **Open**.

> **Upgrading from a debug build?**  
> If you previously installed a local debug APK from Android Studio or USB ADB, uninstall the old debug build first (`Settings → Apps → VillageNova → Uninstall`) because release APKs use a different signing key.

---

## 4. Permissions & Features

- **Internet (`INTERNET`)**: Required to connect to the VillageNova HTTPS cloud backend, browse listings, place orders, manage barter requests, and use the AI Assistant.
- **Microphone (`RECORD_AUDIO`)**: Optional—only requested when you tap the microphone icon for multilingual voice search or voice input in the AI Assistant.

---

## 5. Important Notice on Payments

- **Simulated Demo Online Payments**: Online checkout in VillageNova (`Online Payment (Demo)`) is a simulated academic transaction flow labeled **DEMO**. No real payment gateway is connected and **no real money is transferred**.
- **Cash on Delivery (COD)**: Recorded as `COD_PENDING` until collected and marked paid by the seller or administrator.

---

## 6. Troubleshooting

- **"App not installed as package conflicts with an existing package"**: Uninstall any previously installed debug build of `com.villagenova.app` and install the release APK again.
- **First request takes 30–50 seconds**: If the backend is hosted on Render's free tier, the server may sleep after 15 minutes of inactivity and take a moment to wake up on the first request. Wait a few seconds and retry.
- **Voice search unavailable**: Ensure **Speech Recognition & Synthesis from Google** is enabled on your device and grant Microphone permission when prompted.
