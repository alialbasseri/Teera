# Teera alignment check

Commit `52bd7e74` · [run](https://github.com/alialbasseri/Teera/actions/runs/52048679094)

**2 problems** (2 different ones, the rest the same problem on other sizes) in 3344 checked pictures of 3447. 507 intended cases left out by allow.txt.

| Kind | Count |
|---|---:|
| out of the screen (`outside-screen`) | 2 |

## Per part

| Part | Pictures checked | Problems | Pictures with problems | Errors |
|---|---:|---:|---:|---:|
| adreward | 73 of 73 | 0 | 0 | 0 |
| ceremony | 82 of 154 | 0 | 0 | 0 |
| cups | 4 of 12 | 0 | 0 | 0 |
| dailyhub | 84 of 84 | 0 | 0 | 0 |
| doublewin | 17 of 17 | 0 | 0 | 0 |
| fullscreen | 56 of 58 | 0 | 0 | 0 |
| houseads | 112 of 112 | 0 | 0 | 0 |
| insight | 33 of 33 | 0 | 0 | 0 |
| names | 55 of 55 | 0 | 0 | 0 |
| notify | 44 of 44 | 0 | 0 | 0 |
| online4 | 35 of 35 | 0 | 0 | 0 |
| profile | 220 of 220 | 0 | 0 | 0 |
| quests | 5 of 5 | 0 | 0 | 0 |
| room-ar | 96 of 96 | 0 | 0 | 0 |
| room-bdn | 96 of 96 | 0 | 0 | 0 |
| room-ckb | 96 of 96 | 0 | 0 | 0 |
| room-en | 96 of 96 | 0 | 0 | 0 |
| screens | 151 of 151 | 0 | 0 | 0 |
| season | 86 of 86 | 0 | 0 | 0 |
| social | 34 of 34 | 0 | 0 | 0 |
| store | 310 of 310 | 0 | 0 | 0 |
| sweep-ar-big | 168 of 168 | 0 | 0 | 0 |
| sweep-ar | 168 of 168 | 0 | 0 | 0 |
| sweep-bdn-big | 168 of 168 | 0 | 0 | 0 |
| sweep-bdn | 0 of 0 | 0 | 0 | 1 |
| sweep-ckb-big | 168 of 168 | 0 | 0 | 0 |
| sweep-ckb | 168 of 168 | 0 | 0 | 0 |
| sweep-en-big | 168 of 168 | 0 | 0 | 0 |
| sweep-en | 0 of 0 | 0 | 0 | 1 |
| switchers | 66 of 66 | 0 | 0 | 0 |
| tables-camera | 22 of 22 | 0 | 0 | 0 |
| tables-edges | 22 of 22 | 0 | 0 | 0 |
| tables-more | 10 of 10 | 0 | 0 | 0 |
| tables-more2 | 29 of 28 | 0 | 0 | 0 |
| tables-old | 0 of 0 | 0 | 0 | 1 |
| tables-row | 22 of 22 | 0 | 0 | 0 |
| tour | 242 of 264 | 0 | 0 | 0 |
| web | 138 of 138 | 2 | 2 | 0 |

## Per screen (all sizes together)

| Part | Screen | Problems | Different | Sizes |
|---|---|---:|---:|---:|
| web | `admin-dash-*` | 1 | 1 | 6 |
| web | `admin-features-*` | 1 | 1 | 6 |

## The list for the final alignment pass

Each line is one problem; *on N* is how many pictures (sizes, languages) show it. Red box: the first item, orange box: the second.

1. `web` `admin-dash-*` · out of the screen: «page:page» · up to 11 dp · on 1 · [picture](web/marked/admin-dash-320x568.jpg)
2. `web` `admin-features-*` · out of the screen: «page:page» · up to 17 dp · on 1 · [picture](web/marked/admin-features-412x915.jpg)

## Pictures the check could not read

- `sweep-bdn` (none): no pictures were drawn for this part: the render step failed, so nothing was checked
- `sweep-en` (none): no pictures were drawn for this part: the render step failed, so nothing was checked
- `tables-old` (none): no pictures were drawn for this part: the render step failed, so nothing was checked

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
