#!/usr/bin/env bash
# 에뮬레이터 화면을 폴드7의 접은 크기와 펼친 크기로 바꾸며 앱이 열려 있는지 확인하고 화면을 저장한다.
# 화면 배율 420은 추정값이다. 실제 폴드7의 배율은 휴대폰 설정에 따라 다르다.
set -euo pipefail

apk=$1
out=$2
tests=$3
app=io.github.soezlife7.schedulelist
mkdir -p "$out"

# 에뮬레이터 속도가 매번 다르므로 정해진 시간을 쉬지 않고, 문구가 나올 때까지 최대 60초 기다린다.
check() {
  local deadline=$((SECONDS + 60))
  while true; do
    adb shell "rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml" || true
    adb exec-out cat /sdcard/ui.xml > "$out/$1.xml"
    if grep -q "$2" "$out/$1.xml"; then break; fi
    # 무엇이 화면을 가렸는지 빌드 기록만으로 알 수 있게 남긴다.
    echo "$1: '$2' 문구를 기다리는 중. 지금 화면의 문구:"
    { grep -oE ' text="[^"]+"' "$out/$1.xml" || echo "(없음)"; } | head -20
    if ((SECONDS >= deadline)); then
      adb exec-out screencap -p > "$out/$1.png"
      adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
      adb logcat -d -b crash
      exit 1
    fi
    sleep 2
  done
  adb exec-out screencap -p > "$out/$1.png"
}

# 앞에서 저장한 화면($1)에서 문구($2)가 있는 곳의 가운데를 누른다.
tap() {
  local bounds
  bounds=$(grep -oE "<node [^>]*$2[^>]*>" "$out/$1.xml" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]')
  # shellcheck disable=SC2046
  set -- $(tr -c '0-9\n' ' ' <<< "$bounds")
  adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2))
}

# 느린 에뮬레이터에서 홈 화면 앱의 "응답 없음" 창이 우리 앱을 가리지 않게 한다.
# 우리 앱이 멈추거나 죽으면 아래의 문구와 pid 확인에서 드러난다.
adb shell settings put global hide_error_dialogs 1

adb install -r "$apk"
adb shell wm density 420

adb shell wm size 1080x2520
adb shell am start -W -n "$app/.MainActivity"
check folded "예시: 화분 물 주기"
pid=$(adb shell pidof "$app")

tap folded "예시: 화분 물 주기"
check folded-detail "우선순위"
adb shell input keyevent BACK
check folded-back "새 일정"

adb shell wm size 1968x2184
check unfolded "우선순위"
adb shell cmd uimode night yes
check unfolded-dark "우선순위"
adb shell cmd uimode night no
check unfolded-light "우선순위"

# 위젯의 추가 단추가 여는 화면
adb shell wm size 1080x2520
adb shell am start -W -n "$app/.MainActivity" --ez add true
check folded-add "상태는 할 일로 저장됩니다"
adb shell input keyevent BACK

# 메모 탭
check folded-list "메모 2"
tap folded-list "메모 2"
check folded-memo "예시: 책에서 본 문장"
adb shell wm size 1968x2184
check unfolded-memo "천천히 가도"
adb shell wm size 1080x2520
check folded-memo-again "예시: 책에서 본 문장"
tap folded-memo-again "예시: 책에서 본 문장"
check folded-memo-detail "천천히 가도"
tap folded-memo-detail 'text="삭제"'
check folded-memo-delete "이 메모를 삭제할까요"
adb shell input keyevent BACK
check folded-memo-detail-again 'text="수정"'
tap folded-memo-detail-again 'text="수정"'
check folded-memo-edit "메모 수정"
adb shell am start -W -n "$app/.MainActivity" --ez add_memo true
check folded-memo-add "첫 줄이 노션 메모의 제목"

# 화면을 펼치는 동안 앱이 죽었다가 다시 열리지 않았는지 본다.
test "$pid" = "$(adb shell pidof "$app")"

# 토큰 암호화와 위젯 모양은 안드로이드에서만 확인할 수 있다.
adb install -r "$tests"
adb shell am instrument -w "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/device-tests.txt"
adb pull "/sdcard/Android/data/$app/files/." "$out/" || true
grep -q "^OK (" "$out/device-tests.txt" || { adb logcat -d -b crash; exit 1; }
