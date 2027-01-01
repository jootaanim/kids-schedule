# 초간단아이스케쥴 (Simple Kids Schedule)

아이들 하루 일정을 **병렬 시간표**로 한눈에 보여 주는 안드로이드 앱입니다.
요일 아래에 아이 컬럼을 나란히 두고, 학교·학원·화상수업·예체능 일정과 **셔틀 승차·하차 시간**을
파스텔 블록으로 정리합니다. 지금 이 시각이 어디쯤인지 **빨간 가로줄**이 1분마다 알려 줘요.

- 패키지명: `com.jootaanim.kidsschedule`
- 버전: `1.0.9` (versionCode 10) — 인앱 결제 없는 **광고 전용**
- 변경(v1.0.9): **규칙 14 — 설정 맨 위(첫 카드)에 `앱 공유하기`·`개발자의 다른 앱 보기` 추가** · `앱 공유하기`는 시스템 공유 시트(`ACTION_SEND`, `text/plain`)로 앱 이름·간단 소개·Play 스토어 링크(`https://play.google.com/store/apps/details?id=com.jootaanim.kidsschedule`)를 공유 · `개발자의 다른 앱 보기`는 `ACTION_VIEW`로 개발자 페이지(`https://jootaanim.github.io/`)를 열기 · 둘 다 `ActivityNotFoundException` 안전 처리(안내 메시지) · 새 문자열 10개 언어 반영, 기존 기능(v1.0.8 드래그·카테고리 색상·글씨 자동 맞춤·요일 탭·위젯) 그대로 유지
- 이전 변경(v1.0.8): ① **시간표 블록 길게 눌러 드래그 이동** — 15분 단위 스냅, 표시 범위 클램프, 길이 유지, 셔틀 승차·하차 동반 이동(하루 범위 밖이면 클램프 안내), 드래그 중 반투명 미리보기·목표 칸 하이라이트·이동 시각 칩, `오늘·월·화·수~금·토·일·전체` 모든 보기 지원 ② **카테고리 색상 변경** — 기본 5종·커스텀 모두 팔레트 10색(기존 5색 + 로즈·바이올렛·틸·스카이·라임)에서 선택, 현재 색 체크(✓), 블록·범례·편집기 칩·설정 목록·위젯에 즉시 반영 ③ **블록 글씨 자동 맞춤(5.5~22sp)** — 블록 안쪽 폭·높이를 넘지 않는 범위에서 제목을 최대한 크게(넓은 `오늘`·`월·화`·`토·일` 칸은 15~22sp, 좁은 `수~금`·`전체`는 5.5sp까지), 시간·승차/하차는 비례 크기 ④ **현재 요일 기준 기본 탭** — 앱 첫 화면이 오늘 요일이 포함된 요일 묶음 탭(월·화 / 수~금 / 토·일, 커스텀 탭 우선) ⑤ **요일 탭 커스텀 설정** — 설정 `시간표 탭 설정`에서 요일 묶음 탭 추가·수정·삭제·이름 변경(비우면 `월·수·금` 자동 요약), `오늘`·`전체` 탭 표시 토글, 6탭 이상은 가로 스크롤 ⑥ **홈 화면 위젯** — 오늘 날짜·요일·아이 이름·일정 목록(시간·제목·아이·메모·카테고리 색상 바)·빈 안내·새로고침(↻)·앱 열기, 4×2 리사이즈, 앱에서 일정·카테고리 색 변경 시 즉시 갱신. 새 문자열 10개 언어 반영, `v1.0.7` 커스텀 카테고리 기능 유지
- 최소 지원: Android 8.0 (API 26) / targetSdk 36
- 언어: 한국어·영어·일본어·중국어 번체·스페인어·포르투갈어(브라질)·독일어·프랑스어·인도네시아어·베트남어 (10개 언어 + 영어 폴백)
- 광고: 하단 **Google AdMob 배너** (앱 ID `ca-app-pub-4656291081553950~5590285598` · `banner_main` `ca-app-pub-4656291081553950/7641733861` / 디버그 빌드는 Google 공식 테스트 ID)
- 저장: 모든 일정·아이·설정은 **기기 내부(SharedPreferences)에만 저장** — 계정·로그인·서버 없음

