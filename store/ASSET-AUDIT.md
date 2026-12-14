# Dependency & asset audit for F-Droid (0.1.3)

Updated 2026-12-14: the AI-generated block-screen image blocker is
**resolved** (see below). Nothing has been published or submitted.

## Dependencies
- Runtime: Kotlin stdlib + Android framework only. No proprietary SDKs,
  no ads/analytics/tracking libraries, no Google Play Services.
- Test only: JUnit 4.13.2 (EPL-1.0).
- Build: Android Gradle Plugin 8.5.2, Kotlin 1.9.24 (build-time only).

## Assets — resolved for the fdroid flavor
- ✅ Block-screen artwork: the `fdroid` flavor now ships **original
  vector scenes** at `app/src/fdroid/res/drawable/block_{emerald,dawn,
  night,white_gold}.xml` — hand-authored paradise-inspired arches,
  garden, river, sun disc / dawn / crescent / white-gold medallion,
  no text, licensed GPL-3.0-or-later like the project (noted in each
  file). They use the same resource names, picker choices, default
  (emerald) and custom-gallery option as the direct build, so no code
  or settings changed.
- ✅ The AI-generated images moved out of `main` to
  `app/src/full/res/drawable-nodpi/block_*.webp` and are used **only**
  by the direct `full` build (and internal `core`, which shares
  full's resources) — Fahed's direct-build experience is unchanged.
  The fdroid APK packages zero `block_*.webp` files (verified by
  inspecting the built APK). The folder is in `.gitignore`, like the
  platform logos, so the public repo will not contain them at all;
  do not upload that folder (or `app/src/full/assets/platform/`)
  when creating the repo. Consequence: `full`/`core` only build
  where those local files exist; the `fdroid` flavor builds
  standalone from the public source (verified from a copy with the
  local-only folders and signing material removed: release builds
  unsigned for F-Droid to sign, since release signing is now only
  applied when the local keystore is configured).
- ✅ `app/src/full/assets/platform/*.png` (Instagram/YouTube/Facebook/
  TikTok logos supplied by Fahed): **trademarked, non-free**, kept
  only in the direct `full` build (USE_PLATFORM_LOGOS=true). The
  `fdroid` flavor sets USE_PLATFORM_LOGOS=false, draws original glyph
  badges, and does not package the logo files at all (verified in the
  built APK). Already excluded via `.gitignore`; keep a local copy.
- Launcher icon (0.1.5): Fahed supplied the exact white
  hands/fists-breaking-a-white-chain-on-black image and instructed
  it be used. It is used in the direct `full`/`core` build
  (`app/src/full/res/drawable-nodpi/ic_fg_hands.png`, git-ignored
  with the rest of drawable-nodpi, never published) and as the
  fastlane listing icon locally. ⚠️ Its original licensing is
  unverified, so the `fdroid` flavor keeps the original GPL vector
  launcher icon and the supplied image must NOT be submitted to
  F-Droid unless a free licence for it is confirmed.
- Disguise icons: original vector drawables in res/drawable.
- Fonts: system fonts only. Sounds: none.
- Note: fastlane screenshot 1 (ar/en/es) depicts the full build's
  platform logos in the UI. It contains no AI block-screen image,
  but refresh it from the fdroid build (glyph badges) before
  submitting, so store metadata matches the published app.

## Remaining blockers before F-Droid submission
1. Public source repository URL — needs Fahed's GitHub (or other
   host) username/account; then fill `store/fdroid-metadata.yml`
   (SourceCode/Repo/IssueTracker) and tag the release commit.
2. Public contact email and a hosted privacy-policy URL
   (`store/privacy-policy.md` is drafted; contact is still TODO).
3. Refresh fastlane screenshot 1 from the fdroid build (above).

No other asset/licensing decision is needed from Fahed: the fdroid
flavor's artwork, icons and code are original and GPL-3.0-or-later.
