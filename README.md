# Find Your Self

**Find Your Self** is a free, open-source Android app for personal protection
and recovery. It blocks pornographic websites and content, helps you stay out
of Reels/Shorts-style feeds, and supports recovery with a day counter, daily
tasks, and milestone certificates.

- **Repository:** https://github.com/fahed4494/Find-your-self-
- **License:** GPL-3.0-or-later (see [LICENSE](LICENSE))
- **Distribution:** free via **F-Droid** (open source), so the Accessibility
  version installs from an app store instead of an internet-sideloaded APK.
  It is not distributed on Google Play.
- **Privacy policy:** [PRIVACY.md](PRIVACY.md)

The app appears under its real name, **Find Your Self**, by default. An
optional launcher disguise (Calculator / Private / Notes / Files) can be
enabled from Settings; it is off by default.

## Features (0.1.7)

- **Organized side drawer:** a hamburger button and edge-swipe open an
  RTL-aware drawer (right side in Arabic, left in English/Spanish) with a
  header showing recovery days and protection status, and grouped sections:
  Home; Protection (profiles, Reels/Shorts, keywords & websites, risky apps,
  night protection); Focus (focus session, strict mode); Recovery (daily
  tasks, progress & certificates, "Why did I start?", "Urge now"); and
  Settings (appearance, language, block screen, lock & disguise, permissions,
  privacy & help, about). Each group opens its own clean sub-screen — no long,
  overflowing settings list. A bottom navigation bar remains for the five
  main screens.
- **Recovery counter:** current streak in days with live hours/minutes/seconds
  in a clock-style ring, total clean days, best streak, and a settable start
  date and time. Milestone certificates at 1, 3, 7, 14, 21, 30, 45, 60, 90,
  180, and 365 days. A relapse resets only the current streak; total clean
  days and earned certificates are kept.
- **Daily tasks:** Qur'an reading (15 or 30 minutes), morning and evening
  adhkar with counters, and memorizing a hadith, each with a "Did you complete
  it?" button, saved by date.
- **"Urge now" emergency flow:** a 10-minute timer with immediate calming
  steps.
- **Paradise-inspired block screen** with an encouraging message, several
  selectable images, and an optional custom image from the gallery.
- **Blind personal blocklist:** add a word or website without ever seeing the
  list — not even after PIN authentication. Only a count is shown. You can
  test whether an item is blocked, and remove an item by re-entering it
  exactly. Items are stored only as hashes; the built-in list is also hashes
  and is never displayed.
- **Automatic website blocking without a VPN:** one "Activate protection"
  button opens the required system approval screens one after another, then
  configures filtered Private DNS automatically through the Accessibility
  service — no copying or pasting a hostname. Internet speed is unaffected
  and no VPN icon appears.
- **Accessibility shield:** detects entry into Reels/Shorts (including
  Facebook Reels) and TikTok feeds, and blocks a pornographic term the
  moment it is entered in a browser address bar or an identifiable app
  search field (YouTube, Instagram, Facebook, TikTok, X, Reddit,
  Pinterest, Telegram search, Google Search) — before results, site
  names, or site images can appear. Typing in chats, DMs, comments, or
  any normal composer never triggers the block screen, and ordinary
  visible chat/feed text is not scanned. Normal search stays available;
  only pornographic search terms and sites are blocked.
- **Protection profiles:** Always / Night / Study-Focus / Custom, each with a
  daily schedule, a daily limit for risky apps, and independent toggles for
  apps, websites, keywords, Reels/Shorts, and notification silencing.
  Scheduled profiles only tighten protection, never loosen the baseline.
- **Focus (Pomodoro) sessions** with a short break that relaxes only the
  focus layer, plus on-device usage insights (screen time, app opens,
  risky-app time) from Android usage stats.
- **Notification silencing** through Do Not Disturb policy access — no
  notification listener, and notification contents are never read.
- **Strict mode:** a timed mode that cannot be loosened or stopped before it
  expires, with a choice of unlock method (timer only, PIN, long random
  phrase, friend/accountability code, or a QR card for a friend; manual code
  entry works, camera scanning is planned). A tamper guard blocks attempts to
  uninstall the app or change its permissions while strict mode is active.
  Basic Device Admin support is included.
- **Optional PIN app lock** and optional launcher disguise.
- **Appearance:** near-black design by default (black background and
  black glass cards with emerald/gold accents), with optional styles
  including rich emerald-glass
  (white/gold, night/crescent, black/neon, Islamic arch, clean analytics),
  black/dark or white/light themes, and selectable accent colors.
- **Languages:** Arabic, English, and Spanish for the whole app
  (system/Arabic/English/Spanish selectable in Settings, applied
  immediately with correct RTL/LTR layout); religious content remains in
  Arabic with translated labels and its sources.
- **Refresh-rate aware UI:** animation follows the display's vsync and the
  app requests the highest refresh-rate mode at the current resolution
  (60/90/120 Hz or higher), respecting system and battery settings. Current
  and maximum rates are shown in the protection status.
