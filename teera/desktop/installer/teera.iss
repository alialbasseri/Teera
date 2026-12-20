; The Windows setup in Teera's café look (point 21, second design): one window of its own,
; walnut and felt with the bones on the table, like the game; no wizard pages. «نصّب طيرة»
; installs, a brass rail fills while the files go in, then «العب هسه». Built by the Windows
; workflow from the app the desktop module packs:
;   iscc /DAppVersion=3.0.0 /DAppSource=<createDistributable's Teera folder> /DOutDir=<out> teera.iss
; The pictures come from make_art.py beside this file (art\), drawn at each screen scale so
; nothing is stretched. /SHOTS=1 walks through the window by itself (the workflow's pictures).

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
DisableDirPage=yes
DisableWelcomePage=no
DisableReadyPage=yes
DisableFinishedPage=no
PrivilegesRequired=lowest
OutputDir={#OutDir}
OutputBaseFilename=Teera-{#AppVersion}-Setup
SetupIconFile=..\icon\teera.ico
UninstallDisplayIcon={app}\Teera.exe
UninstallDisplayName=طيرة
WizardStyle=modern
WizardResizable=no
Compression=lzma2/max
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=force
RestartApplications=no

[Languages]
Name: "ar"; MessagesFile: "compiler:Default.isl,arabic.isl"

[Files]
Source: "{#AppSource}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "art\*.bmp"; Flags: dontcopy

[Icons]
Name: "{userprograms}\طيرة"; Filename: "{app}\Teera.exe"
Name: "{userdesktop}\طيرة"; Filename: "{app}\Teera.exe"

[Run]
Filename: "{app}\Teera.exe"; Description: "شغّل طيرة هسه"; Flags: nowait postinstall skipifsilent

[Code]
const
  { The window and its parts in points at 100 %, as in make_art.py. }
  ART_W = 640;  ART_H = 400;
  GO_L = 372;  GO_T = 270;
  TRACK_L = 352;  TRACK_T = 300;  TRACK_R = 592;  TRACK_B = 312;
  PLAY_L = 372;  PLAY_T = 268;
  LATER_L = 432;  LATER_T = 330;
  CLOSE_L = 10;  CLOSE_T = 10;
  CORNER = 14;
  BRASS = $60ACD6;  { Teera's brass, as Windows writes colours (blue, green, red) }

var
  Pct: Integer;
  Back, GoBtn, Fill, PlayBtn, LaterBtn, CloseBtn: TBitmapImage;
  Percent: TLabel;
  FillFull: Integer;
  NextLeft, BackLeft, CancelLeft: Integer;
  ShotTimer, PlaceTimer: LongWord;

function SetTimer(hWnd: LongWord; nIDEvent, uElapse: LongWord; lpTimerFunc: LongWord): LongWord;
  external 'SetTimer@user32.dll stdcall';
function KillTimer(hWnd: LongWord; uIDEvent: LongWord): BOOL;
  external 'KillTimer@user32.dll stdcall';
{ The window has no Windows title bar; its corners are rounded to match the picture's edge. }
function CreateRoundRectRgn(x1, y1, x2, y2, w, h: Integer): LongWord;
  external 'CreateRoundRectRgn@gdi32.dll stdcall';
function SetWindowRgn(hWnd: HWND; hRgn: LongWord; bRedraw: BOOL): Integer;
  external 'SetWindowRgn@user32.dll stdcall';

{ The older install made by the .msi: taken off first, so there is one Teera, not two. }
function MsiEnumRelatedProducts(lpUpgradeCode: String; dwReserved, iProductIndex: DWORD; lpProductBuf: String): UINT;
  external 'MsiEnumRelatedProductsW@msi.dll stdcall';

function S(V: Integer): Integer;
begin
  Result := V * Pct div 100;
end;

{ The pictures were drawn for 100, 125, 150 and 200 %: the one nearest the screen's. }
function PickScale: Integer;
var
  X: Integer;
begin
  X := ScaleX(100);
  if X <= 112 then Result := 100
  else if X <= 137 then Result := 125
  else if X <= 175 then Result := 150
  else Result := 200;
end;

function ArtPath(Name: String): String;
begin
  Result := ExpandConstant('{tmp}\') + Name + '@' + IntToStr(Pct) + '.bmp';
end;

procedure Extract(Name: String);
begin
  ExtractTemporaryFile(Name + '@' + IntToStr(Pct) + '.bmp');
end;

function Picture(Name: String; L, T: Integer): TBitmapImage;
begin
  Result := TBitmapImage.Create(WizardForm);
  Result.Parent := WizardForm;
  Result.Stretch := False;
  Result.Bitmap.LoadFromFile(ArtPath(Name));
  Result.Left := S(L);
  Result.Top := S(T);
  Result.Width := Result.Bitmap.Width;
  Result.Height := Result.Bitmap.Height;
end;

procedure PressNext;
begin
  WizardForm.NextButton.OnClick(WizardForm.NextButton);
end;

procedure GoClick(Sender: TObject);
begin
  PressNext;
end;

procedure PlayClick(Sender: TObject);
begin
  PressNext;
end;

procedure LaterClick(Sender: TObject);
begin
  if WizardForm.RunList.Items.Count > 0 then
    WizardForm.RunList.Checked[0] := False;
  PressNext;
end;

{ The × in the corner: on the last screen it is the same as «بعدين»; before that it asks, as Cancel does. }
procedure CloseClick(Sender: TObject);
begin
  if WizardForm.CurPageID = wpFinished then LaterClick(nil)
  else WizardForm.Close;
end;

procedure RoundCorners;
begin
  SetWindowRgn(WizardForm.Handle,
    CreateRoundRectRgn(0, 0, WizardForm.Width + 1, WizardForm.Height + 1, S(CORNER * 2), S(CORNER * 2)), True);
end;

{ Inno's own pages and buttons stay working underneath; on Teera's screens they are out of sight. }
procedure StockVisible(Show: Boolean);
begin
  WizardForm.OuterNotebook.Visible := Show;
  WizardForm.Bevel.Visible := Show;
  if Show then begin
    WizardForm.NextButton.Left := NextLeft;
    WizardForm.BackButton.Left := BackLeft;
    WizardForm.CancelButton.Left := CancelLeft;
  end else begin
    WizardForm.NextButton.Left := -2000;
    WizardForm.BackButton.Left := -2000;
    WizardForm.CancelButton.Left := -2000;
  end;
end;

{ Where Teera's parts sit. Set again once the window is on screen, because a right-to-left
  setup mirrors its controls when it first shows, and the pictures must stay where drawn. }
procedure PlaceAll;
begin
  Back.Left := 0;  Back.Top := 0;
  GoBtn.Left := S(GO_L);  GoBtn.Top := S(GO_T);
  Fill.Left := S(TRACK_L);  Fill.Top := S(TRACK_T);
  PlayBtn.Left := S(PLAY_L);  PlayBtn.Top := S(PLAY_T);
  LaterBtn.Left := S(LATER_L);  LaterBtn.Top := S(LATER_T);
  CloseBtn.Left := S(CLOSE_L);  CloseBtn.Top := S(CLOSE_T);
  Percent.Left := S(TRACK_L);  Percent.Top := S(TRACK_B + 8);
end;

procedure PlaceTick(Wnd: HWND; Msg: UINT; IdEvent: UINT_PTR; Time: DWORD);
begin
  KillTimer(0, PlaceTimer);
  PlaceTimer := 0;
  PlaceAll;
  RoundCorners;
end;

procedure ShotTick(Wnd: HWND; Msg: UINT; IdEvent: UINT_PTR; Time: DWORD);
begin
  if WizardForm.CurPageID = wpWelcome then PressNext
  else if WizardForm.CurPageID = wpFinished then LaterClick(nil);
end;

procedure InitializeWizard;
begin
  Pct := PickScale;
  Extract('welcome');
  Extract('install');
  Extract('done');
  Extract('go');
  Extract('fill');
  Extract('play');
  Extract('later');
  Extract('close');

  WizardForm.Caption := 'طيرة';
  { Walnut behind the pictures, so the window never flashes white while it opens. }
  WizardForm.Color := $080F18;
  { No Windows title bar: the whole window is Teera's picture. }
  WizardForm.BorderStyle := bsNone;
  WizardForm.ClientWidth := S(ART_W);
  WizardForm.ClientHeight := S(ART_H);
  WizardForm.Position := poScreenCenter;
  NextLeft := WizardForm.NextButton.Left;
  BackLeft := WizardForm.BackButton.Left;
  CancelLeft := WizardForm.CancelButton.Left;

  Back := Picture('welcome', 0, 0);
  GoBtn := Picture('go', GO_L, GO_T);
  GoBtn.Cursor := crHandPoint;
  GoBtn.OnClick := @GoClick;
  Fill := Picture('fill', TRACK_L, TRACK_T);
  FillFull := Fill.Width;
  Fill.Width := 0;
  PlayBtn := Picture('play', PLAY_L, PLAY_T);
  PlayBtn.Cursor := crHandPoint;
  PlayBtn.OnClick := @PlayClick;
  LaterBtn := Picture('later', LATER_L, LATER_T);
  LaterBtn.Cursor := crHandPoint;
  LaterBtn.OnClick := @LaterClick;
  CloseBtn := Picture('close', CLOSE_L, CLOSE_T);
  CloseBtn.Cursor := crHandPoint;
  CloseBtn.OnClick := @CloseClick;

  Percent := TLabel.Create(WizardForm);
  Percent.Parent := WizardForm;
  Percent.Transparent := True;
  Percent.AutoSize := False;
  Percent.Alignment := taCenter;
  Percent.Left := S(TRACK_L);
  Percent.Top := S(TRACK_B + 8);
  Percent.Width := S(TRACK_R - TRACK_L);
  Percent.Height := S(20);
  Percent.Font.Name := 'Segoe UI';
  Percent.Font.Size := 9;
  Percent.Font.Color := BRASS;
  Percent.Caption := '';

  PlaceTimer := SetTimer(0, 0, 60, CreateCallback(@PlaceTick));
  if ExpandConstant('{param:SHOTS|0}') = '1' then
    ShotTimer := SetTimer(0, 0, 2500, CreateCallback(@ShotTick));
end;

procedure CurPageChanged(CurPageID: Integer);
var
  Ours: Boolean;
begin
  Ours := (CurPageID = wpWelcome) or (CurPageID = wpInstalling) or (CurPageID = wpFinished);
  StockVisible(not Ours);
  Back.Visible := Ours;
  GoBtn.Visible := CurPageID = wpWelcome;
  Fill.Visible := CurPageID = wpInstalling;
  Percent.Visible := CurPageID = wpInstalling;
  PlayBtn.Visible := CurPageID = wpFinished;
  LaterBtn.Visible := CurPageID = wpFinished;
  CloseBtn.Visible := Ours and (CurPageID <> wpInstalling);
  PlaceAll;
  if CurPageID = wpWelcome then Back.Bitmap.LoadFromFile(ArtPath('welcome'));
  if CurPageID = wpInstalling then Back.Bitmap.LoadFromFile(ArtPath('install'));
  if CurPageID = wpFinished then begin
    Back.Bitmap.LoadFromFile(ArtPath('done'));
    { «العب هسه» opens the game; «بعدين» closes without it. }
    if WizardForm.RunList.Items.Count > 0 then WizardForm.RunList.Checked[0] := True;
  end;
end;

procedure CurInstallProgressChanged(CurProgress, MaxProgress: Integer);
var
  Done: Extended;
begin
  if MaxProgress <= 0 then Exit;
  Done := CurProgress / MaxProgress;
  if Done > 1 then Done := 1;
  Fill.Width := Round(FillFull * Done);
  Percent.Caption := IntToStr(Round(Done * 100)) + '%';
end;

procedure DeinitializeSetup;
begin
  if ShotTimer <> 0 then KillTimer(0, ShotTimer);
  if PlaceTimer <> 0 then KillTimer(0, PlaceTimer);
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
