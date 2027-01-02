#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
초간단OTT인기순위 — 30분 주기 데이터 수집기

정직한 무료 데이터 소스만 사용한다.
  1) JustWatch 공개 GraphQL API (https://apis.justwatch.com/graphql)
     - 국가 × OTT(패키지)별 인기 순위(popularTitles, POPULAR 정렬)
     - 장르는 제목별 genres(shortName) 로 함께 수집해 앱에서 거른다.
     - OTT 플랫폼들은 공식 30분 단위 '시청률(%)' 을 외부에 공개하지 않으므로
       가짜 %를 만들지 않고 '인기 순위' 로 정직하게 표기한다.
  2) Netflix 공식 Tudum Top 10 TSV
     - https://www.netflix.com/tudum/top10/data/all-weeks-global.tsv
     - https://www.netflix.com/tudum/top10/data/all-weeks-countries.tsv
     - 최신 주간 글로벌 조회수/시청시간, 10개국 주간·4주·52주 누적 순위.

출력:
  docs/data/rankings.json                 앱이 내려받는 최신 데이터
  docs/data/history/daily/YYYY-MM-DD.json 하루 단위 누적 스냅샷(주기 실행마다 갱신)
  docs/data/history/yearly/{YYYY}.json    연도별 연간 누적 순위 아카이브(v1.0.7 — 과거 순위 조회용)
  docs/data/history/yearly/index.json     아카이브가 있는 연도 목록 · 연도별 기록 일수
  docs/data/history/last_run.json         직전 실행 순위(순위 변동 ▲/▼/NEW 계산용)
  app/src/main/assets/seed_rankings.json  오프라인 초기 데이터(최신 rankings.json 사본)

사용:
  python3 tools/collect.py                # 전체 수집 (Netflix TSV 는 하루 1회만 내려받음)
  python3 tools/collect.py --force-netflix
  python3 tools/collect.py --skip-netflix
  python3 tools/collect.py --out docs/data --seed-out app/src/main/assets/seed_rankings.json
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

JW_URL = "https://apis.justwatch.com/graphql"
NF_GLOBAL_URL = "https://www.netflix.com/tudum/top10/data/all-weeks-global.tsv"
NF_COUNTRIES_URL = "https://www.netflix.com/tudum/top10/data/all-weeks-countries.tsv"
UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

# JustWatch 포스터 프로필 — s332(약 48KB, 고해상도) · s166(약 16KB, 축소본). 둘 다 image/jpeg 200 확인.
POSTER_SIZE = "s332"
POSTER_EXT = "jpg"

KST = dt.timezone(dt.timedelta(hours=9))

COUNTRIES = [
    {"code": "KR", "nameEn": "South Korea", "nameKo": "한국", "lang": "ko"},
    {"code": "US", "nameEn": "United States", "nameKo": "미국", "lang": "en"},
    {"code": "JP", "nameEn": "Japan", "nameKo": "일본", "lang": "ja"},
    {"code": "GB", "nameEn": "United Kingdom", "nameKo": "영국", "lang": "en"},
    {"code": "DE", "nameEn": "Germany", "nameKo": "독일", "lang": "de"},
    {"code": "FR", "nameEn": "France", "nameKo": "프랑스", "lang": "fr"},
    {"code": "BR", "nameEn": "Brazil", "nameKo": "브라질", "lang": "pt"},
    {"code": "TW", "nameEn": "Taiwan", "nameKo": "대만", "lang": "zh"},
    {"code": "ID", "nameEn": "Indonesia", "nameKo": "인도네시아", "lang": "id"},
    {"code": "CA", "nameEn": "Canada", "nameKo": "캐나다", "lang": "en"},
]

# 앱의 OTT 플랫폼 목록 — JustWatch 패키지 shortName 매핑(실측 확인: KR/US/JP/GB/DE/FR/BR/TW/ID/CA)
PLATFORMS = [
    {"id": "nfx", "name": "Netflix", "color": "#E50914", "jw": ["nfx", "nfa"]},
    {"id": "dnp", "name": "Disney+", "color": "#1F5FD6", "jw": ["dnp"]},
    {"id": "tvk", "name": "TVING", "color": "#FF2D55", "jw": ["tvk"]},
    {"id": "wav", "name": "wavve", "color": "#2F6BFF", "jw": ["wav"]},
    {"id": "cou", "name": "Coupang Play", "color": "#3D7BFA", "jw": ["cou"]},
    {"id": "wac", "name": "Watcha", "color": "#FF0558", "jw": ["wac"]},
    {"id": "prv", "name": "Prime Video", "color": "#00A8E1", "jw": ["prv", "amp"]},
    {"id": "atp", "name": "Apple TV+", "color": "#5A5A66", "jw": ["atp"]},
    {"id": "mxx", "name": "HBO Max", "color": "#6B2BE0", "jw": ["mxx", "mxu"]},
]
JW_TO_PLATFORM = {}
for _p in PLATFORMS:
    for _c in _p["jw"]:
        JW_TO_PLATFORM[_c] = _p["id"]

GENRES = [
    {"id": "drm", "nameEn": "Drama", "nameKo": "드라마"},
    {"id": "act", "nameEn": "Action & Adventure", "nameKo": "액션·어드벤처"},
    {"id": "cmy", "nameEn": "Comedy", "nameKo": "코미디"},
    {"id": "trl", "nameEn": "Mystery & Thriller", "nameKo": "미스터리·스릴러"},
    {"id": "rma", "nameEn": "Romance", "nameKo": "로맨스"},
    {"id": "scf", "nameEn": "Sci-Fi", "nameKo": "SF"},
    {"id": "ani", "nameEn": "Animation", "nameKo": "애니메이션"},
    {"id": "doc", "nameEn": "Documentary", "nameKo": "다큐멘터리"},
    {"id": "crm", "nameEn": "Crime", "nameKo": "범죄"},
    {"id": "fnt", "nameEn": "Fantasy", "nameKo": "판타지"},
    {"id": "rly", "nameEn": "Variety & Reality", "nameKo": "예능·리얼리티"},
    {"id": "hst", "nameEn": "History", "nameKo": "역사"},
]
GENRE_IDS = {g["id"] for g in GENRES}

OVERALL_LIMIT = 100      # 국가 전체 인기 순위 수집 수 (JustWatch first 최대 100 — 101 이상은 HTTP 422)
PLATFORM_LIMIT = 100     # OTT 별 인기 순위 수집 수 (JustWatch first 최대 100)
GENRE_MIN_TITLES = 100   # 장르 필터에서 장르별로 보장할 최소 작품 수 (v1.0.3+"장르별 100개")
GENRE_TOP_LIMIT = 100    # 그 최소치에 못 미치는 장르를 JustWatch 장르 필터(genres:[code])로 보조 수집하는 상위 개수 (JustWatch first 최대 100)
GENRE_BATCH_ALIASES = 40 # 한 GraphQL 요청에 묶는 장르 보강 alias 수 상한 (요청 수를 줄여 429 를 피한다)
# JustWatch GraphQL 은 한 요청의 complexity 합이 350,000 을 넘으면 거부한다(실측: alias 1개·first 50 = 12,650.
# edges 1,350(alias 27개·first 50) = 341,550 통과 · edges 1,400(alias 28개·first 50) = 354,200 거부).
# 같은 한도에서 first 100 이면 alias 1개 = 25,300 → 13개(edges 1,300) = 328,900 통과 · 14개(edges 1,400) = 354,200 거부.
# 그래서 한 요청에 담는 edges(alias 수 × first) 합을 1,350 이하로 묶는다. (first 100 → alias 13개씩)
GENRE_BATCH_EDGE_BUDGET = 1350
PERIOD_TOP = 100         # 기간(1일·1주·1달·1년) 집계 상위 개수 (일별 스냅샷도 이 수만큼 누적)
# 기간별 장르 목록(byGenre)을 일별 스냅샷에 함께 누적하는 국가(파일 크기를 생각해 KR 만 — v1.0.4 부터 KR 전체(OTT=all), 이후 KR 모든 OTT).
PERIOD_GENRE_COUNTRIES = ("KR",)
BG_PREFIX = "bg:"        # daily[국가] 안에서 장르별 누적 키 접두사 (예: 전체=bg:rly · OTT별=bg:tvk:rly)
BG_ALL = "all"          # 전체(OTT=all) — 기존 daily 파일과 호환되도록 접두사만 붙인 키(bg:<장르>)를 쓴다


