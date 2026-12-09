; BuildBox Desktop Custom Windows Installer (Inno Setup 6)
#ifndef AppVersion
  #define AppVersion "2.0.0"
#endif

[Setup]
AppId={{8F4B7E3A-2D9C-4B5E-9A1F-6C3D8E7A9B01}
AppName=BuildBox Desktop
AppVersion={#AppVersion}
AppVerName=BuildBox Desktop v{#AppVersion}
AppPublisher=BuildBox
AppPublisherURL=https://github.com/mohmaedeslam00116/BuildBox-Desktop
DefaultDirName={localappdata}\Programs\BuildBox
DefaultGroupName=BuildBox Desktop
AllowNoIcons=yes
PrivilegesRequired=lowest
OutputDir=..\dist-out
OutputBaseFilename=BuildBox-Setup-v{#AppVersion}
SetupIconFile=..\desktop\src\main\resources\buildbox.ico
UninstallDisplayIcon={app}\BuildBox.exe
WizardStyle=modern
WizardImageFile=wizard-banner.bmp
WizardSmallImageFile=wizard-small.bmp
WizardImageStretch=yes
Compression=lzma2/ultra64
SolidCompression=yes
DisableProgramGroupPage=yes

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\desktop\build\compose\binaries\main\app\BuildBox\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\BuildBox Desktop"; Filename: "{app}\BuildBox.exe"
Name: "{group}\Uninstall BuildBox Desktop"; Filename: "{uninstallexe}"
Name: "{autodesktop}\BuildBox Desktop"; Filename: "{app}\BuildBox.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\BuildBox.exe"; Description: "{cm:LaunchProgram,BuildBox Desktop}"; Flags: nowait postinstall skipifsilent
