#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""tools/collect.py 단위 테스트 — python3 -m unittest tools/test_collect.py"""
from __future__ import annotations

import datetime as dt
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import collect  # noqa: E402


class HelperTest(unittest.TestCase):
    def test_resolve_poster(self):
        self.assertEqual(
            collect.resolve_poster("/poster/359544722/{profile}/the-90s-club.{format}"),
            "https://images.justwatch.com/poster/359544722/s332/the-90s-club.jpg",
        )
        self.assertEqual(collect.resolve_poster(None), "")
        self.assertEqual(collect.resolve_poster(""), "")
        # s222 는 400 이라 쓰지 않는다(s332·s166 모두 image/jpeg 200 실측)
        self.assertNotIn("s222", collect.resolve_poster("/poster/1/{profile}/a.{format}"))

    def test_normalize_poster_url(self):
        self.assertEqual(
            collect.normalize_poster_url("//images.justwatch.com/poster/1/{profile}/a.{format}"),
            "https://images.justwatch.com/poster/1/s332/a.jpg",
        )
        self.assertEqual(
            collect.normalize_poster_url("/poster/1/{profile}/a.{format}"),
            "https://images.justwatch.com/poster/1/s332/a.jpg",
        )
        self.assertEqual(
            collect.normalize_poster_url("http://images.justwatch.com/poster/1/s166/a.webp"),
            "https://images.justwatch.com/poster/1/s332/a.jpg",
        )
        self.assertEqual(
            collect.normalize_poster_url("https://images.justwatch.com/poster/1/s166/a.avif"),
            "https://images.justwatch.com/poster/1/s332/a.jpg",
        )
        self.assertEqual(collect.normalize_poster_url(""), "")
        self.assertEqual(collect.normalize_poster_url(None), "")

    def test_clean_desc_trims_and_flattens(self):
        self.assertEqual(collect.clean_desc("  hello \n  world  "), "hello world")
        self.assertEqual(len(collect.clean_desc("x" * 500)), 160)
        self.assertEqual(collect.clean_desc(None), "")

    def test_normalize_jw_node(self):
        node = {
            "objectId": 42257,
            "objectType": "SHOW",
            "content": {
                "title": "시그널",
                "originalReleaseYear": 2016,
                "posterUrl": "/poster/251933459/{profile}/signal.{format}",
                "shortDescription": "줄거리",
                "genres": [{"shortName": "drm"}, {"shortName": "zzz"}, {"shortName": "crm"}],
            },
            "offers": [{"package": {"shortName": "nfx"}}, {"package": {"shortName": "nfa"}},
                       {"package": {"shortName": "hlu"}}, {"package": {"shortName": "amp"}}],
        }
        item = collect.normalize_jw_node(node, 2, "ko")
        self.assertEqual(item["id"], "42257")
        self.assertEqual(item["type"], "S")
        self.assertEqual(item["genres"], ["drm", "crm"])
        self.assertEqual(item["rank"], 2)
        self.assertEqual(item["year"], 2016)
        self.assertEqual(item["poster"], "https://images.justwatch.com/poster/251933459/s332/signal.jpg")
        self.assertEqual(collect.platforms_from_offers(node["offers"]), ["nfx", "prv"])

    def test_platform_mapping_covers_country_specific_codes(self):
        self.assertEqual(collect.JW_TO_PLATFORM["amp"], "prv")   # US/JP Prime Video
        self.assertEqual(collect.JW_TO_PLATFORM["prv"], "prv")   # KR Prime Video
        self.assertEqual(collect.JW_TO_PLATFORM["mxx"], "mxx")   # HBO Max
        self.assertEqual(collect.JW_TO_PLATFORM["tvk"], "tvk")   # TVING
        self.assertEqual(collect.JW_TO_PLATFORM["wav"], "wav")   # wavve
        self.assertEqual(collect.JW_TO_PLATFORM["cou"], "cou")   # Coupang Play

    def test_genre_ids_are_the_verified_justwatch_codes(self):
        for g in ["drm", "act", "cmy", "trl", "rma", "scf", "ani", "doc", "crm", "fnt", "rly", "hst"]:
            self.assertIn(g, collect.GENRE_IDS)

    def test_v103_rly_is_named_variety_and_reality(self):
        rly = [g for g in collect.GENRES if g["id"] == "rly"][0]
        self.assertEqual(rly["nameEn"], "Variety & Reality")
        self.assertEqual(rly["nameKo"], "예능·리얼리티")

    def test_v103_collects_top100_and_genre_minimum_100(self):
        self.assertGreaterEqual(collect.OVERALL_LIMIT, 100)
        self.assertGreaterEqual(collect.PLATFORM_LIMIT, 100)
        self.assertEqual(collect.OVERALL_LIMIT, 100)
        self.assertEqual(collect.PLATFORM_LIMIT, 100)
        # 장르별 100개 보장 — 장르 보강 상위 개수도 최소치와 같아야 한다(JustWatch first 최대 100)
        self.assertEqual(collect.GENRE_MIN_TITLES, 100)
        self.assertEqual(collect.GENRE_TOP_LIMIT, 100)

    def test_genre_batch_size_respects_justwatch_complexity_limit(self):
        # 실측: alias 1개·first 50 = complexity 12,650 → 한 요청 한도 350,000.
        # 같은 한도에서 first 100 이면 alias 1개 = 25,300 → edges(alias 수 × first) 합 1,350 이하일 때만 통과
        # (13개 1,300 = 328,900 통과 · 14개 1,400 = 354,200 거부).
        self.assertLessEqual(collect.genre_batch_size() * collect.GENRE_TOP_LIMIT, 1350)
        self.assertEqual(collect.genre_batch_size(), 13)
        self.assertLessEqual(collect.genre_batch_size() * collect.GENRE_TOP_LIMIT * 253, 350000)
        self.assertGreater((collect.genre_batch_size() + 1) * collect.GENRE_TOP_LIMIT * 253, 350000)


def _item(i: int, genres: list) -> dict:
    return {
        "id": str(i), "title": f"T{i}", "year": 2020, "type": "S", "genres": genres,
        "poster": "p", "desc": "", "rank": i,
    }