def bg_key(platform: str, genre: str) -> str:
    """일별 스냅샷의 기간별 장르 누적 키.

    - 전체(OTT="all"): 기존과 같은 "bg:<장르>" (이미 쌓인 daily 파일의 누적을 그대로 이어 쓴다)
    - 개별 OTT: "bg:<OTT>:<장르>" (예: bg:tvk:rly)
    """
    if platform == BG_ALL:
        return BG_PREFIX + genre
    return f"{BG_PREFIX}{platform}:{genre}"


HISTORY_POINTS_CAP = 31  # (이전 점수식 31-순위 참고값) 이제 period_points() 선형 배점을 쓴다
HISTORY_MAX_POINTS = 30  # 정규화 기준(1위 점수) — 1위=30점 … PERIOD_TOP위=1점

PERIOD_WINDOWS = [("1d", 1), ("7d", 7), ("30d", 30), ("365d", 365)]

JW_QUERY_OVERALL = """
query($country: Country!, $language: Language!, $first: Int!) {
  popularTitles(country: $country, first: $first) {
    edges { node {
      objectId objectType
      content(country: $country, language: $language) {
        title originalReleaseYear posterUrl shortDescription runtime
        genres { shortName }
      }
      offers(country: $country, platform: WEB) {
        monetizationType package { shortName }
      }
    } }
  }
}
"""

JW_QUERY_PACKAGE = """
query($country: Country!, $language: Language!, $first: Int!, $filter: TitleFilter) {
  popularTitles(country: $country, first: $first, filter: $filter) {
    edges { node {
      objectId objectType
      content(country: $country, language: $language) {
        title originalReleaseYear posterUrl shortDescription runtime
        genres { shortName }
      }
    } }
  }
}
"""

JW_QUERY_PACKAGES = "query($c:Country!){packages(country:$c,platform:WEB){shortName clearName technicalName}}"

# Netflix 공식 Top 10 제목 → 포스터 매칭용 JustWatch 제목 검색(영어 제목 + Netflix 패키지 필터).
# language=en 으로 물으면 한국·일본 작품도 Tudum 과 같은 영어 제목으로 돌아온다(실측 확인).
JW_QUERY_SEARCH = """
query($country: Country!, $language: Language!, $first: Int!, $filter: TitleFilter) {
  popularTitles(country: $country, first: $first, filter: $filter) {
    edges { node {
      objectId objectType
      content(country: $country, language: $language) { title originalReleaseYear posterUrl }
      offers(country: $country, platform: WEB) { package { shortName } }
    } }
  }
}
"""


# ───────────────────────────── HTTP ─────────────────────────────

def http_post_json(url: str, payload: dict, timeout: int = 30) -> dict:
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers={"Content-Type": "application/json", "User-Agent": UA})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def http_get_text(url: str, timeout: int = 120, retries: int = 3) -> str:
    last = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "text/tab-separated-values,*/*"})
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                return resp.read().decode("utf-8")
        except Exception as exc:  # noqa: BLE001
            last = exc
            time.sleep(1.5 * (attempt + 1))
    raise RuntimeError(f"GET failed: {url}: {last}")


def jw_query(query: str, variables: dict, retries: int = 3) -> dict:
    last = None
    for attempt in range(retries):
        try:
            body = http_post_json(JW_URL, {"query": query, "variables": variables})
            if "errors" in body and body.get("data") is None:
                raise RuntimeError(f"JustWatch GraphQL error: {body['errors']}")
            return body["data"]
        except Exception as exc:  # noqa: BLE001
            last = exc
            # 429(Too Many Requests)는 더 길게 쉬었다가 다시 시도한다.
            wait = 12.0 * (attempt + 1) if "429" in str(exc) else 1.2 * (attempt + 1)
            time.sleep(wait)
    raise RuntimeError(f"JustWatch query failed: {last}")


# ───────────────────────────── 정규화 도우미 ─────────────────────────────

def resolve_poster(template: str | None) -> str:
    """JustWatch 포스터 템플릿(/poster/123/{profile}/slug.{format}) → 실제 이미지 URL.

    실측(2027-01-01): s332·s166 모두 HTTP 200 · Content-Type: image/jpeg (BitmapFactory 호환).
    s222 는 400 이라 쓰지 않는다. """
    if not template:
        return ""
    path = template.replace("{profile}", POSTER_SIZE).replace("{format}", POSTER_EXT)
    if path.startswith("//"):
        return "https:" + path
    if path.startswith("/"):
        return "https://images.justwatch.com" + path
    return path


def normalize_poster_url(url: str | None) -> str:
    """어떤 형태의 JustWatch 포스터 URL 도 https 절대경로 · s332 · .jpg 로 보정한다."""
    u = (url or "").strip()
    if not u:
        return ""
    if u.startswith("//"):
        u = "https:" + u
    elif u.startswith("/"):
        u = "https://images.justwatch.com" + u
    if u.startswith("http://"):
        u = "https://" + u[len("http://"):]
    u = u.replace("{profile}", POSTER_SIZE).replace("{format}", POSTER_EXT)
    u = u.replace("/s166/", "/" + POSTER_SIZE + "/")
    lower = u.lower()
    if lower.startswith("https://images.justwatch.com") and lower.endswith((".avif", ".webp", ".png")):
        u = u[: u.rfind(".")] + ".jpg"
    return u


def clean_desc(text: str | None) -> str:
    if not text:
        return ""
    t = re.sub(r"\s+", " ", text).strip()
    return t[:160]


def norm_title(title: str) -> str:
    t = unicodedata.normalize("NFKC", title or "").lower()
    t = re.sub(r"[^a-z0-9가-힣]+", "", t)
    return t


# ───────────────────────────── Netflix Top 10 포스터 매칭 ─────────────────────────────

def build_poster_index(current: dict) -> dict:
    """JustWatch 현재 수집분(current)에서 '정규화 제목 → 포스터' 색인을 만든다."""
    index: dict[str, dict] = {}
    for code, cdata in (current or {}).items():
        for key, items in ((cdata or {}).get("lists") or {}).items():
            for it in items or []:
                poster = normalize_poster_url(it.get("poster"))
                t = norm_title(it.get("title") or "")
                if not poster or not t:
                    continue
                rec = index.get(t)
                if rec is None:
                    rec = {"poster": poster, "type": it.get("type", ""), "nfx": False, "overall": False, "count": 0}
                    index[t] = rec
                rec["count"] += 1
                if key == "all":
                    rec["overall"] = True
                if key == "nfx" or "nfx" in (it.get("platforms") or []):
                    rec["nfx"] = True
    return index


def lookup_poster_in_index(index: dict, title: str) -> str:
    """1순위 매칭 — 이미 수집한 JustWatch 작품에서 정규화 제목이 같은 포스터."""
    rec = index.get(norm_title(title))
    return rec["poster"] if rec else ""


