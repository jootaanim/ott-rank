# 초간단OTT인기순위 (Simple OTT Rank)

넷플릭스·디즈니+·티빙·웨이브·쿠팡플레이·왓챠·Prime Video·Apple TV+·HBO Max의
**국가별(10개국) · OTT별 · 장르별 인기 순위**를 **30분마다** 갱신해 보여 주는 안드로이드 앱입니다.

- 패키지명: `com.jootaanim.ottrank` · 버전 `1.0.7` (`versionCode 8`)
- 화면: ① 실시간 순위(프로그램명 검색 / 현재·1일·1주·1달·1년 / **연도별 과거 순위 `연도 ▾`** / 국가·OTT·장르 필터 / 작품 상세) ② OTT 비교(현재·1일·1주·1달·1년 기준) ③ 장르 트렌드 ④ 설정·정보
- 언어: en(기본), ko, ja, zh-TW, es, pt-BR, de, fr, id, vi (그 외 언어는 영어 폴백)
- 수익화: 무료 + Google AdMob 배너 광고 전용 (앱 내 결제 기능 없음)
- 데이터: [JustWatch 공개 인기 순위](https://www.justwatch.com) + [Netflix 공식 Tudum Top 10](https://www.netflix.com/tudum/top10)

## 정직한 데이터 기준

OTT 플랫폼들은 30분 단위로 갱신되는 공식 **시청률(%)** 을 외부에 공개하지 않습니다.
이 앱은 가짜 퍼센트를 만들지 않고 **인기 순위**와 **트렌드 지수**로 표시합니다.

| 탭 | 내용 | 출처 |
|---|---|---|
| 현재 | 실시간 인기 순위(국가 × OTT × 장르) | JustWatch `popularTitles` |
| 1일 | 24시간 스냅샷 누적 트렌드 지수 | JustWatch 스냅샷(30분마다) |
| 1주 | 7일 누적 트렌드 지수 / **Netflix 공식 주간 Top 10** | JustWatch 스냅샷 / Netflix Tudum |
| 1달 | 30일 누적 트렌드 지수 / **Netflix 공식 4주 누적** | JustWatch 스냅샷 / Netflix Tudum |
| 1년 | 365일 누적 트렌드 지수 / **Netflix 공식 52주 누적** | JustWatch 스냅샷 / Netflix Tudum |
| 연도 ▾ (2027년·2028년…) | 그 해 1월 1일~12월 31일 연간 누적 트렌드 지수(해가 바뀌어도 다시 조회) | JustWatch 스냅샷 연도별 합산 |

- OTT=Netflix + 장르=전체 + 1주/1달/1년 조합이면 Netflix 공식 Tudum Top 10(주간 조회수·시청시간·국가별 Top 10)을 보여 줍니다.
- 누적 스냅샷이 아직 부족한 기간에는 눈에 띄는 연한 블루 배너(**"수집 N일차 · 데이터 누적 중 (n/M일)"**)와 원탭 **`Netflix 공식 보기`** 버튼을 함께 표시합니다(Netflix 공식 Top 10 조합에서는 배너 대신 공식 주간 안내만 보입니다).
- Netflix 공식 Top 10 항목에도 JustWatch 에서 매칭한 포스터 URL(`poster`)을 채워 보여 줍니다(`s332/*.jpg` · HTTP 200 image/jpeg).

## 수집기 (`tools/collect.py`)

```
python3 tools/test_collect.py        # 단위 테스트 32개
python3 tools/collect.py             # 1회 수집 (Netflix TSV 는 하루 1회만 내려받아 캐시)
python3 tools/collect.py --force-netflix
```

- `docs/data/rankings.json` — 앱이 30분마다 내려받는 최신 데이터(국가 TOP 100·OTT별 TOP 100·장르 보강 포함)
- `docs/data/history/daily/YYYY-MM-DD.json` — 하루 단위 누적 스냅샷(30분 실행마다 갱신)
- `docs/data/history/yearly/{YYYY}.json` — **연도별 연간 누적 순위 아카이브(v1.0.7)** — 국가×OTT×장르 최대 100, `periods["year"]` 모양
- `docs/data/history/yearly/index.json` — 아카이브가 있는 연도 목록(`years`, 최신순) + 연도별 기록 일수(`meta`) — 앱이 `연도 ▾` 드롭다운에 보여 주는 목록
- `docs/data/history/last_run.json` — 직전 실행 순위(▲/▼/NEW 변동 계산)
- `docs/data/netflix_official.json` — Netflix Tudum 최신 주간 파싱 캐시(하루 1회 갱신)
- `docs/data/poster_cache.json` — Netflix Top 10 제목 → JustWatch 포스터 매칭 검색 캐시
- `app/src/main/assets/seed_rankings.json` — 오프라인 초기 데이터(최신 rankings.json 사본)

### 수집 범위

- **국가(10)**: KR · US · JP · GB · DE · FR · BR · TW · ID · CA
  - JustWatch 베트남(VN)은 주요 OTT 패키지가 없어(6개 소규모 패키지뿐) 캐나다(CA)로 대체했습니다.
- **OTT(9)**: Netflix(`nfx`), Disney+(`dnp`), TVING(`tvk`), wavve(`wav`), Coupang Play(`cou`), Watcha(`wac`), Prime Video(`prv`/`amp`), Apple TV+(`atp`), HBO Max(`mxx`/`mxu`)
  - 나라마다 JustWatch 가 실제로 제공하는 패키지만 수집합니다(예: TVING·wavve·Coupang Play·Watcha 는 한국 / HBO Max 는 한국 제외 등).
- **장르(12)**: 드라마(`drm`) · 액션·어드벤처(`act`) · 코미디(`cmy`) · 미스터리·스릴러(`trl`) · 로맨스(`rma`) · SF(`scf`) · 애니메이션(`ani`) · 다큐멘터리(`doc`) · 범죄(`crm`) · 판타지(`fnt`) · 예능·리얼리티(`rly`) · 역사(`hst`)
  - 앱의 장르 필터에는 '전체 · 영화 · 시리즈'도 포함됩니다.
- **수집 수(v1.0.3)**: 국가 전체 `OVERALL_LIMIT = 100`, OTT별 `PLATFORM_LIMIT = 100` (JustWatch `first` 최대 100)
  - 목록에 100개가 안 되는 장르는 `current[국가].byGenre[OTT][장르]` 에 그 장르의 JustWatch 상위 100개(`genres:[장르코드]`)를 따로 모아 **장르마다 최소 100개**(`GENRE_MIN_TITLES = 100` · `GENRE_TOP_LIMIT = 100`)가 보이게 합니다. 기존 Top 100 순위 목록은 그대로 둡니다.
  - 장르 보강은 장르마다 따로 요청하지 않고 GraphQL alias 로 한 요청에 묶어 조회합니다(요청 수 절약). 다만 JustWatch GraphQL 은 한 요청의 complexity 합이 350,000 을 넘으면 거부하므로(실측: alias 1개·first 50 = 12,650 → 27개 341,550 통과 · 28개 354,200 거부. first 100 이면 alias 1개 = 25,300 → 13개(edges 1,300) 328,900 통과 · 14개 354,200 거부) 한 요청에 first×alias 합 1,350 이하(100개면 alias 13개씩)로 묶습니다(`genre_batch_size()`). 카탈로그 자체가 100개 미만인 OTT(예: 한국 쿠팡플레이 13개)는 있는 만큼만 수집합니다.
  - 기간 누적(`1일`·`1주`·`1달`·`1년`) 목록도 `PERIOD_TOP = 100` — 일별 스냅샷(`history/daily/YYYY-MM-DD.json`)에 각 목록 상위 100개를 누적(1위=30점 … 100위=1점 선형 배점)하고, 기간별 집계에서 평균 점수 상위 100개까지 저장합니다.
- **기간별 장르 목록(v1.0.4)**: 한국(KR)은 **모든 OTT**(전체 + 개별 OTT)에서 기간 탭(`1일`·`1주`·`1달`·`1년`)의 장르를 고르면 그 장르의 상위 100개(OTT 카탈로그가 작으면 그 최대)를 보여 줍니다. 일별 스냅샷에 `current.KR.byGenre[OTT][장르]` 상위 100개를 함께 누적(전체=`bg:<장르>` · 개별 OTT=`bg:<OTT>:<장르>`)하고, `periods[기간].KR.byGenre[OTT].<장르>` 로 저장합니다(파일 크기를 생각해 KR 만 수집). 다른 국가는 기존 기간 목록을 장르로 걸러 보여 줍니다.
- **순위 100 표시(v1.0.4)**: 세 자리 순위(`100`)가 두 줄로 접히거나 잘리지 않게 40dp 순위 슬롯 + 한 줄 고정 + 글자 자동 축소(9~15sp)로 표시합니다.
- **설정 탭 제일 상단(v1.0.4 · 규칙 14)**: `앱 공유하기`(ACTION_SEND · text/plain · 플레이스토어 링크)와 `개발자의 다른 앱 보기`(ACTION_VIEW · https://jootaanim.github.io/)를 설정 탭 첫 카드에 둡니다(10개 언어).
- **장르 트렌드(v1.0.5)**: 선택한 목록(전체 TOP 100 등) 안에서 장르 태그가 붙은 **작품 수와 비중(%)을 내림차순**으로 비교합니다(예: 드라마 72개 (72%) … 예능·리얼리티 5개 (5%)). 오른쪽 숫자는 한 줄 고정(`maxLines=1`, 84dp, 9~12sp 자동 축소)으로 `10 / 0` 줄바꿈이 생기지 않습니다. 장르별 인기 Top 3 도 같은 TOP 목록 안 작품으로 보여 줍니다.
- **하단 탭바(v1.0.5)**: 네 탭에 벡터 아이콘(트로피 · 비교 화살표 · 파이 차트 · 톱니)을 얹고 글자를 13.5sp 로 키웠습니다. 선택한 탭은 강조 알약 배경 + 강조색 아이콘·굵은 글씨로 표시하며, 360dp 폭에서 10개 언어 탭 이름이 모두 한 줄로 잘리지 않게 글자 폭을 재어 조절합니다.
- **홈 상단(v1.0.5 · 규칙 15)**: 우측 상단 `i` 버튼과 `문의` 버튼을 모두 없앴습니다. 문의·앱 정보·공유·개발자의 다른 앱 보기는 `설정` 탭에만 둡니다.
- **규칙 13(v1.0.5)**: `MobileAds.initialize(...)` 직전에 `RequestConfiguration.setMaxAdContentRating(MAX_AD_CONTENT_RATING_G)` 로 18세 이상 성인 광고를 차단합니다(`AdSafety.configureThenInitialize`).
- **OTT 비교 기간 선택(v1.0.6)**: `OTT 비교` 탭의 국가 선택 바로 아래에 기간 칩(`현재`·`1일`·`1주`·`1달`·`1년`)을 두고, 부제에 기준을 `업데이트 … · 🇰🇷 대한민국 · 현재/1일/1주/1달/1년` 으로 표시합니다. 두 섹션(`OTT별 1~3위` · `국가별 1위 비교`) 모두 `현재`는 `current`, 기간은 `periods[기간]` 에서 읽으며, 기간 상태는 실시간 순위·장르 트렌드 탭과 공유해 탭을 옮겨도 유지됩니다. 누적 중(partial)인 기간에는 `수집 N일차 — n/M일 누적 중` 안내를, 그 기간 데이터가 없는 국가에는 `이 기간에는 아직 순위 데이터가 없어요` 안내를 보여 줍니다. 부제는 360dp 폭에서 10개 언어 모두 한 줄(9~12sp 자동 축소)로 잘리지 않습니다.
- **규칙 16(v1.0.6)**: 설정 탭 헤더의 회색 부제(`앱 설정`)를 없앴습니다(제목만 표시). `앱 공유하기`·`개발자의 다른 앱 보기` 등 제목만으로 알 수 있는 항목에는 부제를 두지 않고, `기본 국가`·데이터 안내·AdMob 안내처럼 꼭 필요한 설명만 유지합니다.
- **연도별 과거 순위(v1.0.7)**: ① 서버 수집기가 `history/daily/YYYY-MM-DD.json` 스냅샷을 **연도별로 합산**해 `history/yearly/{YYYY}.json`(연간 누적 TOP 100 — 국가 × OTT 전체+개별 OTT × 장르)과 `history/yearly/index.json`(연도 목록·기록 일수)을 만들고, `rankings.json` 에는 목록·일수(`archiveYears`·`archiveMeta`)만 작게 넣습니다(본문은 불리지 않음 · 해가 바뀌면 2027·2028…이 자동으로 쌓임 · daily 가 지워진 지난해는 기존 아카이브 파일 유지). ② 앱 실시간 순위 탭의 기간 칩 줄 **오른쪽 끝**에 컴팩트한 **`연도 ▾`** 드롭다운 버튼을 같은 줄에 둡니다(추가 행 없음 · 기간 칩이 360dp 폭에서 연도 버튼과 함께 한 줄로 다 보임). ③ 누르면 **아래로 펼쳐지는 목록**에 `현재 (실시간·기간)` + 아카이브 연도(`2027년`·`2028년` … 최신순, 연도별 `N일 기록`)가 나오고 골라서 선택합니다. ④ 연도를 고르면 그 해의 `history/yearly/{YYYY}.json` 을 그때만 내려받아(메모리·디스크 캐시 · 불러오는 중/실패+다시 시도 카드) **`2027년 연간 누적 순위 · N일 기록`** 부제(기록 기간 `2027-01-01 ~ 2027-01-02 · 누적 중`)와 연간 TOP 100 목록을 보여 줍니다 — 국가·OTT·장르 필터와 검색도 그 해의 연간 목록 기준. ⑤ 연도 선택 중에는 기간 칩이 흐려지고, 기간 칩을 누르거나 드롭다운의 `현재 (실시간·기간)` 를 고르면 실시간 순위로 돌아옵니다. (오프라인에서 올해 연도를 고르면 지금 데이터의 365일 누적이 같은 해 기록이므로 그대로 보여 줍니다.)

## GitHub Actions

- `.github/workflows/android.yml` — debug·release 단위/Robolectric 테스트 + APK/AAB 빌드
- `.github/workflows/collect.yml` — 30분마다(`*/30 * * * *`) 수집 → `docs/data`·seed 커밋. `workflow_dispatch` 로 cron-job.org 에서 불러도 됩니다.

## 개인정보 · 문의

- 개인정보처리방침: https://jootaanim.github.io/ott-rank/privacy-policy.html
- 문의: 운영자 psdus · psdus0331@gmail.com · https://jootaanim.github.io/ott-rank/contact.html
- 앱은 회원가입·계정이 없고, 기본 국가 설정과 데이터 캐시만 기기 안에 저장합니다.
