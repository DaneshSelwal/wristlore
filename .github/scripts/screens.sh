#!/bin/bash
# Opens each screen with sample values on the CI emulator and saves a picture. Never used with a real phone or watch.
set -u
mkdir -p screens
fails=0
adb shell settings put global hide_error_dialogs 1
adb shell settings put system screen_off_timeout 1800000

shot() { # name, package, extras...
  local name=$1 pkg=$2; shift 2
  adb logcat -c
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/.ScreenPreview" "$@" > /dev/null
  sleep 4
  adb exec-out screencap -p > "screens/$name.png"
  if adb logcat -d -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
    echo "::error::$name crashed"; adb logcat -d -s AndroidRuntime:E | head -40; fails=$((fails+1))
  fi
}
opens() { # the real first screen has to come up without a crash
  adb logcat -c
  adb shell am start -W -n "$1/.MainActivity" > /dev/null; sleep 6
  if adb logcat -d -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
    echo "::error::$1 crashed on opening"; adb logcat -d -s AndroidRuntime:E | head -60; fails=$((fails+1))
  else echo "$1 opened"; fi
}

lite=io.github.daneshselwal.wristlorelite
if [ -f apks/wristlore-lite-debug/app-debug.apk ] || find apks/wristlore-lite-debug -name app-debug.apk | grep -q .; then
  adb install -r "$(find apks/wristlore-lite-debug -name app-debug.apk | head -1)"
  opens $lite
  for f in ClaudeSun Nine Fold Hello Nimbus Codex Lagoon Cosmos Alpine Arctic; do shot "lite-$f" $lite --es face $f; done
  for f in ClaudeSun Fold Nimbus Agy Gemini; do shot "lite-$f-night" $lite --es face $f --ez night true; done
  for s in nokey installing problem custom all ask key photos report loading error days watch watchnokey; do shot "lite-$s" $lite --es show $s; done
  shot lite-tint $lite --es show tint --es face Lagoon
  shot lite-weather $lite --es show weather --es face Nimbus
  shot lite-photos-night $lite --es show photos --ez night true
  shot lite-watch-night $lite --es show watch --es face Lagoon --ez night true
  adb shell wm size 720x1280; adb shell wm density 360          # 320 x 569 dp
  shot lite-small $lite --es face Cosmos
  shot lite-small-report $lite --es show days
  adb shell settings put system font_scale 1.5
  shot lite-small-large-text $lite --es face Nimbus
  shot lite-small-large-text-watch $lite --es show watch
  adb shell settings put system font_scale 1.0
  adb shell wm size reset; adb shell wm density reset
else echo "::error::no Lite APK"; fails=$((fails+1)); fi

main=io.github.daneshselwal.cmfcompanion
apk=$(find apks/android-debug -name app-debug.apk 2>/dev/null | head -1)
if [ -n "$apk" ]; then
  adb install -r "$apk"
  opens $main
  if adb shell dumpsys package $main | grep -q ScreenPreview; then
    for s in $(cat .github/scripts/main-screens.txt); do
      shot "main-$s" $main --es show "$s"
    done
    for s in watch health heart sleep notifications; do shot "main-$s-night" $main --es show $s --ez night true; done
    adb shell wm size 720x1280; adb shell wm density 360
    for s in watch health faces alarms; do shot "main-small-$s" $main --es show $s; done
    adb shell settings put system font_scale 1.5
    for s in watch health notifications; do shot "main-small-large-text-$s" $main --es show $s; done
    adb shell settings put system font_scale 1.0
    adb shell wm size reset; adb shell wm density reset
  fi
else echo "::error::no main app APK"; fails=$((fails+1)); fi
exit $((fails > 0))
