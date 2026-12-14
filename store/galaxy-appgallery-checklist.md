# Galaxy Store / AppGallery readiness checklist (draft, nothing submitted)

## Common
- [ ] Developer account (Samsung / Huawei) — needs Fahed's identity + tax/bank details
- [ ] Privacy policy hosted at a public URL (draft: store/privacy-policy.md)
- [ ] App icon 512x512, screenshots ar/en/es (fastlane/metadata)
- [ ] Accessibility-service declaration + justification video/text:
      core purpose is blocking Reels/Shorts/keywords for self-protection;
      on-device only, no data collection (no INTERNET permission)
- [ ] targetSdk: currently 34 (only SDK platform available in toolchain).
      Raise to 35+ when SDK platform is available; stores may require it.
- [ ] Signed release AAB/APK with the fixed release key (never commit keystore)
- [ ] Content rating questionnaire (self-protection / adult-content blocking)

## Galaxy Store (Samsung)
- [ ] Seller account + app registration, binary upload (APK or AAB)
- [ ] Accessibility apps face extra review; prepare demo account/steps

## AppGallery (Huawei)
- [ ] Developer account + app creation, APK upload
- [ ] Privacy policy URL mandatory; permission justification for
      Accessibility / Usage Access / overlay / DND policy access
- [ ] Note: HMS devices without Google services still run the app
      (no Google dependencies), Private DNS automation may differ
