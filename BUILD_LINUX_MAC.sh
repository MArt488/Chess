#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
python3 tools/prepare_stockfish.py
if command -v gradle >/dev/null 2>&1; then
  gradle :app:assembleDebug
else
  echo 'Install Gradle 8.9 or open this folder in Android Studio and select Build APK.'
  exit 1
fi
printf '\nAPK: app/build/outputs/apk/debug/app-debug.apk\n'
