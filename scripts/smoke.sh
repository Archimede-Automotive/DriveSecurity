#!/usr/bin/env bash
set -euo pipefail
adb install -r app/build/outputs/apk/debug/app-debug.apk
for size in 768x1024 768x816; do
  adb shell wm size "$size"
  adb shell wm density 160
  adb shell am force-stop com.archimede.drivesecurity
  adb shell am start -W -n com.archimede.drivesecurity/.MainActivity | tee "$RUNNER_TEMP/launch.txt"
  grep -q 'Status: ok' "$RUNNER_TEMP/launch.txt"
  sleep 3
  adb shell pidof com.archimede.drivesecurity
done
adb shell wm size reset
adb shell wm density reset
