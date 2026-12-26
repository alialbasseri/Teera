# Item 17 on a real Windows desktop (GitHub's Windows machine): open Teera, F11, close,
# open again (it should come back in full screen), the pill at the top edge, Esc.
$ErrorActionPreference = 'Continue'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing, Microsoft.VisualBasic
$out = Join-Path (Get-Location) 'win-shots'
New-Item -ItemType Directory -Force $out | Out-Null
$exe = (Resolve-Path 'desktop/build/compose/binaries/main/app/Teera/Teera.exe').Path
$settings = Join-Path $env:APPDATA 'Teera\settings.properties'
$log = @()
function Shot($name) {
  $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
  $bmp.Save((Join-Path $out "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
}
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class Mouse { [DllImport("user32.dll")] public static extern void mouse_event(int f, int x, int y, int d, int e); }
"@
function Click($x, $y) { [System.Windows.Forms.Cursor]::Position = New-Object System.Drawing.Point $x, $y; Start-Sleep 1; [Mouse]::mouse_event(2,0,0,0,0); [Mouse]::mouse_event(4,0,0,0,0); Start-Sleep 3 }
function Kept { if (Test-Path $settings) { (Get-Content $settings | Select-String 'fullScreen=') -join '' } else { 'no settings file' } }
function Open { $p = Start-Process $exe -PassThru; Start-Sleep 30; try { [Microsoft.VisualBasic.Interaction]::AppActivate($p.Id) } catch {}; Start-Sleep 2; $p }
function Key($k) { try { [Microsoft.VisualBasic.Interaction]::AppActivate($script:p.Id) } catch {}; Start-Sleep 1; [System.Windows.Forms.SendKeys]::SendWait($k); Start-Sleep 4 }

$log += "screen: $([System.Windows.Forms.Screen]::PrimaryScreen.Bounds)"
$script:p = Open
# The first-open sign-in card: «أنا جديد، بعدين».
Click 512 545
Shot 'win-1-open'
# The mouse over the bar's full screen button: it lights as Windows' own buttons do.
foreach ($x in 400, 250, 170, 161) { [Mouse]::mouse_event(0x8001, [int]($x * 65535 / 1023), [int](17 * 65535 / 767), 0, 0); Start-Sleep -Milliseconds 300 }
Start-Sleep 1
Shot 'win-1b-mouse-on-full-screen-button'
$log += "cursor on the button: $([System.Windows.Forms.Cursor]::Position)"
Key '{F11}'
Shot 'win-2-after-F11'
$log += "after F11: $(Kept)"
# A real mouse move (as a hand on the mouse makes), down the middle and up to the top edge.
foreach ($y in 400, 200, 60, 20, 2) { [Mouse]::mouse_event(0x8001, 32768, [int]($y * 65535 / 767), 0, 0); Start-Sleep -Milliseconds 250 }
foreach ($x in 500, 506, 512) { [Mouse]::mouse_event(0x8001, [int]($x * 65535 / 1023), 170, 0, 0); Start-Sleep -Milliseconds 300 }
Start-Sleep 2
$log += "cursor at the top: $([System.Windows.Forms.Cursor]::Position)"
Shot 'win-3-mouse-at-top-in-full-screen'
Stop-Process -Id $script:p.Id -Force; Start-Sleep 4
$script:p = Open
[Mouse]::mouse_event(0x8001, 32768, 42000, 0, 0)
Start-Sleep 3
Shot 'win-4-opened-again'
$log += "opened again: $(Kept)"
Key '{ESC}'
Shot 'win-5-after-Esc'
$log += "after Esc: $(Kept)"
# The bar's button, pressed with the mouse.
Click 161 17
Shot 'win-6-after-pressing-the-bar-button'
$log += "after the bar's button: $(Kept)"
Stop-Process -Id $script:p.Id -Force -ErrorAction SilentlyContinue
$log | Set-Content (Join-Path $out 'win-log.txt')
$log
