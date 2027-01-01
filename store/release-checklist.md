# Release checklist (store version 3.0.1)

What is ready in the code, and the steps that are Ali's.

## Ready in the code
- Version 3.0.1 everywhere (Android versionName, iOS build 6, Windows build 7).
- Android release signing reads `keystore.properties` (kept out of git; the keystore is in D:\Teera\keys). `./gradlew :app:bundleRelease` makes the AAB for Play.
- Real-money purchases off on Play; rewards are never given for ratings.
- Everything that changes after launch is on the admin page: tester invite (Play closed-test and TestFlight links, banner or blocking screen), move to the store (ask or require), minimum builds per platform, ads and their timing, prices and economy, features on and off, notification words.

## Ali's steps, in order
1. Play Console: create the app, fill **App content** from `play-data-safety.md`, the listing from `listing-ar.md` / `listing-en.md`, upload `graphics/` and `screenshots/`.
2. Upload the AAB to a **closed test** track; copy the closed-test opt-in link into the admin page → المتاجر والمختبرين → Play link; switch the call to banner (or blocking) so current players join. Play asks for 12 testers for 14 days.
3. App Store Connect: create the app, fill **App Privacy** from `app-store-privacy.md`, add the build from the iOS workflow to **TestFlight**, paste the public TestFlight link in the admin page → TestFlight link.
4. After approval: admin page → move to the store: ask first, then require; raise the minimum build when the store build is out.
