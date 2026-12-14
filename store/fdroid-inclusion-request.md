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
  sections and blocked keywords on screen in browsers/social apps,
  guards strict mode against tampering, and configures filtered
  Private DNS automatically after the user taps "Activate
  protection". Screen text is checked in memory against one-way
  hashes and immediately discarded; nothing is stored or sent.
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
AI-generated images (original GPL-3.0-or-later vector artwork in
`app/src/fdroid/res/drawable/block_*.xml`). The direct `full`
flavor's local-only images are git-ignored and not in this
repository; the `fdroid` flavor builds standalone from the public
source. See `store/ASSET-AUDIT.md`.

Privacy policy: https://github.com/fahed4494/Find-your-self-/blob/main/PRIVACY.md
Issue tracker: https://github.com/fahed4494/Find-your-self-/issues

Build: `gradle :app:assembleFdroidRelease` (JDK 17, Android SDK
platform 34). Unsigned from public source; F-Droid signs with its
own key. Note: `gradle/wrapper/gradle-wrapper.jar` and fastlane
PNG images still need to be added to the repository (binary
upload); until then use a system Gradle 8.7.
