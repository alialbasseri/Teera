# Teera alignment check

Commit `affacaff` · [run](https://github.com/alialbasseri/Teera/actions/runs/52108747775)

**0 problems** (0 different ones, the rest the same problem on other sizes) in 242 checked pictures of 244. 5 intended cases left out by allow.txt.

| Kind | Count |
|---|---:|

## Per part

| Part | Pictures checked | Problems | Pictures with problems | Errors |
|---|---:|---:|---:|---:|
| fullscreen | 56 of 58 | 0 | 0 | 0 |
| online4 | 35 of 35 | 0 | 0 | 0 |
| screens | 151 of 151 | 0 | 0 | 0 |

## Per screen (all sizes together)

| Part | Screen | Problems | Different | Sizes |
|---|---|---:|---:|---:|

## The list for the final alignment pass

Each line is one problem; *on N* is how many pictures (sizes, languages) show it. Red box: the first item, orange box: the second.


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
- `overlap-buttons | play-* | button:? | button:طيّر`
- `overlap-buttons | play-* | button:? | button:كمّل للاكس`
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
