# Expense Tracker (Android, Kotlin, Jetpack Compose)

Offline-first expense tracker: Material 3, Room, StateFlow MVVM, `PdfDocument` export.

## Build with GitHub Actions
1. Push this folder to a GitHub repo (branch `main`).
2. Open the **Actions** tab -> *Android CI* -> download the `expense-tracker-debug-apk` artifact.

The workflow installs Gradle 8.7 itself, so no `gradle-wrapper.jar` is needed.
(Optional, for local builds: run `gradle wrapper --gradle-version 8.7` once.)

## Local build
Open in Android Studio (Koala or newer) with JDK 17, or run `gradle assembleDebug`.

## Structure
- `data/` Room entities, DAOs, database, repository (incl. transactional yearly rollover)
- `pdf/PdfExporter.kt` multi-page A4 report saved to Downloads via MediaStore
- `ui/` ViewModel + UiState (StateFlow), Compose screen, theme
- `util/Formatters.kt` money (minor units) and date formatting

## Features
- Amounts in Taka (৳), with a spin-to-pick wheel (৳5 ... ৳100 in steps of 5)
- Add, edit, delete (with Undo) expenses; any date can be chosen
- Today / selected-day total, month -> day -> expense drill-down
- PDF export per month or for everything (saved to Downloads)
- Expenses are kept until you delete a month or everything yourself

## Notes
- Amounts are stored as `Long` poisha; dates as epoch-day (`java.time`).
- DB v2 removed the yearly archive; the migration moves any archived rows back into `expenses`.
- minSdk 29, so no storage permission is required for saving to Downloads.
