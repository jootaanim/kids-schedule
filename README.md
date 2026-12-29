# 초간단아이스케쥴 (Simple Kids Schedule)

아이들 하루 일정을 **병렬 시간표**로 한눈에 보여 주는 안드로이드 앱입니다.
요일 아래에 아이 컬럼을 나란히 두고, 학교·학원·화상수업·예체능 일정과 **셔틀 승차·하차 시간**을
파스텔 블록으로 정리합니다. 지금 이 시각이 어디쯤인지 **빨간 가로줄**이 1분마다 알려 줘요.

> v1.0.2: Google Play Billing을 `7.1.1` → **`8.3.0`**으로 업그레이드했습니다(Play Console의 8.0.0 이상 요구 대응). 8.x API(`QueryProductDetailsResult`, `oneTimePurchaseOfferDetailsList`, `PendingPurchasesParams`, `enableAutoServiceReconnection()`)를 반영했고, v1.0.1의 인앱 결제 **광고 제거**(`remove_ads`, 1회성 영구 · ₩2,900)·구매 복원·즉시 배너 숨김·10개 언어·병렬 시간표·빨간 현재 시간 줄 기능은 그대로입니다.

- 패키지명: `com.jootaanim.kidsschedule`
- 버전: `1.0.2` (versionCode 3)
- 최소 지원: Android 8.0 (API 26) / targetSdk 36
- 언어: 한국어·영어·일본어·중국어 번체·스페인어·포르투갈어(브라질)·독일어·프랑스어·인도네시아어·베트남어 (10개 언어 + 영어 폴백)
- 광고: 하단 **Google AdMob 배너** (앱 ID `ca-app-pub-4656291081553950~5590285598` · `banner_main` `ca-app-pub-4656291081553950/7641733861` / 디버그 빌드는 Google 공식 테스트 ID)
- 저장: 모든 일정·아이·설정은 **기기 내부(SharedPreferences)에만 저장** — 계정·로그인·서버 없음

## 주요 기능

### 1) 병렬 시간표 그리드 (메인 화면)
- 상단: 앱 제목 + 공유 버튼, 주간 기간(`12/28 ~ 1/3`) + `‹` `이번 주` `›` 이동, 세그먼트 탭 **오늘 / 월·화 / 수~금 / 전체**
- 시간축: 기본 **13:00 ~ 21:30**(30분 단위 17칸), 설정에서 시작·종료 시각 변경(예: `08:00 ~ 22:00`)
- 요일 헤더: 오늘 요일은 인디고 강조 + `오늘` 배지 + 날짜, 다른 요일은 요일별 파스텔 헤더
- 아이 컬럼 헤더: 아바타 색 점 + 이름 (기본 이름: 한국어 `첫째/둘째/셋째/넷째`, 영어 `Kid 1~4` …)
- 일정 블록: 카테고리별 파스텔 배경 + 제목 + 시간(`2:10~3:30`, 범위 밖으로 잘리면 `~3:30`) + **승차/하차**(`승차 5:30 · 하차 7:15`)
- 하단 범례: 5개 카테고리 색상 안내 겸 **표시·숨김 필터**(탭하면 해당 카테고리 블록을 숨김)
- **현재 시간 빨간 가로줄**: `오늘`·`월·화`·`수~금`·`전체` 모든 보기에서 **오늘 요일 그룹 위에만** `#FF3B30` 2dp 가로줄 + 왼쪽 끝 빨간 점. 1분마다 자동 갱신(`Handler` 주기 타이머), `onResume` 즉시 갱신, 표시 범위(13:00~21:30)를 벗어나면 숨김. 시각은 `AppClock`(주입 가능한 시간 공급자)만 본다.

### 2) 일정 추가·편집·삭제 (로컬 저장)
- 빈 칸 탭 → 그 아이·날짜·시각이 미리 채워진 **일정 추가** 다이얼로그(시작 = 누른 칸, 종료 = +1시간)
- 일정 블록 탭 → **일정 수정** · 삭제
- 입력: 일정명, 아이, 카테고리(5종 색상), 반복(매주 요일 반복 / 특정 날짜만), 시작·종료 시간, 승차·하차 시간(선택), 메모

### 3) 공유 / 이미지 저장
- 상단 **공유** → 현재 보기(오늘·월·화·수~금·전체)를 1080px 폭의 PNG 로 렌더한 미리보기 + `공유하기` / `이미지로 저장`
- 공유는 `FileProvider`(`cache/share/`)로 `ACTION_SEND`(image/png), 저장은 Android 10+ 에서 권한 없이 `Pictures/KidsSchedule` 에 저장

