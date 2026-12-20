# Play Console → App content → Data safety (Teera 3.0.1)

Matches https://teera.techvisi0n.com/privacy. Checked against the code on 19 Dec 2026.

## Overview questions
- **Does your app collect or share any of the required user data types?** Yes
- **Is all of the user data collected by your app encrypted in transit?** Yes (HTTPS and secure WebSockets only)
- **Do you provide a way for users to request that their data is deleted?** Yes: in the app (Profile → حذف الحساب) and by request on the website.
- **Delete account URL:** https://teera.techvisi0n.com/privacy#delete
- **Account creation:** optional (email and password, Google, Facebook, Apple). The game works without an account.

## Data types

| Category → type | Collected | Shared | Optional | Purposes | Notes |
|---|---|---|---|---|---|
| Personal info → Name | Yes | No | No (a nickname the player types) | App functionality, Account management | Shown to other players |
| Personal info → Email address | Yes | No | Yes | Account management | Only with an account |
| Personal info → User IDs | Yes | No | No | App functionality, Account management | A random player id; Facebook or Apple id when signing in with them |
| Personal info → Other info | Yes | No | Yes | Analytics | Gender and age range, only with Facebook sign-in and only if allowed on Facebook's screen |
| Location → Approximate location | Yes | **Yes (Google AdMob)** | No | Advertising or marketing | AdMob's IP-based approximate location. The game itself reads only the country code set on the phone, not a location |
| Photos and videos → Photos | Yes | No | Yes | App functionality | The player's own profile photo, shown to other players |
| Audio → Voice or sound recordings | Yes, **processed ephemerally** | No | Yes | App functionality | Table talk is relayed live to the other players and never recorded or stored |
| Financial info → Purchase history | Yes | No | Yes | App functionality | Only the store's purchase token, to verify a purchase; real-money purchases are off on Play |
| App activity → App interactions | Yes | No | No | Analytics, App functionality | Games played, opens and minutes, dinars earned and spent, taps on our own ads and the tester invitation (first-party, tied to the random player id) |
| App activity → Other user-generated content | Yes | No | Yes | App functionality | Feedback messages and player reports; likes and gifts between players |
| App info and performance → Diagnostics | Yes | No | No | App functionality, Analytics | Device model and app version |
| Device or other IDs → Device or other IDs | Yes | **Yes (Google AdMob)** | No | App functionality (push token), Advertising or marketing (advertising ID, by AdMob) | Firebase push token; the advertising ID is read by AdMob, not by the game |

Not collected: precise location, contacts, phone number, SMS, calendar, files, health, web history, installed apps, crash logs of our own (Play's Android vitals only).

## Ads
- **Does your app contain ads?** Yes (Google AdMob, and the game's own ads for Tech Vision products).
- **Target audience:** 13 and over. Not designed for children.
