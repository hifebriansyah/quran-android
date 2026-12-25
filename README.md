# Quran for Android

The native Android app of [quran.situs.id](https://quran.situs.id) (project `../quran-web`): the Quran with Arabic text, transliteration and a
translation, in Indonesian and English, and the prayer times of Indonesia. Kotlin and Jetpack Compose, no WebView; Android 8.0 (API 26) and later.

## What it does

- **List** of the 114 surahs by number, juz or order of revelation. The search takes a name, a meaning, a number, or a verse (`2:124`).
- **Surah**: Arabic, Latin and translation of every verse; copy, share, a picker for the surah and the verse. The whole text is in the app, so
  reading needs no connection.
- **Recitation** (Mishary Alafasy): starts at any verse and goes on to the end of the surah; the page follows. It goes on with the screen off,
  with the controls in the notification and on the lock screen. The sound is streamed. Leaving the surah stops it.
- **Verse picture**: the square card of the site, drawn by the app, light or dark. Share sends the verse's address, whose preview is that picture.
- **Prayer times**: a countdown to the next one, today's eight times, and a month's table for each regency and city. Files that were opened are kept
  on the phone. My Location asks for the rough position only, and only when it is tapped.
- Light or dark, Indonesian or English; both are saved. The first language is the phone's (Indonesian, or else English).
- Addresses of the site open in the app. The site has no `assetlinks.json`, so from Android 12 on the user must allow this in the app's
  settings, under "Open by default".

## Build

Needs JDK 17 and the Android SDK with platform 36 (`ANDROID_HOME`).

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest lintDebug assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release APK is signed with this machine's debug key, which is fine for installing it by hand. Google Play needs a real upload key.

## Files

| File | What it is |
|---|---|
| `app/src/main/assets/quran/` | The text, copied unchanged from `../quran-web/data` by `tools/sync_data.sh` |
| `Quran.kt` | Reads the files, splits off the bismillah, searches |
| `Route.kt` | The pages and their addresses on the site |
| `Recitation.kt` | The player (Media3) and its service |
| `Shalat.kt`, `ShalatStore.kt` | Prayer times: the rules, and the files from the bucket `quran-img.situs.id` |
| `QuranViewModel.kt`, `ShalatViewModel.kt` | The open pages, the choices, the loading |
| `Strings.kt`, `Store.kt` | The wording in both languages; the text files and saved choices |
| `ui/` | The Compose screens; colours in `ui/Theme.kt` |
| `tools/make_icons.py` | Writes the icons ([Lucide](https://lucide.dev), ISC License) and the logo as vector drawables |

The prayer times end in 2028 (`SHALAT_YEARS` in `Shalat.kt`), like the source.

## Credits and licences

- Arabic text, English translation (Saheeh International) and English transliteration: [Tanzil.net](https://tanzil.net). The Arabic text is CC BY 3.0
  and must not be changed; the copyright block at the top of each file has to stay.
- Indonesian translation and Latin: Kementerian Agama RI. The Latin comes through equran.id, which states no licence: check that before publishing
  the app. Prayer times: Bimas Islam Kemenag RI, also through equran.id.
- Arabic font: Amiri Quran, SIL Open Font License 1.1 (`app/src/main/assets/amiri-quran-OFL.txt`).
