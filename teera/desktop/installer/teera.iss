; The Windows setup in Teera's café look (point 21): walnut and brass pictures, dominoes laid
; one by one on the welcome page, a tile sliding along the felt while it installs, and the words
; in Iraqi Arabic. Built by the Windows workflow from the app the desktop module packs:
;   iscc /DAppVersion=3.0.1 /DAppSource=<createDistributable's Teera folder> /DOutDir=<out> teera.iss
; The pictures come from make_art.py beside this file.

#ifndef AppVersion
  #define AppVersion "0.0.0"
#endif
#ifndef AppSource
  #define AppSource "..\build\compose\binaries\main\app\Teera"
#endif
#ifndef OutDir
  #define OutDir "..\build\compose\binaries\main\setup"
#endif

[Setup]
; One id for every version, so a new setup replaces the old install in place.
AppId={{B7E3C1A2-5D4F-4E6B-9C8A-7F2D1E3B4A5C}
AppName=طيرة
AppVerName=طيرة {#AppVersion}
AppVersion={#AppVersion}
AppPublisher=Teera
AppPublisherURL=https://teera.techvisi0n.com
VersionInfoVersion={#AppVersion}
VersionInfoProductName=Teera
VersionInfoDescription=Teera - Iraqi dominoes
DefaultDirName={localappdata}\Teera
DefaultGroupName=Teera
DisableProgramGroupPage=yes
DisableDirPage=auto
PrivilegesRequired=lowest
OutputDir={#OutDir}
OutputBaseFilename=Teera-{#AppVersion}-Setup
SetupIconFile=..\icon\teera.ico
UninstallDisplayIcon={app}\Teera.exe
UninstallDisplayName=طيرة
WizardStyle=modern
WizardSizePercent=110
WizardImageFile=wizard.bmp
WizardImageStretch=yes
WizardSmallImageFile=small.bmp
Compression=lzma2/max
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "ar"; MessagesFile: "compiler:Default.isl,arabic.isl"

[Files]
Source: "{#AppSource}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "frames\*.bmp"; Flags: dontcopy
Source: "strip\*.bmp"; Flags: dontcopy

[Icons]
Name: "{userprograms}\طيرة"; Filename: "{app}\Teera.exe"
Name: "{userdesktop}\طيرة"; Filename: "{app}\Teera.exe"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "حط أيقونة على سطح المكتب"; GroupDescription: "إضافات:"

[Run]
Filename: "{app}\Teera.exe"; Description: "شغّل طيرة هسه"; Flags: nowait postinstall skipifsilent

[Code]
const
  FRAMES = 24;
  STRIPS = 16;

var
  Welcome: TBitmapImage;
  Strip: TBitmapImage;
  Frame, StripFrame: Integer;
  TimerId: LongWord;

function SetTimer(hWnd: LongWord; nIDEvent, uElapse: LongWord; lpTimerFunc: LongWord): LongWord;
  external 'SetTimer@user32.dll stdcall';
function KillTimer(hWnd: LongWord; uIDEvent: LongWord): BOOL;
  external 'KillTimer@user32.dll stdcall';

{ The older install made by the .msi: taken off first, so there is one Teera, not two. }
function MsiEnumRelatedProducts(lpUpgradeCode: String; dwReserved, iProductIndex: DWORD; lpProductBuf: String): UINT;
  external 'MsiEnumRelatedProductsW@msi.dll stdcall';

function TwoDigits(N: Integer): String;
begin
  Result := IntToStr(N);
  if N < 10 then Result := '0' + Result;
end;

procedure ShowFrame;
var
  Name: String;
begin
  Name := 'f' + TwoDigits(Frame) + '.bmp';
  Welcome.Bitmap.LoadFromFile(ExpandConstant('{tmp}\') + Name);
end;

procedure Tick(Wnd: HWND; Msg: UINT; IdEvent: UINT_PTR; Time: DWORD);
begin
  if (WizardForm.CurPageID = wpWelcome) or (WizardForm.CurPageID = wpFinished) then begin
    { The dominoes are laid one by one, then the picture rests on the finished line. }
    if Frame < FRAMES - 1 then begin
      Frame := Frame + 1;
      ShowFrame;
    end;
  end;
  if WizardForm.CurPageID = wpInstalling then begin
    StripFrame := (StripFrame + 1) mod STRIPS;
    Strip.Bitmap.LoadFromFile(ExpandConstant('{tmp}\s') + TwoDigits(StripFrame) + '.bmp');
  end;
end;

procedure InitializeWizard;
var
  I: Integer;
begin
  for I := 0 to FRAMES - 1 do ExtractTemporaryFile('f' + TwoDigits(I) + '.bmp');
  for I := 0 to STRIPS - 1 do ExtractTemporaryFile('s' + TwoDigits(I) + '.bmp');

  { The moving picture sits exactly over the welcome page's own. }
  Welcome := TBitmapImage.Create(WizardForm);
  Welcome.Parent := WizardForm.WizardBitmapImage.Parent;
  Welcome.Left := WizardForm.WizardBitmapImage.Left;
  Welcome.Top := WizardForm.WizardBitmapImage.Top;
  Welcome.Width := WizardForm.WizardBitmapImage.Width;
  Welcome.Height := WizardForm.WizardBitmapImage.Height;
  Welcome.Stretch := True;
  Frame := 0;
  ShowFrame;

  { The felt strip under the progress bar while the files go in. }
  Strip := TBitmapImage.Create(WizardForm);
  Strip.Parent := WizardForm.InstallingPage;
  Strip.Left := WizardForm.ProgressGauge.Left;
  Strip.Top := WizardForm.ProgressGauge.Top + WizardForm.ProgressGauge.Height + ScaleY(18);
  Strip.Width := WizardForm.ProgressGauge.Width;
  Strip.Height := ScaleY(48);
  Strip.Stretch := True;
  Strip.Bitmap.LoadFromFile(ExpandConstant('{tmp}\s00.bmp'));

  TimerId := SetTimer(0, 0, 110, CreateCallback(@Tick));
end;

procedure CurPageChanged(CurPageID: Integer);
begin
  if CurPageID = wpFinished then begin
    { The finish page lays the line again, on its own picture. }
    Welcome.Parent := WizardForm.WizardBitmapImage2.Parent;
    Welcome.Left := WizardForm.WizardBitmapImage2.Left;
    Welcome.Top := WizardForm.WizardBitmapImage2.Top;
    Welcome.Width := WizardForm.WizardBitmapImage2.Width;
    Welcome.Height := WizardForm.WizardBitmapImage2.Height;
    Frame := 0;
    ShowFrame;
  end;
end;

procedure DeinitializeSetup;
begin
  if TimerId <> 0 then KillTimer(0, TimerId);
end;

procedure RemoveOldMsi;
var
  Code: String;
  ResultCode: Integer;
begin
  { The .msi builds of Teera share this upgrade code (desktop/build.gradle.kts). }
  Code := StringOfChar(' ', 39);
  if MsiEnumRelatedProducts('{6F0B8A3E-2C41-4D7A-9B1E-5A7C3E9D2F14}', 0, 0, Code) = 0 then begin
    Code := Trim(Code);
    if Length(Code) > 30 then
      Exec('msiexec.exe', '/x ' + Copy(Code, 1, 38) + ' /qn /norestart', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  end;
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssInstall then RemoveOldMsi;
end;
