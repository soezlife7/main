# Schedule List

노션의 Schedule List를 갤럭시 폴드7에서 관리하기 위한 안드로이드 앱입니다. 지금은 앱 뼈대라서 예시 일정만 보이며 노션과 연결되어 있지 않습니다.

- Kotlin, Jetpack Compose, 안드로이드 12(API 31) 이상
- 접은 화면은 목록과 상세를 한 화면씩, 펼친 화면은 나란히 보여줍니다.
- 한 주는 일요일에 시작하고, 마지막 날이 지난 미완료 일정은 지연으로 봅니다.

## APK 받기

푸시할 때마다 GitHub Actions의 **Android** 작업이 APK를 만듭니다. 성공한 실행 화면 아래 Artifacts에서 `schedule-list-apk`를 받아 압축을 풀면 `app-debug.apk`가 있습니다.

지금은 빌드마다 서명이 달라서, 새 APK를 설치하려면 이전 앱을 먼저 지워야 합니다.

## 직접 빌드하기

JDK 17 이상과 Android SDK가 필요합니다.

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## 공개 저장소 주의

노션 토큰, 실제 일정, 사업 이름을 코드, 테스트, 스크린샷에 넣지 않습니다.
