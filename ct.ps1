# Teera combined test (Dec 26): tests, builds, pictures. Pushes ONLY to branches
# combined-test-dec26 (already pushed from the cloud) and combined-pics. Never teera-test.
param([string]$tag = "r1", [string]$only = "")
$ErrorActionPreference = "Continue"
$root = "D:\Teera\ct"; $repo = "D:\Teera\repo"; $wt = "D:\Teera\ct-wt"; $lock = "D:\Teera\BUILD.lock"
$out = "$root\$tag"; $pics = "$root\pics-wt"
New-Item -ItemType Directory -Force -Path $out | Out-Null
$log = "$out\log.txt"
function Say($t) { $line = (Get-Date -Format "HH:mm:ss") + " " + $t; Add-Content -Path $log -Value $line; Write-Host $line }
$env:JAVA_HOME = "C:\Users\ali_a\.jdks\jdk-17.0.21.1+2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

function Take-Lock($why) {
  $t0 = Get-Date
  while ($true) {
    try { New-Item -ItemType File -Path $lock -Value ("combined-test $why " + (Get-Date -Format s)) -ErrorAction Stop | Out-Null; Say "lock taken ($why)"; return }
    catch { if (((Get-Date) - $t0).TotalMinutes -gt 240) { Say "lock wait over 4 h, taking it anyway"; Set-Content $lock "combined-test $why forced"; return }; Start-Sleep -Seconds 10 }
  }
}
function Drop-Lock { Remove-Item -Force $lock -ErrorAction SilentlyContinue; Say "lock released" }

