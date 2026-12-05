# Silent Signals

**Discover the workflows hidden in your daily computer use.**
A Java desktop app that is built to spot the routines you repeat, such as opening the same apps and files in the same order, and turn them into safe, one-click workflows. Everything runs offline and your data never leaves your computer.

<p align="center">
  <a href="https://github.com/AnirudhSingh1245/silent-signals/releases/latest">
    <img src="https://img.shields.io/badge/%E2%AC%87%20Download-SilentSignals%20v1.0.0-1457ff?style=for-the-badge" alt="Download Silent Signals">
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange" alt="Java 21">
  <img src="https://img.shields.io/badge/JavaFX-21-blue" alt="JavaFX 21">
  <img src="https://img.shields.io/badge/SQLite-local-lightgrey" alt="SQLite">
  <img src="https://img.shields.io/badge/Maven-build-green" alt="Maven">
  <img src="https://img.shields.io/badge/Windows-11-0078D4" alt="Windows 11">
</p>

> **Project status: work in progress.** The database and the dashboard are ready.
> Monitoring, pattern detection and workflow execution are **not implemented yet**. See the [roadmap](#roadmap).

## Quick start

1. **Download** `SilentSignals-v1.0.0.zip` from the [Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases/latest) (under **Assets**).
2. **Extract** the zip to any folder, for example `C:\Projects`.
3. **Install the tools** if you do not have them:
   - [JDK 21](https://adoptium.net) (choose version 21, Windows x64 installer)
   - [IntelliJ IDEA Community Edition](https://www.jetbrains.com/idea/download)
4. **Open the project:** in IntelliJ choose **File > Open** and select the extracted `SilentSignals` folder (the one that contains `pom.xml`). Wait until Maven finishes loading. If asked, set the project SDK to JDK 21 under **File > Project Structure**.
5. **Run it:** open `src/main/java/com/silentsignals/Launcher.java` and click the green run button next to `main`.
   Run `Launcher`, not `App`.

The window opens with the dashboard. The database is created automatically at `%LOCALAPPDATA%\SilentSignals\silentsignals.db`.

## What works today

- Creates a local SQLite database automatically and builds all 8 tables from `schema.sql`.
- A dark navy dashboard with an icon sidebar and six pages: Dashboard, Activity Timeline, Detected Patterns, Workflow Builder, Saved Workflows, and Settings and Privacy.
- The dashboard shows real counts, charts, patterns and recent activity from the database. A fresh install shows empty states because the app never creates fake data.
- 15 automated tests for the database and dashboard queries.

## How it will work

1. **Observe:** with your consent, watch only the applications and folders you choose.
2. **Discover:** find sequences you repeat and explain why each one was suggested.
3. **Automate:** turn a suggestion into a workflow, review exactly what it will open, and run it only when you approve.

## Roadmap

| Phase | Feature | Status |
|---|---|---|
| 1 | Maven project, SQLite, schema | Done |
| 2 | Six read-only pages | Done |
| 3 | Navy theme, icon sidebar, charts, workflow map | Done |
| 4 | Consent dialog, monitored applications and folders, pause and resume | Planned |
| 5 | Application launch monitoring | Planned |
| 6 | File monitoring with WatchService | Planned |
| 7 | Timeline filters, search and delete | Planned |
| 8 | Pattern detection and workflow fingerprinting | Planned |
| 9 | Patterns page with accept and dismiss | Planned |
| 10 | Workflow Builder and Saved Workflows | Planned |
| 11 | Workflow execution with confirmation | Planned |
| 12 | Installer and polish | Planned |

## Privacy

- No network code. Nothing is uploaded or synchronized.
- It will never record keystrokes, screenshots, clipboard contents or file contents.
- Monitoring stays off until you give consent.
- Workflows will only ever open applications and files. No shell commands.
- Your data lives only in `%LOCALAPPDATA%\SilentSignals\` and is never part of this repository.

## Troubleshooting

| Problem | Fix |
|---|---|
| "JavaFX runtime components are missing" | You ran `App`. Run `Launcher` instead. |
| Red errors or "release version 21 not supported" | Set the project SDK to JDK 21 in **File > Project Structure**, and set the Maven importer JDK to 21 in **Settings > Build Tools > Maven > Importing**. |
| Window is plain or light colored | Run **Build > Rebuild Project** so the stylesheet is picked up. |
| Anything else | Open an [issue](https://github.com/AnirudhSingh1245/silent-signals/issues) and paste the full error text. |

## For developers

Requirements: JDK 21 and Maven (IntelliJ IDEA bundles Maven).

```
mvn test
mvn javafx:run
```

Tech stack: Java 21, JavaFX 21 (UI built in Java code, styled with `dark-theme.css`), SQLite through JDBC (`org.xerial:sqlite-jdbc`), Maven, JUnit 5 (tests only).

```
src/main/java/com/silentsignals/
    App, Launcher        entry points
    db/                  connections and schema creation
    model/               plain data records
    dao/                 the only code that contains SQL
    service/             business logic
    view/                JavaFX pages and components
    util/                paths and date formatting
src/main/resources/      css/dark-theme.css and db/schema.sql
src/test/java/           JUnit tests
```
