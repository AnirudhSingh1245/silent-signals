# 📡 Silent Signals

### Discover the routines hidden in your daily computer use.

Just download, extract and double-click.

[![Download for Windows](https://img.shields.io/badge/%E2%AC%87%20Download%20for%20Windows-1457ff?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/AnirudhSingh1245/silent-signals/releases/latest/download/SilentSignals-Windows.zip)

![Platform](https://img.shields.io/badge/platform-Windows-0078D6?style=flat-square&logo=windows&logoColor=white)
![Java](https://img.shields.io/badge/built%20with-Java%2021-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![JavaFX](https://img.shields.io/badge/UI-JavaFX-1457ff?style=flat-square)
![Database](https://img.shields.io/badge/storage-SQLite-003B57?style=flat-square&logo=sqlite&logoColor=white)
![Latest release](https://img.shields.io/github/v/release/AnirudhSingh1245/silent-signals?style=flat-square&color=blue)
![Downloads](https://img.shields.io/github/downloads/AnirudhSingh1245/silent-signals/total?style=flat-square&color=brightgreen)

---

## 🚀 Get started in 30 seconds

| Step | What to do |
| ---- | ---------- |
| **1** | Click the blue **Download for Windows** button above. |
| **2** | Right-click the downloaded zip and choose **Extract All**. |
| **3** | Open the `SilentSignals` folder and double-click **`SilentSignals.exe`**. |

That's it. You don't need to install Java or anything else.

> [!TIP]
> Always **extract the zip first**. The app won't run correctly from inside the zip.

> [!NOTE]
> **Windows says "protected your PC"?** The app isn't code-signed yet, so Windows shows this for new apps. Click **More info**, then **Run anyway**. It only appears the first time.

---

## 💡 About Silent Signals

Most of us repeat the same routine every day: open the code editor, then the database tool, then the project notes. Silent Signals is a desktop app built to notice routines like that and turn them into one-click workflows.

It is designed around three ideas:

- 👀 **Observe, only what you choose.** You pick the applications and folders to watch. Silent Signals records only the application name, the file name, the event type and the time. Never keystrokes, screenshots, clipboard contents or file contents.
- 🧠 **Discover with plain, explainable rules.** It looks for sequences you repeat across work sessions and tells you *why* it suggested each one. No AI services and no black box.
- ⚡ **Automate safely.** A workflow can only open applications and files. You see every step before it runs, you can cancel, and nothing ever runs without your approval. No shell commands.

Everything runs offline. Your data never leaves your computer.

> [!IMPORTANT]
> **Project status: work in progress.** The database and the dashboard are ready. Monitoring, pattern detection and workflow execution are **not implemented yet**. See the [roadmap](#-roadmap). A fresh install shows empty screens, because the app never creates fake data.

---

## ✨ What it can do

| | Feature | Status |
| --- | ------- | ------ |
| 📊 | **Dashboard** with counts, charts, patterns and recent activity | ✅ Ready |
| 🗄️ | **Local SQLite database** created automatically | ✅ Ready |
| 🧭 | **Six pages**: Dashboard, Activity Timeline, Detected Patterns, Workflow Builder, Saved Workflows, Settings and Privacy | ✅ Ready (read-only) |
| 🔐 | **Consent and pause or resume controls** | 🔜 Planned |
| 👀 | **Application and file monitoring** | 🔜 Planned |
| 🔍 | **Timeline search, filters and delete** | 🔜 Planned |
| 🧩 | **Pattern detection and workflow fingerprinting** | 🔜 Planned |
| 🛠️ | **Workflow Builder and one-click execution with confirmation** | 🔜 Planned |

---

## 💾 Your data

Everything is stored on **your own computer**. Nothing is uploaded anywhere.

```
C:\Users\<your name>\AppData\Local\SilentSignals\silentsignals.db
```

- ✅ Kept when you close the app or update to a newer version
- 💼 **Backup:** copy `silentsignals.db` somewhere safe
- 🔄 **Start fresh:** close the app and delete `silentsignals.db`

---

## 📥 Other ways to get it

Prefer to work from the source code? Pick any of these.

### Option A: Clone with Git

```
git clone https://github.com/AnirudhSingh1245/silent-signals.git
cd silent-signals
```

### Option B: Download the source as a zip

Click the green **Code** button on this page, then **Download ZIP**, and extract it.

> [!WARNING]
> That button gives you the **source code**, not the app. There is no `.exe` in it. To just use the app, use the **Download for Windows** button at the top.

### Option C: Open in IntelliJ IDEA

1. Install [JDK 21](https://adoptium.net) (choose version 21, Windows x64 installer) and [IntelliJ IDEA Community Edition](https://www.jetbrains.com/idea/download).
2. In IntelliJ choose **File > Open** and select the folder that contains `pom.xml`.
3. Wait until Maven finishes loading. If asked, set the project SDK to JDK 21 under **File > Project Structure**.
4. Open `src/main/java/com/silentsignals/Launcher.java` and click the green run button next to `main`.
   Run `Launcher`, not `App`.

### Option D: Run from the command line

You need JDK 21 and [Maven](https://maven.apache.org/download.cgi) on your PATH.

```
mvn test
mvn javafx:run
```

---

## ❓ FAQ

**Do I need to install Java?**

Not for the Windows download. It already includes everything the app needs. You only need JDK 21 if you build from source.

**Does it work on Mac or Linux?**

The ready-made download is for Windows only. Developers can build from source with Options C or D, but other systems are untested.

**The app doesn't open**

Make sure you extracted the **whole zip** and that you are running `SilentSignals.exe` from the extracted folder, not from inside the zip. If Windows shows a blue warning, click **More info > Run anyway**. If it still doesn't open, please [open an issue](https://github.com/AnirudhSingh1245/silent-signals/issues) and describe what you see.

**I clicked "Download ZIP" on the green Code button and there's no .exe**

That button gives you the **source code**, not the app. Use the **Download for Windows** button at the top of this page, or the [Releases page](https://github.com/AnirudhSingh1245/silent-signals/releases).

**Is it safe to run?**

The full source code is in this repo. Windows warns about it only because the app isn't signed with a paid code-signing certificate. The app has no network code at all.

---

## 🗺️ Roadmap

| Phase | Feature | Status |
| ----- | ------- | ------ |
| 1 | Maven project, SQLite, schema | ✅ Done |
| 2 | Six read-only pages | ✅ Done |
| 3 | Navy theme, icon sidebar, charts, workflow map | ✅ Done |
| 4 | Consent dialog, monitored applications and folders, pause and resume | 🔜 Planned |
| 5 | Application launch monitoring | 🔜 Planned |
| 6 | File monitoring with WatchService | 🔜 Planned |
| 7 | Timeline filters, search and delete | 🔜 Planned |
| 8 | Pattern detection and workflow fingerprinting | 🔜 Planned |
| 9 | Patterns page with accept and dismiss | 🔜 Planned |
| 10 | Workflow Builder and Saved Workflows | 🔜 Planned |
| 11 | Workflow execution with confirmation | 🔜 Planned |
| 12 | Installer and polish | 🔜 Planned |

---

## 🧑‍💻 For developers

<details>
<summary><b>Click to open build instructions</b></summary>

You only need this if you want to change the code. Regular users can skip it.

**Requirements:** JDK 21 and Maven (IntelliJ IDEA bundles Maven).

### Tech stack

Java 21, JavaFX 21 (UI built in Java code, styled with `dark-theme.css`), SQLite through JDBC (`org.xerial:sqlite-jdbc`), Maven, JUnit 5 (tests only).

### Project layout

```
silent-signals/
├── pom.xml
├── build-release.ps1          # builds the Windows app
└── src/
    ├── main/java/com/silentsignals/
    │   ├── App, Launcher      # entry points
    │   ├── db/                # connections and schema creation
    │   ├── model/             # plain data records
    │   ├── dao/               # the only code that contains SQL
    │   ├── service/           # business logic
    │   ├── view/              # JavaFX pages and components
    │   └── util/              # paths and date formatting
    ├── main/resources/        # css/dark-theme.css and db/schema.sql
    └── test/java/             # JUnit tests
```

### Build the Windows app

1. In IntelliJ open the **Maven** panel. Under **Lifecycle** run **clean**, then **package**.
2. Open PowerShell inside the project folder and run:

   ```
   powershell -ExecutionPolicy Bypass -File .\build-release.ps1
   ```

3. The app is created in `dist\SilentSignals\SilentSignals.exe`. Zip the whole `SilentSignals` folder to share it.

### Troubleshooting

| Problem | Fix |
| ------- | --- |
| "JavaFX runtime components are missing" | You ran `App`. Run `Launcher` instead. |
| "release version 21 not supported" or red errors | Set the project SDK to JDK 21 in **File > Project Structure**, and the Maven importer JDK to 21 in **Settings > Build Tools > Maven > Importing**. |
| Window is plain or light colored | Run **Build > Rebuild Project** so the stylesheet is picked up. |
| `jpackage` not found | Install JDK 21 and make sure `JAVA_HOME` points to it. |

</details>

---

Made with ☕ by [Anirudh Singh](https://github.com/AnirudhSingh1245)

If this helped you, consider giving the repo a ⭐