def search_jw_poster(title: str, country: str = "US", sleep_s: float = 1.0) -> dict | None:
    """2순위 매칭 — JustWatch GraphQL 제목 검색(영어 제목 + Netflix 패키지 필터).

    Tudum 의 영어 제목과 후보의 영어 제목이 정규화 기준으로 정확히 같을 때만 채택한다
    (동명의 다른 작품 포스터를 잘못 붙이지 않기 위해).
    검색 자체가 실패(429·네트워크)하면 None 을 돌려줘 '찾음 없음' 캐시를 남기지 않는다."""
    try:
        data = jw_query(
            JW_QUERY_SEARCH,
            {
                "country": country,
                "language": "en",
                "first": 5,
                "filter": {"searchQuery": title, "packages": ["nfx"]},
            },
            retries=1,
        )
    except Exception as exc:  # noqa: BLE001
        print(f"  ! poster search failed {country}/{title}: {exc}", file=sys.stderr)
        return None
    finally:
        if sleep_s:
            time.sleep(sleep_s)
    want = norm_title(title)
    best = None
    best_score = None
    for edge in ((data.get("popularTitles") or {}).get("edges")) or []:
        node = edge.get("node") or {}
        content = node.get("content") or {}
        cand_title = content.get("title") or ""
        poster = normalize_poster_url(content.get("posterUrl"))
        if not poster or norm_title(cand_title) != want:
            continue
        pkgs = {(o.get("package") or {}).get("shortName") for o in (node.get("offers") or [])}
        is_nfx = bool(pkgs & {"nfx", "nfa"})
        typ = "S" if node.get("objectType") == "SHOW" else "M"
        score = (1 if is_nfx else 0, 1 if typ else 0)
        if best_score is None or score > best_score:
            best_score = score
            best = {"poster": poster, "matchedTitle": cand_title, "type": typ, "year": content.get("originalReleaseYear") or 0}
    return best or {}


def enrich_netflix_posters(
    netflix: dict | None,
    current: dict,
    cache: dict,
    kst_date: str,
    search_fn=None,
    sleep_s: float = 1.0,
    allow_search: bool = True,
    deadline: float | None = None,
    on_update=None,
) -> dict:
    """Netflix 공식 Top 10(국가별 주·월·연 + 글로벌 주간)에 포스터 URL 을 채운다.

      1순위: current(JustWatch 수집분)에서 정규화 제목 일치.
      2순위: JustWatch 제목 검색(해당 국가 → 없으면 US → GB) + 결과를 poster_cache 에 저장.
    deadline(monotonic)을 넘기면 남은 검색은 다음 실행으로 미룬다(빈 캐시를 남기지 않는다).
    """
    stats = {"items": 0, "direct": 0, "cache": 0, "searched": 0, "missing": 0, "filled": 0, "deferred": 0}
    if not netflix:
        return stats
    if search_fn is None:
        search_fn = search_jw_poster
    index = build_poster_index(current)
    entries = cache.setdefault("entries", {})

    def find(title: str, country: str) -> str:
        stats["items"] += 1
        direct = lookup_poster_in_index(index, title)
        if direct:
            stats["direct"] += 1
            stats["filled"] += 1
            return direct
        key = f"{country}|{norm_title(title)}"
        ent = entries.get(key) or {}
        if ent.get("poster"):
            stats["cache"] += 1
            stats["filled"] += 1
            return ent["poster"]
        if not allow_search or ent.get("at") == kst_date:
            # 오늘 이미 찾지 못한 제목은 같은 날 반복 요청하지 않는다.
            stats["missing"] += 1
            return ""
        if deadline is not None and time.monotonic() >= deadline:
            stats["deferred"] += 1
            return ""
        result: dict = {}
        failed = False
        for try_country in [country] + [c for c in ("US", "GB") if c != country]:
            r = search_fn(title, try_country, sleep_s=sleep_s)
            if r is None:
                failed = True
                continue
            result = r
            if result.get("poster"):
                break
        if failed and not result.get("poster"):
            # 검색 실패(429 등)는 '찾지 못함'으로 캐시하지 않고 다음 실행에서 다시 시도한다.
            stats["deferred"] += 1
            return ""
        poster = normalize_poster_url(result.get("poster"))
        entries[key] = {
            "poster": poster,
            "title": result.get("matchedTitle", ""),
            "at": kst_date,
        }
        stats["searched"] += 1
        if poster:
            stats["filled"] += 1
        else:
            stats["missing"] += 1
        if on_update is not None:
            on_update()
        return poster

    for code, charts in (netflix.get("countries") or {}).items():
        for chart in ("week", "month", "year"):
            for it in charts.get(chart) or []:
                if it.get("poster"):
                    stats["filled"] += 1
                    stats["items"] += 1
                    continue
                poster = find(it.get("title") or "", code)
                if poster:
                    it["poster"] = poster
    for it in netflix.get("globalWeekly") or []:
        if it.get("poster"):
            stats["filled"] += 1
            stats["items"] += 1
            continue
        poster = find(it.get("title") or "", "US")
        if poster:
            it["poster"] = poster
    return stats


def title_type(object_type: str) -> str:
    return "M" if object_type == "MOVIE" else "S"


def trim_genres(genres: list) -> list:
    out = []
    for g in genres or []:
        sn = g.get("shortName")
        if sn in GENRE_IDS and sn not in out:
            out.append(sn)
    return out[:3]


def normalize_jw_node(node: dict, rank: int, lang: str) -> dict | None:
    content = node.get("content") or {}
    title = (content.get("title") or "").strip()
    if not title:
        return None
    return {
        "id": str(node.get("objectId")),
        "title": title,
        "year": content.get("originalReleaseYear") or 0,
        "type": title_type(node.get("objectType") or "SHOW"),
        "genres": trim_genres(content.get("genres") or []),
        "poster": resolve_poster(content.get("posterUrl")),
        "desc": clean_desc(content.get("shortDescription")),
        "rank": rank,
    }


def platforms_from_offers(offers: list) -> list:
    out = []
    for off in offers or []:
        pkg = (off.get("package") or {}).get("shortName")
        pid = JW_TO_PLATFORM.get(pkg)
        if pid and pid not in out:
            out.append(pid)
    return out


# ───────────────────────────── 수집 ─────────────────────────────

def fetch_available_platforms(country: str) -> list:
    """그 나라 JustWatch 패키지 중 우리 OTT 목록에 해당하는 것 → [(platform, 실제 shortName)]"""
    data = jw_query(JW_QUERY_PACKAGES, {"c": country})
    codes = {p.get("shortName") for p in (data.get("packages") or [])}
    avail = []
    for p in PLATFORMS:
        for c in p["jw"]:
            if c in codes:
                avail.append((p, c))
                break
    return avail


def sort_platforms(plats: list, order: dict) -> list:
    """플랫폼 id 목록 — 중복 제거 후 앱의 OTT 순서(PLATFORMS)대로 정렬."""
    out = []
    for pid in plats or []:
        if pid and pid not in out:
            out.append(pid)
    return sorted(out, key=lambda x: order.get(x, 99))


def genre_counts(items: list) -> dict:
    """목록(items)에서 장르별 작품 수(표시 장르 기준)."""
    return {g["id"]: sum(1 for it in items if g["id"] in (it.get("genres") or [])) for g in GENRES}


