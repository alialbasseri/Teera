# Teera on Google Play: closed test guide (27 Dec 2026)

Everything to copy is ready. Steps marked **(Ali)** are yours (creating the app, declarations, terms, the upload and the send for review). Nothing has been uploaded.

## What is ready
| What | Where |
|---|---|
| Listing, Arabic (default) and English | `listing-ar.md`, `listing-en.md` (use the Name, Short description, Full description lines) |
| Data safety answers | `play-data-safety.md` |
| Icon 512 x 512 (32-bit PNG) | `icon-512.png` |
| Feature graphic 1024 x 500 (your pick C) | `feature-C-home.png` |
| Phone screenshots (real game screens) | `screenshots/1-table-ar.png`, `screenshots/2-home-ar.png`, `screenshots/2-home-en.png` |
| Privacy policy URL | https://teera.techvisi0n.com/privacy |
| Delete account URL | https://teera.techvisi0n.com/privacy#delete |

## Release build check (code on teera-2.0-staging)
- Package name `com.teera.app` (permanent once uploaded), versionCode 35, versionName 3.0.
- targetSdk 36, compileSdk 36, minSdk 26: meets Play's current rule.
- Upload key: `D:\Teera\keys\teera-release.jks` + `D:\Teera\repo\teera\keystore.properties` are on Ali-ROG. Keep the zip backup safe; losing it means asking Google to reset the upload key.
- No foreground service, no location, no SMS or contacts permissions. Mic is for table voice chat.
- AdMob: release build carries the real AdMob app id; ad units stay Google's test ones until the admin page gets the real ones.
- **Server:** a release build goes to the live server by default, and the live server still runs 2.0.1. For the closed test, build against teera-test:
  `gradlew :app:bundleRelease -Pteera.server=wss://teera-test.onrender.com/ws`
  Output: `teera/app/build/outputs/bundle/release/app-release.aab`. Built after the quick fixes are merged and you say yes.

## Play Console steps
1. **(Ali)** Home → **Create app**: name `طيرة - دومينا عراقية`, default language **Arabic – ar**, **Game**, **Free**, tick the declarations, **Create app**.
2. **Store settings**: category **Games → Board**; contact email (the one you want public, your privacy page shows contact@techvisi0n.com); website https://teera.techvisi0n.com.
3. **Main store listing** (Arabic): name, short and full description from `listing-ar.md`; icon, feature graphic, phone screenshots from this folder. **Add translation → English** with `listing-en.md` and `2-home-en.png` + `1-table-ar.png`.
4. **(Ali)** **App content** (Policy → App content), each section:
   - Privacy policy: the URL above.
   - App access: **All functionality is available without special access** (no account needed).
   - Ads: **Yes, my app contains ads**.
   - Content rating: questionnaire, category **Game**. Violence, sexual content, language, drugs: No. Simulated gambling: No (dominoes, dinars are earned only by playing, no real money). Users can interact or share content: **Yes** (chat, voice, profile photo). Shares location: No. Digital purchases: No. Expected result: Everyone / PEGI 3 with "Users interact".
   - Target audience: **13–15, 16–17, 18+** (not children). Appeal to children: No.
   - Data safety: answers in `play-data-safety.md`.
   - Advertising ID: **Yes**, used for Advertising (AdMob).
   - Government app: No. Financial features: None. Health: No. News: No.
5. **Testing → Closed testing** → Create track (or use **Alpha**) → **Testers**: make a Google Group (e.g. teera-testers@googlegroups.com) or an email list, add at least **12 testers**; countries: Iraq (+ any others). Copy the **opt-in link** into the admin page → المتاجر والمختبرين → Play link.
6. **(Ali)** **Create new release** → accept **Play App Signing** (Google keeps the app key, your jks is the upload key) → upload `app-release.aab` → release name `3.0 (35)` → notes from the "What's new" lines → **Review release** → **Start rollout to Closed testing** → **Send for review**.
7. Testers open the opt-in link, accept, install from Play. Google's rule for new personal accounts: **12 testers opted in for 14 days in a row**, then **Apply for production** in the Dashboard.

## Order
Steps 1–5 can be done now. Step 6 waits for the quick-fix round and your yes.
