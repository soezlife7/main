# Schedule List

노션의 Schedule List를 갤럭시 폴드7에서 관리하기 위한 안드로이드 앱입니다. 노션을 연결하기 전에는 예시 일정을 보여줍니다.

- Kotlin, Jetpack Compose, 안드로이드 12(API 31) 이상
- 이번 주, 지연, 날짜 없음 탭으로 나누고, 이번 주 이후 일정은 이번 주 탭 아래쪽에 모읍니다.
- 접은 화면은 목록과 상세를 한 화면씩, 펼친 화면은 나란히 보여줍니다.
- 한 주는 일요일에 시작하고, 마지막 날이 지난 미완료 일정은 지연으로 봅니다.

## 노션 연결

1. [노션 개발자 페이지](https://app.notion.com/developers/connections)에서 API 토큰 방식의 연결을 만들고, 콘텐츠 읽기, 수정, 추가 권한을 켭니다.
2. 노션의 일정 페이지에서 ••• 메뉴의 연결에 방금 만든 연결을 추가합니다.
3. 앱 오른쪽 위 연결 버튼을 누르고 토큰을 붙여 넣습니다.

토큰은 Android Keystore 키로 암호화해 휴대폰에만 저장합니다. 데이터베이스는 속성 이름과 유형(할 일: 제목, 완료: 체크박스, 상태: 상태, 일정: 날짜)으로 찾습니다. 체크하면 완료와 상태를 한 요청으로 함께 바꿉니다. 상세 화면에서 상태와 우선순위를 바꿀 수 있고, 사업, 단계, 담당, 메모는 보기만 합니다. 인터넷이 끊겨 있으면 변경을 휴대폰에 두었다가 연결되면 보냅니다. 노션에서 바꾼 내용은 앱을 열 때, 새로고침할 때, 그리고 약 30분마다 받아옵니다.

## APK 받기

푸시할 때마다 GitHub Actions의 **Android** 작업이 APK를 만들고, 테스트를 통과하면 [Releases](https://github.com/soezlife7/main/releases)에 올립니다. 로그인하지 않아도 휴대폰에서 `schedule-list.apk`를 받을 수 있습니다. 예시 일정으로 찍은 화면은 `screenshots.zip`에 있습니다. 릴리스는 브랜치마다 하나씩이고 항상 최신 빌드로 바뀝니다.

Actions secret `DEBUG_KEYSTORE_BASE64`가 있으면 모든 APK를 같은 키로 서명합니다. 없으면 빌드마다 서명이 달라서, 새 APK를 설치하려면 이전 앱을 먼저 지워야 합니다. 키를 저장소에 올리지 않습니다.

## 직접 빌드하기

JDK 17 이상과 Android SDK가 필요합니다.

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## 글꼴

앱 글꼴은 [IBM Plex Sans KR](https://github.com/IBM/plex) 1.1.0에서 힌팅을 빼고 TTF로 바꾼 것입니다. SIL Open Font License 1.1이 바꾼 글꼴에 원래 이름을 쓰지 못하게 해서 이름을 Schedule Sans KR로 바꿨습니다. 라이선스는 `app/src/main/assets/font-license.txt`에 있습니다.

## 공개 저장소 주의

노션 토큰, 실제 일정, 사업 이름을 코드, 테스트, 스크린샷에 넣지 않습니다.
