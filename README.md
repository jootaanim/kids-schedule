# 초간단아이스케쥴 (Simple Kids Schedule)

아이들 하루 일정을 **병렬 시간표**로 한눈에 보여 주는 안드로이드 앱입니다.
요일 아래에 아이 컬럼을 나란히 두고, 학교·학원·화상수업·예체능 일정과 **셔틀 승차·하차 시간**을
파스텔 블록으로 정리합니다. 지금 이 시각이 어디쯤인지 **빨간 가로줄**이 1분마다 알려 줘요.

- 패키지명: `com.jootaanim.kidsschedule`
- 버전: `1.0.7` (versionCode 8) — 인앱 결제 없는 **광고 전용**
- 변경: **사용자 커스텀 카테고리 추가·삭제**. 기본 5종(학교·방과후 / 공부·학원 / 화상·과외 / 예체능·스포츠 / 기타 일정)은 그대로 두고, 이름을 직접 정해 새 카테고리를 추가할 수 있습니다(기존 파스텔 팔레트 5색 중 색 선택). 진입점은 ① **일정 추가·수정 화면의 카테고리 영역 `+ 추가` 칩**, ② **설정 화면 카테고리 카드의 `+ 카테고리 추가` 버튼**. 빈 이름·중복 이름(대소문자·공백 무시, 기본 카테고리 이름 포함)은 안내와 함께 거부하고 전체 20개까지 추가할 수 있습니다. 추가한 카테고리는 SharedPreferences JSON(`cats` 의 `id`·`name`·`color`)에 저장되어 재시작 후에도 유지되며, 시간표 블록 색·범례·표시/숨김 필터·공유 PNG·편집기 칩에 모두 나타납니다. 커스텀 카테고리는 설정에서 이름 변경·삭제가 가능하고, 삭제하면 그 카테고리의 일정은 **기타 일정**으로 옮겨집니다(기본 5종은 삭제 불가). 10개 언어 `btn_add_category`·`btn_add_category_full`·`dialog_add_category_title`·`cat_name_hint`·`err_category_required`·`err_category_duplicate`·`err_category_limit`·`toast_category_added`·`toast_category_deleted`·`dialog_delete_category_title`·`dialog_delete_category_msg` 추가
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
- `ScreenshotRenderTest` — 1080×1920 스크린샷(오늘·월·화·수~금·토·일·전체·설정+다이얼로그 + v1.0.6 토·일 스위치 ON/OFF·4탭·월~금 5요일 + v1.0.7 커스텀 카테고리 추가 다이얼로그·설정 결과·편집기·시간표 블록) 렌더: `downloads/kids-schedule-store-v1.0.7/`

## 개인정보·문의
- 개인정보처리방침: https://jootaanim.github.io/kids-schedule/privacy-policy.html
- 문의: psdus0331@gmail.com
