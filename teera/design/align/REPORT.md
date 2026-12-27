# Teera alignment check

Commit `3c417540` · [run](https://github.com/alialbasseri/Teera/actions/runs/52077510085)

**3 problems** (2 different ones, the rest the same problem on other sizes) in 186 checked pictures of 186. 1 intended cases left out by allow.txt.

| Kind | Count |
|---|---:|
| button over button (`overlap-buttons`) | 3 |

## Per part

| Part | Pictures checked | Problems | Pictures with problems | Errors |
|---|---:|---:|---:|---:|
| online4 | 35 of 35 | 3 | 1 | 0 |
| screens | 151 of 151 | 0 | 0 | 0 |

## Per screen (all sizes together)

| Part | Screen | Problems | Different | Sizes |
|---|---|---:|---:|---:|
| online4 | `play-*` | 3 | 2 | 11 |

## The list for the final alignment pass

Each line is one problem; *on N* is how many pictures (sizes, languages) show it. Red box: the first item, orange box: the second.

1. `online4` `play-*` · button over button: «button:?» ↔ «button:كمّل للاكس» · up to 10.5 dp · on 2 · [picture](online4/marked/play-xiaomi-redmi.jpg)
2. `online4` `play-*` · button over button: «button:?» ↔ «button:طيّر» · up to 9.0 dp · on 1 · [picture](online4/marked/play-xiaomi-redmi.jpg)

## allow.txt lines that matched nothing

- `cut-ellipsis | phone-landscape-4-cards-* | * | `
- `cut-text | * | [0-9]* | `
- `cut-text | phone-landscape-4-cards-* | * | `
- `lineup-column | * | – | *`
- `lineup-column | insight-* | * | انتبه لفرصة الاكس*`
- `lineup-column | insight-* | * | لا تخلّي بإيدك*`
- `lineup-column | offer-* | * | سكّر`
- `overlap-buttons | *-ad-* | button:tag:store-section-* | button:إعلان*`
- `overlap-buttons | *full-screen* | * | button:اطلع من ملء الشاشة*`
- `overlap-buttons | *full-screen* | button:اطلع من ملء الشاشة* | *`
- `overlap-buttons | 04-match-found-started | button:? | button:*`
- `overlap-buttons | size-* | button:? | button:*`
- `overlap-picture | * | New | draw:tag:store-*`
- `overlap-picture | * | [0-9]* | img:tag:tab:*`
- `overlap-picture | * | جديد | draw:tag:store-*`
- `overlap-picture | * | نوی | draw:tag:store-*`
- `overlap-picture | * | نوێ | draw:tag:store-*`
- `overlap-picture | *widget* | * | draw:DrawBehindElement`
- `overlap-picture | 06-feema-baad | فيما بعد | *`
- `overlap-picture | picker-* | * | draw:*`
- `overlap-picture | tour-7 | * | draw:DrawBehindElement`
- `overlap-text | *full-screen* | * | اطلع من ملء الشاشة*`

<details><summary>Reader notes</summary>

- children via LayoutNode.getZSortedChildren

</details>
