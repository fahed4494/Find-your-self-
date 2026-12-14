# F-Droid inclusion request — Find Your Self (draft, not yet submitted)

Submit at: https://gitlab.com/fdroid/rfp/-/issues/new
(requires a free GitLab account; or open a merge request against
https://gitlab.com/fdroid/fdroiddata adding
`metadata/com.findyourself.app.yml` with the contents of
`store/fdroid-metadata.yml` in this repository.)

---

**App name:** Find Your Self
**Package:** com.findyourself.app
**Source code:** https://github.com/fahed4494/Find-your-self-
**License:** GPL-3.0-or-later
**Version:** 0.1.5 (versionCode 1006), flavor `fdroid`, commit `cba698331e0c5b8970bd116b0ffae3848bfc1c98`
**Category:** Security

Find Your Self is a free, open-source Android app for personal
protection and recovery: it blocks pornographic websites and
keywords, Reels/Shorts sections, and risky apps; it includes a
recovery streak counter, daily tasks (Qur'an reading, morning/
evening adhkar, hadith memorization), milestone certificates, a
focus/Pomodoro session, protection profiles with schedules and
daily limits, usage insights, and a timed strict mode. Arabic
(RTL) first, with English and Spanish.

Why the permissions are needed:

- **Accessibility service** (user-enabled): detects Reels/Shorts
  sections, checks text entered in a browser address bar or an
  identifiable app search field against blocked pornographic terms
  (typing in chats/messages/comments is not checked and ordinary
  screen text is not scanned), guards strict mode against tampering,
  and configures filtered Private DNS automatically after the user
  taps "Activate protection". Search-field text is checked in memory
  against one-way hashes and immediately discarded; nothing is
  stored or sent.
- **Usage Access / overlay / Device Admin / Do Not Disturb policy**
  (all optional, user-granted): risky-app guard, block screen,
  strict-mode friction, notification silencing during focus/night
  profiles. No notification listener; notification contents are
  never read.
- **No INTERNET permission**, no ads, no analytics, no tracking,
  no proprietary dependencies (Kotlin stdlib + Android framework
  only; JUnit test-only).

F-Droid flavor notes: the `fdroid` product flavor contains no
trademarked platform logos (original glyph badges instead) and no
AI-generated block-screen images (original GPL-3.0-or-later vector
artwork in `app/src/fdroid/res/drawable/block_*.xml`). The launcher
icon (white hands breaking a white chain on black) was supplied and
explicitly requested by the app author for this submission; its
original licensing is unverified, so please flag it if a free
licence or replacement is required. The direct `full` flavor's
other local-only images are git-ignored and not in this repository;
the `fdroid` flavor builds standalone from the public source. See
`store/ASSET-AUDIT.md`. Default appearance is near-black with
emerald/gold accents.

Privacy policy: https://github.com/fahed4494/Find-your-self-/blob/main/PRIVACY.md
Issue tracker: https://github.com/fahed4494/Find-your-self-/issues

Build: `gradle :app:assembleFdroidRelease` (JDK 17, Android SDK
platform 34). Unsigned from public source; F-Droid signs with its
own key. Note: `gradle/wrapper/gradle-wrapper.jar` and fastlane
PNG images still need to be added to the repository (binary
upload); until then use a system Gradle 8.7.
