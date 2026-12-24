param([string]$tag = "r1")
$ErrorActionPreference = "Continue"
$root = "D:\Teera\i3"
$repo = "D:\Teera\repo"
New-Item -ItemType Directory -Force -Path $root | Out-Null
git -C $repo fetch -q origin item3-pics:refs/remotes/origin/item3-pics
cmd /c "git -C $repo show origin/item3-pics:admin.html > $root\admin.html"
cmd /c "git -C $repo show origin/item3-pics:frame.html > $root\frame.html"
$chrome = @("C:\Program Files\Google\Chrome\Application\chrome.exe","C:\Program Files (x86)\Google\Chrome\Application\chrome.exe","$env:LOCALAPPDATA\Google\Chrome\Application\chrome.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $chrome) { $chrome = "C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe" }
$out = "$root\shots-$tag"; New-Item -ItemType Directory -Force -Path $out | Out-Null
$base = "file:///D:/Teera/i3/frame.html"
$list = @(
 @("01-desktop-preview-banner", 1440, 900, 1, "?page=stores&fill=banner"),
 @("02-desktop-preview-block-step2", 1440, 900, 1, "?page=stores&fill=block&step=1"),
 @("03-desktop-preview-store-ios", 1440, 900, 1, "?page=stores&fill=banner&store=1&ios=1"),
 @("04-desktop-audit", 1440, 900, 1, "?page=audit"),
 @("05-desktop-audit-guide-undo", 1440, 900, 1, "?page=audit#guide=audit/2"),
 @("06-phone-audit", 390, 844, 3, "?page=audit"),
 @("07-phone-preview", 390, 844, 3, "?page=stores&fill=banner"),
 @("08-tablet-stores-fields", 820, 1180, 2, "?page=stores"),
 @("09-light-audit", 1440, 900, 1, "?page=audit&theme=light"),
 @("10-phone-guide-preview-topic", 390, 844, 3, "?page=stores#guide=stores/6"),
 @("11-laptop-preview-block", 1280, 720, 1, "?page=stores&fill=block"),
 @("12-small-phone-preview", 360, 640, 3, "?page=stores&fill=block")
)
foreach ($s in $list) {
  $name, $w, $h, $dpr, $q = $s
  $file = "$out\$name.png"
  $prof = "$root\prof-$name"
  $src = [uri]::EscapeDataString($q)
  $ww = [Math]::Max($w + 20, 600); $wh = $h + 20
  & $chrome --headless=new --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="$prof" --allow-file-access-from-files --force-device-scale-factor=$dpr --window-size="$ww,$wh" --virtual-time-budget=8000 --screenshot="$file" "${base}?w=${w}&h=${h}&src=${src}" 2>$null | Out-Null
  Remove-Item -Recurse -Force $prof -ErrorAction SilentlyContinue
  if (Test-Path $file) { "ok $name" } else { "MISSING $name" }
}
# push the pictures back
$wt = "$root\pics"
if (-not (Test-Path "$wt\.git")) { git -C $repo worktree add -f $wt origin/item3-pics 2>$null | Out-Null }
git -C $wt checkout -q --detach origin/item3-pics 2>$null
git -C $wt reset -q --hard origin/item3-pics
Copy-Item -Recurse -Force $out "$wt\"
git -C $wt add -A
git -C $wt -c user.name="Claude" -c user.email="noreply@anthropic.com" commit -q -m "item 3 admin guide shots $tag"
git -C $wt push -q origin HEAD:item3-pics
"pushed $tag"
