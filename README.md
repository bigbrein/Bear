# Bear

An Android app (Android 10+) that downloads video, audio or whole playlists from a link
and saves them on your device. It uses [yt-dlp](https://github.com/yt-dlp/yt-dlp) and
FFmpeg under the hood, via [youtubedl-android](https://github.com/JunkFood02/youtubedl-android).

Target sites: YouTube, TikTok, Instagram, X, Pinterest, Reddit (anything yt-dlp supports should work).

## Features (1.0)

- Paste a link, or share one to Bear from another app
- Preview of the link (title, thumbnail, length, playlist size) before downloading
- Video: Best, 4K, 1440p, 1080p, 720p, 480p or 360p (only resolutions the link has), saved as mp4
- Subtitles embedded in the video: the uploader's, optionally falling back to automatic captions
- Accounts: log in to Instagram, X, TikTok or Reddit on the site's own page. The login stays on the
  phone and is only used for links to that site
- History of saved files: open, share, remove from the list or delete
- Audio: MP3, M4A or Opus at Best/320/192/128 kbps, with tags (and cover art for MP3/M4A)
- Your last-used options are remembered
- Download queue that runs in the background (foreground service) with a progress
  notification, a Cancel action and a "finished"/"failed" notification per download
- The queue is saved, and unfinished downloads resume when you reopen Bear
- Cancel, retry and remove per download; "Clear finished"
- Choose which playlist items to download: tick them, or type numbers like `1-20, 35`
- Playlist links download the chosen items into a folder named after the playlist, showing
  "Item 3/20"; unavailable items are skipped and everything else is kept
  (a `watch?v=…&list=…` link downloads just that one video)
- yt-dlp updates itself to the nightly build once a day, plus a manual "Update yt-dlp" button
- Prompt to exempt Bear from battery optimization so the phone doesn't kill downloads
- Files are saved to `Download/Bear`

Known limits for now: one download at a time, no YouTube or Pinterest login.

## Roadmap

1. ~~Proof of concept~~
2. ~~MVP: background downloads with notifications, queue, format/quality picker~~
3. ~~Playlists: choose which items to download~~
4. ~~Logins, history, saved queue, subtitles~~
5. ~~Signed release APKs on GitHub Releases~~

## Building

Requires JDK 17+ and the Android SDK (platform 35).

```
./gradlew assembleDebug
```

APKs land in `app/build/outputs/apk/debug/`. Use `app-arm64-v8a-debug.apk` for almost
every modern phone. GitHub Actions also builds them on every push (see the Actions tab → artifacts).

## Releasing a new version

One-time setup: under the repository's Settings → Secrets and variables → Actions, add
`BEAR_KEYSTORE_BASE64` (the signing keystore, base64-encoded) and `BEAR_KEYSTORE_PASSWORD`.
Never commit the keystore. If it's lost, installed copies can't be updated any more.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and push.
2. Actions tab → Release → Run workflow.

## Install notes (Xiaomi / HyperOS)

- Allow installing from unknown sources for your browser or file manager.
- Tap "Allow" on Bear's battery card. On HyperOS also check Settings → Apps → Bear →
  Battery saver → "No restrictions" so background downloads aren't killed.
- Bear isn't on Google Play: Play doesn't allow YouTube downloaders.
- Only download content you have the right to download.
