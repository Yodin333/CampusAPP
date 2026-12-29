# CampusDesk (Android)

Offline-first student productivity & focus app built with Java, Material Design 3, Room (SQLite), ViewModel/LiveData, WorkManager, and App Widgets.

## Download (Android)
[![Download CampusDesk APK](https://img.shields.io/badge/Download-CampusDesk%20APK-2ea44f?style=for-the-badge&logo=android)](https://github.com/Yodin333/CampusAPP/releases/latest/download/CampusDesk.apk)

- Direct download: [CampusDesk.apk](https://github.com/Yodin333/CampusAPP/releases/latest/download/CampusDesk.apk) (Android 7.0+ / API 24–36)
- To install: open the downloaded `.apk` on your Android phone and allow **Install unknown apps** when prompted.

## Features
- **Dashboard:** Pinned Goal & Reality Check anchor card, live task & spending stats, 6-month spending chart, built-in **Pomodoro Focus Timer**, and interactive **Fate Wheel**.
- **StudyBoard:** Tasks with subject, priority, due dates, daily repeating habits (auto-reset daily, Nepal UTC+5:45 safe), search, status filters, Undo delete, and one-tap **Push to Fate Wheel** to add/remove a task from the active wheel.
- **Notes & Checklists:** Folder organization, plain text notes, interactive checklists, and live search.
- **Expense Tracker:** Monthly navigation, budget progress bar, 6-month bar chart, category filtering, and category totals.
- **Doomscroll Focus Shield & Reality Checks:** Optional foreground service detecting chosen distraction apps with an overlay or full-screen Reality Check, periodic WorkManager reminders, and a Home Screen Reality Widget.
- **JSON Backup & Restore:** Offline full backup export via Android Share Sheet (`FileProvider`) and restore via Storage Access Framework.

## Opening in Android Studio
1. Extract this ZIP and open the `campusdesk_export` folder in Android Studio (Meerkat / Ladybug or newer with JDK 17+ / Gradle 8.11+).
2. Allow Gradle Sync to download AndroidX, Material 3, Room 2.8.0, WorkManager 2.11.2, and Gson dependencies.
3. Run on any Android 7.0+ (API 24) through Android 16 (API 36) device or emulator.
4. *(Optional)* In **Settings**, grant Usage Access, Display Over Other Apps, and Notification permissions to enable the Doomscroll Shield.
