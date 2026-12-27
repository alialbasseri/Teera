# Teera alignment check

Commit `54476bfd` · [run](https://github.com/alialbasseri/Teera/actions/runs/52033394488)

**119 problems** (10 different ones, the rest the same problem on other sizes) in 384 checked pictures of 384. 0 intended cases left out by allow.txt.

| Kind | Count |
|---|---:|
| words over a picture or ornament (`overlap-picture`) | 96 |
| column not lined up (`lineup-column`) | 23 |

## Per part

| Part | Pictures checked | Problems | Pictures with problems | Errors |
|---|---:|---:|---:|---:|
| room-ar | 96 of 96 | 24 | 24 | 0 |
| room-bdn | 96 of 96 | 24 | 24 | 0 |
| room-ckb | 96 of 96 | 24 | 24 | 0 |
| room-en | 96 of 96 | 47 | 24 | 0 |

## Per screen (all sizes together)

| Part | Screen | Problems | Different | Sizes |
|---|---|---:|---:|---:|
| room-en | `en-fs130-*-13-room-wifi` | 24 | 2 | 12 |
| room-en | `en-fs130-*-11-room-full` | 23 | 2 | 12 |
| room-ar | `ar-fs130-*-11-room-full` | 12 | 1 | 12 |
| room-ar | `ar-fs130-*-13-room-wifi` | 12 | 1 | 12 |
| room-bdn | `bdn-fs130-*-11-room-full` | 12 | 1 | 12 |
| room-bdn | `bdn-fs130-*-13-room-wifi` | 12 | 1 | 12 |
| room-ckb | `ckb-fs130-*-11-room-full` | 12 | 1 | 12 |
| room-ckb | `ckb-fs130-*-13-room-wifi` | 12 | 1 | 12 |

## The list for the final alignment pass

Each line is one problem; *on N* is how many pictures (sizes, languages) show it. Red box: the first item, orange box: the second.

1. `room-ar` `ar-fs130-*-11-room-full` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-ar/marked/ar-fs130-ali-realme-11-room-full.jpg)
2. `room-ar` `ar-fs130-*-13-room-wifi` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-ar/marked/ar-fs130-ali-realme-13-room-wifi.jpg)
3. `room-bdn` `bdn-fs130-*-11-room-full` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-bdn/marked/bdn-fs130-ali-realme-11-room-full.jpg)
4. `room-bdn` `bdn-fs130-*-13-room-wifi` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-bdn/marked/bdn-fs130-ali-realme-13-room-wifi.jpg)
5. `room-ckb` `ckb-fs130-*-11-room-full` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-ckb/marked/ckb-fs130-ali-realme-11-room-full.jpg)
6. `room-ckb` `ckb-fs130-*-13-room-wifi` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 15.0 dp · on 12 · [picture](room-ckb/marked/ckb-fs130-ali-realme-13-room-wifi.jpg)
7. `room-en` `en-fs130-*-11-room-full` · column not lined up: «Opponent» ↔ «Remove the bot» · up to 4.2 dp · on 11 · [picture](room-en/marked/en-fs130-ali-realme-11-room-full.jpg)
8. `room-en` `en-fs130-*-11-room-full` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 14.9 dp · on 12 · [picture](room-en/marked/en-fs130-ali-realme-11-room-full.jpg)
9. `room-en` `en-fs130-*-13-room-wifi` · column not lined up: «Opponent» ↔ «Remove the bot» · up to 4.2 dp · on 12 · [picture](room-en/marked/en-fs130-ali-realme-13-room-wifi.jpg)
10. `room-en` `en-fs130-*-13-room-wifi` · words over a picture or ornament: «عبدالرحمن الموسوي» ↔ «draw:DrawBehindElement» · up to 14.9 dp · on 12 · [picture](room-en/marked/en-fs130-ali-realme-13-room-wifi.jpg)

## allow.txt lines that matched nothing

- `cut-text | * | [0-9]* | `
- `overlap-picture | * | New | draw:tag:store-*`
- `overlap-picture | * | [0-9]* | img:tag:tab:*`
- `overlap-picture | * | جديد | draw:tag:store-*`
- `overlap-picture | * | نوی | draw:tag:store-*`
- `overlap-picture | * | نوێ | draw:tag:store-*`

<details><summary>Reader notes</summary>

- children via LayoutNode.getZSortedChildren

</details>
