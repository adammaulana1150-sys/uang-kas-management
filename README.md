# Uang Kas Management

An Android application for managing class or organization cash funds, member dues, payments, expenses, arrears, and reports.

[![Android](https://img.shields.io/badge/Android-26%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)](https://developer.android.com/compose)

## Table of Contents

- [About the Project](#about-the-project)
- [Who It Is For](#who-it-is-for)
- [Key Features](#key-features)
- [How It Works](#how-it-works)
- [Data and Storage](#data-and-storage)
- [Screenshots](#screenshots)
- [Architecture Overview](#architecture-overview)
- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Installation and Quickstart](#installation-and-quickstart)
- [Usage](#usage)
- [Configuration](#configuration)
- [Testing](#testing)
- [Limitations](#limitations)
- [Contributing](#contributing)
- [License](#license)

## About the Project

**Uang Kas Management** is an Android cash-fund organizer for groups that need to track routine contributions and shared spending. It keeps the main workflow in one local app:

1. Create a class or organization.
2. Set a weekly or monthly dues amount.
3. Add members.
4. Record payments and expenses.
5. Monitor arrears and the remaining balance.
6. Export reports or a complete JSON backup.

The project uses Jetpack Compose for the interface and SQLite for local persistence. Its core features do not depend on a remote server.

## Who It Is For

This project is suitable for small groups that manage a regular cash fund, including:

- School classes.
- Community organizations.
- Clubs or informal groups.
- Small committees that track payments and shared expenses.

It is intended for local record keeping by a group administrator. It is not presented as a banking, accounting, or financial reconciliation platform.

## Key Features

### Members and Dues

- Manage multiple classes or organizations.
- Set dues by amount and frequency: weekly or monthly.
- Set an effective start date for dues calculations.
- Add member names and optional phone numbers.
- Search members and filter their payment status.

### Payments and Arrears

- Record full or partial payments with a date and note.
- Use a quick-payment action to add one configured dues installment.
- View payment history and sequential receipt numbers such as `KAS-0001`.
- Edit or delete existing payment records.
- View a payment-period matrix showing paid, partial, unpaid, and not-yet-due periods.
- Review an arrears list and the total outstanding amount.

### Expenses and Reporting

- Record expenses with an amount, date, and description.
- Edit or delete previously recorded expenses.
- View total contributions, total spending, and the current cash balance.
- Export a class report with a summary, member list, payments, and expenses.
- Share payment receipts through Android's share sheet or WhatsApp when the target app is available.

### Backup and Access

- Export the complete local database as JSON.
- Restore data from an exported JSON backup.
- Enable, change, or remove an optional numeric PIN.
- Lock the app after it is stopped or paused and a PIN is configured.

## How It Works

The app groups records by class or organization. Each class has its own dues settings, members, payments, and expenses.

```text
Class / Organization
|-- Dues configuration
|   |-- Amount
|   |-- Weekly or monthly frequency
|   `-- Start date
|-- Members
|   `-- Individual payments
|       |-- Amount
|       |-- Date
|       |-- Note
|       `-- Receipt number
`-- Expenses
    |-- Amount
    |-- Date
    `-- Description
```

The cash summary combines all payments and expenses for the selected class:

```text
Cash balance = total member payments - total class expenses
```

Arrears and payment-matrix status are calculated from the configured dues amount, start date, payment history, weekly or monthly frequency, and elapsed periods.

## Data and Storage

The app stores data in a local SQLite database named `uangkas.db`. The database currently contains tables for:

| Data | Purpose |
| --- | --- |
| `classes` | Class or organization name and dues configuration |
| `members` | Member name and optional number, linked to a class |
| `payments` | Payment amount, date, note, member, and receipt number |
| `expenses` | Expense amount, date, note, and class |
| `receipt_seq` | Sequential receipt-number generation |

Deleting a class or member removes its linked records through SQLite foreign-key cascade rules. The app is local-first: it does not upload records to a remote service.

### Backups and Exports

- A JSON backup contains classes, dues settings, members, payments, and expenses.
- JSON backup files are plain, readable data and should be stored securely.
- The spreadsheet-style report is generated with Android Storage Access Framework and contains summary, payment, and expense sheets.
- The core app does not require environment variables or a cloud account.

### PIN Protection

The optional PIN is stored locally using a SHA-256 hash with a random salt. A PIN restricts access inside the app, but it does not encrypt the SQLite database or exported JSON backup.

## Screenshots

### Class and Organization List

The main screen shows the available classes or organizations and allows quick access to member management.

<img src="docs/screenshots/uang%20kas%20management%20ss.jpeg" alt="Uang Kas Management class list" width="360">

## Architecture Overview

The repository is a single-module Android project:

- **UI:** Jetpack Compose and Material 3.
- **Activity:** `MainActivity` hosts the Compose application.
- **Data:** Android `SQLiteOpenHelper` in `Database.kt`.
- **Dues and payments:** Amount, date, receipt, and sharing helpers in `Payments.kt`.
- **Arrears:** Period and status calculations in `Matrix.kt`.
- **Expenses and summaries:** Compose screens in `ExpensesSummary.kt`.
- **File and PIN features:** Spreadsheet-style export, JSON backup/restore, and PIN management in `ExportBackupPin.kt`.
- **Build:** Kotlin 2.2.10 and Android Gradle Plugin 9.5.3.

## Project Structure

```text
.
|-- app/src/main/java/com/personal/uangkasmanagement/
|   |-- MainActivity.kt       # Compose application entry and navigation
|   |-- Database.kt           # SQLite schema and data access
|   |-- Payments.kt           # Dues, payments, receipts, and sharing
|   |-- Matrix.kt            # Payment matrix and arrears calculations
|   |-- ExpensesSummary.kt   # Expense management and cash summary
|   `-- ExportBackupPin.kt   # Report export, backup, and PIN lock
|-- app/src/main/res/         # Android resources and launcher icons
|-- app/src/test/             # JVM unit tests
|-- app/src/androidTest/      # Android instrumentation tests
|-- gradle/libs.versions.toml # Dependency and plugin versions
|-- build.gradle.kts
`-- settings.gradle.kts
```

## Prerequisites

- Android Studio with support for Android Gradle Plugin 9.5.3.
- Android SDK Platform 37.
- A device or emulator running Android 8.0 (API 26) or newer.
- A JDK compatible with the installed Android Studio and Gradle distribution.

## Installation and Quickstart

### Install a Released APK

The repository contains a release artifact under `app/release/`. Open **`app/release/`**, copy or transfer `uang kas management.apk` to an Android device, then allow installation from the selected source.

If the APK is not suitable for your Android device or is not generated by a release you trust, build the app locally instead.

### Build from Source

1. Clone the repository:

   ```bash
   git clone https://github.com/adammaulana1150-sys/uang-kas-management.git
   cd uang-kas-management
   ```

2. Open the project in Android Studio.
3. Create or update `local.properties` with the Android SDK path for the local machine:

   ```properties
   sdk.dir=<TODO: absolute Android SDK path>
   ```

4. Select an API 26+ device or emulator and run the `app` configuration.

### Build from the Command Line

Windows:

```powershell
.\gradlew.bat assembleDebug
```

Linux/macOS or Git Bash:

```bash
./gradlew assembleDebug
```

The debug APK is created under `app/build/outputs/apk/debug/`.

## Usage

1. Open the app and add a class or organization.
2. Select the class and open **Iuran** to set the amount, frequency, and start date.
3. Add members and optionally enter a phone number for WhatsApp sharing.
4. Open a member and use **Bayar 1x** for a quick payment or **Tambah Manual** for a custom amount.
5. Use the **Anggota**, **Tabel**, **Pengeluaran**, and **Ringkasan** tabs to manage and review records.
6. Open the settings menu to export a backup, restore JSON data, or configure a PIN.
7. Use the spreadsheet export action to save a report for the selected class.

## Configuration

The app uses no environment variables or external API configuration. Android system dialogs provide file selection and sharing.

Configuration sources:

- `app/build.gradle.kts`: application ID, SDK levels, and application version.
- `gradle/libs.versions.toml`: Android and Kotlin dependencies and plugin versions.
- `local.properties`: machine-specific Android SDK location.

## Testing

Run the JVM unit tests:

```powershell
.\gradlew.bat test
```

The unit tests cover Rupiah formatting, date validation, payment status calculations, and arrears logic.

## Limitations

- Records are stored only in the app's local SQLite database.
- No built-in cloud synchronization or multi-device account system is present.
- JSON backups are not encrypted.
- The PIN is an app-access control, not database encryption.
- The repository currently has no Git tags or published package.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before submitting changes.

## License

<!-- TODO: Add an accepted LICENSE file and replace this text with the chosen license name. -->

License status has not yet been declared for this repository.
