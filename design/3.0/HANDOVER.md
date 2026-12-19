# Teera 3.0 handover: continue in Claude Code on Ali's laptop

Ali (2026-12-19) wants to continue everything from Claude Code. Open Claude Code in `D:\Teera\repo\teera`, branch `teera-2.0-staging`. Say: "Read design/3.0/HANDOVER.md and continue."

## Talking to Ali
- Iraqi Arabic.
- Short replies.
- Never repeat his admin key.
- He is strict about alignment and polish.
- He gets angry when agreed points are skipped or swapped for placeholders. Never ship «قريباً» in place of an agreed feature without asking.
- Re-read `design/3.0/AGREED-25-POINTS.md` (his answers are in «تعديل علي» / «جواب علي») before each phase.

## Hard rules
- **Live branch:** never push `claude/android-domino-multiplayer-0drvhg` until Ali says «ارفعها».
- **Test server:** pushing `teera-2.0-staging` deploys teera-test (Render srv-dc9leuflk1mc73fltkbg). Ali approved test pushes, but only after all tests pass.
- **Secrets live only in Render:** Firebase service account, DATABASE_URL, ADMIN_KEY, FACEBOOK_CLIENT_TOKEN. Never in code, the repo or chat. The keystore is in D:\Teera\keys, with passwords in the gitignored keystore.properties. There is a backup in Drive folder «⚠️ مهم جداً - مفتاح طيرة».
- **Before every push:**
  - Run the core, room, server, app and desktop tests.
  - Run `:web:publishToServer`.
  - Rebuild and commit `teera/downloads/teera.apk` (`:app:assembleDebug`).
  - Bump versions together.
- **Store policy:** follow Apple and Google policy fully.
  - No rewards for ratings.
  - Real-money purchases are built but stay OFF on Play, because Iraq is not a merchant country.
- **Never help a player count tiles.**
- **Design:**
  - No vertical scrolling anywhere. Use horizontal pages with a visible arrow or dots hint.
  - Keep the brown café look.
  - The floating nav has home raised in the middle.
  - Seats are fixed slots. Talking and turn rings are overlays.
  - The board zooms only inside its own area.
- **Mockups:** show designs before building. Approved mockups are in `design/3.0/*.dc.html` (Home3, Friends3, Winter*, ThemePicker).

## State (2026-12-19)
- Phases 1–5 are done and pushed to teera-test:
  - store requirements, SDK 36, account deletion, report/mute, Sign in with Apple
  - domain teera.techvisi0n.com and admin login (ADMIN_EMAILS=albasseri@gmail.com set on live + test)
  - new UI
  - winter theme
  - table rebuilt on the winter mockup
  - AdMob (off) and house ads
  - rating prompt
  - invite-a-friend
  - force-Play switch
- Local commits on teera-2.0-staging, NOT pushed (teera-test still runs 7faa32c):
  - 3db9825: start of matchmaking and engagement stats.
  - 7f466a0: matchmaking finished on the server (last code commit).
