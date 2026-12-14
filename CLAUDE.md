# MorphPlayerTV

Android TV version of desktop MorphPlayer (github.com/DaanishSuhood/MorphPlayer, C#/WPF). Kotlin, Jetpack Compose
for TV (`androidx.tv:tv-material`), LibVLC for Android (`org.videolan.android:libvlc-all` 3.x). Single module `:app`.

## Build

- JDK: Android Studio's bundled one. In Git Bash: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
- `./gradlew assembleDebug` (debug adds x86_64 for the emulator); `.\publish.ps1` for a signed release.
- compileSdk 37 (current AndroidX needs it), targetSdk 36, minSdk 24.
- AGP 9 has built-in Kotlin: don't add the `org.jetbrains.kotlin.android` plugin, only `kotlin.plugin.compose`.
- Release builds keep `-dontoptimize` in `proguard-rules.pro`: R8's optimiser breaks LibVLC's event callbacks
  (no time/length/picture, though audio plays). Test release builds, not just debug, before publishing.

## Decisions to keep

- **MIT licence: no GPL dependencies.** That is why there is no YouTube/yt-dlp/NewPipeExtractor support.
  `THIRD-PARTY-NOTICES.md` (with the full LGPL and Apache texts) and `LICENSE` stay at the repo root; the
  `copyLicences` task in `app/build.gradle.kts` copies them into the APK's assets, and Settings → Open-source
  licences (`LicencesScreen`, parsed by `data/Notices.kt`) shows them. Releases still attach the notices for the
  download page. Keep them and the About line in Settings in step with the dependencies. `Notices` only handles the
  Markdown those files use: check the screen after changing their layout.
- Separate repo from desktop MorphPlayer: its updater reads "latest release" of its own repo.
- Sideloaded only (no Play Store). Self-update downloads the release APK and refuses it unless the release's
  `SHA256SUMS.txt` lists its hash. All releases must use the same signing key (`keystore.properties`, git-ignored).
- Behaviour mirrors desktop MorphPlayer where it applies: resume rules (≥3 min long, not within 30 s of either
  end), shuffle rounds, "previous" restarts after 3 s, speed list, stereo modes, `SubtitleFinder` rules.
  Port changes across when one side changes.
- Stereo mode is a LibVLC start-up option (`--stereo-mode`) because the Android bindings have no `setChannel`;
  changing it rebuilds LibVLC and the player.
- The app places the video, not LibVLC's `VLCVideoLayout`/VideoHelper: `PlayerController` attaches `VideoView`'s
  surfaces through `IVLCVout.attachViews(listener)`, and `PlayerScreen` gives the view the picture's shape
  (`PlayerUi.videoAspect`: the file's video track first, the video output second). VideoHelper sizes the surface
  from what the decoder reports, which on Amlogic boxes (the Xiaomi test box) zoomed films and lost their black
  bars, as in vlc-android issue 2423. Logcat tag `MorphPlayerTV` logs both sizes.
- Themes and accents mirror desktop `Themes.cs` (same ids, colours, accent list, 3:1 `readable` rule); the TV
  adds `screen`/`raised` per theme for its menu screens. No "Match Windows"/"Windows accent": TV boxes have no
  light mode or system accent. Screens read colours through `LocalPalette` (`Accent`, `Fg`, …); the player uses
  `OverVideoTheme`, always light on dark. Give `RadioButton`/`Switch` explicit colours (`MorphRadio`,
  `MorphSwitch`): their defaults are cached on the colour scheme and keep the old accent after a change.
- Storage: media permissions show only video/audio; subtitle files need `MANAGE_EXTERNAL_STORAGE`, which many
  TV builds can only grant via adb (`Storage.adbGrantCommand`).
- tv-material components (`Surface`, `ListItem`, `Button`, `IconButton`) for anything focusable; foundation
  `LazyColumn`/`LazyRow` for lists. Every screen sets initial focus explicitly. The exception is `LicencesScreen`:
  it has nothing to focus, so its `LazyColumn` takes focus itself and scrolls on Up/Down.

## Style

Comments and user-facing text are plain and explain why. Strings are inline (one language). Keep the README's
tables in step with behaviour.
