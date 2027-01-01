# Nocturne

A personal Android music player for local files (the name is a working one).
Its flow and queue follow BlackPlayer and its look is inspired by PowerAMP;
all code and artwork here are original.

## Installing

1. On the phone, open this repository's **Releases** page and download the
   `.apk` from the newest release.
2. Open it and allow your browser to install apps when Android asks.
3. Open Nocturne, allow access to music, and scan. It reads the phone's
   `Music` folder; another folder can be chosen in Settings.

Android 8 or newer. A newer release installs over the old one and keeps your
settings.

## Updates

Nocturne checks this repository for a newer release about once a day and offers
to download and install it. Android asks you to allow that the first time. It
can be switched off in Settings, under Accounts, backup and logs.

The app asks for **All files access** only when something needs it: saving a
rating, translation or logo into your files, editing a playlist file, or
reading `.elrc` lyrics.

The update check is the only thing that goes online by itself, and it sends
nothing about you or your music. Last.fm, title lookup and logo fetching are all
off to begin with.

## What it does

- Library tabs you can hide and reorder; artist, album, album artist, genre,
  folder and playlist pages; search (lyrics too) and two-level sorting.
- A queue you can reorder, gapless playback, ReplayGain (track, album or
  automatic, with preamps and clipping protection).
- Ratings read from and written to the files' own tags.
- `.m3u` / `.m3u8` playlists with relative paths, edited in place; any of them
  can be your Favourites.
- Lyrics from tags, `.lrc` and `.elrc`, followed by line or by word.
- Several artists on one song, with your own separators.
- A translated or original title beside the song's, from its tags, or looked up
  on MusicBrainz and optionally saved into the file.
- Band logos in place of names, from the music folder, a picture you pick, or
  fetched from Wikimedia Commons.
- A Now Playing menu showing which playlists hold the song; the buttons under
  the player can be rearranged, and star ratings switched off.
- Home-screen widgets: a small bar, the cover filling a large square, or just
  the cover in a 2×2.
- A progress strip and notification while the library is read.
- Last.fm scrobbling, with each field written as you like from the file's tags
  (`%artist%`, `%rating%`, …) and a rule for what to skip. It needs your own
  [API account](https://www.last.fm/api/account/create); Last.fm in the settings
  walks through it.

## Building

JDK 17 to 21 and the Android SDK. `gradle.properties` points
`org.gradle.java.home` at the author's JDK: change or remove that line, or pass
`-Dorg.gradle.java.home=...`.

```
./gradlew build
```

The installable file is `app/build/outputs/apk/release/app-release.apk`.

Release builds are signed with the key in `.nocturne` in your user folder, made
once with `tools/new-release-key.ps1`. Without one they are signed with the
machine's debug key. Publish releases with the same key every time (and raise
`versionCode`), or nobody can update without uninstalling first.

## Layout

`app` (screens), `core/library` (scanning, tags, playlists, lyrics),
`core/playback` (the player service, queue, Last.fm), `core/dsp` (ReplayGain).