## 주요 기능

### 1) 병렬 시간표 그리드 (메인 화면)
- 상단: 앱 제목 + 공유 버튼, 주간 기간(`12/28 ~ 1/3`) + `‹` `이번 주` `›` 이동, 세그먼트 탭 **오늘 / 월·화 / 수~금 / 토·일 / 전체** (5개, 360dp 한 줄·자동 글씨 축소)
- 보기별 배치 — 모든 보기가 **카드 한 장에 옆으로 나란히** 그려지고 가로 스크롤이 없습니다
  - `오늘` 1일 · `월·화` 2일(월·화) · `수~금` 3일(수·목·금 균등 폭, 기존 글씨 크기 유지) · `토·일` 2일(토·일, `월·화`와 같은 2요일 단일 카드 레이아웃)
  - `전체` **월~일 7요일 전부** — 360dp 폰 폭에서도 7열이 한 화면에 다 들어오도록 컴팩트 모드: 시간축 거터 24dp, 헤더 글씨 7.5sp, 일정 블록 제목 자동 축소(8.5→5.5sp, 고아 줄 피하는 줄바꿈), 시간은 시작 시각만(`1:00`) 표시, 승차·하차는 최대 4줄로 접어 표시. 오늘 요일은 인디고 배경으로 구분(배지 생략)
- 시간축: 기본 **13:00 ~ 21:30**(30분 단위 17칸), 설정에서 시작·종료 시각 변경(예: `08:00 ~ 22:00`)
- 요일 헤더: 오늘 요일은 인디고 강조 + `오늘` 배지 + 날짜, 다른 요일은 요일별 파스텔 헤더 (`수~금`은 요일 전체 이름, `전체`는 짧은 요일 이름 + 날짜)
- 아이 컬럼 헤더: 아바타 색 점 + 이름 (기본 이름: 한국어 `첫째/둘째/셋째/넷째`, 영어 `Kid 1~4` …)
- 일정 블록: 카테고리별 파스텔 배경 + 제목 + 시간(`2:10~3:30`, 범위 밖으로 잘리면 `~3:30`) + **승차/하차**(`승차 5:30 · 하차 7:15`)
- 하단 범례: 기본 5종 + 사용자가 추가한 카테고리 색상 안내 겸 **표시·숨김 필터**(탭하면 해당 카테고리 블록을 숨김)
- **현재 시간 빨간 가로줄**: `오늘`·`월·화`·`수~금`·`토·일`·`전체` 모든 보기에서 **오늘 요일 그룹 위에만**(예: `토·일` 탭에서는 오늘이 토요일·일요일일 때만) `#FF3B30` 2dp 가로줄 + 왼쪽 끝 빨간 점. 1분마다 자동 갱신(`Handler` 주기 타이머), `onResume` 즉시 갱신, 표시 범위(13:00~21:30)를 벗어나면 숨김. 시각은 `AppClock`(주입 가능한 시간 공급자)만 본다.

### 2) 일정 추가·편집·삭제 (로컬 저장)
- 빈 칸 탭 → 그 아이·날짜·시각이 미리 채워진 **일정 추가** 다이얼로그(시작 = 누른 칸, 종료 = +1시간)
- 일정 블록 탭 → **일정 수정** · 삭제
- 입력: 일정명, 아이, 카테고리(기본 5종 + 커스텀 카테고리 + `+ 추가` 칩 → 이름·색을 골라 즉시 추가·선택), 반복(매주 요일 반복 / 특정 날짜만), 시작·종료 시간, 승차·하차 시간(선택), 메모