class GenreBoostTest(unittest.TestCase):
    def _fake_jw(self, calls: list, per_alias: int = 100):
        """alias 로 묶인 장르 보강 쿼리를 흉내 낸다 — 각 alias 마다 first 만큼(기본 100개) 돌려준다."""
        import re as _re

        def fake(query, variables):
            calls.append(query)
            out = {}
            for m in _re.finditer(r"(g\d+_[a-z]+_[a-z]+): popularTitles\(.*?filter: \{genres: \[\"([a-z]+)\"\]", query):
                alias, gid = m.group(1), m.group(2)
                edges = []
                for i in range(per_alias):
                    node = {
                        "objectId": 1000 + i, "objectType": "SHOW",
                        "content": {
                            "title": f"{gid}-{i}", "originalReleaseYear": 2024,
                            "posterUrl": "/poster/1/{profile}/p.{format}", "shortDescription": "d",
                            "genres": [{"shortName": "drm"}],
                        },
                        "offers": [{"package": {"shortName": "tvk"}}],
                    }
                    edges.append({"node": node})
                out[alias] = {"edges": edges}
            return out

        return fake

    def test_deficit_genres_are_boosted_to_100_with_genre_tag_and_rank(self):
        # tvk: drm 100개(≥100, 보강 불필요)·rly 1개·doc 0개 → 100개 미만 장르만 보강 대상
        items = [_item(i, ["drm"]) for i in range(1, 101)]
        items.append(_item(101, ["drm", "rly"]))
        items = [dict(x, rank=i + 1) for i, x in enumerate(items)]
        calls = []
        with mock.patch.object(collect, "jw_query", side_effect=self._fake_jw(calls)):
            boost = collect.fetch_genre_boost(
                "KR", "ko", {"tvk": items}, {"tvk": "tvk"},
                {str(1000 + i): ["tvk"] for i in range(100)}, {"tvk": 2}, sleep_s=0.0,
            )
        self.assertIn("tvk", boost)
        # drm 은 100개로 충분 → 보강 안 함
        self.assertNotIn("drm", boost["tvk"])
        # 100개 미만인 11개 장르만 보강
        for gid in collect.GENRE_IDS:
            if gid == "drm":
                continue
            self.assertIn(gid, boost["tvk"])
            glist = boost["tvk"][gid]
            self.assertEqual(len(glist), 100)
            self.assertEqual([x["rank"] for x in glist], list(range(1, 101)))
            # JustWatch 장르 필터가 고른 작품은 표시 장르 3개 안에 반드시 그 장르가 남는다
            for it in glist:
                self.assertIn(gid, it["genres"])
                self.assertLessEqual(len(it["genres"]), 3)
                self.assertEqual(it["platforms"][0], "tvk")
                self.assertNotIn("delta", it)
                self.assertEqual(it["desc"], "")
        # GraphQL 요청은 first: 100 으로 100개를 요청한다
        self.assertIn("first: 100", calls[0])
        # GraphQL alias 로 묶어 요청 수를 줄인다(장르 수보다 훨씬 적은 요청)
        self.assertLessEqual(len(calls), 2)

    def test_small_catalog_under_100_is_not_queried(self):
        calls = []
        with mock.patch.object(collect, "jw_query", side_effect=self._fake_jw(calls)):
            boost = collect.fetch_genre_boost(
                "KR", "ko", {"cou": [_item(i, ["drm"]) for i in range(1, 100)]},
                {"cou": "cou"}, {}, {"cou": 4}, sleep_s=0.0,
            )
        self.assertEqual(boost, {})
        self.assertEqual(calls, [])

    def test_list_with_all_genres_at_100_makes_no_request(self):
        # 12개 장르가 저마다 100개씩 겹치도록 100개 작품에 12개 장르를 모두 싣는다
        all_genres = [g["id"] for g in collect.GENRES]
        items = [_item(i, list(all_genres)) for i in range(1, 101)]
        calls = []
        with mock.patch.object(collect, "jw_query", side_effect=self._fake_jw(calls)):
            boost = collect.fetch_genre_boost("KR", "ko", {"all": items}, {}, {}, {"all": 0}, sleep_s=0.0)
        self.assertEqual(boost, {})
        self.assertEqual(calls, [])

    def test_alias_batches_stay_under_complexity_limit(self):
        # 목록 5개 × 부족 장르 11개 = alias 55개 → 한 요청에 13개씩, 13+13+13+13+3 = 5요청
        import re as _re
        lists = {}
        for key in ("tvk", "wav", "dnp", "nfx", "prv"):
            lists[key] = [dict(x, rank=i + 1) for i, x in enumerate([_item(i, ["drm"]) for i in range(1, 101)])]
        calls = []
        with mock.patch.object(collect, "jw_query", side_effect=self._fake_jw(calls, per_alias=100)):
            collect.fetch_genre_boost(
                "KR", "ko", lists, {k: k for k in lists}, {}, {k: i for i, k in enumerate(lists)}, sleep_s=0.0,
            )
        self.assertEqual(len(calls), 5)
        for q in calls:
            aliases = _re.findall(r"g\d+_[a-z]+_[a-z]+: popularTitles", q)
            self.assertLessEqual(len(aliases), 13)
            firsts = {int(x) for x in _re.findall(r"first: (\d+)", q)}
            self.assertEqual(firsts, {100})


