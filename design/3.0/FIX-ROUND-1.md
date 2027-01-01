# Ali fix round 1 (2026-12-19), after testing teera-test on Realme

Ali is right that points were skipped or changed without agreement. Do ALL of this, then audit every row of AGREED-25-POINTS.md (Ali's answers in «تعديل علي» / «جواب علي» columns win) and the A–K store table.

## 1. «العب ويا ناس» = real matchmaking (points 12)
- Tapping it puts the player in a queue. NOT the open-tables list.
- Server merges queued players into a NEW room made for them.
- 4 queued -> game starts. 2 or 3 after ~20–30 s -> start with bots filling the empty seats.
- While waiting, and once a game starts with bots, push «تعال العب» to online/recent players (respect quiet hours). Anyone who joins replaces a bot mid-game (existing bot-replace flow, everyone sees a line «X دخل بدل البوت»).
- Nobody joins -> game goes on with bots.
- Matching for everyone now. Admin switch for level-based matching later. First random game free, after that ad or dinar per admin setting.
- The open-tables list stays under «تفرّج». «ويا جماعتك» stays as is (open a room, code).

## 2. Daily login must come back + real engagement system (points 11, 14)
- The daily login reward from the old version was removed. Restore it exactly, then extend it.
- Build the full system agreed in point 11, working NOW, not «قريباً»:
  - 3 daily missions + a weekly chest.
  - Streak with freeze (dinar).
  - Weekly league in groups of 30 (Bronze -> Diamond, like Duolingo).
  - Trophy road unlocking frames/stickers (like Clash Royale).
  - Free season pass.
- Missions and events are generic, not only seasonal. Winter event challenges like «اربح 10» are just one event.
- Everything is configurable from admin and the server (point J).

## 3. No «قريباً» for المهام / الدنانير / المتجر
- Turn them on now.
- The dinar economy works now: earn via login, missions, wins, invites; spend on themes, frames, freezes, random game.
- The store sells cosmetics for dinar now.
- Only real-money purchases stay off on Play (Iraq is not a merchant country).

## 4. Home alignment bug
- On Realme the three cards (ويا جماعتك / ويا البوتات / تفرّج) touch their frame. Fix padding and alignment.
- Check at several sizes, including the 1080x2400 Realme.

## 5. Notifications settings (point 14)
- Not one on/off switch. The player sets times: several daily windows (e.g. morning off, after Asr on), per-type toggles, quiet hours.
- Smart reminders:
  - missions not finished before the player's usual time
  - one mission done, the rest not
  - streak at risk
  - friend online
  - league drop
  - event ending
- Cap per day.

## 6. Audit
- Go through all 25 points + A–K and list for each: done / partial / missing.
- Then implement everything missing or partial.
- Known items to check:
  - point 1 iPhone mic audio
  - 2 bot-replace line for all
  - 3 spectator report + mute for all
  - 4 waiting marker by last round's finisher
  - 5 public profile + likes + dinar gifts + share image
  - 9 photo synced to account, visible to all
  - 10 ~24 frames
  - 13 seasonal icon + home widget both platforms
  - 18 bot training cups public
  - 19 Live Activity + Android Live Updates
  - 20 admin stats (retention D1/7/30, DAU/MAU, session length, funnel, peak hours, ad clicks/leads, game time, pushes sent/opened) + light/dark
  - 21 Windows installer
  - 22 dominoresenha ideas (shot replay clip, funny Iraqi voice lines, weekly tournament)
  - 23 unban/undo kick inside the game
  - 25 emoji sounds split, new stickers
- Report the audit table to Ali before saying done.
