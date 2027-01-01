# openBOOX

[Deutsch](README.md) · English

openBOOX is an Android launcher and local EPUB, PDF, CBZ, and CBR library for BOOX e-readers and tablets. It can return you to your last reading app after a reboot, organize local books into collections, and display BOOX reading statistics. The primary test device is the **BOOX Go Color 7 Gen II** with firmware **4.3.1**.

**[Download APK v0.2.23](https://github.com/Kilowatt-W/kw-releases/releases/download/openboox-v0.2.23/openBOOX-0.2.23.apk)** · [Release notes](https://github.com/Kilowatt-W/kw-releases/releases/tag/openboox-v0.2.23)

Starting with **0.2.23**, tap the **X** at the top right to close Settings and return to the previous tab. It stays visible while you scroll.

<img src="docs/screenshots/settings-close-0.2.23.png" width="520" alt="Settings with a close button in the top right">

## Updates

Starting with **0.2.22**, use **Settings → Updates** to check manually or enable automatic checks. openBOOX checks on launch at most once a day. When a new version is available, you can download the signed APK and confirm installation in Android. [Kilowatt-W release hub](https://github.com/Kilowatt-W/kw-releases/releases)

<img src="docs/screenshots/updates-0.2.22.png" width="520" alt="Update check in the openBOOX settings">

## Screenshots

These screenshots show the Android app in a test environment with fictional books and sample reading activity.

| Reading | Library |
| --- | --- |
| <img src="docs/screenshots/reading-0.2.17.png" width="290" alt="openBOOX reading screen with a book cover and resume action"> | <img src="docs/screenshots/library.png" width="290" alt="openBOOX library with book covers, search, and filters"> |

Starting with **0.2.21**, collection rows show a cover and book count. Series, folders, and reading lists display the author or indicate multiple authors. With **Nur ungelesene Bücher** enabled, the cover, byline, and count reflect the remaining books.

| Collections | Statistics |
| --- | --- |
| <img src="docs/screenshots/collections-0.2.21.png" width="290" alt="openBOOX collections organized into folders and series"> | <img src="docs/screenshots/statistics.png" width="290" alt="openBOOX weekly reading statistics and daily chart"> |

## Features in openBOOX 0.2.23

When switching between the main tabs, openBOOX requests a full E Ink refresh on supported BOOX devices.

- **Resume reading.** Open a local book in NeoReader or return to a supported reader such as Kindle, KOReader, Onleihe 3, Libby, or CDisplayEx. If your Kindle installation offers its last-read-book widget, enable it in **Settings → Appearance and startup**. The reader app manages the reading position. [Android widget hosts](https://developer.android.com/develop/ui/views/appwidgets/host)
- **Local library.** Search EPUB, PDF, CBZ, and CBR metadata and switch between list, cover, and compact views. Sort by last read, date added, file modification, title, author, series, or progress. Edit favorites, reading status, series, and personal reading lists.
- **Automatic collections.** Group folders with at least two books directly inside and recognize series from metadata or numbered titles and filenames. The unread filter keeps books in progress and hides collections when all their books are finished. A finished book can suggest the next available volume.
- **Book import.** Browse a Calibre, BookOrbit, or Komga OPDS catalog or upload books and entire folders over Wi-Fi from a desktop browser. Both import methods support files up to 512 MiB and require write access to the selected library folder. Calibre authentication uses HTTPS and Basic Auth. [Calibre Content Server](https://manual.calibre-ebook.com/en/server.html)
- **Reading statistics.** View day, week, month, year, and all-time totals for BOOX reading time, recorded pages, books, completions, and annotations. Foreground time for supported apps such as Kindle, KOReader, Onleihe 3, Libby, and CDisplayEx comes from Android usage data and is displayed separately. [BOOX Reading Dashboard](https://help.boox.com/653d4/609a8/925e3)
- **Annotation export and diagnostics.** Export available NeoReader highlights and notes as Markdown or CSV. The diagnostic screen checks the BOOX metadata provider and can share a report that excludes book data and file paths.

## Getting started

Starting with **0.2.22**, choose **Schwarzweiß** in the E-Ink theme selector under **Settings → Appearance and startup**. The theme uses black text on white and shows covers, app icons, and the Kindle widget in grayscale.

<img src="docs/screenshots/monochrome-0.2.22.png" width="520" alt="Book cover and collections in the monochrome theme">

Starting with 0.2.18, choose Atkinson Hyperlegible Next in Regular, Medium, or Bold, Source Sans 3, or the system typeface in **Einstellungen → Darstellung und Start → App-Schrift**. This changes the openBOOX interface. For NeoReader, copy the TTF files into the BOOX `Fonts` folder and choose them in an EPUB under **Style → Body font → Import**. NeoReader 4.3.1 lists Atkinson Hyperlegible Next as a single font family. [BOOX font import](https://shop.boox.com/blogs/news/fight-dyslexia) Both bundled fonts use the SIL Open Font License. [Atkinson license](app/src/main/res/raw/atkinson_hyperlegible_next_ofl.txt) · [Source Sans license](app/src/main/res/raw/source_sans_3_ofl.txt)

<img src="docs/screenshots/app-font-weights.png" width="520" alt="Atkinson Hyperlegible Next in Regular, Medium, and Bold in openBOOX settings">

Starting with 0.2.17, a centered, framed card highlights the current book, comic, or last reading app. Open settings using the gear icon. Under **Darstellung und Start → Bücher auf der Startseite**, choose between recently read and newly added books.

**Apps** provides shortcuts to Android settings or the BOOX launcher for disabled apps. If Android settings offers an **Enable** button, return to openBOOX after enabling the app to launch it. On BOOX, you can start a frozen app by tapping its tile in the BOOX launcher. The store icon lists the installed Google Play, F-Droid, and Aurora Store apps.

<img src="docs/screenshots/app-stores-0.2.18.png" width="240" alt="Store menu with F-Droid and Play Store">

Enable **Letzte Lese-App verwenden** and tap **Lese-Apps auswählen** to choose installed apps for **Weiterlesen**. openBOOX skips deselected and disabled apps. Deselecting NeoReader also removes the fallback to the last local book. With an empty selection, automatic resume launches no app.

<img src="docs/screenshots/reader-selection.png" width="520" alt="Example reader selection showing Kindle and KOReader">

1. Build and install the app on a device running **Android 10 or later**. The app interface currently uses German labels.
2. Open **Einstellungen** and use **Bücherordner auswählen** to grant access to your local books folder. Its subfolders become part of the library.
3. For automatic resume, enable **Nach einem Neustart automatisch weiterlesen** and use **Start-App wechseln** to set openBOOX as your Android Home app. In the BOOX launcher, exclude openBOOX from the app freeze list.
4. To return to the last supported reader, enable **Letzte Lese-App verwenden**. Grant Android usage access if openBOOX should also recognize readers opened elsewhere. You can cancel the startup countdown.

For NeoReader, openBOOX uses the last available local book reported by BOOX. Kindle and KOReader open through their usual Android entry points. Access to NeoReader statistics, annotations, and the original file path in KOReader can depend on the BOOX firmware and the reader's permissions. See the [German guide](README.md) for BOOX setup and sync details.

**KOReader.** **Weiterlesen** returns to the running session. To reopen the last book after a restart, use **Menu → File Browser → Start with → Last file** in KOReader. KOReader manages the most recent book and its position. [KOReader user guide](https://koreader.rocks/koreader-user-guide.pdf#page=8)

Starting with **0.2.19**, **Weiterlesen** can display the title and cover of the current KOReader book. Open **Settings → KOReader-Titel und Cover verbinden** and select the local `settings.reader.lua` file in the `koreader` folder. Enable **Letzte Lese-App verwenden** and select KOReader. Android usage access lets openBOOX detect when KOReader was launched independently. The book must be in the shared library folder. openBOOX updates the card when you return from KOReader. If it cannot match the book to your library, it shows the KOReader app card.

<img src="docs/screenshots/koreader-resume-0.2.19.png" width="520" alt="Resume in KOReader with a sample title and cover">

Starting with **0.2.20**, the card also shows the reading percentage saved by KOReader. Set KOReader to store book metadata alongside the book. When you return to the start screen, openBOOX reads the latest saved value from the shared library folder.

<img src="docs/screenshots/koreader-progress-0.2.20.png" width="520" alt="KOReader book card showing 54 percent reading progress">

To reuse typography across books, set up an EPUB and choose **Save document settings as default** in **Document settings** in the top reading menu. Newly opened books inherit these defaults. In books you have opened before, choose **Reset document settings to default** in the same menu. [KOReader formatting guide](https://koreader.rocks/koreader-user-guide.pdf#page=38)

**Onleihe 3 and Libby.** Open the installed library app from **Apps** in openBOOX or grant Android usage access. With **Letzte Lese-App verwenden** enabled, the most recently detected reader appears under **Weiterlesen**. When openBOOX is the Android Home app, it first tries Libby’s shortcut to the most recently opened title. If the shortcut is unavailable, openBOOX launches Libby normally. Onleihe 3 opens through its normal Android entry point, which can bring an open reading view to the foreground. You can set **Meine Medien** as the startup screen in Onleihe 3. Returning directly to a loan and resuming offline are separate checks on BOOX. [Libby shortcut](https://github.com/hissinger/readblio/issues/13) · [Onleihe navigation](https://hilfe.onleihe.de/onleihe-3-hauptmenue-navigation/c-3655)

### Read comics with Mihon

Choose **Öffnen mit … → Für Mihon bereitstellen** in a local CBZ's book details and select the storage folder configured in Mihon. The copy appears under `local/Series/Comic.cbz`. Open it in Mihon under **Browse → Local source**. Launch Mihon from **Apps** in openBOOX or grant Android usage access. With **Letzte Lese-App verwenden** enabled, Mihon appears under **Weiterlesen**. [Mihon local source](https://mihon.app/docs/guides/local-source/)

If BOOX freezes Mihon, enable it in BOOX App Management or exclude it from app freezing. [BOOX App Management](https://help.boox.com/653d4/914cc/c5927)

<img src="docs/screenshots/mihon.png" width="520" alt="Resume reading in Mihon on the openBOOX home screen">

### Read comics with CDisplayEx

Open a local CBZ or CBR from the book details using **Öffnen mit …** and select **CDisplayEx** or **CDisplayEx Lite**. Enable **Letzte Lese-App verwenden** to show the last used CDisplayEx edition under **Weiterlesen**. Use the Android Home button to return to openBOOX. **Weiterlesen** brings the open comic back at the same page. After force-stopping CDisplayEx Lite, the test comic reopened on page 1. [Official Android app](https://www.cdisplayex.com/mobile/)

<img src="docs/screenshots/cdisplayex.png" width="520" alt="Resume reading in CDisplayEx Lite on the openBOOX home screen">

### Import from Komga

<img src="docs/screenshots/import-catalogs.png" width="390" alt="Import menu with Calibre, Wi-Fi, BookOrbit, and Komga">

Choose **Bibliothek → Bücher importieren → Komga-Katalog**. Enter your Komga server’s HTTPS address and your Komga account email and password. If your server uses a base path, enter the full OPDS 2 URL ending in `/opds/v2/catalog`. You can search the catalog for comics and series. Downloaded CBZ and CBR comics retain their covers and issue numbers offline and can be opened in NeoReader. [Komga OPDS documentation](https://komga.org/docs/guides/opds/)

<img src="docs/screenshots/komga.png" width="640" alt="Two comics imported from Komga showing their catalog covers and issue numbers in openBOOX">

### Import from BookOrbit

Use **Bibliothek → Bücher importieren → BookOrbit-Katalog**. Enable OPDS in BookOrbit and create a separate OPDS account. Enter the server’s HTTPS address or the full OPDS URL ending in `/api/v1/opds`, along with the OPDS account credentials. Downloaded EPUBs and PDFs appear in the local library. Covers, series names, and volume numbers supplied by BookOrbit remain available offline. [BookOrbit OPDS documentation](https://bookorbit.app/opds)

The OPDS import also downloads CBZ comics. openBOOX uses the catalog cover, the cover marked in `ComicInfo.xml`, or the first comic page. Series and issue numbers come from the catalog or embedded metadata. Open the downloaded comic in NeoReader or pick a compatible app via **Öffnen mit …**. [BookOrbit download formats](https://bookorbit.app/opds#downloads)

BookOrbit and other compatible OPDS catalogs can also download CBR comics. openBOOX saves the original RAR archive and the supplied cover and series metadata locally for offline reading. [BookOrbit download formats](https://bookorbit.app/opds#downloads)

## Build and install

Use JDK 17 or 21, Android SDK Platform 36, and Build Tools 36.0.0. Set `ANDROID_HOME` or configure the SDK in Android Studio.

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On macOS or Linux, run `sh ./gradlew :app:assembleDebug :app:lintDebug`. To build the release variant, use `:app:assembleRelease`. An update to an existing installation must use the same signing certificate. [Android app signing](https://developer.android.com/studio/publish/app-signing)

[Changelog](CHANGELOG.md) · [Device test guide in German](docs/geraetetest.md) · [Roadmap](ROADMAP.md)
