# Silent Signals

A Java desktop application that is meant to observe selected computer activity, discover recurring workflows, and suggest safe automations. Everything runs offline and all data stays on your computer.

> \*\*Project status: work in progress.\*\* Phases 1 to 3 are done. Monitoring, pattern detection and workflow execution are \*\*not implemented yet\*\* (see the roadmap).





\## Download



Get the latest version from the \[Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases/latest).

Under \*\*Assets\*\*, download `SilentSignals-v1.0.0.zip`.



\## Setup on your computer



1\. Install \*\*JDK 21\*\* from https://adoptium.net (choose version 21, Windows x64 installer).

2\. Extract the zip to any folder, for example `C:\\Projects`.

3\. Install \*\*IntelliJ IDEA Community Edition\*\* from https://www.jetbrains.com/idea/download.

4\. In IntelliJ choose \*\*File > Open\*\* and select the extracted `SilentSignals` folder (the one containing `pom.xml`).

5\. Wait until Maven finishes loading. If asked, set the project SDK to JDK 21 under \*\*File > Project Structure\*\*.

6\. Open `src/main/java/com/silentsignals/Launcher.java` and click the green run button next to `main`.

&#x20;  Run `Launcher`, not `App`.

7\. Optional: open a terminal in IntelliJ and run `mvn test` to check that all 15 tests pass.



The database is created automatically at `%LOCALAPPDATA%\\SilentSignals\\silentsignals.db`.



## Tech stack

* Java 21
* JavaFX 21 (UI built in Java code, styled with `dark-theme.css`)
* SQLite through JDBC (`org.xerial:sqlite-jdbc`)
* Maven
* JUnit 5 (tests only)

## What works today

* Creates a local SQLite database automatically and builds the 8 tables from `schema.sql`.
* A dark navy JavaFX dashboard with an icon rail and six pages: Dashboard, Activity Timeline, Detected Patterns, Workflow Builder, Saved Workflows, Settings and Privacy.
* The dashboard reads real counts, charts, patterns and recent activity from the database. A fresh install shows empty states, because the app never creates fake data.
* 15 automated tests for the database and the dashboard queries.

## Roadmap

|Phase|Feature|Status|
|-|-|-|
|1|Maven project, SQLite, schema|Done|
|2|Six read-only pages|Done|
|3|Navy theme, icon rail, charts, workflow map|Done|
|4|Consent dialog, monitored applications and folders, pause and resume|Planned|
|5|Application launch monitoring|Planned|
|6|File monitoring with WatchService|Planned|
|7|Timeline filters, search and delete|Planned|
|8|Pattern detection and workflow fingerprinting|Planned|
|9|Patterns page with accept and dismiss|Planned|
|10|Workflow Builder and Saved Workflows|Planned|
|11|Workflow execution with confirmation|Planned|
|12|Installer and polish|Planned|

## Requirements

* JDK 21
* Maven (IntelliJ IDEA bundles one)
* Windows 11 is the main target. Other systems should work, but are untested.

## Build, test and run

From the project folder:

```
mvn test
mvn javafx:run
```

In IntelliJ IDEA: open the folder as a Maven project, then run `com.silentsignals.Launcher` (not `App`). `Launcher` avoids the "JavaFX runtime components are missing" error.

## Where your data is stored

`%LOCALAPPDATA%\\SilentSignals\\silentsignals.db` on Windows, or `\~/.silentsignals/` on other systems. The database is never stored in the repository and is excluded by `.gitignore`.

## Privacy

* No network code. Nothing is uploaded or synchronized.
* It will never record keystrokes, screenshots, clipboard contents or file contents.
* Monitoring stays off until the user gives consent.
* Workflows will only ever open applications and files. No shell commands.

## Project layout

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

## Download

Get the latest version from the [Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases/latest).
Under **Assets**, download `SilentSignals-v1.0.0.zip`.

## Setup on your computer

1. Install **JDK 21** from https://adoptium.net (choose version 21, Windows x64 installer).
2. Extract the zip to any folder, for example `C:\\Projects`.
3. Install **IntelliJ IDEA Community Edition** from https://www.jetbrains.com/idea/download.
4. In IntelliJ choose **File > Open** and select the extracted `SilentSignals` folder (the one containing `pom.xml`).
5. Wait until Maven finishes loading. If asked, set the project SDK to JDK 21 under **File > Project Structure**.
6. Open `src/main/java/com/silentsignals/Launcher.java` and click the green run button next to `main`.
Run `Launcher`, not `App`.
7. Optional: open a terminal in IntelliJ and run `mvn test` to check that all 15 tests pass.

The database is created automatically at `%LOCALAPPDATA%\\SilentSignals\\silentsignals.db`.

## Download

Get the latest version from the [Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases/latest).
Under **Assets**, download `SilentSignals-v1.0.0.zip`.

## Setup on your computer

1. Install **JDK 21** from https://adoptium.net (choose version 21, Windows x64 installer).
2. Extract the zip to any folder, for example `C:\\Projects`.
3. Install **IntelliJ IDEA Community Edition** from https://www.jetbrains.com/idea/download.
4. In IntelliJ choose **File > Open** and select the extracted `SilentSignals` folder (the one containing `pom.xml`).
5. Wait until Maven finishes loading. If asked, set the project SDK to JDK 21 under **File > Project Structure**.
6. Open `src/main/java/com/silentsignals/Launcher.java` and click the green run button next to `main`.
Run `Launcher`, not `App`.
7. Optional: open a terminal in IntelliJ and run `mvn test` to check that all 15 tests pass.

The database is created automatically at `%LOCALAPPDATA%\\SilentSignals\\silentsignals.db`.

