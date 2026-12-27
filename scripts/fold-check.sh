#!/usr/bin/env bash
# 에뮬레이터 화면을 폴드7의 접은 크기와 펼친 크기로 바꾸며 앱이 열려 있는지 확인하고 화면을 저장한다.
# 화면 배율 420은 추정값이다. 실제 폴드7의 배율은 휴대폰 설정에 따라 다르다.
set -euo pipefail

apk=$1
out=$2
app=io.github.soezlife7.schedulelist
mkdir -p "$out"

check() {
  sleep 5
  adb exec-out screencap -p > "$out/$1.png"
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null
  adb exec-out cat /sdcard/ui.xml > "$out/$1.xml"
  grep -q "$2" "$out/$1.xml" || { echo "$1: '$2' 문구가 화면에 없습니다"; adb logcat -d -b crash; exit 1; }
}

adb install -r "$apk"
adb shell wm density 420

adb shell wm size 1080x2520
adb shell am start -W -n "$app/.MainActivity"
check folded "예시: 도서관 책 반납"
pid=$(adb shell pidof "$app")

adb shell wm size 1968x2184
check unfolded "왼쪽에서 일정을 고르면"

# 화면을 펼치는 동안 앱이 죽었다가 다시 열리지 않았는지 본다.
test "$pid" = "$(adb shell pidof "$app")"