- Done this round (7f466a0, tests pass: server MatchmakingTest 3/3):
  - «العب ويا ناس» → ClientMessage.FindMatch (all 4 platforms wired via onPlayPeople = viewModel::playPeople).
  - room/Matchmaker.kt: one queue per level (AppConfig.matchByLevel, off) and a new matchmade room (RoomInfo.matchmade).
    - Starts at once with 4.
    - After AppConfig.matchWaitSeconds (default 20), it starts with bots when 2+ are waiting; someone alone waits 2×.
    - Halfway through the wait, a «تعال العب» push (kind "match", at most once per 3 h per player, 25 per table) goes to pushable people not at a table.
    - Anyone who comes later (FindMatch or the push's room code) takes a bot's chair mid-game.
  - Point 2: Room.standIn sends ServerMessage.TableNote «X دخل بدل البوت» to everyone; the app shows it as a notice.
  - Lobby: a matchmade table has no host controls and shows «ندوّرلك ناس… (n من 4)».
  - Stats: ClientMessage.AppEvent (push_opened:KIND, review_asked, invite_shared).
    - FcmPusher counts sent/failed per data["kind"] into ad_events (campaign p-KIND).
    - Every notify() now carries a kind: turn, room, invite, reminder, admin, update, match.
    - AdminStats.engagement (Engagement: play minutes, pushes, rating asks, invites, ad clicks/leads, in-game ad).
- Half-done / not started:
  - Engagement numbers are computed by the server but NOT yet shown on the admin page (room resources admin index.html).
  - No D30, session length, install funnel or light/dark yet (point 20).
  - Matchmaking: no "first random game free, then ad/dinar" yet.
  - A stand-in in a matchmade room stays a watcher after the match ends.
  - Not started: home cards touching their frame (Realme), daily login + dinars/missions/chest/streak freeze/league/trophy road/pass, removing «قريباً», notification time windows + smart reminders, and the rest of the missing points.
  - «فيما بعد»: plays via TTS; the ElevenLabs take (flow r0bwzybhg63BUpbyyWAe) is waiting for Ali's yes to download.
  - Full test suite not run since 7faa32c; only MatchmakingTest and compiles of server/app/desktop.
- Ali's feedback at 17:53 (web + Realme), not started:
  - Realme: the house ad for opening a theme gets stuck. The choices inside it («نزّل هسه» / «خذ هذه») never appear, so the player can't get out. On web it works: the ad ends and the theme opens.
  - Themes must NOT open straight from one ad. They are bought with dinars, and dinars are earned by watching ads.
    - Price them so it takes about 2–3 ads to buy one.
    - AppConfig unlock/price per item already exists (UnlockMode.AD / DINAR); switch the themes to DINAR, make rewarded ads pay dinars, and tune the numbers.
- The audit of the 25 points was sent to Ali. The missing and partial items are listed below.

## Fix round 1 (do in this order): see design/3.0/FIX-ROUND-1.md
1. **«العب ويا ناس» = real matchmaking**
   - Tapping it puts the player in a queue, and the server makes a new room for the players it matches.
   - 4 players start at once.
   - With 2–3 players, send a «تعال العب» push to the others. Bots fill the empty seats if nobody comes.
   - A joiner replaces a bot, and everyone sees the line «X دخل بدل البوت».
2. **Restore the old daily login reward** and extend it, live now and configurable from admin:
   - daily dinar
   - 3 generic daily missions
   - weekly chest
   - streak freeze
   - weekly league (groups of 30, Bronze to Diamond)
   - trophy road
   - season pass
   - Challenges like «اربح 10» must not be winter-only.
3. **Remove «قريباً».** Missions, dinar and the dinar store work now.
4. **Home cards:** ويا جماعتك / ويا البوتات / تفرّج touch their frame on a Realme (1080x2400). Fix the padding and check several sizes.
5. **Notifications:**
   - Player-set time windows, for example morning off and after Asr on.
   - A toggle for each type.
   - Smart reminders: missions unfinished, one mission done and the rest not, streak at risk, friend online, league drop, event ending.
   - A daily cap.
6. **NEW from Ali (2026-12-19):**
   - **Themes cost dinar, not a direct ad unlock.**
     - The player earns dinar by watching rewarded ads, for example 2–3 ads' worth per theme.
     - The price is set per item in admin.
     - Watching ads gives dinar, with a daily cap.
   - **Bug: the house ad is stuck on Android (Realme).**
     - On mobile the ad opens but its buttons (download now / take this) never show, and the player is stuck.
     - It works on web.
     - Fix it, with a close or skip after the timer.
   - **«فيما بعد» voice clip:** it was generated in ElevenLabs with the voice "Teera Maslawi". Download it and add it to the table sounds only after Ali says yes in chat (he was asked).
7. **Then every other partial or missing item:**
   - 1: iPhone mic: other players' audio dies while recording (AVAudioSession).
   - 2: bot-replace line shown to everyone.
   - 4: the «ننتظر» marker goes next to last round's finisher, never next to the player who holds the 4 doubles.
   - 5: public profile (titles, cups, frame, win %), one like per day, dinar gifts, share image.
   - 9: photo saved with the account on the server, visible to all.
   - 10: about 24 frames: 5 free, 8 from titles, 5 seasonal, 6 bought with dinar. The big ones are animated.
   - 13: seasonal icon and home-screen widget on both Android and iOS.
   - 18: bot training points and cups by difficulty, public.
   - 19: iOS Live Activity / Dynamic Island, Android 16 Live Updates, and an ongoing notification on older Android.
   - 20: admin stats:
     - retention D1/7/30
     - DAU/MAU
     - session length
     - install to first game funnel
     - peak hours
     - ad clicks and leads
     - game time
     - pushes sent and opened
     - light/dark admin theme
   - 21: Windows installer in Teera style.
   - 22: dominoresenha ideas: last-tile shot replay clip to share, funny Iraqi voice lines, weekly tournament.
   - 23: undo kick / unban from inside the game.
   - 25: emoji and sounds as separate buttons. New stickers. Each sticker plays its sound.
8. Test everything, push to teera-test, and send Ali screenshots. Ali tests on his Realme.

## At release, only when Ali says «ارفعها»
- Push the live branch.
- Google OAuth web client: add the origin https://teera.techvisi0n.com.
- Meta: app domains and URLs, and add com.teera.app with the release key hash 0SOoH9Y7/clcuD5aZQ8FG5tg304=.
- Play Console: upload the AAB (com.teera.app, versionCode 34+). Take the app-signing SHA-1/256 and put them into Firebase and assetlinks.
- Closed test: 12 testers for 14 days.
- Search Console: submit the sitemap.
- Store privacy URL: https://teera.techvisi0n.com/privacy
- Apple:
  - Sign in with Apple capability for com.teera.ios.
  - Add the AdMob SDK on a Mac.
  - The ATT prompt is already done.

## Ali's own to-dos
- Get 12 Play testers.
- Set up the Apple developer account.
- Confirm the contact@techvisi0n.com mailbox exists.
- Turn on domain autorenew (techvisi0n.com expires 2027-06-04).
- teera-test-db (Render free) expires 2027-01-03.
