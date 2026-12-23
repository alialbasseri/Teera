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
 @("01-desktop-stores", 1440, 900, 1, "?page=stores"),
 @("02-desktop-stores-guide-play12", 1440, 900, 1, "?page=stores#guide=stores/2"),
 @("03-desktop-audit-guide-names", 1440, 900, 1, "?page=audit#guide=audit/1"),
 @("04-tablet-settings", 820, 1180, 2, "?page=settings"),
 @("05-tablet-settings-guide-admob", 820, 1180, 2, "?page=settings#guide=settings/3"),
 @("06-phone-stores", 390, 844, 3, "?page=stores"),
 @("07-phone-guide-storemove", 390, 844, 3, "?page=stores#guide=stores/5"),
 @("08-phone-search-ban", 390, 844, 3, "?page=players&q=%D8%AD%D8%B8%D8%B1"),
 @("09-desktop-light-players-names", 1440, 900, 1, "?page=players&theme=light#guide=players/2"),
 @("10-desktop-shop-guide-lock", 1440, 900, 1, "?page=shop#guide=shop/0"),
 @("11-laptop-features-guide-cup", 1280, 720, 1, "?page=features#guide=features/3"),
 @("12-big-dash-guide-retention", 1920, 1080, 1, "?page=dash#guide=dash/4"),
 @("13-phone-start", 360, 640, 3, "?page=dash#guide=start/0"),
 @("14-desktop-ads", 1440, 900, 1, "?page=ads"),
 @("15-laptop125-messages-guide", 1152, 648, 1, "?page=messages#guide=messages/1")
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
