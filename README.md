<div align="center">
  <img src="ChatGPT Image Sep 2, 2026, 08_20_41 PM.svg" alt="YT by Yashlok Logo" width="140" height="140">
  <br><br>
  
  <h1>YT by Yashlok</h1>

  <div align="center">

<img src="https://img.shields.io/badge/Status-Active_Development-success?style=for-the-badge&logo=github-actions">
<img src="https://img.shields.io/badge/Platform-Android_8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white">
<img src="https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white">
<img src="https://img.shields.io/badge/Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white">
<a href="LICENSE">
  <img src="https://img.shields.io/badge/License-GPL_v3.0-blue?style=for-the-badge&logo=gnu-bash&logoColor=white">
</a>

</div>

  <br><br>
  
  <h3>A privacy-respecting YouTube and YouTube Music client for Android with a local recommendation engine.</h3>
  <p>
    <b>YT by Yashlok</b> is a modern YouTube client built with Jetpack Compose and Material 3.<br>
    It includes an on-device recommendation engine that runs entirely on your phone — no accounts, no tracking, no data leaves your device.
  </p>
</div>

---

## Why YT by Yashlok?

Most open-source YouTube clients give you playback but no way to discover new content. You either use the official app and get tracked, or you use an alternative and lose recommendations entirely.

**YT by Yashlok** gives you both. The recommendation engine learns what you like by analyzing your watch behavior locally. It never leaves your device. You can inspect everything it knows about you, adjust it, or wipe it at any time.

---

## Features

### Video
- High-quality playback via ExoPlayer (Media3) with resolution switching (1080p, 720p, 480p, 360p)
- SponsorBlock — automatically skips sponsors, intros, outros, and filler
- DeArrow — replaces clickbait thumbnails and titles with community-sourced alternatives
- Return YouTube Dislike (RYD)
- Background playback — listen to audio with the screen off
- Picture-in-Picture — keep watching while using other apps
- Casting to smart TVs and streaming devices
- Playback speed control (0.25x to 2x)
- Video chapters with seek jumping
- Gesture controls for brightness, volume, and seeking
- Subtitles with customizable font size, color, and background
- Downloads with VP9, AV1, and standard format support
- Resume playback from where you left off

### Music
- Dedicated music player with album art and audio visualizations
- Queue management with add, remove, and reorder
- Shuffle and repeat (single/all)
- Persistent mini player across the app
- Synchronized lyrics display
- Fetches tracks from YouTube Music

### On-Device Recommendation Engine
- Runs 100% on-device — no server, no telemetry, no account needed
- Learns from what you watch, skip, like, dislike, search for, and how long you watch
- Distinguishes weekday and weekend patterns, morning and night preferences
- Detects when you're getting bored of a topic and mixes in new content
- Prevents your feed from collapsing into the same 2-3 topics
- Surfaces related videos from your recent watches to create natural topic transitions
- Uses engagement signals (like-to-view ratios) to filter out low-quality content
- Full transparency dashboard — see what the algorithm knows and why it recommended something
- Export/import your entire recommendation profile as a file

### Library
- Local watch history
- Favorites and custom playlists
- Shorts feed with bookmarking
- Continue watching shelf
- Subscription management with cached feeds

### Privacy
- No Google account required
- No ads, analytics, or tracking
- All data stored locally on your device
- Import subscriptions and history from NewPipe
- Export or delete everything at any time

### Appearance
- 11 themes: Light, Dark, OLED Black, Ocean Blue, Forest Green, Sunset Orange, Purple Nebula, Midnight Black, Rose Gold, Arctic Ice, Crimson Red
- Built entirely with Jetpack Compose and Material 3

---

## Requirements 
- **Minimum:** Android 8.0 (API 26) or higher

---

## 🙏 Acknowledgments

Special thanks to the open-source projects that make this application possible:

*   **[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor):** Extractor backbone for data parsing.
*   **[ExoPlayer](https://github.com/google/ExoPlayer):** Media3 engine for Android media playback.
*   **[Jetpack Compose](https://developer.android.com/jetpack/compose):** Declarative UI framework.
*   **[Material Design 3](https://m3.material.io/):** Design system guidelines.

---

## 📄 License & Copyright

**YT by Yashlok** is Free Software: You can use, study, share, and improve it.
It is distributed under the **GNU General Public License v3 (GPLv3)**.

**Copyright © 2026 Yashlok Singh**

---

<div align="center">
  <sub>Developed with ❤️ by Yashlok Singh</sub>
</div>
