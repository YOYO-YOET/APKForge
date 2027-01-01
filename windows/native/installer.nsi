Unicode True
!include "MUI2.nsh"
!include "x64.nsh"
!include "LogicLib.nsh"
Name "APK Forge 0.9.3 (x64)"
OutFile "${OUTPUT}"
InstallDir "$LOCALAPPDATA\Programs\APK Forge\0.9.3"
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 16
BrandingText "YOET  •  APK Forge"
VIProductVersion "0.9.3.0"
VIAddVersionKey "ProductName" "APK Forge"
VIAddVersionKey "CompanyName" "YOET"
VIAddVersionKey "FileDescription" "APK Forge Desktop Setup (Windows x64)"
VIAddVersionKey "FileVersion" "0.9.3"
VIAddVersionKey "LegalCopyright" "YOET"
!define MUI_ICON "APKForge.ico"
!define MUI_UNICON "APKForge.ico"
!define MUI_FINISHPAGE_RUN "$INSTDIR\APKForge.exe"
!define MUI_FINISHPAGE_RUN_NOTCHECKED
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "SimpChinese"
!insertmacro MUI_LANGUAGE "English"

Function .onInit
  ${IfNot} ${RunningX64}
    MessageBox MB_ICONSTOP "This app requires Windows x64."
    Abort
  ${EndIf}
FunctionEnd

Section
  SetShellVarContext current
  SetOutPath "$INSTDIR"
  File /r "${PAYLOAD}\*.*"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortCut "$SMPROGRAMS\APK Forge 0.9.3.lnk" "$INSTDIR\APKForge.exe"
  CreateShortCut "$DESKTOP\APK Forge 0.9.3.lnk" "$INSTDIR\APKForge.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093" "DisplayName" "APK Forge 0.9.3 (x64)"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093" "Publisher" "YOET"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093" "DisplayVersion" "0.9.3"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093" "DisplayIcon" "$INSTDIR\APKForge.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd

Section "Uninstall"
  SetShellVarContext current
  Delete "$DESKTOP\APK Forge 0.9.3.lnk"
  Delete "$SMPROGRAMS\APK Forge 0.9.3.lnk"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\APKForge093"
  !include "${REMOVE_LIST}"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
SectionEnd