class HistoryTest(unittest.TestCase):
    def _current(self, ranks):
        items = []
        for i, (tid, title) in enumerate(ranks, start=1):
            items.append({
                "id": tid, "title": title, "year": 2020, "type": "S", "genres": ["drm"],
                "poster": "p", "desc": "", "rank": i, "platforms": ["nfx"], "delta": 0, "isNew": False,
            })
        return {"KR": {"platforms": ["nfx"], "lists": {"all": items, "nfx": [dict(x) for x in items[:3]]}}}

    def test_update_daily_snapshot_accumulates_points(self):
        cur = self._current([("1", "A"), ("2", "B")])
        daily = collect.update_daily_snapshot({}, cur, "2027-01-01")
        self.assertEqual(daily["runs"], 1)
        self.assertEqual(daily["countries"]["KR"]["all"]["1"]["pts"], 30)
        # 1위=30점 … 100위=1점 선형 배점 → 2위는 29.71점
        self.assertAlmostEqual(daily["countries"]["KR"]["all"]["2"]["pts"], 29.71, places=2)
        daily = collect.update_daily_snapshot(daily, cur, "2027-01-01")
        self.assertEqual(daily["runs"], 2)
        self.assertEqual(daily["countries"]["KR"]["all"]["1"]["n"], 2)
        self.assertEqual(daily["countries"]["KR"]["all"]["1"]["pts"], 60)
        self.assertAlmostEqual(daily["countries"]["KR"]["all"]["2"]["pts"], 59.42, places=2)
        # 새 날짜면 초기화
        fresh = collect.update_daily_snapshot(daily, cur, "2027-01-02")
        self.assertEqual(fresh["date"], "2027-01-02")
        self.assertEqual(fresh["runs"], 1)

    def test_period_points_spans_top_100_linearly(self):
        # 1일·1주·1달·1년 누적 목록 100개 — 1위=30점 … 100위=1점
        self.assertEqual(collect.period_points(1), 30.0)
        self.assertEqual(collect.period_points(100), 1.0)
        self.assertAlmostEqual(collect.period_points(2), 29.71, places=2)
        pts = [collect.period_points(r) for r in range(1, 101)]
        self.assertEqual(pts, sorted(pts, reverse=True))
        self.assertEqual(len(set(pts)), 100)
        # 범위를 벗어난 순위는 1~100으로 고정
        self.assertEqual(collect.period_points(0), 30.0)
        self.assertEqual(collect.period_points(150), 1.0)

    def test_daily_snapshot_keeps_top100_and_aggregates_100(self):
        def items_of(n):
            return [{"id": str(i), "title": f"T{i}", "year": 2020, "type": "S", "genres": ["drm"],
                     "poster": "p", "desc": "", "rank": i, "platforms": ["nfx"], "delta": 0, "isNew": False}
                    for i in range(1, n + 1)]
        items = items_of(100)
        cur = {"KR": {"platforms": ["nfx"], "lists": {"all": items, "nfx": [dict(x) for x in items]}}}
        daily = collect.update_daily_snapshot({}, cur, "2027-01-01")
        self.assertEqual(len(daily["countries"]["KR"]["all"]), 100)
        self.assertEqual(len(daily["countries"]["KR"]["nfx"]), 100)
        out = collect.aggregate_period([daily], "KR", "all")
        self.assertEqual(len(out), 100)
        self.assertEqual([o["rank"] for o in out], list(range(1, 101)))
        self.assertEqual(out[0]["id"], "1")
        self.assertEqual(out[0]["score"], 100)
        self.assertEqual(out[99]["id"], "100")
        self.assertEqual(out[99]["score"], 3)
        # 목록이 100개를 넘어도 스냅샷은 상위 100개만 유지
        more = items + [dict(x, id=str(1000 + i), rank=100 + i) for i, x in enumerate(items_of(10), start=1)]
        cur2 = {"KR": {"platforms": ["nfx"], "lists": {"all": more}}}
        daily2 = collect.update_daily_snapshot({}, cur2, "2027-01-02")
        self.assertEqual(len(daily2["countries"]["KR"]["all"]), 100)
        self.assertNotIn("1001", daily2["countries"]["KR"]["all"])

    def test_aggregate_period_ranks_by_average_points(self):
        # 1일: A 1위(30점) / B 2위(29점), 2일: B 1위(30) / A 2위(29) → 평균 동률(29.5) → id 순
        d1 = {"countries": {"KR": {"all": {
            "1": {"t": "A", "y": 2020, "ty": "S", "g": ["drm"], "p": "pa", "pl": ["nfx"], "pts": 30, "n": 1},
            "2": {"t": "B", "y": 2021, "ty": "M", "g": ["cmy"], "p": "pb", "pl": ["nfx"], "pts": 29, "n": 1},
        }}}}
        d2 = {"countries": {"KR": {"all": {
            "1": {"t": "A", "y": 2020, "ty": "S", "g": ["drm"], "p": "pa", "pl": ["nfx"], "pts": 29, "n": 1},
            "2": {"t": "B", "y": 2021, "ty": "M", "g": ["cmy"], "p": "pb", "pl": ["nfx"], "pts": 30, "n": 1},
            "3": {"t": "C", "y": 2022, "ty": "S", "g": [], "p": "pc", "pl": [], "pts": 28, "n": 1},
        }}}}
        out = collect.aggregate_period([d1, d2], "KR", "all")
        self.assertEqual(len(out), 3)
        by_title = {o["title"]: o for o in out}
        self.assertEqual(by_title["C"]["score"], 93)          # 28/30*100 = 93.3
        self.assertEqual(by_title["A"]["samples"], 2)
        self.assertEqual(by_title["A"]["score"], 98)          # 29.5/30*100 = 98.3
        self.assertEqual(out[0]["rank"], 1)

    def test_apply_deltas_up_down_new_and_first_run(self):
        cur = self._current([("1", "A"), ("2", "B"), ("3", "C")])
        collect.apply_deltas(cur, None, had_last_run=False)
        self.assertTrue(all(i["delta"] == 0 and i["isNew"] is False for i in cur["KR"]["lists"]["all"]))
        last = {"ranks": {"KR": {"all": {"1": 2, "2": 1}, "nfx": {}}}}
        collect.apply_deltas(cur, last, had_last_run=True)
        items = cur["KR"]["lists"]["all"]
        self.assertEqual(items[0]["delta"], 1)     # 2위 → 1위 ▲1
        self.assertEqual(items[1]["delta"], -1)    # 1위 → 2위 ▼1
        self.assertIsNone(items[2]["delta"])
        self.assertTrue(items[2]["isNew"])

    def test_build_periods_reads_daily_files_within_window(self):
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            (hist / "daily").mkdir()
            today = dt.date(2027, 1, 10)
            for off, pts in [(0, 30), (1, 29), (20, 5)]:
                day = (today - dt.timedelta(days=off)).isoformat()
                rec = {"KR": {"all": {"1": {"t": "A", "y": 2020, "ty": "S", "g": ["drm"], "p": "p",
                                            "pl": ["nfx"], "pts": pts, "n": 1}}}}
                (hist / "daily" / f"{day}.json").write_text(json.dumps({"date": day, "runs": 1, "countries": rec}))
            cur = self._current([("1", "A")])
            periods, meta = collect.build_periods(hist, today, cur)
            self.assertEqual(meta["1d"]["samples"], 1)
            self.assertFalse(meta["1d"]["partial"])
            self.assertEqual(meta["7d"]["samples"], 2)
            self.assertTrue(meta["7d"]["partial"])
            self.assertEqual(meta["30d"]["samples"], 3)
            self.assertEqual(periods["7d"]["KR"]["all"][0]["score"], 98)  # (30+29)/2/30*100
            self.assertEqual(periods["30d"]["KR"]["all"][0]["samples"], 3)

    # ───────────────────────── v1.0.4 KR 기간별 장르(byGenre) ─────────────────────────

    def _cur_with_genre(self, n: int = 100) -> dict:
        """KR 전체 100개 + byGenre.all.rly 100개(장르 순위 1..100), US 도 byGenre 보유(누적 제외 확인용)."""
        def items(prefix, genre):
            return [{"id": f"{prefix}{i}", "title": f"{prefix}{i}", "year": 2020, "type": "S", "genres": [genre],
                     "poster": "p", "desc": "", "rank": i, "platforms": ["nfx"], "delta": 0, "isNew": False}
                    for i in range(1, n + 1)]
        kr = {"platforms": ["nfx"], "lists": {"all": items("a", "drm"), "nfx": items("a", "drm")[:3]},
              "byGenre": {"all": {"rly": items("r", "rly"), "drm": items("d", "drm")}, "nfx": {"rly": items("x", "rly")}}}
        us = {"platforms": ["nfx"], "lists": {"all": items("u", "drm")},
              "byGenre": {"all": {"rly": items("ur", "rly")}}}
        return {"KR": kr, "US": us}

    def test_v104_daily_snapshot_accumulates_kr_genre_lists_only(self):
        cur = self._cur_with_genre(100)
        daily = collect.update_daily_snapshot({}, cur, "2027-01-02")
        kr = daily["countries"]["KR"]
        # KR 전체(all) 장르 목록은 기존과 같이 "bg:<장르>" 키로 누적한다(이전 daily 파일과 호환).
        self.assertEqual(len(kr["bg:rly"]), 100)
        self.assertEqual(len(kr["bg:drm"]), 100)
        self.assertEqual(kr["bg:rly"]["r1"]["pts"], 30.0)
        self.assertEqual(kr["bg:rly"]["r100"]["pts"], 1.0)
        self.assertEqual(kr["bg:rly"]["r1"]["g"], ["rly"])
        # 개별 OTT(nfx)의 장르 목록도 "bg:<OTT>:<장르>" 키로 함께 누적한다.
        self.assertEqual(len(kr["bg:nfx:rly"]), 100)
        self.assertEqual(kr["bg:nfx:rly"]["x1"]["pts"], 30.0)
        self.assertEqual(kr["bg:nfx:rly"]["x100"]["pts"], 1.0)
        self.assertEqual(kr["bg:nfx:rly"]["x1"]["g"], ["rly"])
        # 기존 전체·OTT별 목록은 그대로
        self.assertEqual(len(kr["all"]), 100)
        self.assertEqual(len(kr["nfx"]), 3)
        # KR 이 아닌 국가는 장르 누적을 만들지 않는다(파일 크기 절약)
        self.assertFalse(any(k.startswith("bg:") for k in daily["countries"]["US"].keys()))
        # 두 번 누적하면 점수·횟수가 합산된다
        daily2 = collect.update_daily_snapshot(daily, cur, "2027-01-02")
        self.assertEqual(daily2["countries"]["KR"]["bg:rly"]["r1"]["pts"], 60.0)
        self.assertEqual(daily2["countries"]["KR"]["bg:rly"]["r1"]["n"], 2)
        self.assertEqual(daily2["countries"]["KR"]["bg:nfx:rly"]["x1"]["pts"], 60.0)
        self.assertEqual(daily2["countries"]["KR"]["bg:nfx:rly"]["x1"]["n"], 2)

    def test_v104_bg_key_is_backward_compatible_for_all_and_namespaced_per_ott(self):
        self.assertEqual(collect.bg_key("all", "rly"), "bg:rly")
        self.assertEqual(collect.bg_key("tvk", "rly"), "bg:tvk:rly")
        self.assertEqual(collect.bg_key("nfx", "rly"), "bg:nfx:rly")
        self.assertNotEqual(collect.bg_key("tvk", "rly"), collect.bg_key("all", "rly"))

    def test_v104_build_periods_has_kr_period_bygenre_with_100(self):
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            (hist / "daily").mkdir()
            today = dt.date(2027, 1, 10)
            cur = self._cur_with_genre(100)
            # 이틀치 일별 스냅샷(2일 전 = 어제 순위가 조금 다른 상태)
            daily = collect.update_daily_snapshot({}, cur, "2027-01-09")
            (hist / "daily" / "2027-01-09.json").write_text(json.dumps(daily, ensure_ascii=False))
            # 오늘은 rly 2위·1위가 뒤바뀐 목록으로 누적
            cur2 = self._cur_with_genre(100)
            rly = cur2["KR"]["byGenre"]["all"]["rly"]
            rly[0], rly[1] = dict(rly[1], rank=1), dict(rly[0], rank=2)
            for i, it in enumerate(rly[2:], start=3):
                it["rank"] = i
            daily_today = collect.update_daily_snapshot({}, cur2, "2027-01-10")
            (hist / "daily" / "2027-01-10.json").write_text(json.dumps(daily_today, ensure_ascii=False))
            periods, meta = collect.build_periods(hist, today, cur)
            self.assertEqual(meta["1d"]["samples"], 1)
            for pid in ("1d", "7d", "30d", "365d"):
                bg = periods[pid]["KR"]["byGenre"]["all"]
                self.assertEqual(len(bg["rly"]), 100, pid)
                self.assertEqual(len(bg["drm"]), 100, pid)
                self.assertEqual([x["rank"] for x in bg["rly"]], list(range(1, 101)))
                self.assertTrue(all("rly" in x["genres"] for x in bg["rly"]))
                self.assertTrue(all(x["score"] in range(1, 101) for x in bg["rly"]))
                self.assertIn("samples", bg["rly"][0])
                # 개별 OTT(nfx) 도 기간별 장르 목록이 100개씩 만들어진다(v1.0.4 이후: KR 모든 OTT).
                self.assertEqual(set(periods[pid]["KR"]["byGenre"].keys()), {"all", "nfx"}, pid)
                nfx_bg = periods[pid]["KR"]["byGenre"]["nfx"]
                self.assertEqual(len(nfx_bg["rly"]), 100, pid)
                self.assertEqual([x["rank"] for x in nfx_bg["rly"]], list(range(1, 101)))
                self.assertTrue(all("rly" in x["genres"] for x in nfx_bg["rly"]))
                self.assertEqual(nfx_bg["rly"][0]["id"], "x1")
                # nfx 에는 rly 만 있는 데이터 — drm 키는 만들지 않는다
                self.assertNotIn("drm", nfx_bg)
            # 1일은 오늘 파일만 사용 — rly 1위는 r2(오늘 1위)
            self.assertEqual(periods["1d"]["KR"]["byGenre"]["all"]["rly"][0]["id"], "r2")
            # 7일은 이틀치 평균
            self.assertEqual(periods["7d"]["KR"]["byGenre"]["all"]["rly"][0]["samples"], 2)
            # 기존 KR · US 기간 목록은 byGenre 와 별개로 그대로
            self.assertEqual(len(periods["1d"]["KR"]["all"]), 100)
            self.assertEqual(periods["1d"]["KR"]["nfx"][0]["rank"], 1)
            # KR 이 아닌 국가에는 byGenre 키가 없다
            self.assertNotIn("byGenre", periods["1d"]["US"])
            self.assertNotIn("byGenre", periods["7d"]["US"])

    def test_v104_old_daily_files_without_genre_keys_still_build(self):
        # 기존(v1.0.3) daily 파일에는 bg:* 키가 없다 → 그 날짜는 장르 누적 0으로 건너뛰고 오늘 것만 집계
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            (hist / "daily").mkdir()
            today = dt.date(2027, 1, 10)
            old = {"KR": {"all": {"1": {"t": "A", "y": 2020, "ty": "S", "g": ["rly"], "p": "p",
                                        "pl": ["nfx"], "pts": 30, "n": 1}}}}
            (hist / "daily" / "2027-01-09.json").write_text(json.dumps({"date": "2027-01-09", "runs": 1, "countries": old}))
            cur = self._cur_with_genre(100)
            daily_today = collect.update_daily_snapshot({}, cur, "2027-01-10")
            (hist / "daily" / "2027-01-10.json").write_text(json.dumps(daily_today, ensure_ascii=False))
            periods, _ = collect.build_periods(hist, today, cur)
            self.assertEqual(len(periods["7d"]["KR"]["byGenre"]["all"]["rly"]), 100)
            # 첫 번째 표본은 오늘 것 1개
            self.assertEqual(periods["7d"]["KR"]["byGenre"]["all"]["rly"][0]["samples"], 1)