- Screenshots inside the app work normally. Installing or deleting other
  apps is unaffected, and VPN apps are not blocked.

## Honest limitations

- **Strict mode is best-effort.** Accessibility + Device Admin cannot fully
  prevent uninstallation or Safe Mode. System-level enforcement needs a
  later **Device Owner** phase (usually requiring a reset or special
  provisioning), and even then recovery factory reset may remain possible on
  many devices.
- Reels/search-field detection depends on the current interfaces of other apps
  and may need rule updates when they change. Detection is conservative to
  avoid breaking normal use.
- An external VPN may override filtered Private DNS with its own DNS; the
  search/Reels shield keeps working.
- On-device image/video detection and blurring inside social apps are not
  included yet (planned; Accessibility screenshots require Android 11+).
- No server, no tracking, and not even the INTERNET permission: all checking
  and data stay on the device.

## Support matrix

| Feature | Minimum | Note |
|---|---|---|
| Whole app | Android 8 (API 26) | `minSdk = 26` |
| Filtered Private DNS | Android 9 (API 28) | Below that, a notice is shown and the shield still works |
| Private DNS status | Android 9 (API 28) | Via LinkProperties |
| Accessibility shield | Android 8 (API 26) | Enabled manually by the user |
| High refresh rate | Device-dependent | Display-mode request from API 23; 120 Hz on Galaxy A52s |
| Image detection (planned) | Android 11 (API 30) | Accessibility screenshots |
| Device Owner (planned) | Device-dependent | Special provisioning / reset usually required |

Primary test target: Samsung Galaxy A52s on Android 14.

## Flavors

- **`fdroid`** — the F-Droid build. It contains no trademarked platform logos
  (original glyph badges instead) and no AI-generated block-screen images
  (original GPL-3.0-or-later vector scenes). It builds standalone from this
  public source.
- **`full`** — the direct build with the author's chosen platform icons and
  block-screen images. Those image files are local-only (git-ignored, never
  published), so the full flavor does not build from a fresh clone without
  them.
- **`core`** — an internal development variant without the Accessibility
  service.

Note on distribution: Google Play Protect hard-blocks internet-sideloaded
APKs that declare an Accessibility service. That is why the Accessibility
version is distributed through F-Droid instead of a direct download link.

## Building from source

Requirements: JDK 17, Android SDK (platform 34, build-tools 34), Gradle 8.7.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

# F-Droid flavor (builds standalone from this repository):
gradle :app:assembleFdroidRelease

# Full flavor (needs the local-only image assets, see above):
gradle :app:assembleFullRelease :app:bundleFullRelease
```

There are no runtime dependencies beyond the Kotlin standard library and the
Android framework; JUnit is used for tests only.

Signing secrets, when present, are read from outside the repository
(`../private/signing.properties` or the `FYS_KEYSTORE`,
`FYS_KEYSTORE_PASSWORD`, `FYS_KEY_ALIAS`, and `FYS_KEY_PASSWORD` environment
variables) and must never be committed. Without them the build is unsigned,
so F-Droid can sign with its own key.

> Note: binary files (`gradle/wrapper/gradle-wrapper.jar` and the fastlane
> icon/screenshot PNGs) are not yet uploaded to this repository. Generate the
> wrapper with `gradle wrapper --gradle-version 8.7`, or use a system
> Gradle 8.7 as in the instructions above.

## Permissions and why they are needed

- **Accessibility service (enabled manually by the user):** detects
  Reels/Shorts entry and blocked keywords in specific apps, guards strict
  mode against tampering, and automates the one-time Private DNS setup.
  Screen text is checked in memory against hashes and immediately forgotten;
  no screen content is stored or sent anywhere.
- **Device Admin (optional):** extra friction against quickly disabling
  protection during strict mode.
- **Display over other apps / Usage access (optional, user-granted):**
  App Guard overlay for user-selected risky apps and on-device usage
  insights.
- **Do Not Disturb policy access (optional):** silences notifications during
  focus/night profiles and restores the previous setting afterwards.
- **ACCESS_NETWORK_STATE:** reads Private DNS status to display it.
- **No INTERNET permission**, no local VPN, no ads, no analytics.

## Roadmap

1. On-device image/video detection with blurring/blocking in social apps.
2. Device Owner strict mode (uninstall/Safe Mode/time-change resistance).
3. Optional accountability partner, trigger reports, scheduled night
   tightening.
4. Encrypted backup, biometric app lock, detection-rule updates.

## License

Find Your Self is free software under **GPL-3.0-or-later**; see
[LICENSE](LICENSE). Store and F-Droid drafts (privacy policy, listings in
Arabic/English/Spanish, fdroiddata metadata) live in `store/` and
`fastlane/`. See `store/ASSET-AUDIT.md` for the asset-licensing audit.
