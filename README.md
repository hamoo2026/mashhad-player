# Mashhad

A dark, fast Android media player for the videos already on your phone. It reads the
device library through MediaStore, lays it out in rows by folder plus a full grid, and
plays anything you tap with a full player: seek, resume where you stopped, subtitles,
speed, and volume/brightness gestures. Arabic and English, RTL included.

It has no catalogue, no streaming, no accounts and no network code at all. It plays the
files on the device and nothing else.

## What is built

- Library: MediaStore scan, live refresh when files change, search, folder rows,
  "continue watching" row, dark adaptive grid with duration and progress.
- Player: Media3 ExoPlayer, play/pause, 10-second skip buttons, scrub bar, resume
  position stored per video (DataStore), playback speed 0.5x to 2x remembered,
  embedded subtitle tracks with an on/off toggle, subtitle file picker for sidecar
  `.srt`/`.vtt`/`.ssa`/`.ttml` files, double-tap to seek, horizontal drag to scrub,
  vertical drag on the left for brightness and on the right for volume.
- Arabic RTL: full `values-ar` translation and RTL-safe layout.

## Not built (deliberately)

- No Android TV or casting UI.
- No online sources, accounts or recommendations.
- No video editing, downloads or transcoding.

## Build

```bash
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:connectedDebugAndroidTest   # needs a device or emulator
```

## Verification

Every push runs `.github/workflows/android.yml`:

1. `verify` compiles the app and the instrumentation test, boots an Android 14 (API 34)
   emulator, installs both, and runs `LibraryPlayerFlowTest`. That test seeds two real
   videos into MediaStore, waits for the library to list them, opens one, plays it,
   pauses and resumes, then re-opens it from the "continue watching" row to prove the
   stored position is used. It also captures `library.png` and `player.png` from the
   emulator screen.
2. `release` only runs if `verify` passed. It builds the signed release APK with the
   keystore held in repository secrets, prints its sha256 and signing certificate
   fingerprint, and publishes the APK with the emulator screenshots as release assets.

The release keystore lives only in repository secrets (`MASHHAD_KEYSTORE_BASE64`,
`MASHHAD_KEYSTORE_PASSWORD`, `MASHHAD_KEY_ALIAS`, `MASHHAD_KEY_PASSWORD`). It is not in
this repository. Keep the same keystore for every future build so updates install over
the old version.