# The pictures branch: status + pictures pushed after every stage, so the cloud can watch GitHub.
function Push-Pics($msg) {
  git -C $repo fetch -q origin combined-pics 2>$null
  if (-not (Test-Path "$pics\.git")) { git -C $repo worktree add -f $pics origin/combined-pics 2>$null | Out-Null }
  git -C $pics checkout -q --detach origin/combined-pics 2>$null
  git -C $pics reset -q --hard origin/combined-pics
  New-Item -ItemType Directory -Force -Path "$pics\$tag" | Out-Null
  Get-ChildItem $out -File | Where-Object { $_.Length -lt 95MB } | Copy-Item -Destination "$pics\$tag\" -Force
  foreach ($d in @("shots","admin","web","tests")) { if (Test-Path "$out\$d") { Copy-Item -Recurse -Force "$out\$d" "$pics\$tag\" } }
  git -C $pics add -A
  git -C $pics -c user.name="Claude" -c user.email="noreply@anthropic.com" commit -q -m "combined ${tag}: $msg" 2>$null
  git -C $pics push -q origin HEAD:combined-pics 2>&1 | Out-Null
  if (Test-Path "G:\My Drive") { $dr = "G:\My Drive\teera-combined\$tag"; New-Item -ItemType Directory -Force -Path $dr | Out-Null; Copy-Item -Recurse -Force "$out\*" $dr -ErrorAction SilentlyContinue }
  Say "pushed: $msg"
}

function Gradle($name, [string[]]$tasks, [int]$minutes = 60) {
  $glog = "$out\gradle-$name.txt"
  $p = Start-Process -FilePath "$wt\teera\gradlew.bat" -ArgumentList ($tasks + @("--continue","--console=plain")) -WorkingDirectory "$wt\teera" -RedirectStandardOutput $glog -RedirectStandardError "$glog.err" -PassThru -NoNewWindow
  if (-not $p.WaitForExit($minutes * 60000)) { Say "$name TIMED OUT after $minutes min"; taskkill /T /F /PID $p.Id 2>$null | Out-Null; & "$wt\teera\gradlew.bat" --stop 2>$null | Out-Null; return 124 }
  $code = $p.ExitCode; Say "$name exit $code"; return $code
}

function Count-Tests($name) {
  $t = 0; $f = 0; $fails = @()
  Get-ChildItem -Recurse -Path "$wt\teera" -Filter "TEST-*.xml" -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match "test-results" } | ForEach-Object {
    [xml]$x = Get-Content $_.FullName -Raw
    $s = $x.testsuite; $t += [int]$s.tests; $f += [int]$s.failures + [int]$s.errors
    foreach ($c in $s.testcase) { if ($c.failure -or $c.error) { $fails += ($s.name + " :: " + $c.name) } }
  }
  New-Item -ItemType Directory -Force -Path "$out\tests" | Out-Null
  ("$name tests=$t failed=$f") | Out-File -Append -Encoding utf8 "$out\tests\summary.txt"
  $fails | Out-File -Append -Encoding utf8 "$out\tests\summary.txt"
  Say "$name tests=$t failed=$f"
}

Say "start $tag"
try {
  # ---- 1. code + tests + builds (holding the lock) ------------------------------------
  Take-Lock "tests+builds"
  git -C $repo fetch -q origin combined-test-dec26 combined-pics
  if (Test-Path $wt) { git -C $repo worktree remove --force $wt 2>$null; Remove-Item -Recurse -Force $wt -ErrorAction SilentlyContinue }
  git -C $repo worktree add -f --detach $wt origin/combined-test-dec26 | Out-Null
  if (Test-Path "$repo\teera\local.properties") { Copy-Item "$repo\teera\local.properties" "$wt\teera\" -Force }
  $head = git -C $wt rev-parse --short HEAD; Say "worktree at $head"
  Push-Pics "started at $head"

  if ($only -eq "windows") {
    $r4 = Gradle "windows" @(":desktop:packageDistributionForCurrentOS") 40
    $inst = Get-ChildItem -Recurse "$wt\teera\desktop\build\compose\binaries" -Include "*.msi","*.exe" -ErrorAction SilentlyContinue
    foreach ($i in $inst) { Copy-Item $i.FullName "$out\" -Force; Say ("windows " + $i.Name + " " + [math]::Round($i.Length/1MB,1) + " MB") }
    "windows=$r4" | Out-File -Encoding utf8 "$out\stage1.txt"
    Drop-Lock; "DONE" | Out-File -Encoding utf8 "$out\DONE.txt"; Push-Pics "windows build done"; return
  }
  $r1 = Gradle "tests" @(":core:test", ":room:test", ":server:test", ":app:testDebugUnitTest") 60
  Count-Tests "core+room+server+app"
  $r2 = Gradle "android" @(":app:assembleDebug") 40
  $apk = Get-ChildItem -Recurse "$wt\teera\app\build\outputs\apk\debug" -Filter "*.apk" -ErrorAction SilentlyContinue | Select-Object -First 1
  if ($apk) { Copy-Item $apk.FullName "$out\teera-combined-debug.apk" -Force; Say ("apk " + [math]::Round($apk.Length/1MB,1) + " MB") } else { Say "NO APK" }
  $r3 = Gradle "web" @(":web:wasmJsBrowserDistribution") 40
  $r4 = Gradle "windows" @(":desktop:packageDistributionForCurrentOS") 40
  $inst = Get-ChildItem -Recurse "$wt\teera\desktop\build\compose\binaries" -Include "*.msi","*.exe" -ErrorAction SilentlyContinue
  foreach ($i in $inst) { Copy-Item $i.FullName "$out\" -Force; Say ("windows " + $i.Name + " " + [math]::Round($i.Length/1MB,1) + " MB") }
  $r5 = Gradle "desktop-tests" @(":desktop:test") 60
  Count-Tests "all incl. desktop"
  "tests=$r1 android=$r2 web=$r3 windows=$r4 desktop=$r5" | Out-File -Encoding utf8 "$out\stage1.txt"
  Drop-Lock
  Push-Pics "tests and builds done"

  # ---- 2. admin pages in Chrome (no lock needed) --------------------------------------
  cmd /c "git -C $repo show origin/combined-pics:admin.html > $root\admin.html"
  cmd /c "git -C $repo show origin/combined-pics:frame.html > $root\frame.html"
  $chrome = @("C:\Program Files\Google\Chrome\Application\chrome.exe","C:\Program Files (x86)\Google\Chrome\Application\chrome.exe","$env:LOCALAPPDATA\Google\Chrome\Application\chrome.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
  if (-not $chrome) { $chrome = "C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe" }
  New-Item -ItemType Directory -Force -Path "$out\admin" | Out-Null
  $base = "file:///D:/Teera/ct/frame.html"
  $list = @(
    @("ads-1366", 1366, 1700, 1, "?page=ads"), @("ads-390", 390, 1700, 2, "?page=ads"), @("ads-320", 320, 1400, 2, "?page=ads"),
    @("settings-1366", 1366, 1700, 1, "?page=settings"), @("settings-390", 390, 1700, 2, "?page=settings"),
    @("shop-1366", 1366, 1700, 1, "?page=shop"), @("shop-390", 390, 1700, 2, "?page=shop"),
    @("players-1366", 1366, 1200, 1, "?page=players"), @("players-390", 390, 1500, 2, "?page=players"),
    @("audit-1366", 1366, 900, 1, "?page=audit"), @("audit-390", 390, 1200, 2, "?page=audit"),
    @("guide-1366", 1366, 900, 1, "?page=shop&q=%D9%85%D8%AA%D8%AC%D8%B1"), @("guide-390", 390, 844, 2, "?page=shop&q=%D9%85%D8%AA%D8%AC%D8%B1"),
    @("stores-1366", 1366, 1200, 1, "?page=stores"), @("dash-1366", 1366, 1200, 1, "?page=dash"), @("ads-light-1366", 1366, 1200, 1, "?page=ads&theme=light")
  )
  foreach ($s in $list) {
    $name, $w, $h, $dpr, $q = $s
    $file = "$out\admin\$name.png"; $prof = "$root\prof-$name"; $src = [uri]::EscapeDataString($q)
    $ww = [Math]::Max($w + 20, 600); $wh = $h + 20
    & $chrome --headless=new --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="$prof" --allow-file-access-from-files --force-device-scale-factor=$dpr --window-size="$ww,$wh" --virtual-time-budget=8000 --screenshot="$file" "${base}?w=${w}&h=${h}&src=${src}" 2>$null | Out-Null
    Remove-Item -Recurse -Force $prof -ErrorAction SilentlyContinue
    if (Test-Path $file) { Say "admin ok $name" } else { Say "admin MISSING $name" }
  }

  # ---- 3. the web game in Chrome (its home screen; no server behind it) ----------------
  $dist = "$wt\teera\web\build\dist\wasmJs\productionExecutable"
  if (Test-Path "$dist\index.html") {
    $job = Start-Job -ArgumentList $dist -ScriptBlock {
      param($d)
      $h = New-Object System.Net.HttpListener; $h.Prefixes.Add("http://localhost:8799/"); $h.Start()
      $types = @{ ".html"="text/html"; ".js"="text/javascript"; ".mjs"="text/javascript"; ".wasm"="application/wasm"; ".png"="image/png"; ".ttf"="font/ttf"; ".json"="application/json"; ".css"="text/css"; ".m4a"="audio/mp4"; ".svg"="image/svg+xml" }
      while ($h.IsListening) {
        $c = $h.GetContext(); $p = $c.Request.Url.AbsolutePath.TrimStart("/"); if ($p -eq "") { $p = "index.html" }
        $f = Join-Path $d $p
        if (Test-Path $f -PathType Leaf) { $b = [IO.File]::ReadAllBytes($f); $e = [IO.Path]::GetExtension($f).ToLower(); if ($types[$e]) { $c.Response.ContentType = $types[$e] }; $c.Response.OutputStream.Write($b, 0, $b.Length) } else { $c.Response.StatusCode = 404 }
        $c.Response.Close()
      }
    }
    Start-Sleep -Seconds 3
    New-Item -ItemType Directory -Force -Path "$out\web" | Out-Null
    foreach ($s in @(@("web-390x844", 390, 844, 2), @("web-360x800", 360, 800, 3), @("web-1366x768", 1366, 768, 1), @("web-820x1180", 820, 1180, 2))) {
      $name, $w, $h, $dpr = $s; $file = "$out\web\$name.png"; $prof = "$root\prof-$name"
      $ww = [Math]::Max($w + 20, 600); $wh = $h + 20
      & $chrome --headless=new --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="$prof" --force-device-scale-factor=$dpr --window-size="$ww,$wh" --virtual-time-budget=20000 --screenshot="$file" "${base}?w=${w}&h=${h}&url=http%3A%2F%2Flocalhost%3A8799%2F" 2>$null | Out-Null
      Remove-Item -Recurse -Force $prof -ErrorAction SilentlyContinue
    }
    Stop-Job $job -ErrorAction SilentlyContinue; Remove-Job $job -Force -ErrorAction SilentlyContinue
  }
  Push-Pics "admin and web pictures"

  # ---- 4. the game's screens on every size (one render at a time, lock each) ----------
  $renders = @("ScreensRender","StoreRender","QuestsRender","NotifyRender","NamesRender","AdRewardRender","SeatOptionsRender","DoubleWinRender","OnlineFourRender","CupRender")
  foreach ($r in $renders) {
    Take-Lock $r
    $dir = "$out\shots\$r"; New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $code = Gradle "render-$r" @(":desktop:test", "--tests", "*$r*", "-Pteera.screens=$dir") 45
    $n = (Get-ChildItem -Recurse $dir -File -ErrorAction SilentlyContinue | Measure-Object).Count
    Say "$r pictures=$n exit=$code"
    Drop-Lock
    Push-Pics "$r ($n pictures)"
  }
  "DONE" | Out-File -Encoding utf8 "$out\DONE.txt"
  Push-Pics "all done"
}
catch { Say ("ERROR " + $_.Exception.Message); Push-Pics "stopped with an error" }
finally {
  $c = Get-Content $lock -ErrorAction SilentlyContinue
  if ($c -and ($c -match "^combined-test")) { Drop-Lock }
  & "$wt\teera\gradlew.bat" --stop 2>$null | Out-Null
  Say "end"
}
