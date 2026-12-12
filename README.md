# MediRx Pro — Digital Prescription & Clinic Manager

<!-- DIRECT_APK_DOWNLOAD_START -->
<p align="left">
  <a href="https://github.com/rajeevr550/MediRx-Pro/releases/download/latest-apk/MediRx-Pro.apk">
    <img src="https://img.shields.io/badge/Download_APK-MediRx_Pro_(Direct)-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Download MediRx Pro APK (Direct)" />
  </a>
  <a href="https://github.com/rajeevr550/MediRx-Pro/releases/tag/latest-apk">
    <img src="https://img.shields.io/badge/GitHub_Release-Latest_APK_Page-1565C0?style=for-the-badge&logo=github&logoColor=white" alt="View Latest APK Release" />
  </a>
</p>

> **Direct APK Download (No ZIP needed):** [Download `MediRx-Pro.apk` directly](https://github.com/rajeevr550/MediRx-Pro/releases/download/latest-apk/MediRx-Pro.apk)
<!-- DIRECT_APK_DOWNLOAD_END -->

Available as both a **Native Android App** (Kotlin + Jetpack Compose + Room SQLite) and a **Standalone Desktop Web App** (`docs/index.html` — ready for Chrome, Edge, Safari, Firefox, and GitHub Pages).

## Key Features

- **Editable Clinic Header & Branding:** Customize App Name, App Logo, Clinic Name, Doctor Name, Qualification, Medical Registration No., Address, and Contact Number (persisted locally and printed on every letterhead).
- **Super Admin Panel & 6-Digit PIN Lock:** Dedicated Super Admin panel with separate 6-digit PIN security to add, edit, or delete clinic settings, patients, medicines, Rx presets, Hindi diet plans, lab tests, complaints, fees, and backups.
- **Fast Rx Builder:** Auto-generated sequential Prescription IDs (`RX-2026-001`), editable date, patient details, compact 4-column vitals (`BP`, `Weight`, `Pulse`, `SpO2`), diagnosis notes, **1-click Fast Rx Presets**, Hindi Diet Plans, and dynamic medicine rows with dosage-form shortcuts & smart drug autocomplete.
- **Desktop Split-Pane & Keyboard Speed:** Side-by-side Rx Builder + Live Saved Records on desktop browsers and large Android tablets/ChromeOS, plus desktop shortcuts (`Ctrl+S` Save, `Ctrl+P` Save & Print, `Alt+M` Add Medicine, `/` Search) and JSON Backup/Restore.
- **Saved Patient Records:** Persistent local storage with instant search (Patient Name, Rx ID, Phone, Date), date filters, **Edit Mode**, one-tap **Follow-up / Duplicate**, and **Delete**.
- **A4 Print Preview, PDF & Bluetooth Thermal Printing:** Clean A4 prescription preview with `@media print` desktop printing, native Android `PrintManager` PDF export, and 58mm/80mm Bluetooth thermal printer support.

## 1. Run on Desktop Web Browser (Instant / GitHub Pages)

- **Local Desktop:** Open `docs/index.html` directly in Chrome, Edge, Firefox, or Safari.
- **Live Web URL via GitHub Pages:** In your GitHub repo, go to **Settings → Pages → Build and deployment → Source: Deploy from a branch**, select **`main`** and folder **`/docs`**, then click **Save**. Your live desktop web app will be hosted automatically!

## 2. Automatic Android APK Build & Direct Download via GitHub Actions

This repository includes `.github/workflows/build-apk.yml` to build and publish `MediRx-Pro.apk` automatically on every push to `main`/`master` (or manually via **Run workflow**):

1. Click the green **Download APK — MediRx Pro (Direct)** button at the top of this page to download `MediRx-Pro.apk` directly (no ZIP extraction required).
2. On your Android device, tap the downloaded `MediRx-Pro.apk` file to install or update in place.
3. You can also download the APK anytime from the **Releases** section (`latest-apk`) or the **Actions → Build MediRx Pro APK → Artifacts** tab.
