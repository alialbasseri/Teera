# Teera alignment check

Commit `c164f5dc` · [run](https://github.com/alialbasseri/Teera/actions/runs/52015066558)

**7445 problems** (2525 different ones, the rest the same problem on other sizes) in 2952 checked pictures of 3048. 670 intended cases left out by allow.txt.

| Kind | Count |
|---|---:|
| words on words (`overlap-text`) | 2496 |
| words over a picture or ornament (`overlap-picture`) | 2241 |
| button over button (`overlap-buttons`) | 1785 |
| text does not fit (`cut-text`) | 138 |
| words cut off by their box (`clipped`) | 48 |
| out of the screen (`outside-screen`) | 14 |
| out of its card or button (`outside-box`) | 430 |
| row not level (`lineup-row`) | 51 |
| column not lined up (`lineup-column`) | 242 |

## Per part

| Part | Pictures checked | Problems | Pictures with problems | Errors |
|---|---:|---:|---:|---:|
| adreward | 73 of 73 | 20 | 4 | 0 |
| ceremony | 82 of 154 | 209 | 12 | 0 |
| cups | 4 of 4 | 0 | 0 | 0 |
| dailyhub | 84 of 84 | 4 | 2 | 0 |
| doublewin | 17 of 17 | 0 | 0 | 0 |
| fullscreen | 56 of 58 | 9 | 5 | 0 |
| houseads | 112 of 112 | 8 | 3 | 0 |
| insight | 33 of 33 | 13 | 4 | 0 |
| names | 55 of 55 | 711 | 55 | 0 |
| notify | 44 of 44 | 0 | 0 | 0 |
| online4 | 35 of 35 | 11 | 2 | 0 |
| profile | 220 of 220 | 37 | 23 | 0 |
| quests | 5 of 5 | 0 | 0 | 0 |
| screens | 151 of 151 | 4 | 4 | 0 |
| season | 89 of 89 | 43 | 41 | 0 |
| social | 34 of 34 | 0 | 0 | 0 |
| store | 310 of 310 | 246 | 88 | 0 |
| sweep-ar-big | 144 of 144 | 912 | 54 | 0 |
| sweep-ar | 144 of 144 | 237 | 25 | 0 |
| sweep-bdn-big | 144 of 144 | 937 | 68 | 0 |
| sweep-bdn | 144 of 144 | 403 | 36 | 0 |
| sweep-ckb-big | 144 of 144 | 930 | 86 | 0 |
| sweep-ckb | 144 of 144 | 305 | 38 | 0 |
| sweep-en-big | 144 of 144 | 1781 | 66 | 0 |
| sweep-en | 144 of 144 | 577 | 25 | 0 |
| switchers | 66 of 66 | 20 | 18 | 0 |
| tables-camera | 22 of 22 | 0 | 0 | 0 |
| tables-edges | 22 of 22 | 0 | 0 | 0 |
| tables-old | 22 of 22 | 0 | 0 | 0 |
| tables-row | 22 of 22 | 0 | 0 | 0 |
| tour | 242 of 264 | 28 | 18 | 0 |

## Per screen (all sizes together)

| Part | Screen | Problems | Different | Sizes |
|---|---|---:|---:|---:|
| sweep-en-big | `en-fs130-*-10-room-alone` | 837 | 139 | 12 |
| sweep-en-big | `en-fs130-*-11-room-full` | 837 | 191 | 12 |
| sweep-ar-big | `ar-fs130-*-10-room-alone` | 419 | 116 | 12 |
| sweep-bdn-big | `bdn-fs130-*-11-room-full` | 416 | 164 | 12 |
| sweep-ar-big | `ar-fs130-*-11-room-full` | 409 | 170 | 12 |
| sweep-bdn-big | `bdn-fs130-*-10-room-alone` | 408 | 112 | 12 |
| sweep-ckb-big | `ckb-fs130-*-11-room-full` | 403 | 158 | 12 |
| sweep-ckb-big | `ckb-fs130-*-10-room-alone` | 396 | 105 | 12 |
| sweep-en | `en-fs100-*-11-room-full` | 290 | 140 | 12 |
| sweep-en | `en-fs100-*-10-room-alone` | 284 | 90 | 12 |
| sweep-bdn | `bdn-fs100-*-10-room-alone` | 203 | 86 | 12 |
| sweep-bdn | `bdn-fs100-*-11-room-full` | 188 | 98 | 12 |
| names | `*-2-new-name-free` | 183 | 73 | 11 |
| names | `*-1-new-name-taken` | 177 | 78 | 11 |
| names | `*-3-name-was-taken` | 177 | 71 | 11 |
| sweep-ckb | `ckb-fs100-*-11-room-full` | 138 | 64 | 12 |
| sweep-ckb | `ckb-fs100-*-10-room-alone` | 135 | 55 | 12 |
| sweep-ar | `ar-fs100-*-10-room-alone` | 126 | 46 | 12 |
| sweep-ar | `ar-fs100-*-11-room-full` | 110 | 54 | 12 |
| names | `*-4-profile-name-taken` | 87 | 43 | 11 |
| names | `*-5-rename-too-soon` | 87 | 43 | 11 |
| ceremony | `home-*-3-share-choice` | 77 | 35 | 4 |
| store | `store-*-1-frames-p3` | 68 | 21 | 10 |
| ceremony | `home-*-1-cup-rising` | 66 | 40 | 4 |
| ceremony | `home-*-2-cup-landed` | 66 | 40 | 4 |
| sweep-bdn-big | `bdn-fs130-*-12-table` | 56 | 15 | 12 |
| store | `store-*-1-frames-p2` | 46 | 15 | 11 |
| sweep-ar-big | `ar-fs130-*-12-table` | 42 | 5 | 12 |
| sweep-ckb-big | `ckb-fs130-*-12-table` | 41 | 5 | 12 |
| sweep-en-big | `en-fs130-*-12-table` | 40 | 5 | 12 |
| sweep-ar-big | `ar-fs130-*-03-league` | 36 | 3 | 12 |
| sweep-bdn-big | `bdn-fs130-*-03-league` | 36 | 3 | 12 |
| sweep-ckb-big | `ckb-fs130-*-03-league` | 36 | 3 | 12 |
| sweep-en-big | `en-fs130-*-03-league` | 36 | 6 | 12 |
| store | `store-*-1-frames-p4` | 32 | 15 | 6 |
| sweep-en-big | `en-fs130-*-02-quests` | 24 | 2 | 12 |
| tour | `whats-new-0` | 22 | 11 | 22 |
| sweep-ckb-big | `ckb-fs130-*-07-ranking` | 21 | 7 | 12 |
| sweep-ckb | `ckb-fs100-*-12-table` | 20 | 9 | 12 |
| store | `store-*-1-frames-p5` | 17 | 9 | 4 |
| store | `store-*-3-bones-p1` | 15 | 1 | 12 |
| store | `store-*-1-frames-p1` | 14 | 6 | 12 |
| season | `winter-*-1-ticket` | 12 | 2 | 12 |
| season | `winter-*-2-next` | 12 | 2 | 12 |
| sweep-bdn-big | `bdn-fs130-*-02-quests` | 12 | 1 | 12 |
| sweep-bdn | `bdn-fs100-*-05-profile` | 12 | 1 | 12 |
| sweep-ckb-big | `ckb-fs130-*-02-quests` | 12 | 1 | 12 |
| switchers | `switch-*-4-winter` | 12 | 2 | 12 |
| adreward | `*-w2-ad-reward-button` | 11 | 10 | 2 |
| sweep-ckb-big | `ckb-fs130-*-05-profile` | 11 | 1 | 12 |
| sweep-ckb | `ckb-fs100-*-05-profile` | 11 | 1 | 12 |
| adreward | `*-w1-ad-playing` | 9 | 9 | 2 |
| online4 | `07-bot-took-over` | 9 | 3 | 1 |
| insight | `insight-whole-*-1-open` | 6 | 6 | 1 |
| profile | `profilebig-*-2-mine-b` | 6 | 6 | 4 |
| store | `store-*-1-frames-p6` | 6 | 4 | 1 |
| sweep-bdn-big | `bdn-fs130-*-01-home` | 6 | 2 | 12 |
| profile | `profile-*-2-mine-c` | 5 | 3 | 12 |
| season | `winter-*-3-how` | 5 | 2 | 5 |
| sweep-ar-big | `ar-fs130-*-01-home` | 5 | 1 | 12 |
| sweep-ckb-big | `ckb-fs130-*-01-home` | 5 | 1 | 12 |
| sweep-en-big | `en-fs130-*-01-home` | 5 | 1 | 12 |
| profile | `profile-*-2-mine-b` | 4 | 4 | 12 |
| profile | `profile-*-4-newcomer-b` | 4 | 2 | 12 |
| store | `offer-*-avatar-short` | 4 | 1 | 4 |
| store | `offer-*-bones-buy` | 4 | 1 | 4 |
| store | `offer-*-felt-use` | 4 | 1 | 4 |
| store | `offer-*-frame-buy` | 4 | 1 | 4 |
| store | `offer-*-frame-won` | 4 | 1 | 4 |
| store | `offer-*-gift-picker` | 4 | 1 | 4 |
| store | `offer-*-sticker-won` | 4 | 1 | 4 |
| store | `offer-*-theme` | 4 | 1 | 4 |
| store | `offer-*-voice-buy` | 4 | 1 | 4 |
| store | `store-*-3-bones-p2` | 4 | 1 | 5 |
| switchers | `switch-*-5-rules-next` | 4 | 2 | 12 |
| dailyhub | `hub-realme-big-text-2-day5-page5` | 3 | 3 | 1 |
| houseads | `phone-landscape-1-silencer-poster-a-open` | 3 | 3 | 1 |
| houseads | `phone-landscape-1-silencer-poster-b-skip` | 3 | 3 | 1 |
| insight | `insight-whole-360-1-open` | 3 | 3 | 1 |
| profile | `profile-*-3-mine-buy-c` | 3 | 1 | 12 |
| profile | `profilebig-*-3-mine-buy-b` | 3 | 3 | 4 |
| season | `winter-small-big-text-1-ticket` | 3 | 3 | 1 |
| store | `store-*-6-stickers-p5` | 3 | 3 | 1 |
| store | `store-*-6-stickers-p6` | 3 | 3 | 1 |
| sweep-ckb-big | `ckb-fs130-*-08-rules` | 3 | 3 | 12 |
| sweep-en | `en-fs100-*-12-table` | 3 | 3 | 12 |
| tour | `tour-7` | 3 | 1 | 22 |
| fullscreen | `edge-small-window-900x640-5-table-in-full-screen` | 2 | 2 | 1 |
| fullscreen | `edge-web-1280x800-5-table-in-full-screen` | 2 | 2 | 1 |
| fullscreen | `edge-*-5-table-in-full-screen` | 2 | 2 | 1 |
| fullscreen | `edge-windows-1920x1080-5-table-in-full-screen` | 2 | 2 | 1 |
| houseads | `phone-landscape-4-cards-a` | 2 | 2 | 1 |
| insight | `insight-*-1-open` | 2 | 2 | 11 |
| insight | `insight-*-2-locked` | 2 | 2 | 11 |
| online4 | `06-feema-baad` | 2 | 2 | 1 |
| profile | `profile-*-3-mine-buy-b` | 2 | 2 | 12 |
| profile | `profilebig-*-1-other-b` | 2 | 2 | 4 |
| sweep-bdn-big | `bdn-fs130-*-06-friends` | 2 | 2 | 12 |
| sweep-ckb-big | `ckb-fs130-*-06-friends` | 2 | 2 | 12 |
| sweep-en-big | `en-fs130-*-06-friends` | 2 | 2 | 12 |
| switchers | `switch-web-1280x800-5-rules-next` | 2 | 2 | 1 |
| dailyhub | `hub-realme-big-text-1-home` | 1 | 1 | 1 |
| fullscreen | `edge-windows-1920x1080-3-rules` | 1 | 1 | 1 |
| profile | `profile-*-2-mine-a` | 1 | 1 | 12 |
| profile | `profile-*-3-mine-buy-a` | 1 | 1 | 12 |
| profile | `profile-*-4-newcomer-c` | 1 | 1 | 12 |
| profile | `profilebig-*-1-other-c` | 1 | 1 | 4 |
| profile | `profilebig-*-2-mine-a` | 1 | 1 | 4 |
| profile | `profilebig-*-2-mine-c` | 1 | 1 | 4 |
| profile | `profilebig-*-3-mine-buy-a` | 1 | 1 | 4 |
| profile | `profilebig-*-3-mine-buy-c` | 1 | 1 | 4 |
| screens | `unlock-house-ad` | 1 | 1 | 1 |
| screens | `event` | 1 | 1 | 1 |
| screens | `theme-picker-winter-on` | 1 | 1 | 1 |
| screens | `theme-picker` | 1 | 1 | 1 |
| season | `missions-realme-big-text-page5` | 1 | 1 | 1 |
| season | `missions-realme-big-text-page6` | 1 | 1 | 1 |
| season | `missions-realme-big-text-page7` | 1 | 1 | 1 |
| season | `missions-realme-big-text-page8` | 1 | 1 | 1 |
| season | `winter-realme-big-text-1-ticket` | 1 | 1 | 1 |
| season | `winter-realme-big-text-2-next` | 1 | 1 | 1 |
| season | `winter-realme-big-text-3-how` | 1 | 1 | 1 |
| season | `winter-small-big-text-2-next` | 1 | 1 | 1 |
| season | `winter-small-big-text-3-how` | 1 | 1 | 1 |
| season | `winter-web-1280x800-1-ticket` | 1 | 1 | 1 |
| season | `winter-web-1280x800-2-next` | 1 | 1 | 1 |
| store | `store-*-6-stickers-p1` | 1 | 1 | 12 |
| store | `store-*-7-themes-p1` | 1 | 1 | 12 |
| sweep-ar-big | `ar-fs130-*-07-ranking` | 1 | 1 | 12 |
| sweep-ar | `ar-fs100-*-08-rules` | 1 | 1 | 12 |
| sweep-bdn-big | `bdn-fs130-*-09-tutorial` | 1 | 1 | 12 |
| sweep-ckb | `ckb-fs100-*-07-ranking` | 1 | 1 | 12 |
| switchers | `switch-*-3-rules` | 1 | 1 | 12 |
| switchers | `switch-web-1280x800-4-winter` | 1 | 1 | 1 |
| tour | `extra-widget-web-wide-1280` | 1 | 1 | 1 |
| tour | `extra-widget-*-100` | 1 | 1 | 1 |
| tour | `extra-widget-windows-1920x1080-150` | 1 | 1 | 1 |

## The list for the final alignment pass

Each line is one problem; *on N* is how many pictures (sizes, languages) show it. Red box: the first item, orange box: the second.

1. `adreward` `*-w1-ad-playing` · button over button: «button:tag:store-section-felts» ↔ «button:إعلان TECH VISION تريد تطبيق مثل …» · up to 41.0 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
2. `adreward` `*-w1-ad-playing` · button over button: «button:عرض اليوم · الإطارات زيتون خصم 30…» ↔ «button:TECH VISION تريد تطبيق مثل طيرة؟ …» · up to 124.5 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
3. `adreward` `*-w1-ad-playing` · button over button: «button:tag:page-back» ↔ «button:الجائزة بعد 8» · up to 16.0 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
4. `adreward` `*-w1-ad-playing` · button over button: «button:tag:page-next» ↔ «button:سكّر بدون الجائزة» · up to 16.0 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
5. `adreward` `*-w1-ad-playing` · button over button: «button:زيتون» ↔ «button:TECH VISION تريد تطبيق مثل طيرة؟ …» · up to 90.5 dp · on 1 · [picture](adreward/marked/windows-1366x768-w1-ad-playing.jpg)
6. `adreward` `*-w1-ad-playing` · words on words: «زيتون» ↔ «TECH VISION» · up to 9.4 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
7. `adreward` `*-w1-ad-playing` · words on words: «✓ عندك» ↔ «تريد تطبيق مثل طيرة؟» · up to 4.0 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
8. `adreward` `*-w1-ad-playing` · words on words: «100 🪙 للإعلان» ↔ «اللي سوّوا طيرة يسوّولك موقعك وتط…» · up to 15.3 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
9. `adreward` `*-w1-ad-playing` · words on words: «باقيلك 6 إعلانات اليوم، بعدها 50 …» ↔ «اللي سوّوا طيرة يسوّولك موقعك وتط…» · up to 9.9 dp · on 1 · [picture](adreward/marked/ali-realme-w1-ad-playing.jpg)
10. `adreward` `*-w2-ad-reward-button` · button over button: «button:tag:back» ↔ «button:✕» · up to 32.0 dp · on 2 · [picture](adreward/marked/windows-1366x768-w2-ad-reward-button.jpg)
11. `adreward` `*-w2-ad-reward-button` · button over button: «button:tag:store-section-felts» ↔ «button:إعلان TECH VISION تريد تطبيق مثل …» · up to 41.0 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
12. `adreward` `*-w2-ad-reward-button` · button over button: «button:عرض اليوم · الإطارات زيتون ✓ عندك» ↔ «button:TECH VISION تريد تطبيق مثل طيرة؟ …» · up to 124.5 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
13. `adreward` `*-w2-ad-reward-button` · button over button: «button:tag:page-back» ↔ «button:خذ جائزتك» · up to 16.0 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
14. `adreward` `*-w2-ad-reward-button` · button over button: «button:tag:page-next» ↔ «button:خذ جائزتك» · up to 16.0 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
15. `adreward` `*-w2-ad-reward-button` · button over button: «button:زيتون» ↔ «button:TECH VISION تريد تطبيق مثل طيرة؟ …» · up to 90.5 dp · on 1 · [picture](adreward/marked/windows-1366x768-w2-ad-reward-button.jpg)
16. `adreward` `*-w2-ad-reward-button` · words on words: «زيتون» ↔ «TECH VISION» · up to 9.4 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
17. `adreward` `*-w2-ad-reward-button` · words on words: «✓ عندك» ↔ «تريد تطبيق مثل طيرة؟» · up to 4.0 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
18. `adreward` `*-w2-ad-reward-button` · words on words: «100 🪙 للإعلان» ↔ «اللي سوّوا طيرة يسوّولك موقعك وتط…» · up to 15.3 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
19. `adreward` `*-w2-ad-reward-button` · words on words: «باقيلك 6 إعلانات اليوم، بعدها 50 …» ↔ «اللي سوّوا طيرة يسوّولك موقعك وتط…» · up to 9.9 dp · on 1 · [picture](adreward/marked/ali-realme-w2-ad-reward-button.jpg)
20. `ceremony` `home-*-1-cup-rising` · button over button: «button:الدوري» ↔ «button:شارك الكاس» · up to 49.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
21. `ceremony` `home-*-1-cup-rising` · button over button: «button:شنو الجديد» ↔ «button:صورة» · up to 15.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
22. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:HOME» ↔ «button:شارك الكاس» · up to 28.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
23. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:HOME» ↔ «button:صورة متحركة» · up to 31.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
24. `ceremony` `home-*-1-cup-rising` · button over button: «button:القوانين» ↔ «button:صورة» · up to 15.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
25. `ceremony` `home-*-1-cup-rising` · button over button: «button:بلّغ أو اقترح» ↔ «button:صورة» · up to 15.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
26. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:QUESTS» ↔ «button:شارك الكاس» · up to 49.0 dp · on 2 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
27. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:HOME» ↔ «button:tag:cup-next» · up to 28.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
28. `ceremony` `home-*-1-cup-rising` · button over button: «button:المهام» ↔ «button:شارك الكاس» · up to 49.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
29. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:SHOP» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
30. `ceremony` `home-*-1-cup-rising` · button over button: «button:البروفايل» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
31. `ceremony` `home-*-1-cup-rising` · button over button: «button:الرئيسية» ↔ «button:شارك الكاس» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
32. `ceremony` `home-*-1-cup-rising` · button over button: «button:الرئيسية» ↔ «button:كمّل» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
33. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:LEAGUE» ↔ «button:شارك الكاس» · up to 49.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-1-cup-rising.jpg)
34. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:SHOP» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-1-cup-rising.jpg)
35. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:PROFILE» ↔ «button:tag:cup-next» · up to 12.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-1-cup-rising.jpg)
36. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:link:القوانين» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
37. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
38. `ceremony` `home-*-1-cup-rising` · button over button: «button:المتجر» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
39. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:PROFILE» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
40. `ceremony` `home-*-1-cup-rising` · button over button: «button:tag:tab:HOME» ↔ «button:كمّل» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
41. `ceremony` `home-*-1-cup-rising` · button over button: «button:المتجر» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
42. `ceremony` `home-*-1-cup-rising` · words on words: «ويا البوتات» ↔ «بطل الأسبوع» · up to 13.3 dp · on 4 · [picture](ceremony/marked/home-fold-unfolded-1-cup-rising.jpg)
43. `ceremony` `home-*-1-cup-rising` · words on words: «تدرّب» ↔ «بطل الأسبوع» · up to 8.3 dp · on 3 · [picture](ceremony/marked/home-fold-unfolded-1-cup-rising.jpg)
44. `ceremony` `home-*-1-cup-rising` · words on words: «POWERED BY» ↔ «صورة» · up to 4.5 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
45. `ceremony` `home-*-1-cup-rising` · words on words: «TECH VISION» ↔ «صورة» · up to 13.3 dp · on 3 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
46. `ceremony` `home-*-1-cup-rising` · words on words: «شارك الكاس» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 13.6 dp · on 3 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
47. `ceremony` `home-*-1-cup-rising` · words on words: «ويا جماعتك» ↔ «بطل الأسبوع» · up to 13.3 dp · on 2 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
48. `ceremony` `home-*-1-cup-rising` · words on words: «الدوري» ↔ «شارك الكاس» · up to 4.1 dp · on 2 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
49. `ceremony` `home-*-1-cup-rising` · words on words: «العب ويا ناس» ↔ «بطل الأسبوع» · up to 7.4 dp · on 2 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
50. `ceremony` `home-*-1-cup-rising` · words on words: «غرفة أو كود» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
51. `ceremony` `home-*-1-cup-rising` · words on words: «الطاولات» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
52. `ceremony` `home-*-1-cup-rising` · words on words: «المهام» ↔ «شارك الكاس» · up to 4.1 dp · on 1 · [picture](ceremony/marked/home-ali-realme-1-cup-rising.jpg)
53. `ceremony` `home-*-1-cup-rising` · words on words: «شنو الجديد» ↔ «شلون تشاركه؟» · up to 4.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
54. `ceremony` `home-*-1-cup-rising` · words on words: «◆» ↔ «شلون تشاركه؟» · up to 4.2 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
55. `ceremony` `home-*-1-cup-rising` · words on words: «الدوري» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
56. `ceremony` `home-*-1-cup-rising` · words on words: «المتجر» ↔ «كمّل» · up to 4.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
57. `ceremony` `home-*-1-cup-rising` · words on words: «المتجر» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
58. `ceremony` `home-*-1-cup-rising` · words on words: «كمّل» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 13.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-1-cup-rising.jpg)
59. `ceremony` `home-*-1-cup-rising` · words on words: «تدرّب» ↔ «ويا شريكك حمزة · 500 دينار» · up to 7.8 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-1-cup-rising.jpg)
60. `ceremony` `home-*-2-cup-landed` · button over button: «button:الدوري» ↔ «button:شارك الكاس» · up to 49.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
61. `ceremony` `home-*-2-cup-landed` · button over button: «button:شنو الجديد» ↔ «button:صورة» · up to 15.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
62. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:HOME» ↔ «button:شارك الكاس» · up to 28.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
63. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:HOME» ↔ «button:صورة متحركة» · up to 31.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
64. `ceremony` `home-*-2-cup-landed` · button over button: «button:القوانين» ↔ «button:صورة» · up to 15.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
65. `ceremony` `home-*-2-cup-landed` · button over button: «button:بلّغ أو اقترح» ↔ «button:صورة» · up to 15.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
66. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:QUESTS» ↔ «button:شارك الكاس» · up to 49.0 dp · on 2 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
67. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:HOME» ↔ «button:tag:cup-next» · up to 28.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
68. `ceremony` `home-*-2-cup-landed` · button over button: «button:المهام» ↔ «button:شارك الكاس» · up to 49.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
69. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:SHOP» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
70. `ceremony` `home-*-2-cup-landed` · button over button: «button:البروفايل» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
71. `ceremony` `home-*-2-cup-landed` · button over button: «button:الرئيسية» ↔ «button:شارك الكاس» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
72. `ceremony` `home-*-2-cup-landed` · button over button: «button:الرئيسية» ↔ «button:كمّل» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
73. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:LEAGUE» ↔ «button:شارك الكاس» · up to 49.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-2-cup-landed.jpg)
74. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:SHOP» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-2-cup-landed.jpg)
75. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:PROFILE» ↔ «button:tag:cup-next» · up to 12.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-2-cup-landed.jpg)
76. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:link:القوانين» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
77. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
78. `ceremony` `home-*-2-cup-landed` · button over button: «button:المتجر» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
79. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:PROFILE» ↔ «button:كمّل» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
80. `ceremony` `home-*-2-cup-landed` · button over button: «button:tag:tab:HOME» ↔ «button:كمّل» · up to 28.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
81. `ceremony` `home-*-2-cup-landed` · button over button: «button:المتجر» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
82. `ceremony` `home-*-2-cup-landed` · words on words: «ويا البوتات» ↔ «بطل الأسبوع» · up to 13.3 dp · on 4 · [picture](ceremony/marked/home-fold-unfolded-2-cup-landed.jpg)
83. `ceremony` `home-*-2-cup-landed` · words on words: «تدرّب» ↔ «بطل الأسبوع» · up to 8.3 dp · on 3 · [picture](ceremony/marked/home-fold-unfolded-2-cup-landed.jpg)
84. `ceremony` `home-*-2-cup-landed` · words on words: «POWERED BY» ↔ «صورة» · up to 4.5 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
85. `ceremony` `home-*-2-cup-landed` · words on words: «TECH VISION» ↔ «صورة» · up to 13.3 dp · on 3 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
86. `ceremony` `home-*-2-cup-landed` · words on words: «شارك الكاس» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 13.6 dp · on 3 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
87. `ceremony` `home-*-2-cup-landed` · words on words: «ويا جماعتك» ↔ «بطل الأسبوع» · up to 13.3 dp · on 2 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
88. `ceremony` `home-*-2-cup-landed` · words on words: «الدوري» ↔ «شارك الكاس» · up to 4.1 dp · on 2 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
89. `ceremony` `home-*-2-cup-landed` · words on words: «العب ويا ناس» ↔ «بطل الأسبوع» · up to 7.4 dp · on 2 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
90. `ceremony` `home-*-2-cup-landed` · words on words: «غرفة أو كود» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
91. `ceremony` `home-*-2-cup-landed` · words on words: «الطاولات» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
92. `ceremony` `home-*-2-cup-landed` · words on words: «المهام» ↔ «شارك الكاس» · up to 4.1 dp · on 1 · [picture](ceremony/marked/home-ali-realme-2-cup-landed.jpg)
93. `ceremony` `home-*-2-cup-landed` · words on words: «شنو الجديد» ↔ «شلون تشاركه؟» · up to 4.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
94. `ceremony` `home-*-2-cup-landed` · words on words: «◆» ↔ «شلون تشاركه؟» · up to 4.2 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
95. `ceremony` `home-*-2-cup-landed` · words on words: «الدوري» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
96. `ceremony` `home-*-2-cup-landed` · words on words: «المتجر» ↔ «كمّل» · up to 4.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
97. `ceremony` `home-*-2-cup-landed` · words on words: «المتجر» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
98. `ceremony` `home-*-2-cup-landed` · words on words: «كمّل» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 13.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-2-cup-landed.jpg)
99. `ceremony` `home-*-2-cup-landed` · words on words: «تدرّب» ↔ «ويا شريكك حمزة · 500 دينار» · up to 7.8 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-2-cup-landed.jpg)
100. `ceremony` `home-*-3-share-choice` · button over button: «button:شنو الجديد» ↔ «button:صورة» · up to 15.0 dp · on 4 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
101. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:HOME» ↔ «button:شارك الكاس» · up to 28.0 dp · on 4 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
102. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:HOME» ↔ «button:صورة متحركة» · up to 31.0 dp · on 4 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
103. `ceremony` `home-*-3-share-choice` · button over button: «button:القوانين» ↔ «button:صورة» · up to 15.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
104. `ceremony` `home-*-3-share-choice` · button over button: «button:بلّغ أو اقترح» ↔ «button:صورة» · up to 15.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
105. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:QUESTS» ↔ «button:شارك الكاس» · up to 49.0 dp · on 3 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
106. `ceremony` `home-*-3-share-choice` · button over button: «button:الدوري» ↔ «button:شارك الكاس» · up to 49.0 dp · on 3 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
107. `ceremony` `home-*-3-share-choice` · button over button: «button:المتجر» ↔ «button:كمّل» · up to 50.0 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
108. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:PROFILE» ↔ «button:كمّل» · up to 50.0 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
109. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:HOME» ↔ «button:كمّل» · up to 28.0 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
110. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:HOME» ↔ «button:tag:cup-next» · up to 28.0 dp · on 2 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
111. `ceremony` `home-*-3-share-choice` · button over button: «button:POWERED BY TECH VISION» ↔ «button:صورة» · up to 27.0 dp · on 1 · [picture](ceremony/marked/home-ali-realme-3-share-choice.jpg)
112. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:LEAGUE» ↔ «button:شارك الكاس» · up to 49.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-3-share-choice.jpg)
113. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:SHOP» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-3-share-choice.jpg)
114. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:tab:PROFILE» ↔ «button:tag:cup-next» · up to 12.0 dp · on 1 · [picture](ceremony/marked/home-fold-unfolded-3-share-choice.jpg)
115. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:link:القوانين» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
116. `ceremony` `home-*-3-share-choice` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:صورة» · up to 7.0 dp · on 1 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
117. `ceremony` `home-*-3-share-choice` · button over button: «button:المتجر» ↔ «button:tag:cup-next» · up to 50.0 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
118. `ceremony` `home-*-3-share-choice` · words on words: «ويا البوتات» ↔ «بطل الأسبوع» · up to 13.3 dp · on 4 · [picture](ceremony/marked/home-fold-unfolded-3-share-choice.jpg)
119. `ceremony` `home-*-3-share-choice` · words on words: «POWERED BY» ↔ «صورة» · up to 4.5 dp · on 4 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
120. `ceremony` `home-*-3-share-choice` · words on words: «TECH VISION» ↔ «صورة» · up to 13.3 dp · on 4 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
121. `ceremony` `home-*-3-share-choice` · words on words: «شارك الكاس» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 13.6 dp · on 4 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
122. `ceremony` `home-*-3-share-choice` · words on words: «تدرّب» ↔ «بطل الأسبوع» · up to 8.3 dp · on 3 · [picture](ceremony/marked/home-fold-unfolded-3-share-choice.jpg)
123. `ceremony` `home-*-3-share-choice` · words on words: «ويا جماعتك» ↔ «بطل الأسبوع» · up to 13.3 dp · on 2 · [picture](ceremony/marked/home-ali-realme-3-share-choice.jpg)
124. `ceremony` `home-*-3-share-choice` · words on words: «الدوري» ↔ «شارك الكاس» · up to 4.1 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
125. `ceremony` `home-*-3-share-choice` · words on words: «الدوري» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
126. `ceremony` `home-*-3-share-choice` · words on words: «المتجر» ↔ «كمّل» · up to 4.6 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
127. `ceremony` `home-*-3-share-choice` · words on words: «المتجر» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 8.9 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
128. `ceremony` `home-*-3-share-choice` · words on words: «كمّل» ↔ «تشتغل بالواتساب مثل فيديو قصير» · up to 14.1 dp · on 2 · [picture](ceremony/marked/home-ali-realme-3-share-choice.jpg)
129. `ceremony` `home-*-3-share-choice` · words on words: «العب ويا ناس» ↔ «بطل الأسبوع» · up to 7.4 dp · on 2 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
130. `ceremony` `home-*-3-share-choice` · words on words: «غرفة أو كود» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-3-share-choice.jpg)
131. `ceremony` `home-*-3-share-choice` · words on words: «الطاولات» ↔ «بطل الأسبوع» · up to 2.3 dp · on 1 · [picture](ceremony/marked/home-ali-realme-3-share-choice.jpg)
132. `ceremony` `home-*-3-share-choice` · words on words: «شنو الجديد» ↔ «شلون تشاركه؟» · up to 4.6 dp · on 1 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
133. `ceremony` `home-*-3-share-choice` · words on words: «◆» ↔ «شلون تشاركه؟» · up to 4.2 dp · on 1 · [picture](ceremony/marked/home-iphone-15-3-share-choice.jpg)
134. `ceremony` `home-*-3-share-choice` · words on words: «تدرّب» ↔ «ويا شريكك حمزة · 500 دينار» · up to 7.8 dp · on 1 · [picture](ceremony/marked/home-windows-1366x768-3-share-choice.jpg)
135. `dailyhub` `hub-realme-big-text-1-home` · out of its card or button: «5» ↔ «tag:daily-days» · up to 1.9 dp · on 1 · [picture](dailyhub/marked/hub-realme-big-text-1-home.jpg)
136. `dailyhub` `hub-realme-big-text-2-day5-page5` · out of its card or button: «خذ» ↔ «tag:pass-1» · up to 2.3 dp · on 1 · [picture](dailyhub/marked/hub-realme-big-text-2-day5-page5.jpg)
137. `dailyhub` `hub-realme-big-text-2-day5-page5` · out of its card or button: «خذ» ↔ «tag:pass-5» · up to 2.3 dp · on 1 · [picture](dailyhub/marked/hub-realme-big-text-2-day5-page5.jpg)
138. `dailyhub` `hub-realme-big-text-2-day5-page5` · out of its card or button: «خذ» ↔ «tag:pass-2» · up to 2.3 dp · on 1 · [picture](dailyhub/marked/hub-realme-big-text-2-day5-page5.jpg)
139. `fullscreen` `edge-*-5-table-in-full-screen` · button over button: «button:فريقك ⁦0⁩ خصمك ⁦0⁩» ↔ «button:اطلع من ملء الشاشة · Esc» · up to 29.5 dp · on 1 · [picture](fullscreen/marked/edge-windows-1366x768-5-table-in-full-screen.jpg)
140. `fullscreen` `edge-*-5-table-in-full-screen` · words on words: «الهدف» ↔ «اطلع من ملء الشاشة · Esc» · up to 5.5 dp · on 1 · [picture](fullscreen/marked/edge-windows-1366x768-5-table-in-full-screen.jpg)
141. `fullscreen` `edge-small-window-900x640-5-table-in-full-screen` · button over button: «button:فريقك ⁦0⁩ خصمك ⁦0⁩» ↔ «button:اطلع من ملء الشاشة · Esc» · up to 29.5 dp · on 1 · [picture](fullscreen/marked/edge-small-window-900x640-5-table-in-full-screen.jpg)
142. `fullscreen` `edge-small-window-900x640-5-table-in-full-screen` · words on words: «الهدف» ↔ «اطلع من ملء الشاشة · Esc» · up to 5.5 dp · on 1 · [picture](fullscreen/marked/edge-small-window-900x640-5-table-in-full-screen.jpg)
143. `fullscreen` `edge-web-1280x800-5-table-in-full-screen` · button over button: «button:فريقك ⁦0⁩ خصمك ⁦0⁩» ↔ «button:اطلع من ملء الشاشة · Esc» · up to 29.5 dp · on 1 · [picture](fullscreen/marked/edge-web-1280x800-5-table-in-full-screen.jpg)
144. `fullscreen` `edge-web-1280x800-5-table-in-full-screen` · words on words: «الهدف» ↔ «اطلع من ملء الشاشة · Esc» · up to 5.5 dp · on 1 · [picture](fullscreen/marked/edge-web-1280x800-5-table-in-full-screen.jpg)
145. `fullscreen` `edge-windows-1920x1080-3-rules` · column not lined up: «–» ↔ «الچفت بنص الگيم ينحط بالعرض، وينل…» · up to 3.2 dp · on 1 · [picture](fullscreen/marked/edge-windows-1920x1080-3-rules.jpg)
146. `fullscreen` `edge-windows-1920x1080-5-table-in-full-screen` · button over button: «button:فريقك ⁦0⁩ خصمك ⁦0⁩» ↔ «button:اطلع من ملء الشاشة · Esc» · up to 29.5 dp · on 1 · [picture](fullscreen/marked/edge-windows-1920x1080-5-table-in-full-screen.jpg)
147. `fullscreen` `edge-windows-1920x1080-5-table-in-full-screen` · words on words: «الهدف» ↔ «اطلع من ملء الشاشة · Esc» · up to 5.5 dp · on 1 · [picture](fullscreen/marked/edge-windows-1920x1080-5-table-in-full-screen.jpg)
148. `houseads` `phone-landscape-1-silencer-poster-a-open` · text does not fit: «تخطّى بعد 4» · up to 23.5 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-a-open.jpg)
149. `houseads` `phone-landscape-1-silencer-poster-a-open` · out of its card or button: «تخطّى بعد 4» ↔ «tag:ad-wait» · up to 12.7 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-a-open.jpg)
150. `houseads` `phone-landscape-1-silencer-poster-a-open` · out of the screen: «تخطّى بعد 4» · up to 4.7 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-a-open.jpg)
151. `houseads` `phone-landscape-1-silencer-poster-b-skip` · text does not fit: «كمّل» · up to 23.5 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-b-skip.jpg)
152. `houseads` `phone-landscape-1-silencer-poster-b-skip` · out of its card or button: «كمّل» ↔ «tag:ad-skip» · up to 12.7 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-b-skip.jpg)
153. `houseads` `phone-landscape-1-silencer-poster-b-skip` · out of the screen: «كمّل» · up to 4.7 dp · on 1 · [picture](houseads/marked/phone-landscape-1-silencer-poster-b-skip.jpg)
154. `houseads` `phone-landscape-4-cards-a` · text does not fit: «تريد تطبيق مثل طيرة؟» · up to 11.5 dp · on 1 · [picture](houseads/marked/phone-landscape-4-cards-a.jpg)
155. `houseads` `phone-landscape-4-cards-a` · text does not fit: «شوف» · up to 11.5 dp · on 1 · [picture](houseads/marked/phone-landscape-4-cards-a.jpg)
156. `insight` `insight-*-1-open` · out of its card or button: «أحسن فتحة» ↔ «tag:insight-layer» · up to 6.0 dp · on 1 · [picture](insight/marked/insight-ipad-1-open.jpg)
157. `insight` `insight-*-1-open` · out of its card or button: «أضعف فتحة» ↔ «tag:insight-layer» · up to 6.0 dp · on 1 · [picture](insight/marked/insight-ipad-1-open.jpg)
158. `insight` `insight-*-2-locked` · out of its card or button: «•» ↔ «tag:insight-layer» · up to 8.2 dp · on 1 · [picture](insight/marked/insight-windows-1366x768-2-locked.jpg)
159. `insight` `insight-*-2-locked` · out of its card or button: «أسلوب لعبك: السدّاد، الحذِر، القن…» ↔ «tag:insight-layer» · up to 8.2 dp · on 1 · [picture](insight/marked/insight-windows-1366x768-2-locked.jpg)
160. `insight` `insight-whole-*-1-open` · column not lined up: «أكثر شي تگوله: «غشعنا على وجه الخ…» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 5.2 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
161. `insight` `insight-whole-*-1-open` · column not lined up: «أكثر شي تگوله: «غشعنا على وجه الخ…» ↔ «لا تخلّي بإيدك مجموع كبير لآخر ال…» · up to 4.4 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
162. `insight` `insight-whole-*-1-open` · column not lined up: «أكثر شريك لعبت وياه: عبود نفط» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 5.5 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
163. `insight` `insight-whole-*-1-open` · column not lined up: «أكثر شريك لعبت وياه: عبود نفط» ↔ «لا تخلّي بإيدك مجموع كبير لآخر ال…» · up to 4.7 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
164. `insight` `insight-whole-*-1-open` · column not lined up: «أسلوبك» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 5.2 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
165. `insight` `insight-whole-*-1-open` · column not lined up: «أسلوبك» ↔ «لا تخلّي بإيدك مجموع كبير لآخر ال…» · up to 4.4 dp · on 1 · [picture](insight/marked/insight-whole-320-1-open.jpg)
166. `insight` `insight-whole-360-1-open` · column not lined up: «أكثر شي تگوله: «غشعنا على وجه الخ…» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 6.0 dp · on 1 · [picture](insight/marked/insight-whole-360-1-open.jpg)
167. `insight` `insight-whole-360-1-open` · column not lined up: «أكثر شريك لعبت وياه: عبود نفط» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 6.3 dp · on 1 · [picture](insight/marked/insight-whole-360-1-open.jpg)
168. `insight` `insight-whole-360-1-open` · column not lined up: «أسلوبك» ↔ «انتبه لفرصة الاكس أو «طيرة»، جيما…» · up to 6.0 dp · on 1 · [picture](insight/marked/insight-whole-360-1-open.jpg)
169. `names` `*-1-new-name-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 8 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
170. `names` `*-1-new-name-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:العربية» · up to 53.0 dp · on 7 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
171. `names` `*-1-new-name-taken` · button over button: «button:شنو الجديد» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 6 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
172. `names` `*-1-new-name-taken` · button over button: «button:شنو الجديد» ↔ «button:English» · up to 29.5 dp · on 5 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
173. `names` `*-1-new-name-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:العربية» · up to 53.0 dp · on 5 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
174. `names` `*-1-new-name-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:کوردی سۆرانی» · up to 52.0 dp · on 5 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
175. `names` `*-1-new-name-taken` · button over button: «button:بلّغ أو اقترح» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 5 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
176. `names` `*-1-new-name-taken` · button over button: «button:القوانين» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
177. `names` `*-1-new-name-taken` · button over button: «button:بلّغ أو اقترح» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
178. `names` `*-1-new-name-taken` · button over button: «button:تفرّج الطاولات» ↔ «button:کوردی سۆرانی» · up to 47.0 dp · on 4 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
179. `names` `*-1-new-name-taken` · button over button: «button:القوانين» ↔ «button:کوردی بادینی» · up to 29.0 dp · on 4 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
180. `names` `*-1-new-name-taken` · button over button: «button:موسم الشتاء · راس السنة بعد 4 يوم» ↔ «button:کوردی بادینی» · up to 44.5 dp · on 3 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
181. `names` `*-1-new-name-taken` · button over button: «button:POWERED BY TECH VISION» ↔ «button:English» · up to 17.5 dp · on 3 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
182. `names` `*-1-new-name-taken` · button over button: «button:تفرّج الطاولات» ↔ «button:العربية» · up to 53.0 dp · on 3 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
183. `names` `*-1-new-name-taken` · button over button: «button:شوف» ↔ «button:کوردی بادینی» · up to 18.5 dp · on 3 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
184. `names` `*-1-new-name-taken` · button over button: «button:تدرّب» ↔ «button:کوردی سۆرانی» · up to 48.5 dp · on 2 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
185. `names` `*-1-new-name-taken` · button over button: «button:الطاولات» ↔ «button:العربية» · up to 50.5 dp · on 2 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
186. `names` `*-1-new-name-taken` · button over button: «button:الطاولات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 2 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
187. `names` `*-1-new-name-taken` · button over button: «button:tag:link:القوانين» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 2 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
188. `names` `*-1-new-name-taken` · button over button: «button:✕» ↔ «button:کوردی بادینی» · up to 18.5 dp · on 2 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
189. `names` `*-1-new-name-taken` · button over button: «button:العب ويا ناس» ↔ «button:العربية» · up to 31.0 dp · on 2 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
190. `names` `*-1-new-name-taken` · button over button: «button:تفرّج» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 2 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
191. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:کوردی بادینی» · up to 28.5 dp · on 2 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
192. `names` `*-1-new-name-taken` · button over button: «button:tag:home-ad-close» ↔ «button:کوردی سۆرانی» · up to 12.0 dp · on 2 · [picture](names/marked/realme-1080x2400-1-new-name-taken.jpg)
193. `names` `*-1-new-name-taken` · button over button: «button:?» ↔ «button:العربية» · up to 12.0 dp · on 2
194. `names` `*-1-new-name-taken` · button over button: «button:ويا البوتات» ↔ «button:العربية» · up to 26.5 dp · on 2
195. `names` `*-1-new-name-taken` · button over button: «button:ويا البوتات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 2
196. `names` `*-1-new-name-taken` · button over button: «button:تدرّب» ↔ «button:العربية» · up to 34.5 dp · on 1 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
197. `names` `*-1-new-name-taken` · button over button: «button:tag:live» ↔ «button:العربية» · up to 34.5 dp · on 1 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
198. `names` `*-1-new-name-taken` · button over button: «button:tag:live» ↔ «button:کوردی سۆرانی» · up to 48.5 dp · on 1 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
199. `names` `*-1-new-name-taken` · button over button: «button:tag:techVision» ↔ «button:English» · up to 23.5 dp · on 1 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
200. `names` `*-1-new-name-taken` · button over button: «button:موسم الشتاء · راس السنة بعد 4 يوم» ↔ «button:کوردی سۆرانی» · up to 18.5 dp · on 1 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
201. `names` `*-1-new-name-taken` · button over button: «button:Player» ↔ «button:العربية» · up to 32.5 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
202. `names` `*-1-new-name-taken` · button over button: «button:Player» ↔ «button:کوردی سۆرانی» · up to 14.5 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
203. `names` `*-1-new-name-taken` · button over button: «button:العب ويا ناس» ↔ «button:کوردی سۆرانی» · up to 16.5 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
204. `names` `*-1-new-name-taken` · button over button: «button:العب ويا ناس» ↔ «button:کوردی بادینی» · up to 25.5 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
205. `names` `*-1-new-name-taken` · button over button: «button:tag:playFriends» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
206. `names` `*-1-new-name-taken` · button over button: «button:tag:playBots» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
207. `names` `*-1-new-name-taken` · button over button: «button:tag:live» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-1-new-name-taken.jpg)
208. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ ✕» ↔ «button:کوردی بادینی» · up to 50.5 dp · on 1 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
209. `names` `*-1-new-name-taken` · button over button: «button:tag:link:القوانين» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
210. `names` `*-1-new-name-taken` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
211. `names` `*-1-new-name-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
212. `names` `*-1-new-name-taken` · button over button: «button:tag:playBots» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
213. `names` `*-1-new-name-taken` · button over button: «button:tag:playBots» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
214. `names` `*-1-new-name-taken` · button over button: «button:تفرّج» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
215. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:English» · up to 20.5 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
216. `names` `*-1-new-name-taken` · button over button: «button:شوف» ↔ «button:English» · up to 10.5 dp · on 1 · [picture](names/marked/iphone-pro-max-1-new-name-taken.jpg)
217. `names` `*-1-new-name-taken` · button over button: «button:تفرّج» ↔ «button:العربية» · up to 7.0 dp · on 1 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
218. `names` `*-1-new-name-taken` · button over button: «button:POWERED BY» ↔ «button:کوردی بادینی» · up to 22.0 dp · on 1 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
219. `names` `*-1-new-name-taken` · button over button: «button:tag:tab:HOME» ↔ «button:English» · up to 28.0 dp · on 1 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
220. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION شوف» ↔ «button:کوردی سۆرانی» · up to 18.0 dp · on 1 · [picture](names/marked/realme-1080x2400-1-new-name-taken.jpg)
221. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION شوف» ↔ «button:کوردی بادینی» · up to 24.5 dp · on 1 · [picture](names/marked/realme-1080x2400-1-new-name-taken.jpg)
222. `names` `*-1-new-name-taken` · button over button: «button:شوف» ↔ «button:کوردی سۆرانی» · up to 8.0 dp · on 1 · [picture](names/marked/realme-1080x2400-1-new-name-taken.jpg)
223. `names` `*-1-new-name-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:کوردی سۆرانی» · up to 14.0 dp · on 1 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
224. `names` `*-1-new-name-taken` · button over button: «button:العب ويا ناس» ↔ «button:?» · up to 32.0 dp · on 1
225. `names` `*-1-new-name-taken` · button over button: «button:غرفة أو كود» ↔ «button:کوردی سۆرانی» · up to 47.0 dp · on 1
226. `names` `*-1-new-name-taken` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:کوردی بادینی» · up to 32.0 dp · on 1
227. `names` `*-1-new-name-taken` · button over button: «button:POWERED BY» ↔ «button:English» · up to 19.0 dp · on 1
228. `names` `*-1-new-name-taken` · button over button: «button:tag:event» ↔ «button:کوردی بادینی» · up to 36.5 dp · on 1
229. `names` `*-1-new-name-taken` · words over a picture or ornament: «اسمك» ↔ «draw:DrawWithCacheElement» · up to 5.4 dp · on 11 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
230. `names` `*-1-new-name-taken` · words on words: «◆» ↔ «کوردی بادینی» · up to 6.9 dp · on 4 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
231. `names` `*-1-new-name-taken` · words on words: «دومينا عراقية · أربعة · فريقين» ↔ «طيرة» · up to 18.4 dp · on 4 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
232. `names` `*-1-new-name-taken` · words on words: «POWERED BY» ↔ «English» · up to 18.1 dp · on 4 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
233. `names` `*-1-new-name-taken` · words on words: «تدرّب» ↔ «کوردی سۆرانی» · up to 10.2 dp · on 3 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
234. `names` `*-1-new-name-taken` · words on words: «شنو الجديد» ↔ «کوردی بادینی» · up to 10.8 dp · on 3 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
235. `names` `*-1-new-name-taken` · words on words: «طيرة» ↔ «طيرة» · up to 5.7 dp · on 3 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
236. `names` `*-1-new-name-taken` · words on words: «ويا البوتات» ↔ «کوردی سۆرانی» · up to 12.1 dp · on 3 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
237. `names` `*-1-new-name-taken` · words on words: «TECH VISION» ↔ «English» · up to 13.3 dp · on 3 · [picture](names/marked/samsung-s24-1-new-name-taken.jpg)
238. `names` `*-1-new-name-taken` · words on words: «موسم الشتاء · راس السنة بعد 4 يوم» ↔ «کوردی بادینی» · up to 13.3 dp · on 2 · [picture](names/marked/fold-folded-1-new-name-taken.jpg)
239. `names` `*-1-new-name-taken` · words on words: «بلّغ أو اقترح» ↔ «کوردی بادینی» · up to 8.2 dp · on 2 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
240. `names` `*-1-new-name-taken` · words on words: «نسخة 3.0.0» ↔ «English» · up to 15.9 dp · on 2 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
241. `names` `*-1-new-name-taken` · words on words: «شنو الجديد» ↔ «English» · up to 15.3 dp · on 2 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
242. `names` `*-1-new-name-taken` · words on words: «العب ويا ناس» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 5.9 dp · on 1 · [picture](names/marked/fold-unfolded-1-new-name-taken.jpg)
243. `names` `*-1-new-name-taken` · words on words: «TECH VISION» ↔ «کوردی بادینی» · up to 1.9 dp · on 1 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
244. `names` `*-1-new-name-taken` · words on words: «تريد تطبيق مثل طيرة؟» ↔ «کوردی بادینی» · up to 12.2 dp · on 1 · [picture](names/marked/iphone-15-1-new-name-taken.jpg)
245. `names` `*-1-new-name-taken` · words on words: «Player» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 6.4 dp · on 1 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
246. `names` `*-1-new-name-taken` · words on words: «POWERED BY» ↔ «کوردی بادینی» · up to 1.4 dp · on 1 · [picture](names/marked/iphone-se-1-new-name-taken.jpg)
247. `names` `*-2-new-name-free` · button over button: «button:ويا البوتات تدرّب» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 9 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
248. `names` `*-2-new-name-free` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 8 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
249. `names` `*-2-new-name-free` · button over button: «button:ويا البوتات تدرّب» ↔ «button:العربية» · up to 53.0 dp · on 8 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
250. `names` `*-2-new-name-free` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:العربية» · up to 53.0 dp · on 7 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
251. `names` `*-2-new-name-free` · button over button: «button:شنو الجديد» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 6 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
252. `names` `*-2-new-name-free` · button over button: «button:بلّغ أو اقترح» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 6 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
253. `names` `*-2-new-name-free` · button over button: «button:شنو الجديد» ↔ «button:English» · up to 29.5 dp · on 5 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
254. `names` `*-2-new-name-free` · button over button: «button:القوانين» ↔ «button:کوردی بادینی» · up to 32.0 dp · on 5 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
255. `names` `*-2-new-name-free` · button over button: «button:تفرّج الطاولات» ↔ «button:العربية» · up to 46.0 dp · on 4 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
256. `names` `*-2-new-name-free` · button over button: «button:تفرّج الطاولات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 4 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
257. `names` `*-2-new-name-free` · button over button: «button:القوانين» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
258. `names` `*-2-new-name-free` · button over button: «button:بلّغ أو اقترح» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
259. `names` `*-2-new-name-free` · button over button: «button:POWERED BY TECH VISION» ↔ «button:English» · up to 17.5 dp · on 3 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
260. `names` `*-2-new-name-free` · button over button: «button:العب ويا ناس» ↔ «button:العربية» · up to 32.0 dp · on 3 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
261. `names` `*-2-new-name-free` · button over button: «button:✕» ↔ «button:کوردی بادینی» · up to 16.5 dp · on 2 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
262. `names` `*-2-new-name-free` · button over button: «button:الطاولات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 2 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
263. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:کوردی بادینی» · up to 24.5 dp · on 2 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
264. `names` `*-2-new-name-free` · button over button: «button:شوف» ↔ «button:کوردی بادینی» · up to 14.5 dp · on 2 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
265. `names` `*-2-new-name-free` · button over button: «button:تفرّج» ↔ «button:العربية» · up to 53.0 dp · on 2 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
266. `names` `*-2-new-name-free` · button over button: «button:تفرّج» ↔ «button:کوردی سۆرانی» · up to 32.5 dp · on 2 · [picture](names/marked/samsung-s24-2-new-name-free.jpg)
267. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ ✕» ↔ «button:کوردی بادینی» · up to 44.5 dp · on 1 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
268. `names` `*-2-new-name-free` · button over button: «button:tag:house-card-open» ↔ «button:کوردی بادینی» · up to 34.5 dp · on 1 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
269. `names` `*-2-new-name-free` · button over button: «button:tag:techVision» ↔ «button:English» · up to 23.5 dp · on 1 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
270. `names` `*-2-new-name-free` · button over button: «button:الطاولات» ↔ «button:العربية» · up to 53.0 dp · on 1 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
271. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟» ↔ «button:کوردی سۆرانی» · up to 30.5 dp · on 1 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
272. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
273. `names` `*-2-new-name-free` · button over button: «button:tag:link:القوانين» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 1 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
274. `names` `*-2-new-name-free` · button over button: «button:Player» ↔ «button:العربية» · up to 32.5 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
275. `names` `*-2-new-name-free` · button over button: «button:Player» ↔ «button:کوردی سۆرانی» · up to 14.5 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
276. `names` `*-2-new-name-free` · button over button: «button:العب ويا ناس» ↔ «button:کوردی سۆرانی» · up to 16.5 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
277. `names` `*-2-new-name-free` · button over button: «button:العب ويا ناس» ↔ «button:کوردی بادینی» · up to 25.5 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
278. `names` `*-2-new-name-free` · button over button: «button:tag:playFriends» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
279. `names` `*-2-new-name-free` · button over button: «button:tag:playBots» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
280. `names` `*-2-new-name-free` · button over button: «button:tag:live» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-2-new-name-free.jpg)
281. `names` `*-2-new-name-free` · button over button: «button:تريد تطبيق مثل طيرة؟» ↔ «button:کوردی بادینی» · up to 50.5 dp · on 1 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
282. `names` `*-2-new-name-free` · button over button: «button:tag:home-ad-close» ↔ «button:کوردی بادینی» · up to 18.5 dp · on 1 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
283. `names` `*-2-new-name-free` · button over button: «button:tag:link:القوانين» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
284. `names` `*-2-new-name-free` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
285. `names` `*-2-new-name-free` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
286. `names` `*-2-new-name-free` · button over button: «button:تدرّب» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
287. `names` `*-2-new-name-free` · button over button: «button:تدرّب» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
288. `names` `*-2-new-name-free` · button over button: «button:الطاولات» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
289. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:English» · up to 20.5 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
290. `names` `*-2-new-name-free` · button over button: «button:شوف» ↔ «button:English» · up to 10.5 dp · on 1 · [picture](names/marked/iphone-pro-max-2-new-name-free.jpg)
291. `names` `*-2-new-name-free` · button over button: «button:POWERED BY» ↔ «button:کوردی بادینی» · up to 22.0 dp · on 1 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
292. `names` `*-2-new-name-free` · button over button: «button:tag:tab:HOME» ↔ «button:English» · up to 28.0 dp · on 1 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
293. `names` `*-2-new-name-free` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:کوردی سۆرانی» · up to 18.0 dp · on 1 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
294. `names` `*-2-new-name-free` · button over button: «button:شوف» ↔ «button:کوردی سۆرانی» · up to 8.0 dp · on 1 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
295. `names` `*-2-new-name-free` · button over button: «button:tag:home-ad-close» ↔ «button:کوردی سۆرانی» · up to 12.0 dp · on 1 · [picture](names/marked/realme-1080x2400-2-new-name-free.jpg)
296. `names` `*-2-new-name-free` · button over button: «button:موسم الشتاء · راس السنة بعد 4 يوم…» ↔ «button:کوردی بادینی» · up to 28.5 dp · on 1 · [picture](names/marked/samsung-s24-2-new-name-free.jpg)
297. `names` `*-2-new-name-free` · button over button: «button:tag:playFriends» ↔ «button:کوردی سۆرانی» · up to 47.0 dp · on 1
298. `names` `*-2-new-name-free` · button over button: «button:tag:live» ↔ «button:کوردی سۆرانی» · up to 47.0 dp · on 1
299. `names` `*-2-new-name-free` · button over button: «button:POWERED BY» ↔ «button:English» · up to 19.0 dp · on 1
300. `names` `*-2-new-name-free` · button over button: «button:?» ↔ «button:العربية» · up to 11.5 dp · on 1
301. `names` `*-2-new-name-free` · button over button: «button:tag:event» ↔ «button:کوردی بادینی» · up to 36.5 dp · on 1
302. `names` `*-2-new-name-free` · words over a picture or ornament: «اسمك» ↔ «draw:DrawWithCacheElement» · up to 5.4 dp · on 11 · [picture](names/marked/samsung-s24-2-new-name-free.jpg)
303. `names` `*-2-new-name-free` · words on words: «تدرّب» ↔ «کوردی سۆرانی» · up to 10.2 dp · on 6 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
304. `names` `*-2-new-name-free` · words on words: «◆» ↔ «کوردی بادینی» · up to 6.9 dp · on 6 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
305. `names` `*-2-new-name-free` · words on words: «دومينا عراقية · أربعة · فريقين» ↔ «طيرة» · up to 18.4 dp · on 4 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
306. `names` `*-2-new-name-free` · words on words: «ويا البوتات» ↔ «کوردی سۆرانی» · up to 11.1 dp · on 4 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
307. `names` `*-2-new-name-free` · words on words: «POWERED BY» ↔ «English» · up to 18.1 dp · on 4 · [picture](names/marked/samsung-s24-2-new-name-free.jpg)
308. `names` `*-2-new-name-free` · words on words: «تريد تطبيق مثل طيرة؟» ↔ «کوردی بادینی» · up to 12.7 dp · on 3 · [picture](names/marked/fold-folded-2-new-name-free.jpg)
309. `names` `*-2-new-name-free` · words on words: «شنو الجديد» ↔ «کوردی بادینی» · up to 10.8 dp · on 3 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
310. `names` `*-2-new-name-free` · words on words: «بلّغ أو اقترح» ↔ «کوردی بادینی» · up to 8.2 dp · on 3 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
311. `names` `*-2-new-name-free` · words on words: «طيرة» ↔ «طيرة» · up to 5.7 dp · on 3 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
312. `names` `*-2-new-name-free` · words on words: «TECH VISION» ↔ «English» · up to 13.3 dp · on 3 · [picture](names/marked/samsung-s24-2-new-name-free.jpg)
313. `names` `*-2-new-name-free` · words on words: «العب ويا ناس» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 16.0 dp · on 2 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
314. `names` `*-2-new-name-free` · words on words: «نسخة 3.0.0» ↔ «English» · up to 15.9 dp · on 2 · [picture](names/marked/fold-unfolded-2-new-name-free.jpg)
315. `names` `*-2-new-name-free` · words on words: «شنو الجديد» ↔ «English» · up to 15.3 dp · on 2 · [picture](names/marked/iphone-15-2-new-name-free.jpg)
316. `names` `*-2-new-name-free` · words on words: «Player» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 6.4 dp · on 1 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
317. `names` `*-2-new-name-free` · words on words: «POWERED BY» ↔ «کوردی بادینی» · up to 1.4 dp · on 1 · [picture](names/marked/iphone-se-2-new-name-free.jpg)
318. `names` `*-2-new-name-free` · words on words: «العب ويا ناس» ↔ «العربية» · up to 2.4 dp · on 1
319. `names` `*-2-new-name-free` · words on words: «TECH VISION» ↔ «کوردی بادینی» · up to 12.4 dp · on 1
320. `names` `*-3-name-was-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 8 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
321. `names` `*-3-name-was-taken` · button over button: «button:تفرّج الطاولات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 7 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
322. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 7 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
323. `names` `*-3-name-was-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:?» · up to 53.0 dp · on 6 · [picture](names/marked/realme-1080x2400-3-name-was-taken.jpg)
324. `names` `*-3-name-was-taken` · button over button: «button:تفرّج الطاولات» ↔ «button:?» · up to 53.0 dp · on 6 · [picture](names/marked/realme-1080x2400-3-name-was-taken.jpg)
325. `names` `*-3-name-was-taken` · button over button: «button:شنو الجديد» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 6 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
326. `names` `*-3-name-was-taken` · button over button: «button:بلّغ أو اقترح» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 6 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
327. `names` `*-3-name-was-taken` · button over button: «button:شنو الجديد» ↔ «button:English» · up to 29.5 dp · on 5 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
328. `names` `*-3-name-was-taken` · button over button: «button:القوانين» ↔ «button:کوردی بادینی» · up to 32.0 dp · on 5 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
329. `names` `*-3-name-was-taken` · button over button: «button:موسم الشتاء · راس السنة بعد 4 يوم…» ↔ «button:کوردی بادینی» · up to 48.0 dp · on 4 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
330. `names` `*-3-name-was-taken` · button over button: «button:القوانين» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-3-name-was-taken.jpg)
331. `names` `*-3-name-was-taken` · button over button: «button:بلّغ أو اقترح» ↔ «button:English» · up to 23.5 dp · on 4 · [picture](names/marked/fold-folded-3-name-was-taken.jpg)
332. `names` `*-3-name-was-taken` · button over button: «button:POWERED BY TECH VISION» ↔ «button:English» · up to 19.0 dp · on 4 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
333. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:?» · up to 53.0 dp · on 4 · [picture](names/marked/realme-1080x2400-3-name-was-taken.jpg)
334. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات» ↔ «button:?» · up to 34.5 dp · on 2 · [picture](names/marked/fold-folded-3-name-was-taken.jpg)
335. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات» ↔ «button:کوردی سۆرانی» · up to 53.0 dp · on 2 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
336. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:العربية» · up to 53.0 dp · on 2 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
337. `names` `*-3-name-was-taken` · button over button: «button:tag:techVision» ↔ «button:English» · up to 23.5 dp · on 1 · [picture](names/marked/fold-folded-3-name-was-taken.jpg)
338. `names` `*-3-name-was-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:العربية» · up to 53.0 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
339. `names` `*-3-name-was-taken` · button over button: «button:الطاولات» ↔ «button:العربية» · up to 53.0 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
340. `names` `*-3-name-was-taken` · button over button: «button:الطاولات» ↔ «button:کوردی سۆرانی» · up to 8.5 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
341. `names` `*-3-name-was-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟» ↔ «button:کوردی سۆرانی» · up to 30.5 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
342. `names` `*-3-name-was-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
343. `names` `*-3-name-was-taken` · button over button: «button:tag:link:القوانين» ↔ «button:کوردی بادینی» · up to 32.5 dp · on 1 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
344. `names` `*-3-name-was-taken` · button over button: «button:عمر 10» ↔ «button:العربية» · up to 32.5 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
345. `names` `*-3-name-was-taken` · button over button: «button:عمر 10» ↔ «button:کوردی سۆرانی» · up to 14.5 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
346. `names` `*-3-name-was-taken` · button over button: «button:?» ↔ «button:کوردی سۆرانی» · up to 16.5 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
347. `names` `*-3-name-was-taken` · button over button: «button:?» ↔ «button:کوردی بادینی» · up to 25.5 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
348. `names` `*-3-name-was-taken` · button over button: «button:tag:playFriends» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
349. `names` `*-3-name-was-taken` · button over button: «button:tag:playBots» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
350. `names` `*-3-name-was-taken` · button over button: «button:tag:live» ↔ «button:English» · up to 53.0 dp · on 1 · [picture](names/marked/ipad-3-name-was-taken.jpg)
351. `names` `*-3-name-was-taken` · button over button: «button:tag:link:القوانين» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
352. `names` `*-3-name-was-taken` · button over button: «button:tag:link:بلّغ أو اقترح» ↔ «button:English» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
353. `names` `*-3-name-was-taken` · button over button: «button:?» ↔ «button:?» · up to 29.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
354. `names` `*-3-name-was-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
355. `names` `*-3-name-was-taken` · button over button: «button:ويا البوتات تدرّب» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
356. `names` `*-3-name-was-taken` · button over button: «button:تفرّج الطاولات» ↔ «button:کوردی بادینی» · up to 12.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
357. `names` `*-3-name-was-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:کوردی بادینی» · up to 22.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
358. `names` `*-3-name-was-taken` · button over button: «button:TECH VISION تريد تطبيق مثل طيرة؟ …» ↔ «button:English» · up to 20.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
359. `names` `*-3-name-was-taken` · button over button: «button:شوف» ↔ «button:کوردی بادینی» · up to 12.0 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
360. `names` `*-3-name-was-taken` · button over button: «button:شوف» ↔ «button:English» · up to 10.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
361. `names` `*-3-name-was-taken` · button over button: «button:✕» ↔ «button:کوردی بادینی» · up to 16.5 dp · on 1 · [picture](names/marked/iphone-pro-max-3-name-was-taken.jpg)
362. `names` `*-3-name-was-taken` · button over button: «button:العب ويا ناس» ↔ «button:?» · up to 31.0 dp · on 1 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
363. `names` `*-3-name-was-taken` · button over button: «button:POWERED BY TECH VISION» ↔ «button:کوردی بادینی» · up to 22.0 dp · on 1 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
364. `names` `*-3-name-was-taken` · button over button: «button:tag:tab:HOME» ↔ «button:English» · up to 28.0 dp · on 1 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
365. `names` `*-3-name-was-taken` · button over button: «button:موسم الشتاء · راس السنة بعد 4 يوم…» ↔ «button:کوردی سۆرانی» · up to 6.5 dp · on 1 · [picture](names/marked/realme-1080x2400-3-name-was-taken.jpg)
366. `names` `*-3-name-was-taken` · button over button: «button:العب ويا ناس» ↔ «button:العربية» · up to 32.0 dp · on 1
367. `names` `*-3-name-was-taken` · button over button: «button:ويا جماعتك غرفة أو كود» ↔ «button:tag:lang-ckb» · up to 47.0 dp · on 1
368. `names` `*-3-name-was-taken` · button over button: «button:تدرّب» ↔ «button:tag:lang-ckb» · up to 47.0 dp · on 1
369. `names` `*-3-name-was-taken` · button over button: «button:الطاولات» ↔ «button:tag:lang-ckb» · up to 47.0 dp · on 1
370. `names` `*-3-name-was-taken` · button over button: «button:tag:home-ad» ↔ «button:کوردی سۆرانی» · up to 6.5 dp · on 1
371. `names` `*-3-name-was-taken` · button over button: «button:tag:home-ad» ↔ «button:کوردی بادینی» · up to 36.5 dp · on 1
372. `names` `*-3-name-was-taken` · words over a picture or ornament: «اسمك» ↔ «draw:DrawWithCacheElement» · up to 5.4 dp · on 11 · [picture](names/marked/samsung-s24-3-name-was-taken.jpg)
373. `names` `*-3-name-was-taken` · words on words: «◆» ↔ «کوردی بادینی» · up to 6.9 dp · on 6 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
374. `names` `*-3-name-was-taken` · words on words: «العب ويا ناس» ↔ «Choose your language» · up to 16.0 dp · on 4 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
375. `names` `*-3-name-was-taken` · words on words: «ويا البوتات» ↔ «کوردی سۆرانی» · up to 11.1 dp · on 4 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
376. `names` `*-3-name-was-taken` · words on words: «تدرّب» ↔ «کوردی سۆرانی» · up to 6.3 dp · on 4 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
377. `names` `*-3-name-was-taken` · words on words: «POWERED BY» ↔ «English» · up to 18.1 dp · on 4 · [picture](names/marked/samsung-s24-3-name-was-taken.jpg)
378. `names` `*-3-name-was-taken` · words on words: «العب ويا ناس» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 16.0 dp · on 3 · [picture](names/marked/realme-1080x2400-3-name-was-taken.jpg)
379. `names` `*-3-name-was-taken` · words on words: «شنو الجديد» ↔ «کوردی بادینی» · up to 10.8 dp · on 3 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
380. `names` `*-3-name-was-taken` · words on words: «بلّغ أو اقترح» ↔ «کوردی بادینی» · up to 8.2 dp · on 3 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
381. `names` `*-3-name-was-taken` · words on words: «طيرة» ↔ «طيرة» · up to 5.7 dp · on 3 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
382. `names` `*-3-name-was-taken` · words on words: «TECH VISION» ↔ «English» · up to 13.3 dp · on 3 · [picture](names/marked/samsung-s24-3-name-was-taken.jpg)
383. `names` `*-3-name-was-taken` · words on words: «موسم الشتاء · راس السنة بعد 4 يوم» ↔ «کوردی بادینی» · up to 18.7 dp · on 2 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
384. `names` `*-3-name-was-taken` · words on words: «نسخة 3.0.0» ↔ «English» · up to 15.9 dp · on 2 · [picture](names/marked/fold-unfolded-3-name-was-taken.jpg)
385. `names` `*-3-name-was-taken` · words on words: «شنو الجديد» ↔ «English» · up to 15.3 dp · on 2 · [picture](names/marked/iphone-15-3-name-was-taken.jpg)
386. `names` `*-3-name-was-taken` · words on words: «دومينا عراقية · أربعة · فريقين» ↔ «طيرة» · up to 18.4 dp · on 2 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
387. `names` `*-3-name-was-taken` · words on words: «POWERED BY» ↔ «کوردی بادینی» · up to 1.4 dp · on 1 · [picture](names/marked/iphone-se-3-name-was-taken.jpg)
388. `names` `*-3-name-was-taken` · words on words: «العب ويا ناس» ↔ «العربية» · up to 2.4 dp · on 1
389. `names` `*-3-name-was-taken` · words on words: «TECH VISION» ↔ «کوردی بادینی» · up to 12.4 dp · on 1
390. `names` `*-3-name-was-taken` · words on words: «تريد تطبيق مثل طيرة؟» ↔ «کوردی بادینی» · up to 1.7 dp · on 1
391. `names` `*-4-profile-name-taken` · button over button: «button:?» ↔ «button:العربية» · up to 43.5 dp · on 5 · [picture](names/marked/iphone-15-4-profile-name-taken.jpg)
392. `names` `*-4-profile-name-taken` · button over button: «button:?» ↔ «button:کوردی سۆرانی» · up to 43.0 dp · on 5 · [picture](names/marked/realme-1080x2400-4-profile-name-taken.jpg)
393. `names` `*-4-profile-name-taken` · button over button: «button:اسمك» ↔ «button:العربية» · up to 35.5 dp · on 4 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
394. `names` `*-4-profile-name-taken` · button over button: «button:اسمك» ↔ «button:کوردی سۆرانی» · up to 43.0 dp · on 4 · [picture](names/marked/realme-1080x2400-4-profile-name-taken.jpg)
395. `names` `*-4-profile-name-taken` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:العربية» · up to 38.0 dp · on 3 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
396. `names` `*-4-profile-name-taken` · button over button: «button:tag:open-insight» ↔ «button:English» · up to 10.0 dp · on 1 · [picture](names/marked/fold-folded-4-profile-name-taken.jpg)
397. `names` `*-4-profile-name-taken` · button over button: «button:مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «button:العربية» · up to 49.0 dp · on 1 · [picture](names/marked/fold-unfolded-4-profile-name-taken.jpg)
398. `names` `*-4-profile-name-taken` · button over button: «button:tag:profile-name» ↔ «button:کوردی سۆرانی» · up to 34.0 dp · on 1 · [picture](names/marked/fold-unfolded-4-profile-name-taken.jpg)
399. `names` `*-4-profile-name-taken` · button over button: «button:tag:profile-name» ↔ «button:کوردی بادینی» · up to 8.0 dp · on 1 · [picture](names/marked/fold-unfolded-4-profile-name-taken.jpg)
400. `names` `*-4-profile-name-taken` · button over button: «button:?» ↔ «button:کوردی بادینی» · up to 8.0 dp · on 1 · [picture](names/marked/fold-unfolded-4-profile-name-taken.jpg)
401. `names` `*-4-profile-name-taken` · button over button: «button:tag:avatar-0» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
402. `names` `*-4-profile-name-taken` · button over button: «button:tag:avatar-1» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
403. `names` `*-4-profile-name-taken` · button over button: «button:tag:avatar-2» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
404. `names` `*-4-profile-name-taken` · button over button: «button:tag:avatar-3» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
405. `names` `*-4-profile-name-taken` · button over button: «button:تحليل لعبك» ↔ «button:English» · up to 16.0 dp · on 1 · [picture](names/marked/iphone-15-4-profile-name-taken.jpg)
406. `names` `*-4-profile-name-taken` · button over button: «button:تحليل لعبك مهاراتك وأسلوبك، وبطاق…» ↔ «button:English» · up to 37.5 dp · on 1 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
407. `names` `*-4-profile-name-taken` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:کوردی سۆرانی» · up to 24.5 dp · on 1 · [picture](names/marked/iphone-se-4-profile-name-taken.jpg)
408. `names` `*-4-profile-name-taken` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:tag:lang-en» · up to 14.5 dp · on 1
409. `names` `*-4-profile-name-taken` · button over button: «button:tag:open-public-profile» ↔ «button:العربية» · up to 25.0 dp · on 1
410. `names` `*-4-profile-name-taken` · button over button: «button:تحليل لعبك افتح ‹» ↔ «button:English» · up to 26.5 dp · on 1
411. `names` `*-4-profile-name-taken` · words over a picture or ornament: «اسمك» ↔ «draw:DrawWithCacheElement» · up to 5.4 dp · on 17 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
412. `names` `*-4-profile-name-taken` · words on words: «tag:profile-name» ↔ «العربية» · up to 15.9 dp · on 3 · [picture](names/marked/iphone-15-4-profile-name-taken.jpg)
413. `names` `*-4-profile-name-taken` · words on words: «سجلّي» ↔ «کوردی بادینی» · up to 13.7 dp · on 3 · [picture](names/marked/fold-folded-4-profile-name-taken.jpg)
414. `names` `*-4-profile-name-taken` · words on words: «السيرفر بعد ما يحفظ الگيمات» ↔ «English» · up to 15.4 dp · on 3 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
415. `names` `*-4-profile-name-taken` · words on words: «رمزك: C98812» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/fold-folded-4-profile-name-taken.jpg)
416. `names` `*-4-profile-name-taken` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «Choose your language» · up to 10.2 dp · on 2 · [picture](names/marked/fold-folded-4-profile-name-taken.jpg)
417. `names` `*-4-profile-name-taken` · words on words: «رمزك: B28A88» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/iphone-15-4-profile-name-taken.jpg)
418. `names` `*-4-profile-name-taken` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «طيرة» · up to 10.7 dp · on 2 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
419. `names` `*-4-profile-name-taken` · words on words: «رمزك: F695E5» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/realme-1080x2400-4-profile-name-taken.jpg)
420. `names` `*-4-profile-name-taken` · words on words: «رمزك: DFF3D8» ↔ «طيرة» · up to 6.5 dp · on 2
421. `names` `*-4-profile-name-taken` · words on words: «سجلّي» ↔ «Choose your language» · up to 16.0 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
422. `names` `*-4-profile-name-taken` · words on words: «اختار صورتك» ↔ «کوردی بادینی» · up to 11.1 dp · on 1 · [picture](names/marked/ipad-4-profile-name-taken.jpg)
423. `names` `*-4-profile-name-taken` · words on words: «tag:profile-name» ↔ «Choose your language» · up to 12.9 dp · on 1 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
424. `names` `*-4-profile-name-taken` · words on words: «سجلّي» ↔ «کوردی سۆرانی» · up to 18.7 dp · on 1 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
425. `names` `*-4-profile-name-taken` · words on words: «مهاراتك وأسلوبك، وبطاقة شهرك» ↔ «English» · up to 8.2 dp · on 1 · [picture](names/marked/iphone-pro-max-4-profile-name-taken.jpg)
426. `names` `*-4-profile-name-taken` · words on words: «رمزك: 85261C» ↔ «Choose your language» · up to 12.0 dp · on 1 · [picture](names/marked/iphone-se-4-profile-name-taken.jpg)
427. `names` `*-4-profile-name-taken` · words on words: «رمزك: EA090B» ↔ «طيرة» · up to 4.0 dp · on 1 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
428. `names` `*-4-profile-name-taken` · words on words: «بروفايلك العام» ↔ «Choose your language» · up to 5.5 dp · on 1 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
429. `names` `*-4-profile-name-taken` · words on words: «tag:profile-name» ↔ «کوردی سۆرانی» · up to 6.4 dp · on 1 · [picture](names/marked/samsung-s24-4-profile-name-taken.jpg)
430. `names` `*-4-profile-name-taken` · words on words: «رمزك: 3F7633» ↔ «کوردی سۆرانی» · up to 8.9 dp · on 1
431. `names` `*-4-profile-name-taken` · words on words: «بروفايلك العام» ↔ «کوردی بادینی» · up to 9.9 dp · on 1
432. `names` `*-4-profile-name-taken` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «کوردی بادینی» · up to 4.2 dp · on 1
433. `names` `*-4-profile-name-taken` · words on words: «السيرفر بعد ما يحفظ الگيمات» ↔ «کوردی بادینی» · up to 5.9 dp · on 1
434. `names` `*-5-rename-too-soon` · button over button: «button:?» ↔ «button:العربية» · up to 43.5 dp · on 5 · [picture](names/marked/iphone-15-5-rename-too-soon.jpg)
435. `names` `*-5-rename-too-soon` · button over button: «button:اسمك» ↔ «button:العربية» · up to 35.5 dp · on 4 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
436. `names` `*-5-rename-too-soon` · button over button: «button:اسمك» ↔ «button:کوردی سۆرانی» · up to 43.0 dp · on 4 · [picture](names/marked/realme-1080x2400-5-rename-too-soon.jpg)
437. `names` `*-5-rename-too-soon` · button over button: «button:?» ↔ «button:کوردی سۆرانی» · up to 43.0 dp · on 4 · [picture](names/marked/realme-1080x2400-5-rename-too-soon.jpg)
438. `names` `*-5-rename-too-soon` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:العربية» · up to 38.0 dp · on 3 · [picture](names/marked/samsung-s24-5-rename-too-soon.jpg)
439. `names` `*-5-rename-too-soon` · button over button: «button:tag:open-insight» ↔ «button:English» · up to 10.0 dp · on 1 · [picture](names/marked/fold-folded-5-rename-too-soon.jpg)
440. `names` `*-5-rename-too-soon` · button over button: «button:مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «button:العربية» · up to 49.0 dp · on 1 · [picture](names/marked/fold-unfolded-5-rename-too-soon.jpg)
441. `names` `*-5-rename-too-soon` · button over button: «button:tag:profile-name» ↔ «button:tag:lang-ckb» · up to 34.0 dp · on 1 · [picture](names/marked/fold-unfolded-5-rename-too-soon.jpg)
442. `names` `*-5-rename-too-soon` · button over button: «button:tag:profile-name» ↔ «button:کوردی بادینی» · up to 8.0 dp · on 1 · [picture](names/marked/fold-unfolded-5-rename-too-soon.jpg)
443. `names` `*-5-rename-too-soon` · button over button: «button:?» ↔ «button:tag:lang-ckb» · up to 42.0 dp · on 1 · [picture](names/marked/fold-unfolded-5-rename-too-soon.jpg)
444. `names` `*-5-rename-too-soon` · button over button: «button:?» ↔ «button:کوردی بادینی» · up to 8.0 dp · on 1 · [picture](names/marked/fold-unfolded-5-rename-too-soon.jpg)
445. `names` `*-5-rename-too-soon` · button over button: «button:tag:avatar-0» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
446. `names` `*-5-rename-too-soon` · button over button: «button:tag:avatar-1» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
447. `names` `*-5-rename-too-soon` · button over button: «button:tag:avatar-2» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
448. `names` `*-5-rename-too-soon` · button over button: «button:tag:avatar-3» ↔ «button:English» · up to 43.5 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
449. `names` `*-5-rename-too-soon` · button over button: «button:تحليل لعبك» ↔ «button:English» · up to 16.0 dp · on 1 · [picture](names/marked/iphone-15-5-rename-too-soon.jpg)
450. `names` `*-5-rename-too-soon` · button over button: «button:تحليل لعبك مهاراتك وأسلوبك، وبطاق…» ↔ «button:English» · up to 37.5 dp · on 1 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
451. `names` `*-5-rename-too-soon` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:tag:lang-ckb» · up to 24.5 dp · on 1 · [picture](names/marked/iphone-se-5-rename-too-soon.jpg)
452. `names` `*-5-rename-too-soon` · button over button: «button:بروفايلك العام مثل ما يشوفه الكل:…» ↔ «button:English» · up to 14.5 dp · on 1
453. `names` `*-5-rename-too-soon` · button over button: «button:tag:open-public-profile» ↔ «button:العربية» · up to 25.0 dp · on 1
454. `names` `*-5-rename-too-soon` · button over button: «button:تحليل لعبك افتح ‹» ↔ «button:English» · up to 26.5 dp · on 1
455. `names` `*-5-rename-too-soon` · words over a picture or ornament: «اسمك» ↔ «draw:DrawWithCacheElement» · up to 5.4 dp · on 17 · [picture](names/marked/samsung-s24-5-rename-too-soon.jpg)
456. `names` `*-5-rename-too-soon` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 11.7 dp · on 3 · [picture](names/marked/iphone-15-5-rename-too-soon.jpg)
457. `names` `*-5-rename-too-soon` · words on words: «سجلّي» ↔ «کوردی بادینی» · up to 13.7 dp · on 3 · [picture](names/marked/fold-folded-5-rename-too-soon.jpg)
458. `names` `*-5-rename-too-soon` · words on words: «السيرفر بعد ما يحفظ الگيمات» ↔ «English» · up to 15.4 dp · on 3 · [picture](names/marked/samsung-s24-5-rename-too-soon.jpg)
459. `names` `*-5-rename-too-soon` · words on words: «رمزك: 5B24A8» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/fold-folded-5-rename-too-soon.jpg)
460. `names` `*-5-rename-too-soon` · words on words: «بروفايلك العام» ↔ «اختار لغتك · زمانەکەت هەڵبژێرە» · up to 6.0 dp · on 2 · [picture](names/marked/realme-1080x2400-5-rename-too-soon.jpg)
461. `names` `*-5-rename-too-soon` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «Choose your language» · up to 10.2 dp · on 2 · [picture](names/marked/fold-folded-5-rename-too-soon.jpg)
462. `names` `*-5-rename-too-soon` · words on words: «tag:profile-name» ↔ «العربية» · up to 15.9 dp · on 2 · [picture](names/marked/fold-folded-5-rename-too-soon.jpg)
463. `names` `*-5-rename-too-soon` · words on words: «رمزك: E1E6C6» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/iphone-15-5-rename-too-soon.jpg)
464. `names` `*-5-rename-too-soon` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «طيرة» · up to 10.7 dp · on 2 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
465. `names` `*-5-rename-too-soon` · words on words: «رمزك: 1CA218» ↔ «طيرة» · up to 16.0 dp · on 2 · [picture](names/marked/realme-1080x2400-5-rename-too-soon.jpg)
466. `names` `*-5-rename-too-soon` · words on words: «سجلّي» ↔ «Choose your language» · up to 16.0 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
467. `names` `*-5-rename-too-soon` · words on words: «اختار صورتك» ↔ «کوردی بادینی» · up to 11.1 dp · on 1 · [picture](names/marked/ipad-5-rename-too-soon.jpg)
468. `names` `*-5-rename-too-soon` · words on words: «tag:profile-name» ↔ «Choose your language» · up to 12.9 dp · on 1 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
469. `names` `*-5-rename-too-soon` · words on words: «سجلّي» ↔ «کوردی سۆرانی» · up to 18.7 dp · on 1 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
470. `names` `*-5-rename-too-soon` · words on words: «مهاراتك وأسلوبك، وبطاقة شهرك» ↔ «English» · up to 8.2 dp · on 1 · [picture](names/marked/iphone-pro-max-5-rename-too-soon.jpg)
471. `names` `*-5-rename-too-soon` · words on words: «رمزك: 4D2BCC» ↔ «Choose your language» · up to 12.0 dp · on 1 · [picture](names/marked/iphone-se-5-rename-too-soon.jpg)
472. `names` `*-5-rename-too-soon` · words on words: «بروفايلك العام» ↔ «Choose your language» · up to 5.5 dp · on 1 · [picture](names/marked/samsung-s24-5-rename-too-soon.jpg)
473. `names` `*-5-rename-too-soon` · words on words: «رمزك: A44F4F» ↔ «کوردی سۆرانی» · up to 8.9 dp · on 1
474. `names` `*-5-rename-too-soon` · words on words: «بروفايلك العام» ↔ «کوردی بادینی» · up to 9.9 dp · on 1
475. `names` `*-5-rename-too-soon` · words on words: «مثل ما يشوفه الكل: أرقامك، كؤوسك،…» ↔ «کوردی بادینی» · up to 4.2 dp · on 1
476. `names` `*-5-rename-too-soon` · words on words: «السيرفر بعد ما يحفظ الگيمات» ↔ «کوردی بادینی» · up to 5.9 dp · on 1
477. `online4` `06-feema-baad` · words over a picture or ornament: «فيما بعد» ↔ «draw:DrawBehindElement» · up to 16.4 dp · on 1 · [picture](online4/marked/06-feema-baad.jpg)
478. `online4` `06-feema-baad` · words on words: «دور عمر» ↔ «فيما بعد» · up to 10.4 dp · on 1 · [picture](online4/marked/06-feema-baad.jpg)
479. `online4` `07-bot-took-over` · words on words: «فريقك» ↔ «نور طلع من الطاولة، يلعب بوت بكرس…» · up to 8.2 dp · on 3 · [picture](online4/marked/07-bot-took-over.jpg)
480. `online4` `07-bot-took-over` · words on words: «خصمك» ↔ «نور طلع من الطاولة، يلعب بوت بكرس…» · up to 8.2 dp · on 3 · [picture](online4/marked/07-bot-took-over.jpg)
481. `online4` `07-bot-took-over` · words on words: «الهدف» ↔ «نور طلع من الطاولة، يلعب بوت بكرس…» · up to 7.5 dp · on 3 · [picture](online4/marked/07-bot-took-over.jpg)
482. `profile` `profile-*-2-mine-a` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profile-ipad-2-mine-a.jpg)
483. `profile` `profile-*-2-mine-b` · out of its card or button: «يلعب من 12/2026» ↔ «tag:profile-card» · up to 17.2 dp · on 1 · [picture](profile/marked/profile-fold-unfolded-2-mine-b.jpg)
484. `profile` `profile-*-2-mine-b` · out of its card or button: «بعدك ما ربحت كاس. كل عشر انتصارات…» ↔ «tag:profile-card» · up to 19.7 dp · on 1 · [picture](profile/marked/profile-fold-unfolded-2-mine-b.jpg)
485. `profile` `profile-*-2-mine-b` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profile-ipad-2-mine-b.jpg)
486. `profile` `profile-*-2-mine-b` · out of its card or button: «button:📤 شارك بروفايلك بصورة» ↔ «tag:profile-card» · up to 22.0 dp · on 1 · [picture](profile/marked/profile-ipad-2-mine-b.jpg)
487. `profile` `profile-*-2-mine-c` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 3 · [picture](profile/marked/profile-windows-1366x768-2-mine-c.jpg)
488. `profile` `profile-*-2-mine-c` · out of its card or button: «أول فوز» ↔ «tag:profile-card» · up to 13.2 dp · on 1 · [picture](profile/marked/profile-windows-1366x768-2-mine-c.jpg)
489. `profile` `profile-*-2-mine-c` · out of its card or button: «أول طيرة» ↔ «tag:profile-card» · up to 13.2 dp · on 1 · [picture](profile/marked/profile-windows-1366x768-2-mine-c.jpg)
490. `profile` `profile-*-3-mine-buy-a` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profile-ipad-3-mine-buy-a.jpg)
491. `profile` `profile-*-3-mine-buy-b` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profile-ipad-3-mine-buy-b.jpg)
492. `profile` `profile-*-3-mine-buy-b` · out of its card or button: «عاج · 250 دينار من المتجر» ↔ «tag:profile-card» · up to 2.2 dp · on 1 · [picture](profile/marked/profile-windows-1366x768-3-mine-buy-b.jpg)
493. `profile` `profile-*-3-mine-buy-c` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 3 · [picture](profile/marked/profile-windows-1366x768-3-mine-buy-c.jpg)
494. `profile` `profile-*-4-newcomer-b` · out of its card or button: «button:🤍 لايك» ↔ «tag:profile-card» · up to 31.5 dp · on 2 · [picture](profile/marked/profile-fold-unfolded-4-newcomer-b.jpg)
495. `profile` `profile-*-4-newcomer-b` · out of its card or button: «button:🎁 هدية» ↔ «tag:profile-card» · up to 31.5 dp · on 2 · [picture](profile/marked/profile-fold-unfolded-4-newcomer-b.jpg)
496. `profile` `profile-*-4-newcomer-c` · out of its card or button: «دوري برونز» ↔ «tag:profile-card» · up to 4.2 dp · on 1 · [picture](profile/marked/profile-fold-unfolded-4-newcomer-c.jpg)
497. `profile` `profilebig-*-1-other-b` · out of its card or button: «button:🤍 لايك» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-1-other-b.jpg)
498. `profile` `profilebig-*-1-other-b` · out of its card or button: «button:🎁 هدية» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-1-other-b.jpg)
499. `profile` `profilebig-*-1-other-c` · out of its card or button: «رمزه K7P2 · ذهبي» ↔ «tag:profile-card» · up to 8.6 dp · on 1 · [picture](profile/marked/profilebig-ipad-1-other-c.jpg)
500. `profile` `profilebig-*-2-mine-a` · out of its card or button: «بعدك ما ربحت كاس. كل عشر انتصارات…» ↔ «tag:profile-card» · up to 52.3 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-a.jpg)
501. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:—» ↔ «tag:profile-card» · up to 3.5 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
502. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:tag:frame-wood» ↔ «tag:profile-card» · up to 3.5 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
503. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:tag:frame-brass» ↔ «tag:profile-card» · up to 3.5 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
504. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:tag:frame-ivory» ↔ «tag:profile-card» · up to 3.5 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
505. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:tag:frame-lapis» ↔ «tag:profile-card» · up to 3.5 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
506. `profile` `profilebig-*-2-mine-b` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-b.jpg)
507. `profile` `profilebig-*-2-mine-c` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-2-mine-c.jpg)
508. `profile` `profilebig-*-3-mine-buy-a` · out of its card or button: «بعدك ما ربحت كاس. كل عشر انتصارات…» ↔ «tag:profile-card» · up to 52.3 dp · on 1 · [picture](profile/marked/profilebig-ipad-3-mine-buy-a.jpg)
509. `profile` `profilebig-*-3-mine-buy-b` · out of its card or button: «رمزه A1B2 · نحاسي» ↔ «tag:profile-card» · up to 11.1 dp · on 1 · [picture](profile/marked/profilebig-ipad-3-mine-buy-b.jpg)
510. `profile` `profilebig-*-3-mine-buy-b` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-3-mine-buy-b.jpg)
511. `profile` `profilebig-*-3-mine-buy-b` · out of its card or button: «button:اشتري بـ 250 دينار» ↔ «tag:profile-card» · up to 35.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-3-mine-buy-b.jpg)
512. `profile` `profilebig-*-3-mine-buy-c` · out of its card or button: «button:tag:frame-olive» ↔ «tag:profile-card» · up to 14.0 dp · on 1 · [picture](profile/marked/profilebig-ipad-3-mine-buy-c.jpg)
513. `screens` `event` · row not level: «وصلت 0 من 4» ↔ «شلون؟» · up to 4.2 dp · on 1 · [picture](screens/marked/winter_event.jpg)
514. `screens` `theme-picker` · text does not fit: «📺 اربح دنانير» · up to 270.0 dp · on 1 · [picture](screens/marked/winter_theme-picker.jpg)
515. `screens` `theme-picker-winter-on` · text does not fit: «📺 اربح دنانير» · up to 270.0 dp · on 1 · [picture](screens/marked/winter_theme-picker-winter-on.jpg)
516. `screens` `unlock-house-ad` · text does not fit: «📺 اربح دنانير» · up to 270.0 dp · on 1 · [picture](screens/marked/ads_unlock-house-ad.jpg)
517. `season` `missions-realme-big-text-page5` · out of its card or button: «خذ» ↔ «tag:pass-days:2» · up to 2.3 dp · on 1 · [picture](season/marked/missions-realme-big-text-page5.jpg)
518. `season` `missions-realme-big-text-page6` · out of its card or button: «خذ» ↔ «tag:pass-days:2» · up to 2.3 dp · on 1 · [picture](season/marked/missions-realme-big-text-page6.jpg)
519. `season` `missions-realme-big-text-page7` · out of its card or button: «خذ» ↔ «tag:pass-days:2» · up to 2.3 dp · on 1 · [picture](season/marked/missions-realme-big-text-page7.jpg)
520. `season` `missions-realme-big-text-page8` · out of its card or button: «خذ» ↔ «tag:pass-days:2» · up to 2.3 dp · on 1 · [picture](season/marked/missions-realme-big-text-page8.jpg)
521. `season` `winter-*-1-ticket` · row not level: «وصلت 5 من 16» ↔ «شلون؟» · up to 4.2 dp · on 11 · [picture](season/marked/winter-xiaomi-redmi-1-ticket.jpg)
522. `season` `winter-*-1-ticket` · row not level: «5 من 16» ↔ «؟» · up to 4.2 dp · on 1 · [picture](season/marked/winter-small-320x568-1-ticket.jpg)
523. `season` `winter-*-2-next` · row not level: «وصلت 5 من 16» ↔ «شلون؟» · up to 4.2 dp · on 11 · [picture](season/marked/winter-windows-1366x768-2-next.jpg)
524. `season` `winter-*-2-next` · row not level: «5 من 16» ↔ «؟» · up to 4.2 dp · on 1 · [picture](season/marked/winter-small-320x568-2-next.jpg)
525. `season` `winter-*-3-how` · row not level: «وصلت 5 من 16» ↔ «الجوائز» · up to 4.2 dp · on 4 · [picture](season/marked/winter-windows-1366x768-3-how.jpg)
526. `season` `winter-*-3-how` · row not level: «5 من 16» ↔ «✕» · up to 4.0 dp · on 1 · [picture](season/marked/winter-small-320x568-3-how.jpg)
527. `season` `winter-realme-big-text-1-ticket` · row not level: «5 من 16» ↔ «؟» · up to 4.0 dp · on 1 · [picture](season/marked/winter-realme-big-text-1-ticket.jpg)
528. `season` `winter-realme-big-text-2-next` · row not level: «5 من 16» ↔ «؟» · up to 4.0 dp · on 1 · [picture](season/marked/winter-realme-big-text-2-next.jpg)
529. `season` `winter-realme-big-text-3-how` · row not level: «5 من 16» ↔ «✕» · up to 4.0 dp · on 1 · [picture](season/marked/winter-realme-big-text-3-how.jpg)
530. `season` `winter-small-big-text-1-ticket` · column not lined up: «ثلج على صورتك + 20 دينار» ↔ «أخذتها ✓» · up to 4.7 dp · on 1 · [picture](season/marked/winter-small-big-text-1-ticket.jpg)
531. `season` `winter-small-big-text-1-ticket` · column not lined up: «ستيكر طيرة ثلج» ↔ «أخذتها ✓» · up to 5.0 dp · on 1 · [picture](season/marked/winter-small-big-text-1-ticket.jpg)
532. `season` `winter-small-big-text-1-ticket` · row not level: «5 من 16» ↔ «؟» · up to 4.0 dp · on 1 · [picture](season/marked/winter-small-big-text-1-ticket.jpg)
533. `season` `winter-small-big-text-2-next` · row not level: «5 من 16» ↔ «؟» · up to 4.0 dp · on 1 · [picture](season/marked/winter-small-big-text-2-next.jpg)
534. `season` `winter-small-big-text-3-how` · row not level: «5 من 16» ↔ «✕» · up to 4.0 dp · on 1 · [picture](season/marked/winter-small-big-text-3-how.jpg)
535. `season` `winter-web-1280x800-1-ticket` · row not level: «وصلت 5 من 16» ↔ «شلون؟» · up to 4.2 dp · on 1 · [picture](season/marked/winter-web-1280x800-1-ticket.jpg)
536. `season` `winter-web-1280x800-2-next` · row not level: «وصلت 5 من 16» ↔ «شلون؟» · up to 4.2 dp · on 1 · [picture](season/marked/winter-web-1280x800-2-next.jpg)
537. `store` `offer-*-avatar-short` · column not lined up: «الصور» ↔ «سكّر» · up to 4.1 dp · on 4 · [picture](store/marked/offer-windows-1366x768-avatar-short.jpg)
538. `store` `offer-*-bones-buy` · column not lined up: «البولات · نادر» ↔ «سكّر» · up to 3.8 dp · on 4 · [picture](store/marked/offer-windows-1366x768-bones-buy.jpg)
539. `store` `offer-*-felt-use` · column not lined up: «قماش الطاولة · نادر» ↔ «سكّر» · up to 3.8 dp · on 4 · [picture](store/marked/offer-windows-1366x768-felt-use.jpg)
540. `store` `offer-*-frame-buy` · column not lined up: «الإطارات · أسطوري» ↔ «سكّر» · up to 4.0 dp · on 4 · [picture](store/marked/offer-windows-1366x768-frame-buy.jpg)
541. `store` `offer-*-frame-won` · column not lined up: «الإطارات · نادر» ↔ «سكّر» · up to 3.9 dp · on 4 · [picture](store/marked/offer-windows-1366x768-frame-won.jpg)
542. `store` `offer-*-gift-picker` · column not lined up: «من دنانيرك: 300 🪙 · عندك 1250 🪙» ↔ «سكّر» · up to 3.9 dp · on 4 · [picture](store/marked/offer-windows-1366x768-gift-picker.jpg)
543. `store` `offer-*-sticker-won` · column not lined up: «الستيكرات · نادر» ↔ «سكّر» · up to 4.0 dp · on 4 · [picture](store/marked/offer-windows-1366x768-sticker-won.jpg)
544. `store` `offer-*-theme` · column not lined up: «الثيمات» ↔ «سكّر» · up to 3.7 dp · on 4 · [picture](store/marked/offer-windows-1366x768-theme.jpg)
545. `store` `offer-*-voice-buy` · column not lined up: «الأصوات» ↔ «سكّر» · up to 3.7 dp · on 4 · [picture](store/marked/offer-small-320x568-voice-buy.jpg)
546. `store` `store-*-1-frames-p1` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار بطل الشهر» · up to 5.5 dp · on 6 · [picture](store/marked/store-ali-realme-1-frames-p1.jpg)
547. `store` `store-*-1-frames-p1` · words over a picture or ornament: «أسطوري» ↔ «draw:DrawBehindElement» · up to 11.5 dp · on 3
548. `store` `store-*-1-frames-p1` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار شهر ورا شهر» · up to 1.5 dp · on 2
549. `store` `store-*-1-frames-p1` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار ذهب وردي» · up to 17.5 dp · on 1
550. `store` `store-*-1-frames-p1` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار شفق» · up to 18.0 dp · on 1
551. `store` `store-*-1-frames-p1` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار عنقاء» · up to 17.5 dp · on 1
552. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار نحاسي» · up to 5.5 dp · on 6 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
553. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار أقوى لاعب» · up to 5.5 dp · on 5 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
554. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ملك الطيرة» · up to 5.5 dp · on 5 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
555. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار شهر ورا شهر» · up to 5.5 dp · on 5 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
556. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار نار المية» · up to 5.5 dp · on 4 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
557. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار خمسين فوز» · up to 5.5 dp · on 4 · [picture](store/marked/store-ali-realme-1-frames-p2.jpg)
558. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ألماس متحرك» · up to 5.5 dp · on 4
559. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار فضي» · up to 5.0 dp · on 2
560. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ذهبي» · up to 5.0 dp · on 2
561. `store` `store-*-1-frames-p2` · words over a picture or ornament: «أسطوري» ↔ «draw:DrawBehindElement» · up to 10.0 dp · on 2
562. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار بطل الشتاء» · up to 1.5 dp · on 2
563. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار بطل الشهر» · up to 8.0 dp · on 2
564. `store` `store-*-1-frames-p2` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار ذهب وردي» · up to 16.0 dp · on 1
565. `store` `store-*-1-frames-p2` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار شفق» · up to 16.5 dp · on 1
566. `store` `store-*-1-frames-p2` · words over a picture or ornament: «نادر» ↔ «draw:DrawBehindElement» · up to 2.5 dp · on 1
567. `store` `store-*-1-frames-p3` · words over a picture or ornament: «أسطوري» ↔ «draw:DrawBehindElement» · up to 15.2 dp · on 14
568. `store` `store-*-1-frames-p3` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار ذهب وردي» · up to 18.4 dp · on 5
569. `store` `store-*-1-frames-p3` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار شفق» · up to 18.4 dp · on 5
570. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار إطار الثلج» · up to 5.5 dp · on 4 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
571. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ألعاب نارية» · up to 5.5 dp · on 4 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
572. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار بطل الشتاء» · up to 5.5 dp · on 4 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
573. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ياقوت» · up to 5.5 dp · on 4
574. `store` `store-*-1-frames-p3` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار عنقاء» · up to 18.4 dp · on 4
575. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار فضي» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
576. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ذهبي» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
577. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ألماس متحرك» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p3.jpg)
578. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:DrawBehindElement» · up to 2.5 dp · on 3
579. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار فانوس رمضان» · up to 5.0 dp · on 2
580. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار زمرد» · up to 5.0 dp · on 2
581. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ياقوت أزرق» · up to 5.0 dp · on 2
582. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار نار المية» · up to 4.0 dp · on 1
583. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار خمسين فوز» · up to 4.0 dp · on 1
584. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار نحاسي» · up to 4.5 dp · on 1
585. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار أقوى لاعب» · up to 8.0 dp · on 1
586. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ملك الطيرة» · up to 8.0 dp · on 1
587. `store` `store-*-1-frames-p3` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار شهر ورا شهر» · up to 8.0 dp · on 1
588. `store` `store-*-1-frames-p4` · words over a picture or ornament: «أسطوري» ↔ «draw:DrawBehindElement» · up to 15.7 dp · on 6 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
589. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار فانوس رمضان» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
590. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار زمرد» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
591. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ياقوت» · up to 5.5 dp · on 3 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
592. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:DrawBehindElement» · up to 2.5 dp · on 3
593. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ياقوت أزرق» · up to 5.5 dp · on 2 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
594. `store` `store-*-1-frames-p4` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار ذهب وردي» · up to 18.4 dp · on 2 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
595. `store` `store-*-1-frames-p4` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار شفق» · up to 18.4 dp · on 2 · [picture](store/marked/store-ali-realme-1-frames-p4.jpg)
596. `store` `store-*-1-frames-p4` · words over a picture or ornament: «أسطوري» ↔ «draw:img:إطار عنقاء» · up to 18.4 dp · on 2
597. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار إطار الثلج» · up to 4.0 dp · on 1
598. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار ألعاب نارية» · up to 4.0 dp · on 1
599. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار بطل الشتاء» · up to 4.5 dp · on 1
600. `store` `store-*-1-frames-p4` · words over a picture or ornament: «نادر» ↔ «draw:img:إطار نار المية» · up to 8.0 dp · on 1

… and 1925 more in problems.json.gz

## allow.txt lines that matched nothing

- `cut-text | * | [0-9]* | `
- `overlap-picture | * | New | draw:tag:store-*`
- `overlap-picture | * | [0-9]* | img:tag:tab:*`
- `overlap-picture | * | جديد | draw:tag:store-*`
- `overlap-picture | * | نوی | draw:tag:store-*`
- `overlap-picture | * | نوێ | draw:tag:store-*`

<details><summary>Reader notes</summary>

- children via LayoutNode.getChildren$ui

</details>
