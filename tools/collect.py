#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
초간단OTT시청률 — 30분 주기 데이터 수집기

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
    {"id": "rly", "nameEn": "Reality", "nameKo": "리얼리티"},
    {"id": "hst", "nameEn": "History", "nameKo": "역사"},
]
GENRE_IDS = {g["id"] for g in GENRES}

OVERALL_LIMIT = 40       # 국가 전체 인기 순위 수집 수
PLATFORM_LIMIT = 16      # OTT 별 인기 순위 수집 수
PERIOD_TOP = 12          # 기간(1일·1주·1달·1년) 집계 상위 개수
HISTORY_POINTS_CAP = 31  # 점수 = 31 - 순위 → 1위=30점 ... 30위=1점
HISTORY_MAX_POINTS = 30  # 정규화 기준(1위 점수)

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
            time.sleep(1.2 * (attempt + 1))
    raise RuntimeError(f"JustWatch query failed: {last}")


# ───────────────────────────── 정규화 도우미 ─────────────────────────────

def resolve_poster(template: str | None) -> str:
    """JustWatch 포스터 템플릿(/poster/123/{profile}/slug.{format}) → 실제 이미지 URL."""
    if not template:
        return ""
    path = template.replace("{profile}", "s166").replace("{format}", "jpg")
    if path.startswith("/"):
        return "https://images.justwatch.com" + path
    return path


def clean_desc(text: str | None) -> str:
    if not text:
        return ""
    t = re.sub(r"\s+", " ", text).strip()
    return t[:160]


def norm_title(title: str) -> str:
    t = unicodedata.normalize("NFKC", title or "").lower()
    t = re.sub(r"[^a-z0-9가-힣]+", "", t)
    return t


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
    return {"platforms": [p["id"] for p, _ in avail_pairs], "lists": lists}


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

def update_daily_snapshot(daily: dict, current: dict, kst_date: str) -> dict:
    """오늘의 일별 파일에 이번 실행의 순위 점수(31-순위)를 누적한다."""
    if daily.get("date") != kst_date:
        daily = {"date": kst_date, "runs": 0, "countries": {}}
    daily["runs"] = int(daily.get("runs", 0)) + 1
    for code, cdata in current.items():
        cd = daily.setdefault("countries", {}).setdefault(code, {})
        for key, items in cdata["lists"].items():
            kd = cd.setdefault(key, {})
            for it in items[:30]:
                pts = max(1, HISTORY_POINTS_CAP - it["rank"])
                rec = kd.get(it["id"])
                if rec is None:
                    rec = {
                        "id": it["id"], "t": it["title"], "y": it.get("year", 0), "ty": it.get("type", "S"),
                        "g": it.get("genres", []), "p": it.get("poster", ""), "pl": it.get("platforms", []),
                        "pts": 0, "n": 0, "best": 99,
                    }
                    kd[it["id"]] = rec
                rec["pts"] += pts
                rec["n"] += 1
                rec["best"] = min(rec["best"], it["rank"])
                if it.get("poster"):
                    rec["p"] = it["poster"]
                if it.get("platforms"):
                    rec["pl"] = it["platforms"]
        # 오늘 파일이 너무 커지지 않게 상위 60개(전체)·상위 20개(OTT별)만 유지
        for key in list(cd.keys()):
            kd = cd[key]
            cap = 60 if key == "all" else 20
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


def aggregate_period(daily_files: list, code: str, key: str, top: int = PERIOD_TOP) -> list:
    """일별 스냅샷들을 합쳐 (평균 점수 → 0..100 지수) 상위 목록을 만든다."""
    totals: dict[str, dict] = {}
    for d in daily_files:
        cd = ((d.get("countries") or {}).get(code) or {}).get(key) or {}
        for tid, rec in cd.items():
            agg = totals.get(tid)
            if agg is None:
                agg = {
                    "id": tid, "title": rec.get("t", ""), "year": rec.get("y", 0), "type": rec.get("ty", "S"),
                    "genres": rec.get("g", []), "poster": rec.get("p", ""), "platforms": rec.get("pl", []),
                    "pts": 0, "n": 0,
                }
                totals[tid] = agg
            agg["pts"] += int(rec.get("pts", 0))
            agg["n"] += int(rec.get("n", 0))
            if rec.get("p"):
                agg["poster"] = rec["p"]
            if rec.get("pl"):
                agg["platforms"] = rec["pl"]
    ranked = []
    for agg in totals.values():
        if agg["n"] <= 0:
            continue
        avg = agg["pts"] / agg["n"]            # 1..30
        score = int(round(avg / HISTORY_MAX_POINTS * 100))
        ranked.append((avg, score, agg))
    ranked.sort(key=lambda x: (-x[0], x[2]["id"]))
    out = []
    for i, (avg, score, agg) in enumerate(ranked[:top]):
        out.append({
            "id": agg["id"], "title": agg["title"], "year": agg["year"], "type": agg["type"],
            "genres": agg["genres"], "poster": agg["poster"], "platforms": agg["platforms"],
            "rank": i + 1, "score": max(1, min(100, score)), "samples": agg["n"],
            "delta": 0, "isNew": False,
        })
    return out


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
                   collect_day: int, updated_at: dt.datetime) -> dict:
    updated_kst = updated_at.astimezone(KST)
    data = {
        "schema": 1,
        "appVersion": "1.0.0",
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
        "current": current,
        "periods": periods,
        "netflix": netflix or {"latestWeek": "", "countries": {}, "globalWeekly": []},
    }
    return data


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="초간단OTT시청률 수집기")
    ap.add_argument("--out", default=str(ROOT / "docs" / "data"))
    ap.add_argument("--seed-out", default=str(ROOT / "app" / "src" / "main" / "assets" / "seed_rankings.json"))
    ap.add_argument("--netflix-cache", default=str(ROOT / "docs" / "data" / "netflix_official.json"))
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

    # Netflix 공식 Top 10 — 하루 1회 갱신(캐시), --force-netflix 로 강제
    netflix = None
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
            print(f"[collect] netflix: using today's cache (week {netflix.get('latestWeek')})")
        else:
            try:
                print("[collect] netflix: downloading Tudum TSV …")
                g_tsv = http_get_text(NF_GLOBAL_URL)
                c_tsv = http_get_text(NF_COUNTRIES_URL)
                netflix = build_netflix_official(g_tsv, c_tsv, [c["code"] for c in COUNTRIES])
                netflix["fetchedDate"] = kst_date
                cache_path.write_text(json.dumps({"fetchedDate": kst_date, "data": netflix}, ensure_ascii=False), encoding="utf-8")
                print(f"[collect] netflix: week {netflix['latestWeek']}, countries {len(netflix['countries'])}")

                # 전체 원본 TSV 는 저장하지 않는다. 최신 주간 데이터만 작게 남긴다.
            except Exception as exc:  # noqa: BLE001
                print(f"  ! Netflix TSV 실패: {exc}", file=sys.stderr)
                if cached is not None:
                    netflix = cached.get("data")
                    print("  ~ 이전 캐시를 유지합니다")
    if netflix is None and cache_path.is_file():
        try:
            netflix = json.loads(cache_path.read_text(encoding="utf-8")).get("data")
        except Exception:  # noqa: BLE001
            netflix = None

    rankings = build_rankings(current, periods, period_meta, netflix, collect_day, now)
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
