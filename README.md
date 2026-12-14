# MorphPlayerTV

**MorphPlayerTV** is the Android TV version of [MorphPlayer](https://github.com/DaanishSuhood/MorphPlayer):
a media player for Android TV and Google TV boxes, built on [LibVLC](https://www.videolan.org/vlc/libvlc.html),
the playback engine behind VLC.

Because LibVLC does the decoding, it plays practically anything VLC plays: MKV, MP4, AVI, WebM, FLAC, MP3,
Opus, HLS and RTSP streams and more, using the box's video chip for 4K and HEVC. Around that engine it puts a
remote-friendly interface, in a choice of themes and accent colours: browse a USB drive, pick a file, and its
folder becomes the playlist.

Last updated: 18 November 2026

---

## Install

MorphPlayerTV isn't on the Play Store; it's installed from its APK.

1. On the box, install **Downloader** (by AFTVnews) from the Play Store, and allow it to install apps when asked.
2. In Downloader, enter the APK link from the [latest release](https://github.com/DaanishSuhood/MorphPlayerTV/releases/latest)
   (`MorphPlayerTV-<version>.apk`).
3. Open **MorphPlayerTV** from the apps row.

Or, from a PC with [adb](https://developer.android.com/tools/releases/platform-tools) and **Network debugging** on
in the box's Developer options: `adb connect <box-ip>` then `adb install MorphPlayerTV-<version>.apk`.

It runs on Android TV 7.0 and later, 32-bit and 64-bit ARM.

Later versions install from inside the app: **Settings → Update to MorphPlayerTV x.y.z**.

---

## USB drives and subtitle files

The first time, MorphPlayerTV asks for permission to see your drives. With that alone, Android shows it videos
and music but hides every other file, **subtitle files among them**. To have `.srt` and other subtitle files
beside your videos found automatically, MorphPlayerTV also needs **All files access**:

- **Settings → USB access** opens the screen for it, on boxes that have one.
- Many Android TV boxes leave that screen out. Then give it once from a PC with adb:

  ```
  adb shell appops set --uid io.github.daanishsuhood.morphplayertv MANAGE_EXTERNAL_STORAGE allow
  ```

Subtitle files are matched as desktop MorphPlayer matches them:

| Subtitle file | Found for |
| --- | --- |
| `Movie.srt`, `Movie.en.srt`, `Movie.eng.forced.srt` | `Movie.mkv`: the same name, or the same name with more after it |
| `The.Movie.2020.WEB-DL.en.srt` | `The.Movie.2020.1080p.BluRay.x264-GRP.mkv`: the same title and year, from another release |
| `Show Name - 1x02.srt` | `Show.Name.S01E02.720p.mkv`: the same title, season and episode |
| `Subs/Movie/2_English.srt` | `Movie.mkv`, in a `Subs` folder named after it |
| `Subs/2_English.srt` | the video beside the `Subs` folder, when it's the only video there |

Each is named by its language in the **Subtitles** menu, and one is turned on straight away: full subtitles
before forced-only ones, then the box's language.

---

## The remote

### Playing, with the controls hidden

| Button | Action |
| --- | --- |
| **OK** | Pause (and show the controls) / play |
| **◀ / ▶** | Seek 10 s. Hold to seek further: 30 s, then 60 s steps |
| **▲ / ▼** | Show the controls |
| **Menu** | Options panel |
| **Back** | Leave the player |
| **⏯ ⏭ ⏮ ⏩ ⏪** (media keys) | Play/pause, next, previous, +30 s, −30 s |

### Controls and options

The control bar has the seek bar (focus it and use ◀ / ▶), **previous / play / next**, and buttons for the
**audio track**, **subtitles** and the **options panel**: playback speed (0.25× to 4×, pitch kept), shuffle,
repeat (off, all, one), stereo mode and audio passthrough. **Previous** restarts the current file if it is more
than 3 seconds in, as in VLC. **Back** closes the panel, then the controls.

### Resume

Files longer than 3 minutes start where you left them, and **Start over** is offered for a few seconds.
Positions near either end aren't kept. The home screen's **Continue watching** row lists them.

---

## Streams

**Open a stream** plays an address: an HLS (`.m3u8`) stream, an M3U or PLS playlist, a video or audio file on a
web server, or an `rtsp://` camera. M3U and PLS playlists open as playlists, so next and previous work.
Streams you open are listed for next time; hold OK on one to remove it.

Typing addresses with a remote is slow, so the box also serves a small page: the home screen shows its address
(such as `http://192.168.1.20:8080`) and a QR code. Open it on a phone or PC on the same network, paste a link,
and it plays on the TV. The same page has a colour picker for a custom accent colour. It runs only while
MorphPlayerTV is open, and only accepts stream addresses and a colour.

---

## Settings

| Setting | What it does |
| --- | --- |
| **USB access** | Shows what MorphPlayerTV can see on your drives, and how to give it All files access |
| **Audio passthrough** | Sends Dolby and DTS sound untouched over HDMI, for a soundbar or AV receiver to decode |
| **Stereo mode** | Original, Stereo, Mono, Left or Right only, Reverse stereo, Headphones (a binaural mix of 5.1 and 7.1) |
| **Hardware decoding** | On by default. Turn off only for a file that shows a green or broken picture |
| **Theme** | **Dark** (the default), **Black**, **Midnight**, **Forest**, **Plum** or **Light**, as in desktop MorphPlayer. The player stays light on dark over the video in every theme |
| **Accent colour** | The colour of the seek bar, progress bars, icons and focus outlines: **Orange** (the default), **Red**, **Pink**, **Purple**, **Blue**, **Teal**, **Green** or **Gold**, or any colour from the phone page. One that would be hard to see is lightened or darkened just enough to stand out |
| **Check for updates automatically** | Once a day, asks GitHub for a newer release |
| **Open-source licences** | MorphPlayerTV's MIT licence, and the licences of LibVLC and the other libraries it uses |

---

## Building from source

| Needed | How to get it |
| --- | --- |
| Android Studio (includes the JDK) | `winget install --id Google.AndroidStudio -e` |
| Android SDK platform 37 | Android Studio's SDK Manager |

Open the folder in Android Studio and run, or from a terminal with `JAVA_HOME` set to Android Studio's `jbr`:

```
gradlew assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The debug build also includes x86_64, for the Android TV emulator.

### Release signing

Every release must be signed with the same key, or installed copies refuse to update. Make the key once and
keep it, with its passwords, somewhere safe outside the repository:

```
keytool -genkeypair -v -keystore C:\path\to\morphplayertv-release.jks -alias morphplayertv -keyalg RSA -keysize 4096 -validity 36500
```

Then create `keystore.properties` in the repository root (it's git-ignored):

```
storeFile=C:/path/to/morphplayertv-release.jks
storePassword=…
keyAlias=morphplayertv
keyPassword=…
```

`.\publish.ps1` then builds `artifacts\MorphPlayerTV-<version>.apk` and `artifacts\SHA256SUMS.txt`. Raise
`versionCode` and `versionName` in `app/build.gradle.kts` first, and publish both files on a release tagged
`v<version>`: the in-app updater needs both.

---

## How it works

| File | Purpose |
| --- | --- |
| `MainActivity.kt` | The screens and the Back stack; "Open with" from other apps; links from the phone page |
| `player/PlayerController.kt` | The LibVLC player: playlist, shuffle, repeat, resume, tracks, subtitle files, audio settings |
| `ui/PlayerScreen.kt` | Video, remote keys, control bar, seek bar and options panel |
| `ui/HomeScreen.kt` | Drives, Continue watching, streams, the phone page's address |
| `ui/BrowserScreen.kt` | Folder browsing; a folder's media becomes the playlist |
| `ui/StreamsScreen.kt`, `ui/SettingsScreen.kt` | Opening streams; settings |
| `ui/LicencesScreen.kt`, `data/Notices.kt` | The licences screen; reads the licence files the build copies into the APK |
| `ui/Themes.kt`, `ui/Theme.kt` | The themes and accent colours (ported from desktop MorphPlayer), and the palette the screens draw with |
| `data/SubtitleFinder.kt` | Finds a video's subtitle files and names them by language (ported from desktop MorphPlayer) |
| `data/Storage.kt` | USB drives and storage permissions |
| `data/Playlists.kt` | Reads M3U and PLS playlists |
| `data/AppState.kt` | What's remembered: resume positions, recent streams, settings |
| `net/LinkServer.kt` | The "send a link" page |
| `net/Updates.kt` | Checks GitHub for a release, downloads it, checks its SHA-256 and installs it |
| `tools/icon/make_icons.py` | Draws the launcher icon and the TV banner (`python -I tools/icon/make_icons.py`, needs Pillow) |

- **Playback**: one LibVLC `MediaPlayer` renders into a `VLCVideoLayout` inside the Compose UI, with hardware
  decoding (MediaCodec) on by default.
- **Stereo mode** is a LibVLC start-up option on Android, so changing it restarts the engine where playback was.
- **Threading**: LibVLC posts its events to the main thread, where all player state lives.

## Limitations

- **No YouTube or website links.** The libraries that read them on Android are GPL-licensed, which would rule
  out MorphPlayerTV's MIT licence.
- **No network shares (SMB, DLNA) yet.** Planned.
- **Subtitle files need All files access** (see above).
- **No seek bar previews** or playlist thumbnails, which are too heavy for most TV boxes.

## Licence

MIT; see [LICENSE](LICENSE). LibVLC and the other libraries are under their own licences; see
[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md). The app carries both and shows them under **Settings → Open-source licences**.