def genre_batch_size() -> int:
    """한 GraphQL 요청에 묶는 장르 보강 alias 수 — complexity 한도(edges 합 1,350)와 상한을 함께 지킨다."""
    return max(1, min(GENRE_BATCH_ALIASES, GENRE_BATCH_EDGE_BUDGET // max(1, GENRE_TOP_LIMIT)))


def fetch_genre_boost(code: str, lang: str, lists: dict, jw_code_by_pid: dict, catalog_platforms: dict,
                      order: dict, sleep_s: float = 0.25) -> dict:
    """목록("all"·OTT별)에서 GENRE_MIN_TITLES개가 안 되는 장르만 JustWatch 장르 필터로 상위 GENRE_TOP_LIMIT개를 보조 수집.

    반환: {listKey: {genreId: [item, ...]}} — 장르별 자체 순위(rank 1..N) 목록이며 기존 Top 100 목록은 건드리지 않는다.
    목록 자체가 GENRE_MIN_TITLES개 미만이면(예: KR 쿠팡플레이 13개) 실제 제공 작품이 그 수뿐이므로 조회하지 않는다.
    요청 수를 줄이기 위해 한 국가의 부족 장르들을 GraphQL alias 로 한 요청에 묶어 조회한다(429 방지).
    한 요청의 alias 수는 complexity 한도(edges 합 1,350) 안으로 제한한다 — first 100 이면 13개씩.
    """
    plan: list[tuple[str, str | None, str]] = []
    for key, items in lists.items():
        if len(items) < GENRE_MIN_TITLES:
            continue
        counts = genre_counts(items)
        for g in GENRES:
            if counts[g["id"]] < GENRE_MIN_TITLES:
                plan.append((key, jw_code_by_pid.get(key), g["id"]))
    if not plan:
        return {}

    NODE = ("edges { node { objectId objectType "
            "content(country: $country, language: $language) { title originalReleaseYear posterUrl shortDescription runtime genres { shortName } } "
            "offers(country: $country, platform: WEB) { package { shortName } } } }")
    by_genre: dict[str, dict] = {}
    batch_size = genre_batch_size()
    for start in range(0, len(plan), batch_size):
        chunk = plan[start:start + batch_size]
        parts = []
        aliases = []
        for idx, (key, jw_code, gid) in enumerate(chunk):
            alias = f"g{idx}_{key}_{gid}".replace("-", "_")
            aliases.append(alias)
            pkgs = f', packages: ["{jw_code}"]' if (key != "all" and jw_code) else ""
            parts.append(f"  {alias}: popularTitles(country: $country, language: $language, first: {GENRE_TOP_LIMIT}, "
                         f"filter: {{genres: [\"{gid}\"]{pkgs}}}) {{ {NODE} }}")
        query = "query($country: Country!, $language: Language!) {\n" + "\n".join(parts) + "\n}"
        try:
            data = jw_query(query, {"country": code, "language": lang})
        except Exception as exc:  # noqa: BLE001
            print(f"  ! {code} 장르 보강 배치 실패: {exc}", file=sys.stderr)
            time.sleep(sleep_s)
            continue
        for (key, jw_code, gid), alias in zip(chunk, aliases):
            edges = ((data.get(alias) or {}).get("edges")) or []
            glist = []
            for i, edge in enumerate(edges):
                node = edge.get("node") or {}
                it = normalize_jw_node(node, i + 1, lang)
                if not it:
                    continue
                # JustWatch 장르 필터가 이 장르로 분류한 작품 — 표시 장르 3개 안에 반드시 gid 가 남게 한다.
                if gid not in it["genres"]:
                    it["genres"] = ([gid] + it["genres"])[:3]
                plats = platforms_from_offers(node.get("offers") or [])
                if not plats:
                    plats = list(catalog_platforms.get(it["id"], []))
                if key != "all":
                    plats = [key] + plats
                it["platforms"] = sort_platforms(plats, order)
                it["desc"] = ""
                it.pop("delta", None)
                it.pop("isNew", None)
                glist.append(it)
            if glist:
                by_genre.setdefault(key, {})[gid] = glist
        time.sleep(sleep_s)
    return by_genre


def fetch_country(country: dict, sleep_s: float = 0.25) -> dict:
    code = country["code"]
    lang = country["lang"]
    avail_pairs = fetch_available_platforms(code)
    time.sleep(sleep_s)

    data = jw_query(JW_QUERY_OVERALL, {"country": code, "language": lang, "first": OVERALL_LIMIT})
    edges = ((data.get("popularTitles") or {}).get("edges")) or []
    overall = []
    catalog_platforms: dict[str, list] = {}
    for i, edge in enumerate(edges):
        node = edge.get("node") or {}
        item = normalize_jw_node(node, i + 1, lang)
        if not item:
            continue
        item["platforms"] = platforms_from_offers(node.get("offers") or [])
        catalog_platforms[item["id"]] = item["platforms"]
        overall.append(item)
    time.sleep(sleep_s)

    lists = {"all": overall}
    for p, jw_code in avail_pairs:
        try:
            d = jw_query(
                JW_QUERY_PACKAGE,
                {"country": code, "language": lang, "first": PLATFORM_LIMIT, "filter": {"packages": [jw_code]}},
            )
        except Exception as exc:  # noqa: BLE001
            print(f"  ! {code}/{p['id']} 수집 실패: {exc}", file=sys.stderr)
            continue
        edges = ((d.get("popularTitles") or {}).get("edges")) or []
        plist = []
        for i, edge in enumerate(edges):
            item = normalize_jw_node(edge.get("node") or {}, i + 1, lang)
            if not item:
                continue
            plats = list(catalog_platforms.get(item["id"], []))
            if p["id"] not in plats:
                plats.insert(0, p["id"])
            item["platforms"] = plats
            plist.append(item)
        if plist:
            lists[p["id"]] = plist
        time.sleep(sleep_s)

    # 전체 목록의 작품에 OTT별 목록에서 확인된 플랫폼을 합친다(제공 OTT 표기 정확도).
    extra_platforms: dict[str, list] = {}
    for key, items in lists.items():
        if key == "all":
            continue
        for it in items:
            lst = extra_platforms.setdefault(it["id"], [])
            if key not in lst:
                lst.append(key)
    order = {p["id"]: i for i, p in enumerate(PLATFORMS)}
    for it in overall:
        plats = list(it.get("platforms") or [])
        for pid in extra_platforms.get(it["id"], []):
            if pid not in plats:
                plats.append(pid)
        it["platforms"] = sorted(plats, key=lambda x: order.get(x, 99))
    for key, items in lists.items():
        if key == "all":
            continue
        for it in items:
            plats = list(it.get("platforms") or [])
            for pid in extra_platforms.get(it["id"], []):
                if pid not in plats:
                    plats.append(pid)
            it["platforms"] = sorted(plats, key=lambda x: order.get(x, 99))
    # OTT별 목록은 줄거리를 빼서 데이터 크기를 줄인다(상세 설명은 전체 목록의 같은 작품에서 가져온다).
    for key, items in lists.items():
        if key != "all":
            for it in items:
                it["desc"] = ""

    # 장르 필터 보강 — 기존 순위 목록은 그대로 두고, GENRE_MIN_TITLES개가 안 되는 장르만 장르 전용 상위 GENRE_TOP_LIMIT개를 따로 모은다.
    jw_code_by_pid = {p["id"]: jc for p, jc in avail_pairs}
    by_genre = fetch_genre_boost(code, lang, lists, jw_code_by_pid, catalog_platforms, order, sleep_s)
    return {"platforms": [p["id"] for p, _ in avail_pairs], "lists": lists, "byGenre": by_genre}


def apply_deltas(current: dict, last_run: dict | None, had_last_run: bool) -> None:
    """직전 실행 순위와 비교해 delta(양수=상승) · isNew 를 채운다."""
    prev_ranks = ((last_run or {}).get("ranks") or {})
    for code, cdata in current.items():
        for key, items in cdata["lists"].items():
            prev_map = ((prev_ranks.get(code) or {}).get(key) or {})
            for it in items:
                if not had_last_run:
                    it["delta"] = 0
                    it["isNew"] = False
                    continue
                pr = prev_map.get(it["id"])
                if pr is None:
                    it["delta"] = None
                    it["isNew"] = True
                else:
                    it["delta"] = int(pr) - int(it["rank"])
                    it["isNew"] = False


def ranks_snapshot(current: dict) -> dict:
    out = {}
    for code, cdata in current.items():
        out[code] = {}
        for key, items in cdata["lists"].items():
            out[code][key] = {it["id"]: it["rank"] for it in items}
    return out


# ───────────────────────────── 일별 스냅샷 누적 ─────────────────────────────

def period_points(rank: int) -> float:
    """기간 누적 점수 — 1위=30점 … PERIOD_TOP위=1점을 선형으로 배분한다(소수 둘째 자리 반올림)."""
    r = max(1, min(PERIOD_TOP, int(rank)))
    if r <= 1 or PERIOD_TOP <= 1:
        return float(HISTORY_MAX_POINTS)
    return round(HISTORY_MAX_POINTS - (HISTORY_MAX_POINTS - 1) * (r - 1) / (PERIOD_TOP - 1), 2)


def _accumulate_daily(kd: dict, items: list) -> None:
    """한 목록의 작품 순위 점수(1위=30점 … PERIOD_TOP위=1점)를 daily 레코드(kd)에 누적한다."""
    for it in items[:PERIOD_TOP]:
        pts = period_points(it["rank"])
        rec = kd.get(it["id"])
        if rec is None:
            rec = {
                "id": it["id"], "t": it["title"], "y": it.get("year", 0), "ty": it.get("type", "S"),
                "g": it.get("genres", []), "p": it.get("poster", ""), "pl": it.get("platforms", []),
                "pts": 0, "n": 0, "best": 99,
            }
            kd[it["id"]] = rec
        rec["pts"] = round(rec["pts"] + pts, 2)
        rec["n"] += 1
        rec["best"] = min(rec["best"], it["rank"])
        if it.get("poster"):
            rec["p"] = it["poster"]
        if it.get("platforms"):
            rec["pl"] = it["platforms"]


def update_daily_snapshot(daily: dict, current: dict, kst_date: str) -> dict:
    """오늘의 일별 파일에 이번 실행의 순위 점수(1위=30점 … PERIOD_TOP위=1점)를 누적한다."""
    if daily.get("date") != kst_date:
        daily = {"date": kst_date, "runs": 0, "countries": {}}
    daily["runs"] = int(daily.get("runs", 0)) + 1
    for code, cdata in current.items():
        cd = daily.setdefault("countries", {}).setdefault(code, {})
        for key, items in cdata["lists"].items():
            _accumulate_daily(cd.setdefault(key, {}), items)
        # KR 장르별 기간 누적(v1.0.4~): current[KR].byGenre[OTT][장르] 상위 100개를 누적한다.
        # 전체(OTT=all)는 "bg:<장르>", 개별 OTT 는 "bg:<OTT>:<장르>" 키.
        if code in PERIOD_GENRE_COUNTRIES:
            for pkey, genres in (cdata.get("byGenre") or {}).items():
                for gid, items in (genres or {}).items():
                    if items:
                        _accumulate_daily(cd.setdefault(bg_key(pkey, gid), {}), items)
        # 오늘 파일이 너무 커지지 않게 목록마다 상위 PERIOD_TOP개만 유지(전체·OTT별·장르별 동일)
        for key in list(cd.keys()):
            kd = cd[key]
            cap = PERIOD_TOP
            if len(kd) > cap:
                top = sorted(kd.values(), key=lambda r: (-r["pts"], r["best"]))[:cap]
                cd[key] = {r["id"]: r for r in top}
    return daily


def _load_daily_files(hist_dir: Path, today: dt.date, window_days: int) -> list:
    files = []
    for i in range(window_days):
        day = (today - dt.timedelta(days=i)).isoformat()
        f = hist_dir / "daily" / f"{day}.json"
        if f.is_file():
            try:
                files.append(json.loads(f.read_text(encoding="utf-8")))
            except Exception:  # noqa: BLE001
                continue
    return files


def _merge_daily_record(totals: dict, tid: str, rec: dict) -> None:
    """daily 레코드 하나(작품 id · 누적 점수 · 표본 수 · 최고 순위)를 totals 에 합산한다."""
    agg = totals.get(tid)
    if agg is None:
        agg = {
            "id": tid, "title": rec.get("t", ""), "year": rec.get("y", 0), "type": rec.get("ty", "S"),
            "genres": rec.get("g", []), "poster": rec.get("p", ""), "platforms": rec.get("pl", []),
            "pts": 0.0, "n": 0, "best": 99,
        }
        totals[tid] = agg
    agg["pts"] += float(rec.get("pts", 0))
    agg["n"] += int(rec.get("n", 0))
    if rec.get("best") is not None:
        agg["best"] = min(agg["best"], int(rec.get("best", 99)))
    if rec.get("p"):
        agg["poster"] = rec["p"]
    if rec.get("pl"):
        agg["platforms"] = rec["pl"]


def rank_totals(totals: dict, top: int = PERIOD_TOP) -> list:
    """작품별 누적 점수 totals → (평균 점수 → 0..100 지수) 상위 목록."""
    ranked = []
    for agg in totals.values():
        if agg["n"] <= 0:
            continue
        avg = agg["pts"] / agg["n"]            # 1..30
        score = int(round(avg / HISTORY_MAX_POINTS * 100))
        ranked.append((avg, score, agg))
    # 평균 점수 내림차순 → 같으면 최고 순위(best) → id 순으로 안정 정렬
    ranked.sort(key=lambda x: (-x[0], x[2]["best"], x[2]["id"]))
    out = []
    for i, (avg, score, agg) in enumerate(ranked[:top]):
        out.append({
            "id": agg["id"], "title": agg["title"], "year": agg["year"], "type": agg["type"],
            "genres": agg["genres"], "poster": agg["poster"], "platforms": agg["platforms"],
            "rank": i + 1, "score": max(1, min(100, score)), "samples": agg["n"],
            "delta": 0, "isNew": False,
        })
    return out


def aggregate_period(daily_files: list, code: str, key: str, top: int = PERIOD_TOP) -> list:
    """일별 스냅샷들을 합쳐 (평균 점수 → 0..100 지수) 상위 목록을 만든다."""
    totals: dict[str, dict] = {}
    for d in daily_files:
        cd = ((d.get("countries") or {}).get(code) or {}).get(key) or {}
        for tid, rec in cd.items():
            _merge_daily_record(totals, tid, rec)
    return rank_totals(totals, top)


# ───────────────────────────── 연도별 아카이브(v1.0.7) ─────────────────────────────
#
# 해가 바뀐 뒤에도 "2027년"·"2028년" 연간 순위를 다시 볼 수 있게, daily 스냅샷을 연도별로 합산해
#   docs/data/history/yearly/{YYYY}.json  연도별 연간 누적 순위(국가×OTT×장르, 최대 100)
#   docs/data/history/yearly/index.json   아카이브가 있는 연도 목록 + 연도별 기록 일수
# 로 따로 저장한다. rankings.json 에는 목록(archiveYears)·일수(archiveMeta)만 작게 넣어 본문(rankings.json)을
# 불리지 않는다. 연도 파일은 daily 스냅샷이 있는 해만 다시 만들고, daily 가 지워진 지난해는 기존 파일을 그대로 둔다.

YEARLY_DIR = "yearly"
YEARLY_PERIOD_ID = "year"


def scan_daily_years(hist_dir: Path) -> dict[int, list[Path]]:
    """daily/YYYY-MM-DD.json 파일을 연도별로 묶는다(날짜 오름차순)."""
    out: dict[int, list[Path]] = {}
    daily_dir = hist_dir / "daily"
    if not daily_dir.is_dir():
        return out
    for f in sorted(daily_dir.glob("*.json")):
        name = f.stem
        if len(name) >= 4 and name[:4].isdigit():
            out.setdefault(int(name[:4]), []).append(f)
    return out


def aggregate_year(daily_paths: list[Path], country_codes: list[str], top: int = PERIOD_TOP) -> dict:
    """한 해의 daily 파일들을 하나씩 읽어(메모리 절약) 국가 × 목록의 연간 누적 순위를 만든다.

    반환: {country: {listKey: [items], "byGenre": {platformKey: {genreId: [items]}}}} — periods[pid] 와 같은 모양.
    """
    allowed = set(country_codes)
    totals: dict[str, dict[str, dict[str, dict]]] = {}
    for path in daily_paths:
        try:
            d = json.loads(path.read_text(encoding="utf-8"))
        except Exception:  # noqa: BLE001
            continue
        for code, cd in (d.get("countries") or {}).items():
            if code not in allowed or not isinstance(cd, dict):
                continue
            for key, kd in cd.items():
                if not isinstance(kd, dict):
                    continue
                bucket = totals.setdefault(code, {}).setdefault(key, {})
                for tid, rec in kd.items():
                    if isinstance(rec, dict):
                        _merge_daily_record(bucket, tid, rec)
    countries: dict[str, dict] = {}
    for code in country_codes:
        keys = totals.get(code) or {}
        entry: dict = {}
        by_genre: dict = {}
        for key, bucket in keys.items():
            lst = rank_totals(bucket, top)
            if not lst:
                continue
            if key.startswith(BG_PREFIX):
                rest = key[len(BG_PREFIX):]
                if ":" in rest:
                    pkey, gid = rest.split(":", 1)
                else:
                    pkey, gid = BG_ALL, rest
                by_genre.setdefault(pkey, {})[gid] = lst
            else:
                entry[key] = lst
        if by_genre:
            # 장르 순서는 GENRES 순서로 정리한다.
            order = {g["id"]: i for i, g in enumerate(GENRES)}
            entry["byGenre"] = {
                pkey: dict(sorted(gmap.items(), key=lambda kv: order.get(kv[0], 99)))
                for pkey, gmap in by_genre.items()
            }
        countries[code] = entry
    return countries


def build_yearly_archives(hist_dir: Path, today: dt.date, now: dt.datetime) -> tuple[dict, dict[int, dict]]:
    """daily 스냅샷을 연도별로 합산해 yearly/{YYYY}.json 아카이브 데이터와 index 를 만든다.

    반환: (index, {year: archive}) — archive 는 RankingParser 가 그대로 읽는 periods[YEARLY_PERIOD_ID] 모양.
    daily 가 이미 삭제된 해는 yearly/{YYYY}.json 의 기존 메타만 index 에 남긴다.
    """
    yearly_dir = hist_dir / YEARLY_DIR
    yearly_dir.mkdir(parents=True, exist_ok=True)
    year_files = scan_daily_years(hist_dir)
    codes = [c["code"] for c in COUNTRIES]
    meta: dict[str, dict] = {}
    archives: dict[int, dict] = {}

    # 기존 아카이브(지난해 daily 가 지워진 해) — 메타만 유지
    existing: dict[int, dict] = {}
    for f in sorted(yearly_dir.glob("[0-9][0-9][0-9][0-9].json")):
        if not f.stem.isdigit():
            continue
        y = int(f.stem)
        try:
            old = json.loads(f.read_text(encoding="utf-8"))
        except Exception:  # noqa: BLE001
            continue
        existing[y] = {
            "days": int(old.get("days", 0)), "from": old.get("from", ""),
            "to": old.get("to", ""), "partial": bool(old.get("partial", False)),
        }

    updated_utc = now.astimezone(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    updated_kst = now.astimezone(KST).strftime("%Y-%m-%d %H:%M")

    for year in sorted(year_files):
        paths = year_files[year]
        countries = aggregate_year(paths, codes)
        days = len(paths)
        date_from = paths[0].stem
        date_to = paths[-1].stem
        partial = year == today.year
        archives[year] = {
            "schema": 1,
            "kind": "yearly_archive",
            "year": year,
            "updatedAt": updated_utc,
            "updatedAtKst": updated_kst,
            "days": days,
            "from": date_from,
            "to": date_to,
            "partial": partial,
            "countries": [{"code": c["code"], "nameEn": c["nameEn"], "nameKo": c["nameKo"]} for c in COUNTRIES],
            "platforms": [{"id": "all", "name": "ALL", "color": "#1F6FEB"}] + [
                {"id": p["id"], "name": p["name"], "color": p["color"]} for p in PLATFORMS
            ],
            "genres": [{"id": g["id"], "nameEn": g["nameEn"], "nameKo": g["nameKo"]} for g in GENRES],
            "periodMeta": {YEARLY_PERIOD_ID: {"days": days, "samples": days, "partial": partial}},
            "periods": {YEARLY_PERIOD_ID: countries},
        }
        meta[str(year)] = {"days": days, "from": date_from, "to": date_to, "partial": partial}

    for y, m in existing.items():
        if str(y) not in meta:
            meta[str(y)] = m

    years_desc = sorted((int(k) for k in meta.keys()), reverse=True)
    index = {
        "schema": 1,
        "kind": "yearly_archive_index",
        "updatedAt": updated_utc,
        "updatedAtKst": updated_kst,
        "years": years_desc,
        "meta": {str(y): meta[str(y)] for y in years_desc},
    }
    return index, archives


def write_yearly_archives(hist_dir: Path, index: dict, archives: dict[int, dict]) -> Path:
    """yearly/{YYYY}.json 과 yearly/index.json 을 저장한다."""
    yearly_dir = hist_dir / YEARLY_DIR
    yearly_dir.mkdir(parents=True, exist_ok=True)
    for year, archive in archives.items():
        (yearly_dir / f"{year}.json").write_text(
            json.dumps(archive, ensure_ascii=False, separators=(",", ":")), encoding="utf-8"
        )
    idx_path = yearly_dir / "index.json"
    idx_path.write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    return idx_path


def build_periods(hist_dir: Path, today: dt.date, current: dict) -> tuple[dict, dict]:
    periods = {}
    meta = {}
    for pid, days in PERIOD_WINDOWS:
        files = _load_daily_files(hist_dir, today, days)
        per_country = {}
        for code, cdata in current.items():
            per_country[code] = {}
            for key in cdata["lists"].keys():
                per_country[code][key] = aggregate_period(files, code, key)
            # KR 기간별 장르 목록(v1.0.4~) — current[KR].byGenre 의 모든 OTT(전체 포함) × 장르마다 최대 100개.
            # daily 의 "bg:<장르>"(전체) · "bg:<OTT>:<장르>"(OTT별) 누적분을 합산한다. KR 이 아니면 없다.
            if code in PERIOD_GENRE_COUNTRIES:
                by_genre = {}
                # current.KR.byGenre 에 실제로 있는 OTT 키만 만든다(장르 보강이 없는 OTT 는 기존 기간 목록 필터로 폴백).
                for pkey in (cdata.get("byGenre") or {}).keys():
                    gmap = {}
                    for g in GENRES:
                        lst = aggregate_period(files, code, bg_key(pkey, g["id"]))
                        if lst:
                            gmap[g["id"]] = lst
                    if gmap:
                        by_genre[pkey] = gmap
                if by_genre:
                    per_country[code]["byGenre"] = by_genre
        periods[pid] = per_country
        meta[pid] = {"days": days, "samples": len(files), "partial": len(files) < days}
    return periods, meta


# ───────────────────────────── Netflix Tudum ─────────────────────────────

def _parse_tsv(text: str) -> list:
    lines = text.replace("\r\n", "\n").split("\n")
    rows = [ln.split("\t") for ln in lines if ln.strip()]
    if not rows:
        return []
    header = rows[0]
    return [dict(zip(header, r)) for r in rows[1:]]


def _nf_int(v) -> int:
    try:
        return int(float(v))
    except Exception:  # noqa: BLE001
        return 0


def build_netflix_official(global_tsv: str, countries_tsv: str, focus_codes: list) -> dict:
    grows = _parse_tsv(global_tsv)
    crows = _parse_tsv(countries_tsv)
    weeks = sorted({r["week"] for r in grows if r.get("week")})
    if not weeks:
        raise RuntimeError("Netflix TSV: no weeks")
    latest_week = weeks[-1]

    # 글로벌 최신 주간 — 조회수(weekly_views) 순
    latest_rows = [r for r in grows if r.get("week") == latest_week]
    latest_rows.sort(key=lambda r: -_nf_int(r.get("weekly_views")))
    global_weekly = []
    views_by_title = {}
    for i, r in enumerate(latest_rows[:10]):
        cat = r.get("category", "")
        typ = "TV" if cat.upper().startswith("TV") else "Films"
        title = r.get("show_title", "").strip()
        season = r.get("season_title", "").strip()
        rec = {
            "rank": i + 1, "title": title, "season": "" if season == "N/A" else season,
            "category": cat, "type": typ,
            "views": _nf_int(r.get("weekly_views")), "hours": _nf_int(r.get("weekly_hours_viewed")),
            "weeks": _nf_int(r.get("cumulative_weeks_in_top_10")),
        }
        global_weekly.append(rec)
        views_by_title[norm_title(title)] = {
            "views": rec["views"], "hours": rec["hours"], "type": typ, "category": cat,
        }

    cweeks = sorted({r["week"] for r in crows if r.get("week")})
    clatest = cweeks[-1] if cweeks else latest_week
    month_weeks = set(cweeks[-4:])
    year_weeks = set(cweeks[-52:])

    by_country: dict[str, list] = {c: [] for c in focus_codes}
    for r in crows:
        iso = r.get("country_iso2")
        if iso in by_country:
            by_country[iso].append(r)

    def merged_rank(week_rows: list, window: set, pick_latest: bool) -> list:
        """TV·Films 각 차트를 11-순위 점수로 합산해 하나의 통합 순위로 만든다."""
        agg: dict[tuple, dict] = {}
        for r in week_rows:
            w = r.get("week")
            if pick_latest:
                if w != window:
                    continue
                pts = 11 - _nf_int(r.get("weekly_rank"))
                add_weeks = _nf_int(r.get("cumulative_weeks_in_top_10"))
                occur = 1
            else:
                if w not in window:
                    continue
                pts = 11 - _nf_int(r.get("weekly_rank"))
                add_weeks = 1
                occur = 1
            cat = r.get("category", "TV")
            typ = "TV" if cat == "TV" else "Films"
            title = r.get("show_title", "").strip()
            season = r.get("season_title", "").strip()
            season = "" if season == "N/A" else season
            key = (typ, title, season)
            rec = agg.get(key)
            if rec is None:
                rec = {"title": title, "season": season, "type": typ, "score": 0, "weeks": 0, "occur": 0,
                       "latestRank": 99}
                agg[key] = rec
            rec["score"] += pts
            rec["occur"] += occur
            rec["weeks"] = max(rec["weeks"], add_weeks) if pick_latest else rec["weeks"] + add_weeks
            if pick_latest:
                rec["weeks"] = add_weeks
                rec["latestRank"] = _nf_int(r.get("weekly_rank"))
        ranked = sorted(agg.values(), key=lambda x: (-x["score"], x["latestRank"], x["title"]))
        out = []
        for i, rec in enumerate(ranked[:10]):
            item = {
                "rank": i + 1, "title": rec["title"], "season": rec["season"], "type": rec["type"],
                "weeks": rec["weeks"], "score": rec["score"],
            }
            gv = views_by_title.get(norm_title(rec["title"]))
            if gv and gv.get("type") == rec["type"]:
                item["views"] = gv["views"]
                item["hours"] = gv["hours"]
            out.append(item)
        return out

    countries_out = {}
    for code in focus_codes:
        rows = by_country.get(code) or []
        if not rows:
            continue
        countries_out[code] = {
            "week": merged_rank(rows, clatest, True),
            "month": merged_rank(rows, month_weeks, False),
            "year": merged_rank(rows, year_weeks, False),
        }
    return {
        "latestWeek": clatest,
        "globalLatestWeek": latest_week,
        "weeksCovered": {"month": len(month_weeks), "year": len(year_weeks)},
        "globalWeekly": global_weekly,
        "countries": countries_out,
    }


# ───────────────────────────── 메인 ─────────────────────────────

def build_rankings(current: dict, periods: dict, period_meta: dict, netflix: dict | None,
                   collect_day: int, updated_at: dt.datetime,
                   archive_years: list | None = None, archive_meta: dict | None = None) -> dict:
    updated_kst = updated_at.astimezone(KST)
    data = {
        "schema": 1,
        "appVersion": "1.0.7",
        "updatedAt": updated_at.astimezone(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "updatedAtKst": updated_kst.strftime("%Y-%m-%d %H:%M"),
        "intervalMinutes": 30,
        "collectDay": collect_day,
        "basis": "popularity_rank",
        "basisNote": "OTT platforms do not publish a 30-minute ratings (%) API. This app shows popularity rankings from JustWatch and official Netflix Top 10 weekly views/hours — not a ratings percentage.",
        "sources": [
            {"id": "justwatch", "name": "JustWatch", "url": "https://www.justwatch.com", "what": "popularity rank by country & platform"},
            {"id": "netflix", "name": "Netflix Tudum Top 10", "url": "https://www.netflix.com/tudum/top10", "what": "official weekly views, hours and country Top 10"},
        ],
        "countries": [{"code": c["code"], "nameEn": c["nameEn"], "nameKo": c["nameKo"]} for c in COUNTRIES],
        "platforms": [{"id": "all", "name": "ALL", "color": "#1F6FEB"}] + [
            {"id": p["id"], "name": p["name"], "color": p["color"]} for p in PLATFORMS
        ],
        "genres": [{"id": g["id"], "nameEn": g["nameEn"], "nameKo": g["nameKo"]} for g in GENRES],
        "periodMeta": period_meta,
        # v1.0.7 — 연도별 과거 순위 아카이브 목록(작게). 본문 목록은 history/yearly/{YYYY}.json 에 따로 있다.
        "archiveYears": list(archive_years or []),
        "archiveMeta": dict(archive_meta or {}),
        "current": current,
        "periods": periods,
        "netflix": netflix or {"latestWeek": "", "countries": {}, "globalWeekly": []},
    }
    return data


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="초간단OTT인기순위 수집기")
    ap.add_argument("--out", default=str(ROOT / "docs" / "data"))
    ap.add_argument("--seed-out", default=str(ROOT / "app" / "src" / "main" / "assets" / "seed_rankings.json"))
    ap.add_argument("--netflix-cache", default=str(ROOT / "docs" / "data" / "netflix_official.json"))
    ap.add_argument("--poster-cache", default=str(ROOT / "docs" / "data" / "poster_cache.json"))
    ap.add_argument("--skip-poster-search", action="store_true", help="Netflix 포스터의 JustWatch 제목 검색을 생길 때만 끈다(테스트용)")
    ap.add_argument("--poster-time-budget", type=float, default=0.0, help="Netflix 포스터 제목 검색에 쓸 시간 상한(초, 0=무제한). 넘으면 캐시를 저장하고 다음 실행으로 미룬다.")
    ap.add_argument("--force-netflix", action="store_true")
    ap.add_argument("--skip-netflix", action="store_true")
    ap.add_argument("--now", default="", help="테스트용 고정 시각 (ISO, 예 2027-01-01T03:30:00Z)")
    args = ap.parse_args(argv)

    out_dir = Path(args.out)
    hist_dir = out_dir / "history"
    (hist_dir / "daily").mkdir(parents=True, exist_ok=True)
    now = dt.datetime.fromisoformat(args.now) if args.now else dt.datetime.now(dt.timezone.utc)
    if now.tzinfo is None:
        now = now.replace(tzinfo=dt.timezone.utc)
    kst = now.astimezone(KST)
    kst_date = kst.date().isoformat()
    today = kst.date()

    print(f"[collect] start {now.isoformat()} (KST {kst_date})")

    last_run = None
    last_path = hist_dir / "last_run.json"
    had_last_run = last_path.is_file()
    if had_last_run:
        try:
            last_run = json.loads(last_path.read_text(encoding="utf-8"))
        except Exception:  # noqa: BLE001
            had_last_run = False

    current = {}
    for c in COUNTRIES:
        try:
            cdata = fetch_country(c)
        except Exception as exc:  # noqa: BLE001
            print(f"  ! country {c['code']} 실패: {exc}", file=sys.stderr)
            continue
        current[c["code"]] = cdata
        counts = ", ".join(f"{k}:{len(v)}" for k, v in cdata["lists"].items())
        print(f"  - {c['code']} ({len(cdata['platforms'])} OTT) {counts}")
        # 국가 하나가 끝날 때마다 부분 결과를 임시 저장(중단 대비)
        tmp = out_dir / "rankings.partial.json"
        tmp.write_text(json.dumps({"current": current}, ensure_ascii=False), encoding="utf-8")

    if not current:
        print("!! 수집된 국가가 없습니다", file=sys.stderr)
        return 2

    apply_deltas(current, last_run, had_last_run)

    # 오늘의 일별 스냅샷 갱신
    daily_path = hist_dir / "daily" / f"{kst_date}.json"
    daily = {}
    if daily_path.is_file():
        try:
            daily = json.loads(daily_path.read_text(encoding="utf-8"))
        except Exception:  # noqa: BLE001
            daily = {}
    daily = update_daily_snapshot(daily, current, kst_date)
    daily_path.write_text(json.dumps(daily, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    collect_day = len(list((hist_dir / "daily").glob("*.json")))

    periods, period_meta = build_periods(hist_dir, today, current)

    # 연도별 아카이브(v1.0.7) — daily 스냅샷을 연도별로 합산해 history/yearly/{YYYY}.json · index.json 으로 저장
    yearly_index, yearly_archives = build_yearly_archives(hist_dir, today, now)
    write_yearly_archives(hist_dir, yearly_index, yearly_archives)
    print(f"[collect] yearly archives: years={yearly_index['years']} meta={yearly_index['meta']}")

    # Netflix 공식 Top 10 — 하루 1회 갱신(캐시), --force-netflix 로 강제
    netflix = None
    netflix_fetched_date = None
    cache_path = Path(args.netflix_cache)
    if not args.skip_netflix:
        cached = None
        if cache_path.is_file():
            try:
                cached = json.loads(cache_path.read_text(encoding="utf-8"))
            except Exception:  # noqa: BLE001
                cached = None
        fresh_today = cached is not None and cached.get("fetchedDate") == kst_date
        if cached is not None and fresh_today and not args.force_netflix:
            netflix = cached.get("data")
            netflix_fetched_date = cached.get("fetchedDate") or kst_date
            print(f"[collect] netflix: using today's cache (week {netflix.get('latestWeek')})")
        else:
            try:
                print("[collect] netflix: downloading Tudum TSV …")
                g_tsv = http_get_text(NF_GLOBAL_URL)
                c_tsv = http_get_text(NF_COUNTRIES_URL)
                netflix = build_netflix_official(g_tsv, c_tsv, [c["code"] for c in COUNTRIES])
                netflix["fetchedDate"] = kst_date
                netflix_fetched_date = kst_date
                cache_path.write_text(json.dumps({"fetchedDate": kst_date, "data": netflix}, ensure_ascii=False), encoding="utf-8")
                print(f"[collect] netflix: week {netflix['latestWeek']}, countries {len(netflix['countries'])}")

                # 전체 원본 TSV 는 저장하지 않는다. 최신 주간 데이터만 작게 남긴다.
            except Exception as exc:  # noqa: BLE001
                print(f"  ! Netflix TSV 실패: {exc}", file=sys.stderr)
                if cached is not None:
                    netflix = cached.get("data")
                    netflix_fetched_date = cached.get("fetchedDate") or kst_date
                    print("  ~ 이전 캐시를 유지합니다")
    if netflix is None and cache_path.is_file():
        try:
            cached = json.loads(cache_path.read_text(encoding="utf-8"))
            netflix = cached.get("data")
            netflix_fetched_date = cached.get("fetchedDate") or kst_date
        except Exception:  # noqa: BLE001
            netflix = None

    # Netflix 공식 Top 10 포스터 매칭 — Tudum TSV 에는 포스터가 없다.
    #  ① 이미 수집한 JustWatch current 에서 정규화 제목 일치 ② 미매칭은 JustWatch 제목 검색(캐시).
    if netflix is not None:
        poster_cache_path = Path(args.poster_cache)
        poster_cache = {"version": 1, "entries": {}}
        if poster_cache_path.is_file():
            try:
                poster_cache = json.loads(poster_cache_path.read_text(encoding="utf-8"))
            except Exception:  # noqa: BLE001
                poster_cache = {"version": 1, "entries": {}}
        def _save_poster_cache() -> None:
            try:
                poster_cache_path.parent.mkdir(parents=True, exist_ok=True)
                poster_cache_path.write_text(
                    json.dumps(poster_cache, ensure_ascii=False, separators=(",", ":")), encoding="utf-8"
                )
            except Exception as exc:  # noqa: BLE001
                print(f"  ! 포스터 캐시 저장 실패: {exc}", file=sys.stderr)

        deadline = (time.monotonic() + args.poster_time_budget) if args.poster_time_budget > 0 else None
        stats = enrich_netflix_posters(
            netflix, current, poster_cache, kst_date,
            allow_search=not args.skip_poster_search,
            deadline=deadline,
            on_update=_save_poster_cache,
        )
        print(f"[collect] netflix posters: {stats}")
        try:
            _save_poster_cache()
            # 캐시에도 포스터가 채워진 데이터를 되돌려 둔다(다음 실행에서 재검색 없이 재사용).
            if cache_path.parent.is_dir():
                cache_path.write_text(
                    json.dumps({"fetchedDate": netflix_fetched_date or kst_date, "data": netflix}, ensure_ascii=False),
                    encoding="utf-8",
                )
        except Exception as exc:  # noqa: BLE001
            print(f"  ! 포스터 캐시 저장 실패: {exc}", file=sys.stderr)

    rankings = build_rankings(
        current, periods, period_meta, netflix, collect_day, now,
        archive_years=yearly_index["years"], archive_meta=yearly_index["meta"],
    )
    out_dir.mkdir(parents=True, exist_ok=True)
    out_json = json.dumps(rankings, ensure_ascii=False, separators=(",", ":"))
    (out_dir / "rankings.json").write_text(out_json, encoding="utf-8")

    # 직전 실행 순위 저장(다음 실행의 변동 계산용)
    last_payload = {
        "updatedAt": rankings["updatedAt"],
        "ranks": ranks_snapshot(current),
    }
    last_path.write_text(json.dumps(last_payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    # 오프라인 초기 데이터(seed) — 최신 데이터 사본
    seed_path = Path(args.seed_out)
    seed_path.parent.mkdir(parents=True, exist_ok=True)
    seed_path.write_text(out_json, encoding="utf-8")

    partial = out_dir / "rankings.partial.json"
    if partial.exists():
        partial.unlink()

    print(f"[collect] done: {out_dir / 'rankings.json'} ({len(out_json)} bytes), collectDay={collect_day}, "
          f"periods={ {k: v['samples'] for k, v in period_meta.items()} }")
    return 0


if __name__ == "__main__":
    sys.exit(main())