### 4) 설정 화면
- 아이 관리(1~4명): 추가, 이름 변경, 색상 순환(8색 팔레트), 삭제(그 아이 일정도 함께 삭제)
- 시간표 표시 범위(시작·종료 시각, 30분 단위 스냅, 최소 2시간 범위)
- 카테고리 이름 변경(기본값 복원 가능)
- 앱 언어 선택(시스템 기본 + 10개 언어, `attachBaseContext` 로 즉시 적용)
- 데이터 초기화 / 샘플 데이터 다시 채우기
- **광고 제거(인앱 결제 v1.0.1~v1.0.2)**: 1회성 비소모성 상품 `remove_ads`(기본 표시가 ₩2,900, Play 연결 시 `formattedPrice` 실시간 사용) 구매 버튼 · **구매 복원** 버튼 · 구매 후 `광고 제거 완료 ✓` 배지
- 개인정보처리방침 링크(`https://jootaanim.github.io/kids-schedule/privacy-policy.html`), 버전, 로컬 저장·AdMob 고지

### 5) 광고 제거 인앱 결제 (v1.0.1~v1.0.2)
- Google Play Billing(`billing-ktx:8.3.0`)으로 1회성 영구 `remove_ads` 상품을 구매한다.
- 앱 시작·복귀(`onResume`) 때 `queryPurchasesAsync(INAPP)`로 구매 내역을 자동 복원하고, 승인되지 않은 구매는 `acknowledgePurchase`로 즉시 승인한다.
- 구매가 확인되면 배너 슬롯을 즉시 `GONE`으로 숨기고(본문이 그만큼 넓어져 여백이 바로 복구된다) 재로드를 막으며, `SharedPreferences("billing_prefs")` 캐시로 오프라인·재시작 뒤에도 광고를 숨긴다. 구매 후에는 **`광고 제거 완료 ✓`** 배지를 보여 준다.
- 환불·취소로 Play 구매 내역이 사라진 것이 확인되면 광고를 다시 보여 준다. Play 스토어가 없는 에뮬레이터·Robolectric에서는 크래시 없이 안내 문구로 대체한다.
- 결제 UI는 `res/values/bools.xml`의 `billing_enabled`(스토어용 `true`, 광고 없는 개인용 빌드는 `false`)로 분리한다.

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
  MainActivity.kt        진입 Activity, 3단 레이아웃, 세그먼트/주 이동, 시계 티커, 공유·저장, 설정 동작, AdMob·광고 제거 결제 연동
  AdFreeStore.kt         광고 제거 상태 캐시(SharedPreferences "billing_prefs")
  BillingManager.kt      Google Play Billing 8.3.0 — remove_ads 구매·복원·승인
  ScheduleScreen.kt      메인 시간표 화면 빌더 (헤더·세그먼트·그리드·범례·힌트)
  TimetableGridView.kt   병렬 시간표 그리드 커스텀 뷰 (격자·블록·빨간 현재 시간 줄·탭 히트테스트·접근성)
  ShareCardRenderer.kt   시간표 PNG 이미지 렌더러 (1080px)
  EventEditor.kt         일정 추가·편집 다이얼로그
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
- `ScheduleStoreTest` — 첫 실행 샘플 시드, JSON 왕복, 손상 JSON 폴백, 카테고리 복원, 초기화
- `MainActivityTest` — 헤더·기간·세그먼트 전환, 주 이동, 범례 필터, **빨간 줄 위치·1분 갱신·범위 밖 숨김·오늘 그룹 한정**, 자정 롤오버, 빈 칸 탭→추가, 블록 탭→수정→삭제, 승차·하차, 공유 미리보기·FileProvider 인텐트, **배너 3단 비겹침 레이아웃**
- `RedLineRenderTest` — 실제 픽셀(네이티브 그래픽)로 빨간 줄 두께 2dp·왼쪽 점·다른 요일엔 없음·1분마다 내려감·범위 밖 소멸 확인
- `SettingsTest` — 아이 추가/이름/색상/삭제, 표시 범위, 카테고리 이름, 초기화/샘플, 언어 선택, 개인정보처리방침
- `BillingTest` — `AdFreeStore` 캐시 왕복, Play 미연결 환경 크래시 0건·기본가 ₩2,900·구매 복원 버튼, 구매 시 즉시 배너 숨김·`광고 제거 완료 ✓` 배지·재시작 유지, 환불·자동 복원·대기·취소 상태, 10개 언어 결제 문자열, 금지 브랜드명 0건
- `BrandingAndLocaleTest` — 10개 언어 문자열 완전성, **브랜드명 0건 단언**, locales_config, 기기·앱 언어별 화면
- `ScreenshotRenderTest` — 1080×1920 스크린샷 4장(+추가 다이얼로그)와 광고 제거 전후 2장(`remove-ads`, `ad-removed`) 렌더: `downloads/kids-schedule-store-v1.0.2/screenshots/`

## 개인정보·문의
- 개인정보처리방침: https://jootaanim.github.io/kids-schedule/privacy-policy.html
- 문의: psdus0331@gmail.com
