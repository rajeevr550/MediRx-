# MediRx Pro — Digital Prescription & Clinic Manager

Available as both a **Native Android App** (Kotlin + Jetpack Compose + Room SQLite) and a **Standalone Desktop Web App** (`docs/index.html` — ready for Chrome, Edge, Safari, Firefox, and GitHub Pages).

## Key Features

- **Editable Clinic Header:** Customize Clinic Name, Doctor Name, Qualification, Medical Registration No., Address, and Contact Number (persisted locally and printed on every A4 letterhead).
- **Fast Rx Builder:** Auto-generated sequential Prescription IDs (`RX-2026-001`), editable date, patient details, compact 4-column vitals (`BP`, `Weight`, `Pulse`, `SpO2`), diagnosis notes, **1-click Fast Rx Presets** (*Viral Fever*, *URTI / Cough*, *Gastritis / GERD*, *Allergy / Rhinitis*), and dynamic medicine rows with dosage-form shortcuts & smart drug autocomplete.
- **Desktop Split-Pane & Keyboard Speed:** Side-by-side Rx Builder + Live Saved Records on desktop browsers and large Android tablets/ChromeOS, plus desktop shortcuts (`Ctrl+S` Save, `Ctrl+P` Save & Print, `Alt+M` Add Medicine, `/` Search) and JSON Backup/Restore.
- **Saved Patient Records:** Persistent local storage with instant search (Patient Name, Rx ID, Phone, Date), date filters, **Edit Mode**, one-tap **Follow-up / Duplicate**, and **Delete**.
- **A4 Print Preview & PDF Export:** Clean paper-white A4 prescription preview with `@media print` desktop printing and native Android `PrintManager` PDF export.

## 1. Run on Desktop Web Browser (Instant / GitHub Pages)

- **Local Desktop:** Open `docs/index.html` directly in Chrome, Edge, Firefox, or Safari.
- **Live Web URL via GitHub Pages:** In your GitHub repo, go to **Settings → Pages → Build and deployment → Source: Deploy from a branch**, select **`main`** and folder **`/docs`**, then click **Save**. Your live desktop web app will be hosted automatically!

## 2. Automatic Android APK Build via GitHub Actions

This repository includes `.github/workflows/build-apk.yml` to build the Android `.apk` automatically on every push to `main`/`master` (or manually via **Run workflow**):

1. Open the **Actions** tab in your GitHub repository.
2. Click the latest **Build MediRx Pro APK** run.
3. Under **Artifacts**, download **MediRx-Pro-APK** and unzip it to install the `.apk` on your Android device.