class NetflixTest(unittest.TestCase):
    GLOBAL = (
        "week\tcategory\tweekly_rank\tshow_title\tseason_title\tweekly_hours_viewed\truntime\tweekly_views\tcumulative_weeks_in_top_10\n"
        "2026-12-06\tTV (English)\t1\tOLD SHOW\tOld: Season 1\t1000\t1\t500\t5\n"
        "2026-12-27\tFilms (English)\t1\tBig Film\tN/A\t50800000\t2.4\t20900000\t1\n"
        "2026-12-27\tTV (Non-English)\t1\tKorean Show\tKorean Show: Season 2\t9000000\t1\t3000000\t3\n"
        "2026-12-27\tTV (English)\t1\tUS Show\tUS Show: Season 1\t8000000\t1\t2500000\t2\n"
    )
    COUNTRIES = (
        "country_name\tcountry_iso2\tweek\tcategory\tweekly_rank\tshow_title\tseason_title\tcumulative_weeks_in_top_10\n"
        "South Korea\tKR\t2026-12-27\tTV\t1\tKorean Show\tKorean Show: Season 2\t3\n"
        "South Korea\tKR\t2026-12-27\tFilms\t1\tBig Film\tN/A\t1\n"
        "South Korea\tKR\t2026-12-20\tTV\t1\tKorean Show\tKorean Show: Season 2\t2\n"
        "South Korea\tKR\t2026-12-20\tTV\t2\tOther Show\tOther Show: Season 1\t1\n"
        "United States\tUS\t2026-12-27\tTV\t1\tUS Show\tUS Show: Season 1\t2\n"
    )

    def test_build_netflix_official(self):
        out = collect.build_netflix_official(self.GLOBAL, self.COUNTRIES, ["KR", "US"])
        self.assertEqual(out["latestWeek"], "2026-12-27")
        self.assertEqual(out["globalLatestWeek"], "2026-12-27")
        self.assertEqual(out["globalWeekly"][0]["title"], "Big Film")
        self.assertEqual(out["globalWeekly"][0]["views"], 20900000)
        self.assertEqual(len(out["globalWeekly"]), 3)
        kr = out["countries"]["KR"]
        self.assertTrue(kr["week"])
        # 주간: 점수 = 11-순위 → TV1위(10) 와 Films1위(10) 동률, 합산
        titles = [x["title"] for x in kr["week"]]
        self.assertIn("Big Film", titles)
        self.assertIn("Korean Show", titles)
        # 월간: Korean Show 2주 연속(10+10) + Other Show(10) → Korean Show 최상위
        self.assertEqual(kr["month"][0]["title"], "Korean Show")
        self.assertEqual(kr["month"][0]["weeks"], 2)   # 이 창(2주) 안에서 Top10 에 오른 주 수
        # 연간도 동일하게 계산됨
        self.assertTrue(kr["year"])
        self.assertEqual(out["countries"]["US"]["week"][0]["title"], "US Show")
        self.assertNotIn("FR", out["countries"])