### 3) 공유 / 이미지 저장
- 상단 **공유** → 현재 보기(오늘·월·화·수~금·토·일·전체)를 1080px 폭의 PNG 로 렌더한 미리보기 + `공유하기` / `이미지로 저장`
- 공유는 `FileProvider`(`cache/share/`)로 `ACTION_SEND`(image/png), 저장은 Android 10+ 에서 권한 없이 `Pictures/KidsSchedule` 에 저장

### 4) 설정 화면
- 아이 관리(1~4명): 추가, 이름 변경, 색상 순환(8색 팔레트), 삭제(그 아이 일정도 함께 삭제)
- 시간표 표시 범위(시작·종료 시각, 30분 단위 스냅, 최소 2시간 범위)
- **토·일 표시 스위치**(기본 ON): 끄면 상단 `토·일` 탭과 `전체` 탭의 토·일 컬럼이 숨겨지고 상단 탭이 4개(`오늘 | 월·화 | 수~금 | 전체`)로 바뀜
- 카테고리: 기본 5종 이름 변경(기본값 복원 가능), **`+ 카테고리 추가`**(이름 + 팔레트 5색 선택, 빈 이름·중복 거부), 커스텀 카테고리 이름 변경·삭제(삭제 시 그 카테고리 일정은 기타 일정으로 이동)
- 앱 언어 선택(시스템 기본 + 10개 언어, `attachBaseContext` 로 즉시 적용)
- 데이터 초기화 / 샘플 데이터 다시 채우기
- 개인정보처리방침 링크(`https://jootaanim.github.io/kids-schedule/privacy-policy.html`), 버전, 로컬 저장·AdMob 고지

## 화면·레이아웃 구조 (광고 비겹침 3단)
```
root_column (세로 LinearLayout)
├─ page_host   (weight = 1, FrameLayout)   ← ScrollView 본문 (헤더·그리드·범례·힌트)
├─ banner_slot (wrap, 기본 GONE)            ← AdMob 적응형 배너. 로드 성공 시에만 VISIBLE, 실패 시 GONE
└─ tab_bar     (56dp, 고정)                 ← 시간표 / 설정
```
배너가 떠 있으면 본문이 그만큼 줄어들고, 닫혀 있으면(GONE) 높이 0이라 빈 공간이 없습니다. 어떤 상태에서도 배너·탭바가 본문을 가리지 않습니다(테스트로 단언).

## 소스 구조
```
app/src/main/java/com/jootaanim/kidsschedule/
  MainActivity.kt        진입 Activity, 3단 레이아웃, 세그먼트/주 이동, 시계 티커, 공유·저장, 설정 동작, AdMob
  ScheduleScreen.kt      메인 시간표 화면 빌더 (헤더·세그먼트·그리드·범례·힌트)
  TimetableGridView.kt   병렬 시간표 그리드 커스텀 뷰 (격자·블록·빨간 현재 시간 줄·탭 히트테스트·접근성·7일 컴팩트 모드)
  CompactBlockText.kt    컴팩트(전체 7요일) 블록 글자 자동 축소·줄바꿈 순수 계산
  BlockAutoFit.kt        일반 블록 글씨 자동 맞춤(5.5~22sp) 순수 계산
  DayTabs.kt             요일 묶음 탭(오늘·기본·커스텀·전체) 계산·라벨
  DragMove.kt            드래그 이동 순수 로직(15분 스냅·클램프·길이 유지·승차/하차 동반 이동)
  ScheduleWidgetProvider.kt  홈 화면 위젯(RemoteViews 렌더·즉시 갱신)
  ShareCardRenderer.kt   시간표 PNG 이미지 렌더러 (1080px)
  EventEditor.kt         일정 추가·편집 다이얼로그
  CategoryEditor.kt      새 카테고리 추가 다이얼로그(이름·팔레트 색) · 카테고리 이름 목록
  SettingsScreen.kt      설정 화면 빌더
  ScheduleModels.kt      Child / Category / ScheduleEvent / ScheduleSettings / KidsScheduleData
  ScheduleLogic.kt       주 계산·일정 필터·레인 배치·현재 시간 줄 계산·데이터 변경 헬퍼
  ScheduleStore.kt       SharedPreferences JSON 저장/불러오기
  SampleData.kt          첫 실행·샘플 데이터 (문자열 리소스로 로컬라이즈)
  Formats.kt             AppLocale(리소스 로케일) · 날짜/시각 표기
  AppClock.kt            주입 가능한 현재 시각 공급자
  Ui.kt                  공용 스타일·FlowLayout
tools/
  gen_strings.py         문자열 리소스 10개 언어 생성기
  gen_assets.py          런처 아이콘(적응형·모노크롬·512) 생성기
  gen_feature.py         피처 그래픽(1024×500) 생성기
  playstore_listings_10lang.py  Play 스토어 등록 문구 10개 언어 생성·검증
docs/                    GitHub Pages (index.html · privacy-policy.html · icon-512.png)
```

