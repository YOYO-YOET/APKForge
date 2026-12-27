@echo off
setlocal
cd /d "%~dp0"
if not exist "runtime\python.exe" (
  echo This launcher requires the Windows portable package.
  pause
  exit /b 1
)
"runtime\python.exe" -B "windows_sandbox.py" "%~f1"
pause
