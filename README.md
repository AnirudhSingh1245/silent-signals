# Silent Signals

[![Download for Windows](https://img.shields.io/badge/Download-Windows%20ZIP-1457ff?style=for-the-badge&logo=windows)](https://github.com/AnirudhSingh1245/silent-signals/releases/latest/download/SilentSignals-Windows.zip)

Download the latest Windows package from the [GitHub Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases/latest). Extract the ZIP and run `Run-SilentSignals.bat`. Java 21 or later must be installed.

**Silent Signals** is a local-first Java desktop application that helps you understand repeated activity on your computer and turn useful patterns into safe, user-approved workflows.

It is designed around privacy: monitoring is opt-in, activity stays in a local SQLite database, and workflows are limited to opening applications and files.

> **Project status:** Core features are implemented and manually tested. The project includes application and folder monitoring, activity timelines, rule-based pattern detection, and user-approved workflows. Automated tests are included in the repository.

## Features

- **Consent-based monitoring:** choose which applications and folders Silent Signals may monitor; pause or resume monitoring at any time.
- **Activity timeline:** review recorded application launches and file-system events, with filtering and search.
- **Pattern detection:** find recurring activity sequences using explainable, rule-based detection.
- **Workflow builder:** create, edit, reorder, save, and delete workflows.
- **Safe workflow execution:** preview actions and confirm before running. Workflows can open applications and files; they do not run shell commands.
- **Dashboard:** view activity statistics, recent events, detected patterns, suggestions, and a visual workflow map.
- **Local storage:** data is stored in SQLite on your computer.

## Privacy and safety

- Monitoring stays disabled until you explicitly grant consent.
- You can configure monitored and excluded applications and folders.
- The app records activity metadata such as application names, file names, event types, and timestamps. It does not record keystrokes, screenshots, clipboard contents, or file contents.
- Activity data is stored locally. The application is designed to work offline and does not upload or synchronize your activity.
- Workflow actions are restricted to opening applications and files, with a confirmation step before execution. No shell-command execution is provided.

## Requirements

- Windows 11 is the primary target.
- JDK 21.
- Maven 3.9 or later.
- Internet access is needed the first time Maven downloads dependencies.

Other operating systems may work, but are not currently verified.

## Run from source

Clone the repository and open a terminal in the project folder:

```powershell
git clone https://github.com/AnirudhSingh1245/silent-signals.git
cd silent-signals
mvn clean test
mvn javafx:run
```

The JavaFX Maven plugin starts the application using `com.silentsignals.App`.

## Build the application

Create the Maven application JAR and copy runtime dependencies:

```powershell
mvn clean package
```

The application JAR is created in `target/`, and runtime dependency JARs are copied to `target/libs/`.

For a Windows folder/ZIP distribution, run the packaging script from the repository root:

```powershell
.\build-release.ps1
```

The script creates a Windows ZIP under `dist/` containing the application JAR, required runtime libraries, a launch script, and setup instructions. Java 21 or later must be installed on the target computer. The ZIP does not bundle a Java runtime or create a standalone `.exe` installer. Extract the ZIP and run `Run-SilentSignals.bat`.

## Automated tests

Run all unit and integration tests with:

```powershell
mvn clean test
```

The project includes tests for database access, activity services, monitoring configuration, pattern detection, and workflow behavior. GitHub Actions runs the Maven test/build on Windows for pushes and pull requests.

## Data location

On Windows, the SQLite database is stored at:

```text
%LOCALAPPDATA%\SilentSignals\silentsignals.db
```

The database is created automatically. It is not stored inside the project folder.

## Technology

- Java 21
- JavaFX 21
- SQLite and Xerial JDBC
- Maven
- JUnit 5

## Project structure

```text
src/
  main/java/com/silentsignals/
    dao/       Database queries
    db/        Database connection and schema
    model/     Application data models
    service/   Monitoring, detection, and workflow logic
    util/      Shared utilities
    view/      JavaFX pages and components
  main/resources/
    css/       Application theme
    db/        SQLite schema
  test/java/   Automated tests
```

## Current limitations

- Windows 11 is the primary platform; other operating systems are not verified.
- Monitoring behavior can vary with Windows permissions, process visibility, and file-system watcher limits.
- The Windows ZIP requires Java 21 or later; a bundled-runtime installer is not currently provided.

## Contributing

Issues and suggestions are welcome. Please include your Windows version, Java version, and relevant application logs when reporting a problem.

## License

No license has been added yet. Until a license is added, the repository should not be treated as granting permission to redistribute or modify the project.