## 빌드·테스트
```bash
. /workspace/tools/env.sh
export GRADLE_USER_HOME=/workspace/tools/gradle-home
cd /workspace/tmp/kids-schedule
./gradlew testDebugUnitTest testReleaseUnitTest --no-daemon --offline      # Robolectric API 35
RELEASE_SIGNING_PROPERTIES=/workspace/downloads/kids-schedule-keystore/keystore.properties \
  ./gradlew assembleRelease bundleRelease --no-daemon --offline             # 서명 APK · AAB
```
- 서명 키(공개 저장소에 커밋 금지): `downloads/kids-schedule-keystore/` — 자세한 내용은 그 폴더의 `README.txt`
- CI: `.github/workflows/android.yml` — push/PR 시 debug·release 단위 테스트, Debug APK, Release 빌드 검증

### 테스트 구성 (Robolectric API 35 · debug/release 변형)
- `ScheduleLogicTest` — 주 계산, 30분 칸 수, 반복/특정 날짜 판정, 레인 배치·범위 클리핑, 현재 시간 줄 가시성·비율, 시각 표기, 데이터 변경(아이 1~4명·카테고리 이름·표시 범위)
- `ScheduleStoreTest` — 첫 실행 샘플 시드, JSON 왕복, 손상 JSON 폴백, 카테고리 복원, **커스텀 카테고리(이름·색) 왕복·구버전 JSON 호환·잘못된 커스텀 항목 정리**, 초기화
- `MainActivityTest` — 헤더·기간·세그먼트 전환, 주 이동(오늘 탭 주차 이동 포함), 범례 필터, **빨간 줄 위치·1분 갱신·범위 밖 숨김·오늘 그룹 한정**, 자정 롤오버, 빈 칸 탭→추가, 블록 탭→수정→삭제, 승차·하차, 공유 미리보기·FileProvider 인텐트, **배너 3단 비겹침 레이아웃**
- `RedLineRenderTest` — 실제 픽셀(네이티브 그래픽)로 빨간 줄 두께 2dp·왼쪽 점·다른 요일엔 없음·1분마다 내려감·범위 밖 소멸 확인
- `SettingsTest` — 아이 추가/이름/색상/삭제, 표시 범위, 카테고리 이름, 초기화/샘플, 언어 선택, 개인정보처리방침
- `CustomCategoryLogicTest` — 커스텀 카테고리 순수 로직(추가·공백 정리·팔레트 색·색 대체, 빈 이름·중복·개수 초과 거부, 삭제 시 일정→기타 일정 이동·기본 5종 삭제 불가, 색 매핑) 4건
- `CustomCategoryUiTest` — 설정에서 추가(이름·색)·빈 이름/중복 안내·재시작 유지·범례/필터·이름 변경 검증·삭제(일정 이동), 일정 편집기 `+ 추가` 인라인 추가·칩 선택·블록 렌더 픽셀·공유 PNG 5건
- `BrandingAndLocaleTest` — 10개 언어 문자열 완전성, **브랜드명 0건 단언**, locales_config, 기기·앱 언어별 화면
- `CompactBlockTextTest` — 컴팩트 블록 글씨 자동 축소·줄바꿈 순수 단위 테스트 6건(제목 완전 표시·고아 줄 금지·시간·승차/하차)
- `CompactWeekLayoutTest` — 360dp(1080×1920)·412dp 폰에서 `전체` 7요일 단일 카드·균등 폭·화면 안, `수~금` 3요일 단일 카드, 블록별 글자 완전 표시·렌더 픽셀 확인 7건
- `SatSunAndSegmentTabsLayoutTest` — 360dp 폰에서 세그먼트 탭 5개(오늘·월·화·수~금·토·일·전체)가 한 줄·균등 폭·화면 안에 줄바꿈/잘림 없이 들어오는지(10개 언어 모두), `토·일` 탭이 `월·화`와 같은 2요일 단일 카드로 토·일을 보여 주고 빈 칸 탭·블록·렌더 픽셀이 맞는지 4건
- `WeekendVisibilityTest` — 토·일 표시 기본 ON(5탭·전체 7요일·스위치 ON), OFF 시 `토·일` 탭 숨김·4탭 360dp 균등 배치(10개 언어)·`전체` 월~금 5요일 컴팩트 카드·영구 저장, `토·일` 탭 선택 중 OFF → `오늘` 이동, 오늘이 토요일이어도 정상 동작(오늘 탭은 토요일 그대로, 전체엔 빨간 줄 없음), 다시 ON 원복 8건
- `BlockAutoFitTest` — 블록 글씨 자동 맞춤 순수 검증(넓은 칸 > 좁은 칸, 최대 22sp·하한 5.5sp, 모든 배치의 높이·너비 경계, 말줄임, 승차/하차 표시)
- `DragMoveTest` — 드래그 이동 순수 검증(15분 스냅·범위 클램프·길이 유지, 요일/날짜 변경, 반복 요일 처리, 승차/하차 동반 이동·클램프 플래그, moveTo)
- `TimetableDragUiTest` — 롱프레스 드래그 UI(오늘·월·화·수~금·전체 탭 이동·스냅·저장·다시 그리기, 부모 가로채기 차단, 짧은 탭·스크롤·취소 충돌 방지)
- `AutoFitLayoutTest` — 오늘/수~금/전체 탭 글씨 자동 맞춤 화면 검증 + 배너 표시/숨김 비겹침
- `CategoryColorTest` — 카테고리 색상 변경(팔레트 10색, 기본·커스텀, 즉시 반영·영속 저장·편집기 칩·블록 픽셀)
- `DayTabsTest` — 오늘 요일 기본 탭 매칭·폴백, 요일 탭 추가/수정/삭제·영속 저장·구버전 호환, 오늘/전체 토글, 주말 필터, 6탭 이상 가로 스크롤, 새 문자열 10개 언어
- `WidgetTest` — 홈 위젯 RemoteViews inflate·바인딩·빈 안내·높이별 줄 수·색상 바·즉시 갱신·미리보기 PNG
- `ScreenshotRenderTest` — 1080×1920 스크린샷(오늘·월·화·수~금·토·일·전체·설정+다이얼로그 + v1.0.8 기본 탭·드래그 미리보기/이동 후·카테고리 색상 다이얼로그/변경·자동 맞춤·요일 탭 설정/커스텀 탭) 렌더: `downloads/kids-schedule-store-v1.0.8/` (+ `32_widget_preview.png`)
- `ShareAndMoreAppsTest` — 규칙 14: 설정 맨 위 첫 카드·`앱 공유하기`(ACTION_SEND text/plain 앱 이름·소개·Play 스토어 링크)·`개발자의 다른 앱 보기`(ACTION_VIEW 개발자 페이지)·ActivityNotFoundException 안전 안내 메시지·10개 언어 문자열·금지어/BILLING 0건

## 개인정보·문의
- 개인정보처리방침: https://jootaanim.github.io/kids-schedule/privacy-policy.html
- 문의: psdus0331@gmail.com
