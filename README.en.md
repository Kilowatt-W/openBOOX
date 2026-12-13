# openBOOX

[Deutsch](README.md) · English

openBOOX is an Android launcher and local EPUB/PDF library for BOOX e-readers and tablets. It can return you to your last reading app after a reboot, organize local books into collections, and display BOOX reading statistics. The primary test device is the **BOOX Go Color 7 Gen II** with firmware **4.3.1**.

**[Download APK v0.2.7](https://github.com/Kilowatt-W/openBOOX/releases/download/v0.2.7/openBOOX-0.2.7.apk)** · [Release notes](https://github.com/Kilowatt-W/openBOOX/releases/tag/v0.2.7)

## Screenshots

These screenshots show the Android app in a test environment with fictional books and sample reading activity.

| Reading | Library |
| --- | --- |
| <img src="docs/screenshots/reading.png" width="290" alt="openBOOX reading screen with a book cover and resume action"> | <img src="docs/screenshots/library.png" width="290" alt="openBOOX library with book covers, search, and filters"> |

| Collections | Statistics |
| --- | --- |
| <img src="docs/screenshots/collections.png" width="290" alt="openBOOX collections organized into folders and series"> | <img src="docs/screenshots/statistics.png" width="290" alt="openBOOX weekly reading statistics and daily chart"> |

## Features in openBOOX 0.2.7

- **Resume reading.** Open a local book in NeoReader or return to Kindle or KOReader. If your Kindle installation offers its last-read-book widget, enable it in **Settings → Appearance and startup**. The reader app manages the reading position. [Android widget hosts](https://developer.android.com/develop/ui/views/appwidgets/host)
- **Local library.** Search EPUB and PDF metadata and switch between list, cover, and compact views. Sort by last read, date added, file modification, title, author, series, or progress. Edit favorites, reading status, series, and personal reading lists.
- **Automatic collections.** Group folders with at least two books directly inside and recognize series from metadata or numbered titles and filenames. The unread filter keeps books in progress and hides collections when all their books are finished. A finished book can suggest the next available volume.
- **Book import.** Browse a Calibre OPDS catalog or upload books and entire folders over Wi-Fi from a desktop browser. Both import methods support files up to 512 MiB and require write access to the selected library folder. Calibre authentication uses HTTPS and Basic Auth. [Calibre Content Server](https://manual.calibre-ebook.com/en/server.html)
- **Reading statistics.** View day, week, month, year, and all-time totals for BOOX reading time, recorded pages, books, completions, and annotations. Kindle and KOReader foreground time comes from Android usage data and is displayed separately. [BOOX Reading Dashboard](https://booxsupport.zendesk.com/hc/en-us/articles/10701454503572-Reading-Dashboard)
- **Annotation export and diagnostics.** Export available NeoReader highlights and notes as Markdown or CSV. The diagnostic screen checks the BOOX metadata provider and can share a report that excludes book data and file paths.

## Getting started

1. Build and install the app on a device running **Android 10 or later**. The app interface currently uses German labels.
2. Open **Einstellungen** and use **Bücherordner auswählen** to grant access to your local books folder. Its subfolders become part of the library.
3. For automatic resume, enable **Nach einem Neustart automatisch weiterlesen** and use **Start-App wechseln** to set openBOOX as your Android Home app. In the BOOX launcher, exclude openBOOX from the app freeze list.
4. To resume Kindle or KOReader, enable **Letzte Lese-App verwenden**. Grant Android usage access if openBOOX should also recognize readers opened elsewhere. You can cancel the startup countdown.

For NeoReader, openBOOX uses the last available local book reported by BOOX. Kindle and KOReader open through their usual Android entry points. Access to NeoReader statistics, annotations, and the original file path in KOReader can depend on the BOOX firmware and the reader's permissions. See the [German guide](README.md) for BOOX setup and sync details.

## Build and install

Use JDK 17 or 21, Android SDK Platform 36, and Build Tools 36.0.0. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On macOS or Linux, run `sh ./gradlew :app:assembleDebug :app:lintDebug`. To build the release variant, use `:app:assembleRelease`. An update to an existing installation must use the same signing certificate. [Android app signing](https://developer.android.com/studio/publish/app-signing)

[Changelog](CHANGELOG.md) · [Device test guide in German](docs/geraetetest.md) · [Roadmap](ROADMAP.md)