class PosterMatchTest(unittest.TestCase):
    def _current(self):
        return {
            "KR": {"platforms": ["nfx"], "lists": {"all": [
                {"id": "1", "title": "Good Partner", "type": "S", "poster": "https://images.justwatch.com/poster/356387758/s332/good-partner-2024.jpg", "platforms": ["nfx"], "rank": 1},
                {"id": "2", "title": "Nine to Six", "type": "S", "poster": "https://images.justwatch.com/poster/356994699/s166/nine-to-six.jpg", "platforms": ["nfx"], "rank": 2},
            ]}},
            "US": {"platforms": ["nfx"], "lists": {"all": [
                {"id": "3", "title": "Good Partner", "type": "S", "poster": "https://images.justwatch.com/poster/356387758/s332/good-partner-2024.jpg", "platforms": ["nfx"], "rank": 1},
            ]}},
        }

    def test_build_poster_index_and_lookup_normalizes_title(self):
        idx = collect.build_poster_index(self._current())
        self.assertEqual(
            collect.lookup_poster_in_index(idx, "good partner"),
            "https://images.justwatch.com/poster/356387758/s332/good-partner-2024.jpg",
        )
        # s166 으로 들어 있어도 s332 로 정규화된다
        self.assertEqual(
            collect.lookup_poster_in_index(idx, "Nine to Six"),
            "https://images.justwatch.com/poster/356994699/s332/nine-to-six.jpg",
        )
        self.assertEqual(collect.lookup_poster_in_index(idx, "없는 제목"), "")

    def test_enrich_netflix_posters_direct_match_cache_and_search_fallback(self):
        netflix = {
            "latestWeek": "2026-12-27",
            "globalWeekly": [{"rank": 1, "title": "Good Partner", "type": "TV"}],
            "countries": {
                "KR": {
                    "week": [
                        {"rank": 1, "title": "Good Partner", "type": "TV"},
                        {"rank": 2, "title": "Mission: Cross 2", "type": "Films"},
                        {"rank": 3, "title": "Unknown Film", "type": "Films"},
                    ],
                    "month": [{"rank": 1, "title": "Mission: Cross 2", "type": "Films"}],
                    "year": [{"rank": 1, "title": "Good Partner", "type": "TV"}],
                }
            },
        }
        calls = []

        def fake_search(title, country="US", sleep_s=0.0):
            calls.append((title, country))
            if title == "Mission: Cross 2":
                return {"poster": "/poster/358086200/{profile}/keuroseu-2-2026.{format}", "matchedTitle": "Mission: Cross 2"}
            return {}

        cache = {"version": 1, "entries": {}}
        stats = collect.enrich_netflix_posters(netflix, self._current(), cache, "2027-01-01", search_fn=fake_search, sleep_s=0.0)
        kr = netflix["countries"]["KR"]
        # 1순위: JustWatch current 정규화 제목 일치
        self.assertEqual(kr["week"][0]["poster"], "https://images.justwatch.com/poster/356387758/s332/good-partner-2024.jpg")
        # 2순위: JustWatch 제목 검색 → s332 .jpg 로 정규화
        self.assertEqual(kr["week"][1]["poster"], "https://images.justwatch.com/poster/358086200/s332/keuroseu-2-2026.jpg")
        # 같은 제목이 월간에도 채워진다(검색은 한 번만)
        self.assertEqual(kr["month"][0]["poster"], "https://images.justwatch.com/poster/358086200/s332/keuroseu-2-2026.jpg")
        # 미매칭은 비워 두고, 같은 날 반복 검색하지 않는다
        self.assertNotIn("poster", kr["week"][2])
        self.assertEqual([c for c in calls if c[0] == "Mission: Cross 2"], [("Mission: Cross 2", "KR")])
        self.assertIn("KR|missioncross2", cache["entries"])
        self.assertEqual(cache["entries"]["KR|missioncross2"]["at"], "2027-01-01")
        # 글로벌 주간도 매칭된다
        self.assertEqual(netflix["globalWeekly"][0]["poster"], "https://images.justwatch.com/poster/356387758/s332/good-partner-2024.jpg")
        self.assertGreaterEqual(stats["filled"], 4)

        # 두 번째 실행(같은 날): 캐시 히트 — 미매칭 제목은 재검색하지 않는다(calls 증가 없음)
        before = len(calls)
        cache2 = {"version": 1, "entries": dict(cache["entries"])}
        netflix2 = {
            "globalWeekly": [],
            "countries": {"KR": {"week": [{"rank": 1, "title": "Mission: Cross 2"}, {"rank": 2, "title": "Unknown Film"}], "month": [], "year": []}},
        }
        collect.enrich_netflix_posters(netflix2, {}, cache2, "2027-01-01", search_fn=fake_search, sleep_s=0.0)
        self.assertEqual(len(calls), before)
        self.assertEqual(netflix2["countries"]["KR"]["week"][0]["poster"], "https://images.justwatch.com/poster/358086200/s332/keuroseu-2-2026.jpg")

    def test_enrich_netflix_posters_falls_back_to_us_when_country_search_misses(self):
        netflix = {"globalWeekly": [], "countries": {"JP": {"week": [{"rank": 1, "title": "Hope", "type": "Films"}], "month": [], "year": []}}}
        tried = []

        def fake_search(title, country="US", sleep_s=0.0):
            tried.append(country)
            if country == "US":
                return {"poster": "https://images.justwatch.com/poster/347716279/s332/hope-2026.jpg", "matchedTitle": "Hope"}
            return {}

        collect.enrich_netflix_posters(netflix, {}, {"entries": {}}, "2027-01-01", search_fn=fake_search, sleep_s=0.0)
        self.assertEqual(tried[:2], ["JP", "US"])
        self.assertEqual(netflix["countries"]["JP"]["week"][0]["poster"], "https://images.justwatch.com/poster/347716279/s332/hope-2026.jpg")

    def test_search_jw_poster_accepts_only_exact_english_title(self):
        fake = {"popularTitles": {"edges": [
            {"node": {"objectType": "SHOW", "content": {"title": "Hope Again", "posterUrl": "/poster/1/{profile}/hope-again.{format}"}, "offers": [{"package": {"shortName": "nfx"}}]}},
            {"node": {"objectType": "MOVIE", "content": {"title": "Hope", "posterUrl": "/poster/2/{profile}/hope.{format}"}, "offers": [{"package": {"shortName": "nfx"}}]}},
        ]}}
        with mock.patch.object(collect, "jw_query", return_value=fake):
            res = collect.search_jw_poster("Hope", "KR", sleep_s=0.0)
        self.assertEqual(res["poster"], "https://images.justwatch.com/poster/2/s332/hope.jpg")
        self.assertEqual(res["matchedTitle"], "Hope")
        self.assertEqual(res["type"], "M")
        with mock.patch.object(collect, "jw_query", return_value=fake):
            self.assertEqual(collect.search_jw_poster("Unknown", "KR", sleep_s=0.0), {})


