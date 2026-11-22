@echo off
setlocal

rem ============================================================
rem Poxiao poster generator launcher
rem Edit API_KEY only, then double click this bat.
rem ============================================================

set "API_KEY=%POXIAO_IMAGE_API_KEY%"
if "%API_KEY%"=="" set "API_KEY=PUT_YOUR_API_KEY_HERE"
set "BASE_URL=https://api.xiaomeihua.cn"
set "API_PATH=/v1/chat/completions"
set "MODEL=gpt-image-2"
rem Some relays reject custom 16:9 sizes. Generate with a common supported size,
rem then the ps1 crops the saved PNG to 16:9 automatically.
set "IMAGE_SIZE=1536x1024"
set "CROP_TO_16_9=1"
set "OUT_DIR=%USERPROFILE%\Desktop\Poxiao-Poster-gpt-image-2-output"

if "%API_KEY%"=="PUT_YOUR_API_KEY_HERE" (
  echo Please edit this bat and set API_KEY first.
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0generate_poxiao_showcase_image2.ps1"

pause