class YearlyArchiveTest(unittest.TestCase):
    """v1.0.7 — 연도별 과거 순위 아카이브(history/yearly/{YYYY}.json · index.json)."""

    def _write_daily(self, hist: Path, day: str, lists: dict, code: str = "KR") -> None:
        (hist / "daily").mkdir(parents=True, exist_ok=True)
        (hist / "daily" / f"{day}.json").write_text(
            json.dumps({"date": day, "runs": 1, "countries": {code: lists}}), encoding="utf-8"
        )

    def _rec(self, pts: float, title: str, genre: str = "drm") -> dict:
        return {"t": title, "y": 2020, "ty": "S", "g": [genre], "p": "p", "pl": ["nfx"],
                "pts": pts, "n": 1, "best": 1}

    def test_aggregate_year_ranks_by_average_points_and_keeps_shape(self):
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            self._write_daily(hist, "2027-01-01", {
                "all": {"1": self._rec(30, "A"), "2": self._rec(29, "B")},
                "nfx": {"1": self._rec(30, "A")},
                "bg:rly": {"1": self._rec(30, "A", "rly")},
                "bg:nfx:drm": {"1": self._rec(30, "A")},
            })
            self._write_daily(hist, "2027-01-02", {
                "all": {"1": self._rec(29, "A"), "2": self._rec(30, "B")},
                "nfx": {"1": self._rec(29, "A")},
                "bg:rly": {"1": self._rec(29, "A", "rly")},
                "bg:nfx:drm": {"1": self._rec(29, "A")},
            })
            paths = sorted((hist / "daily").glob("2027-*.json"))
            countries = collect.aggregate_year(paths, ["KR", "US"])
            self.assertEqual(set(countries.keys()), {"KR", "US"})
            kr = countries["KR"]
            self.assertEqual(sorted(k for k in kr.keys() if k != "byGenre"), ["all", "nfx"])
            self.assertEqual(len(kr["all"]), 2)
            # A·B 평균 동률(29.5) → 최고 순위 동률 → id 순 → A(1) then B(2)
            self.assertEqual([x["id"] for x in kr["all"]], ["1", "2"])
            self.assertEqual(kr["all"][0]["score"], 98)          # 29.5/30*100
            self.assertEqual(kr["all"][0]["samples"], 2)
            self.assertEqual(kr["all"][0]["rank"], 1)
            self.assertEqual(kr["all"][0]["title"], "A")
            self.assertEqual(kr["byGenre"]["all"]["rly"][0]["title"], "A")
            self.assertEqual(kr["byGenre"]["nfx"]["drm"][0]["id"], "1")
            # daily 가 없는 나라(US)는 빈 항목
            self.assertEqual(countries["US"], {})

    def test_build_yearly_archives_multiyear_rollover_2027_and_2028(self):
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            self._write_daily(hist, "2027-12-30", {"all": {"1": self._rec(30, "OldTop")}})
            self._write_daily(hist, "2027-12-31", {"all": {"1": self._rec(30, "OldTop"), "2": self._rec(10, "OldTwo")}})
            self._write_daily(hist, "2028-01-01", {"all": {"9": self._rec(30, "NewTop")}})
            self._write_daily(hist, "2028-01-02", {"all": {"9": self._rec(30, "NewTop")}})
            now = dt.datetime(2028, 1, 2, 5, 0, tzinfo=dt.timezone.utc)
            index, archives = collect.build_yearly_archives(hist, dt.date(2028, 1, 2), now)
            # 최신 연도가 먼저 — 2028, 2027
            self.assertEqual(index["years"], [2028, 2027])
            self.assertEqual(index["meta"]["2027"], {"days": 2, "from": "2027-12-30", "to": "2027-12-31", "partial": False})
            self.assertEqual(index["meta"]["2028"], {"days": 2, "from": "2028-01-01", "to": "2028-01-02", "partial": True})
            self.assertEqual(index["updatedAtKst"], "2028-01-02 14:00")
            # 2027 아카이브에는 2027 daily 만, 2028 아카이브에는 2028 daily 만 들어간다(해 넘어가도 섞이지 않음)
            a27 = archives[2027]
            a28 = archives[2028]
            self.assertEqual(a27["year"], 2027)
            self.assertEqual(a28["year"], 2028)
            self.assertEqual(a27["days"], 2)
            self.assertFalse(a27["partial"])
            self.assertTrue(a28["partial"])
            kr27 = a27["periods"]["year"]["KR"]["all"]
            kr28 = a28["periods"]["year"]["KR"]["all"]
            self.assertEqual([x["title"] for x in kr27], ["OldTop", "OldTwo"])
            self.assertEqual([x["title"] for x in kr28], ["NewTop"])
            self.assertEqual(a27["periodMeta"]["year"], {"days": 2, "samples": 2, "partial": False})
            self.assertEqual(a28["periodMeta"]["year"], {"days": 2, "samples": 2, "partial": True})
            # RankingParser(앱)가 읽는 메타도 함께 들어 있다
            self.assertEqual(len(a27["countries"]), 10)
            self.assertEqual(a27["platforms"][0]["id"], "all")
            self.assertEqual(a27["genres"][0]["id"], "drm")

    def test_write_yearly_archives_and_keep_old_year_when_daily_deleted(self):
        with tempfile.TemporaryDirectory() as td:
            hist = Path(td)
            self._write_daily(hist, "2027-05-01", {"all": {"1": self._rec(30, "Keep")}})
            now = dt.datetime(2027, 5, 1, 3, 0, tzinfo=dt.timezone.utc)
            index, archives = collect.build_yearly_archives(hist, dt.date(2027, 5, 1), now)
            idx_path = collect.write_yearly_archives(hist, index, archives)
            self.assertTrue(idx_path.is_file())
            self.assertTrue((hist / "yearly" / "index.json").is_file())
            self.assertTrue((hist / "yearly" / "2027.json").is_file())
            self.assertEqual(json.loads(idx_path.read_text(encoding="utf-8"))["years"], [2027])
            # daily 가 지워진 뒤에도 기존 2027 아카이브 메타는 index 에 남는다
            (hist / "daily" / "2027-05-01.json").unlink()
            self._write_daily(hist, "2028-01-01", {"all": {"9": self._rec(30, "Next")}})
            now2 = dt.datetime(2028, 1, 1, 3, 0, tzinfo=dt.timezone.utc)
            index2, archives2 = collect.build_yearly_archives(hist, dt.date(2028, 1, 1), now2)
            self.assertEqual(index2["years"], [2028, 2027])
            self.assertEqual(index2["meta"]["2027"]["days"], 1)
            self.assertIn(2028, archives2)
            self.assertNotIn(2027, archives2)   # 다시 계산하지 않고 기존 파일을 그대로 둔다
            json_data = json.loads((hist / "yearly" / "2027.json").read_text(encoding="utf-8"))
            self.assertEqual(json_data["periods"]["year"]["KR"]["all"][0]["title"], "Keep")


class EndToEndTest(unittest.TestCase):
    def test_main_runs_offline_with_mocked_network(self):
        def fake_fetch(country, sleep_s=0.0):
            code = country["code"]
            items = []
            for i, t in enumerate([f"{code} Show One", f"{code} Show Two", "Big Film"], start=1):
                items.append({
                    "id": f"{code}B" if t == "Big Film" else f"{code}{i}", "title": t, "year": 2026, "type": "S", "genres": ["drm"],
                    "poster": "https://images.justwatch.com/poster/1/s332/p.jpg", "desc": "d", "rank": i, "platforms": ["nfx"], "delta": 0, "isNew": False,
                })
            return {"platforms": ["nfx"], "lists": {"all": items, "nfx": items}}

        with tempfile.TemporaryDirectory() as td:
            out_dir = Path(td) / "data"
            seed = Path(td) / "seed.json"
            cache = Path(td) / "netflix_official.json"
            poster_cache = Path(td) / "poster_cache.json"
            with mock.patch.object(collect, "fetch_country", side_effect=fake_fetch), \
                 mock.patch.object(collect, "http_get_text", side_effect=[NetflixTest.GLOBAL, NetflixTest.COUNTRIES]):
                rc = collect.main(["--out", str(out_dir), "--seed-out", str(seed),
                                   "--netflix-cache", str(cache), "--poster-cache", str(poster_cache),
                                   "--skip-poster-search", "--force-netflix",
                                   "--now", "2027-01-01T04:30:00Z"])
            self.assertEqual(rc, 0)
            data = json.loads((out_dir / "rankings.json").read_text(encoding="utf-8"))
            self.assertEqual(data["schema"], 1)
            self.assertEqual(len(data["countries"]), 10)
            self.assertEqual(data["collectDay"], 1)
            self.assertEqual(data["current"]["KR"]["lists"]["nfx"][0]["title"], "KR Show One")
            self.assertEqual(data["periodMeta"]["7d"]["partial"], True)
            self.assertEqual(data["netflix"]["latestWeek"], "2026-12-27")
            # Netflix Top 10 포스터가 JustWatch 수집분에서 매칭되어 채워진다
            kr_week = data["netflix"]["countries"]["KR"]["week"]
            big = [x for x in kr_week if x["title"] == "Big Film"][0]
            self.assertEqual(big["poster"], "https://images.justwatch.com/poster/1/s332/p.jpg")
            self.assertTrue(poster_cache.is_file())
            self.assertEqual(seed.read_text(encoding="utf-8"), (out_dir / "rankings.json").read_text(encoding="utf-8"))
            self.assertTrue((out_dir / "history" / "daily").is_dir())
            self.assertTrue((out_dir / "history" / "last_run.json").is_file())
            # v1.0.7 — 연도별 아카이브 파일·index 와 rankings.json 의 archiveYears/archiveMeta
            # (첫 실행은 --now 2027-01-01 KST 고정 시각 — 실제 시계와 무관하게 2027-01-01 기록이 된다)
            today_kst = dt.date(2027, 1, 1)
            yr = today_kst.year
            yearly_dir = out_dir / "history" / "yearly"
            self.assertTrue((yearly_dir / "index.json").is_file())
            self.assertTrue((yearly_dir / f"{yr}.json").is_file())
            yidx = json.loads((yearly_dir / "index.json").read_text(encoding="utf-8"))
            self.assertEqual(yidx["years"], [yr])
            self.assertEqual(yidx["meta"][str(yr)]["days"], 1)
            self.assertEqual(yidx["meta"][str(yr)]["from"], today_kst.isoformat())
            self.assertTrue(yidx["meta"][str(yr)]["partial"])
            y27 = json.loads((yearly_dir / f"{yr}.json").read_text(encoding="utf-8"))
            self.assertEqual(y27["year"], yr)
            kr_year = y27["periods"]["year"]["KR"]["all"]
            self.assertEqual(kr_year[0]["title"], "KR Show One")
            self.assertEqual(y27["periodMeta"]["year"], {"days": 1, "samples": 1, "partial": True})
            self.assertEqual(data["archiveYears"], [yr])
            self.assertEqual(data["archiveMeta"][str(yr)]["from"], today_kst.isoformat())
            self.assertEqual(data["archiveMeta"][str(yr)]["days"], 1)

            # 두 번째 실행: 순위가 바뀌면 delta 가 계산된다
            def fake_fetch2(country, sleep_s=0.0):
                code = country["code"]
                items = []
                for i, t in enumerate([f"{code} Show Two", f"{code} Show One", f"{code} Show Three"], start=1):
                    items.append({
                        "id": f"{code}{'2' if i == 1 else ('1' if i == 2 else '3')}", "title": t, "year": 2026,
                        "type": "S", "genres": ["drm"], "poster": "p", "desc": "d", "rank": i,
                        "platforms": ["nfx"], "delta": 0, "isNew": False,
                    })
                return {"platforms": ["nfx"], "lists": {"all": items, "nfx": items}}

            with mock.patch.object(collect, "fetch_country", side_effect=fake_fetch2):
                rc2 = collect.main(["--out", str(out_dir), "--seed-out", str(seed),
                                    "--netflix-cache", str(cache), "--poster-cache", str(poster_cache),
                                    "--skip-poster-search", "--skip-netflix",
                                    "--now", "2027-01-02T04:30:00Z"])
            self.assertEqual(rc2, 0)
            data2 = json.loads((out_dir / "rankings.json").read_text(encoding="utf-8"))
            top = data2["current"]["KR"]["lists"]["nfx"]
            self.assertEqual(top[0]["title"], "KR Show Two")
            self.assertEqual(top[0]["delta"], 1)
            self.assertEqual(top[1]["delta"], -1)
            self.assertIsNone(top[2]["delta"])
            self.assertTrue(top[2]["isNew"])
            self.assertEqual(data2["periodMeta"]["1d"]["samples"], 1)
            # 두 번째 실행(2027-01-02 KST)은 2027 아카이브를 2일(01-01 · 01-02) 기록으로 다시 만든다
            yidx2 = json.loads((yearly_dir / "index.json").read_text(encoding="utf-8"))
            self.assertEqual(yidx2["years"], [2027])
            self.assertEqual(yidx2["meta"]["2027"]["days"], 2)
            self.assertEqual(yidx2["meta"]["2027"]["from"], "2027-01-01")
            self.assertEqual(yidx2["meta"]["2027"]["to"], "2027-01-02")


if __name__ == "__main__":
    unittest.main(verbosity=2)
