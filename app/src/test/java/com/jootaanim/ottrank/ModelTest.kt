package com.jootaanim.ottrank

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** rankings.json 파싱 · 기간/국가/OTT/장르 필터 로직 · Netflix 공식 Top 10 규칙 검증. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class ModelTest {

    private lateinit var data: RankingData

    @Before
    fun setUp() {
        data = seedData()
    }

    @Test
    fun parseSeed_hasTenCountriesPlatformsGenresAndLiveLists() {
        assertEquals(10, data.countries.size)
        assertEquals(listOf("KR", "US", "JP", "GB", "DE", "FR", "BR", "TW", "ID", "CA"), data.countryCodes)
        assertTrue("platforms ${data.platforms.size}", data.platforms.size >= 10)
        assertEquals("all", data.platforms.first().id)
        assertEquals(12, data.genres.size)
        assertTrue(data.updatedAt.isNotBlank())
        assertTrue(data.updatedAtKst.isNotBlank())
        assertEquals(30, data.intervalMinutes)
        assertTrue(data.collectDay >= 1)
        assertEquals(setOf("KR", "US", "JP", "GB", "DE", "FR", "BR", "TW", "ID", "CA"), data.current.keys)
        val kr = data.current["KR"]!!
        assertTrue(kr.containsKey("all"))
        assertTrue(kr.containsKey("nfx"))
        assertTrue(kr.containsKey("tvk"))
        assertTrue(kr.containsKey("wav"))
        assertTrue(kr["all"]!!.size >= 30)
        // 순위는 1부터 오름차순
        val ranks = kr["all"]!!.map { it.rank }
        assertEquals(ranks.sorted(), ranks)
        assertEquals(1, ranks.first())
        // 장르 ID 는 모두 알려진 코드
        for (item in kr["all"]!!) {
            for (g in item.genres) assertTrue("unknown genre $g", data.genres.any { it.id == g })
        }
    }

    @Test
    fun listForNow_returnsJustWatchRankListAndFiltersByGenreAndType() {
        val all = RankEngine.listFor(data, "KR", "all", "all", "now")
        assertEquals(TitleItem.SRC_JW, all.sourceKind)
        assertFalse(all.partial)
        assertEquals(data.current["KR"]!!["all"]!!.size, all.items.size)

        val drama = RankEngine.listFor(data, "KR", "all", "drm", "now")
        assertTrue(drama.items.isNotEmpty())
        assertTrue(drama.items.all { it.genres.contains("drm") })

        val movies = RankEngine.listFor(data, "KR", "all", "movie", "now")
        assertTrue(movies.items.isNotEmpty())
        assertTrue(movies.items.all { it.isMovie })

        val series = RankEngine.listFor(data, "KR", "all", "series", "now")
        assertTrue(series.items.isNotEmpty())
        assertTrue(series.items.all { !it.isMovie })
    }

    @Test
    fun platformSpecificLists_existOnlyWhereTheOttIsAvailable() {
        val krPlatforms = RankEngine.availablePlatforms(data, "KR").map { it.id }
        assertEquals("all", krPlatforms.first())
        assertTrue(krPlatforms.containsAll(listOf("nfx", "dnp", "tvk", "wav", "prv", "atp")))

        val krNfx = RankEngine.listFor(data, "KR", "nfx", "all", "now")
        assertTrue(krNfx.items.isNotEmpty())
        assertTrue(krNfx.items.all { it.platforms.contains("nfx") })

        // TVING 은 한국에만 있다 → 미국에서 고르면 빈 목록
        val usTvk = RankEngine.listFor(data, "US", "tvk", "all", "now")
        assertTrue(usTvk.items.isEmpty())
        // HBO Max 는 미국에 있고 한국에는 없다
        val usMax = RankEngine.listFor(data, "US", "mxx", "all", "now")
        assertTrue(usMax.items.isNotEmpty())
        assertTrue(data.current["KR"]!!["mxx"] == null)
    }

    @Test
    fun snapshotPeriods_reportPartialWhileAccumulating() {
        // 수집 첫날: 1일은 표본 1개로 완료, 7일·30일·365일은 누적 중
        val oneDay = RankEngine.listFor(data, "KR", "all", "all", "1d")
        assertEquals(TitleItem.SRC_JW, oneDay.sourceKind)
        assertEquals(data.periodMeta["1d"]!!.partial, oneDay.partial)
        assertTrue(oneDay.items.isNotEmpty())
        assertTrue(oneDay.items.first().score in 1..100)

        val week = RankEngine.listFor(data, "KR", "tvk", "all", "7d")
        assertEquals(TitleItem.SRC_JW, week.sourceKind)
        assertTrue("7d 누적 중 표시", week.partial)
        assertEquals(7, week.days)
        assertTrue(week.samples >= 1)

        val month = RankEngine.listFor(data, "KR", "tvk", "all", "30d")
        assertTrue(month.partial)
        assertEquals(30, month.days)

        val year = RankEngine.listFor(data, "KR", "tvk", "all", "365d")
        assertTrue(year.partial)
        assertEquals(365, year.days)
    }

    @Test
    fun netflixOfficialTop10_isUsedForNetflixAllGenreWeekMonthYear() {
        val nf = data.netflix
        assertNotNull(nf)
        assertTrue(nf!!.latestWeek.isNotBlank())
        val week = RankEngine.listFor(data, "KR", "nfx", "all", "7d")
        assertEquals(TitleItem.SRC_NF, week.sourceKind)
        assertFalse(week.partial)
        assertTrue(week.items.isNotEmpty())
        assertTrue(week.items.all { it.isNetflixOfficial })
        assertEquals(data.netflix!!.countries["KR"]!!["week"]!!.size, week.items.size)

        val month = RankEngine.listFor(data, "KR", "nfx", "all", "30d")
        assertEquals(TitleItem.SRC_NF, month.sourceKind)
        assertTrue(month.items.isNotEmpty())
        assertTrue(month.items.first().weeks > 0)

        val year = RankEngine.listFor(data, "KR", "nfx", "all", "365d")
        assertEquals(TitleItem.SRC_NF, year.sourceKind)
        assertTrue(year.items.isNotEmpty())
        // 52주 누적이라 주간보다 점수가 크다
        assertTrue(year.items.first().score >= week.items.first().score)

        // Netflix 라도 장르를 고르면 장르 정보가 있는 JustWatch 누적 목록 사용
        val nfDrama = RankEngine.listFor(data, "KR", "nfx", "drm", "7d")
        assertEquals(TitleItem.SRC_JW, nfDrama.sourceKind)
        assertTrue(nfDrama.partial)
        // '현재' 는 JustWatch 실시간
        val nfNow = RankEngine.listFor(data, "KR", "nfx", "all", "now")
        assertEquals(TitleItem.SRC_JW, nfNow.sourceKind)
        // 다른 OTT 는 공식 데이터 없음 → 누적 목록
        val tving = RankEngine.listFor(data, "KR", "tvk", "all", "7d")
        assertEquals(TitleItem.SRC_JW, tving.sourceKind)
    }

    @Test
    fun deltaLabels_coverUpDownNewSameAndOfficial() {
        val base = data.current["KR"]!!["all"]!!.first()
        assertEquals("▲2", RankEngine.deltaLabel(base.copy(delta = 2, isNew = false)))
        assertEquals("▼1", RankEngine.deltaLabel(base.copy(delta = -1, isNew = false)))
        assertEquals("—", RankEngine.deltaLabel(base.copy(delta = 0, isNew = false)))
        assertEquals("—", RankEngine.deltaLabel(base.copy(delta = null, isNew = false)))
        assertEquals("NEW", RankEngine.deltaLabel(base.copy(delta = null, isNew = true)))
        val nf = TitleItem("nf:x:y", "x", 0, "S", emptyList(), "", "", 1, listOf("nfx"), null, false, source = TitleItem.SRC_NF)
        assertEquals("—", RankEngine.deltaLabel(nf))
    }

    @Test
    fun genreCounts_ordersGenresByFrequencyAndGenreOptionsIncludeTypeFiltersFirst() {
        val items = RankEngine.listFor(data, "KR", "all", "all", "now").items
        val counts = RankEngine.genreCounts(items)
        assertTrue(counts.isNotEmpty())
        assertTrue(counts.first().second >= counts.last().second)
        assertTrue(counts.all { data.genres.any { g -> g.id == it.first } })

        val opts = RankEngine.genreOptions(data)
        assertEquals(listOf("all", "movie", "series"), opts.take(3))
        assertEquals(3 + data.genres.size, opts.size)
        // 모든 장르 옵션에 표시 이름 리소스가 있다
        for (id in opts) {
            val res = RankEngine.genreLabelRes(id)
            assertTrue(res != 0)
        }
    }

    @Test
    fun genreShares_v105_countTitlesInTop100WithSharePercent_descending() {
        val top = RankEngine.listFor(data, "KR", "all", "all", "now").items
        assertEquals(100, top.size)
        val shares = RankEngine.genreShares(top)
        assertTrue(shares.isNotEmpty())
        // 내림차순 + 같은 수면 장르 id 오름차순
        for (i in 1 until shares.size) {
            val a = shares[i - 1]
            val b = shares[i]
            assertTrue("${a.id}(${a.count}) -> ${b.id}(${b.count})", a.count > b.count || (a.count == b.count && a.id < b.id))
        }
        // 실제 목록에서 장르 태그가 붙은 작품 수 · 목록 대비 비중(%)
        for (s in shares) {
            val n = top.count { it.genres.contains(s.id) }
            assertEquals(s.id, n, s.count)
            assertEquals(s.id, Math.round(n * 100f / top.size), s.percent)
        }
        // v1.0.4 처럼 모든 막대가 100 으로 똑같지 않다
        assertTrue("장르별 수가 서로 다르다", shares.map { it.count }.toSet().size >= 5)
        assertTrue("가장 많은 장르 < 100", shares.first().count < 100)
        assertTrue(RankEngine.genreShares(emptyList()).isEmpty())
    }

    @Test
    fun enrich_fillsDescriptionAndGenresFromOverallList() {
        val nfxItem = data.current["KR"]!!["nfx"]!!.first()
        val enriched = RankEngine.enrich(data, "KR", nfxItem)
        assertEquals(nfxItem.id, enriched.id)
        val same = data.current["KR"]!!["all"]!!.firstOrNull { it.id == nfxItem.id }
        if (same != null && same.desc.isNotBlank()) {
            assertEquals(same.desc, enriched.desc)
        }
        assertEquals(nfxItem.rank, enriched.rank)
    }

    @Test
    fun topByPlatform_excludesAllAndReturnsTopFirst() {
        val top = RankEngine.topByPlatform(data, "KR")
        assertTrue(top.size >= 6)
        assertTrue(top.none { it.first.id == "all" })
        for ((plat, list) in top) {
            assertTrue(list.isNotEmpty())
            assertEquals(1, list.first().rank)
            assertEquals(plat.id, data.platforms.firstOrNull { it.id == plat.id }?.id)
        }
    }

    @Test
    fun parser_rejectsEmptyStringGracefully() {
        // 잘못된 JSON 은 예외 → DataRepository 가 시드로 폴백한다
        var threw = false
        try {
            RankingParser.parse("not json")
        } catch (_: Throwable) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun accumulatingBanner_shownOnlyForPartialNonOfficialLists() {
        // 1주 · 전체 OTT → JustWatch 누적(partial) → 배너 표시
        val weekAll = RankEngine.listFor(data, "KR", "all", "all", "7d")
        assertTrue(weekAll.partial)
        assertTrue(RankEngine.showAccumulatingBanner("7d", weekAll))
        assertTrue(RankEngine.showAccumulatingBanner("30d", RankEngine.listFor(data, "KR", "all", "all", "30d")))
        assertTrue(RankEngine.showAccumulatingBanner("365d", RankEngine.listFor(data, "KR", "all", "all", "365d")))

        // '현재'는 배너 없음
        val now = RankEngine.listFor(data, "KR", "all", "all", "now")
        assertFalse(RankEngine.showAccumulatingBanner("now", now))

        // Netflix 공식 Top 10 조합(넷플릭스 · 전체 · 1주/1달/1년) → 배너 숨김
        for (p in listOf("7d", "30d", "365d")) {
            val official = RankEngine.listFor(data, "KR", "nfx", "all", p)
            assertEquals(TitleItem.SRC_NF, official.sourceKind)
            assertFalse(official.partial)
            assertFalse("공식 조합 $p", RankEngine.showAccumulatingBanner(p, official))
        }
        assertTrue(RankEngine.isNetflixOfficialCombo("nfx", "all", "7d"))
        assertTrue(RankEngine.isNetflixOfficialCombo("nfx", "all", "30d"))
        assertTrue(RankEngine.isNetflixOfficialCombo("nfx", "all", "365d"))
        assertFalse(RankEngine.isNetflixOfficialCombo("nfx", "all", "1d"))
        assertFalse(RankEngine.isNetflixOfficialCombo("nfx", "drm", "7d"))
        assertFalse(RankEngine.isNetflixOfficialCombo("tvk", "all", "7d"))

        // Netflix 라도 장르를 고르면 누적(JustWatch) → 배너 표시
        val nfxDrama = RankEngine.listFor(data, "KR", "nfx", "drm", "7d")
        assertEquals(TitleItem.SRC_JW, nfxDrama.sourceKind)
        assertTrue(RankEngine.showAccumulatingBanner("7d", nfxDrama))
        // 다른 OTT 는 공식 데이터가 없어 누적 목록 → 배너 표시
        assertTrue(RankEngine.showAccumulatingBanner("7d", RankEngine.listFor(data, "KR", "tvk", "all", "7d")))

        // 공식 목록이면 partial 값이 true 여도 배너를 숨긴다
        val official = RankEngine.listFor(data, "KR", "nfx", "all", "7d")
        assertFalse(RankEngine.showAccumulatingBanner("7d", official.copy(partial = true)))

        // 1일: 현재 데이터는 1/1일 완료(partial=false)라 배너 없음 — partial 이면 표시
        val day = RankEngine.listFor(data, "KR", "all", "all", "1d")
        assertEquals(data.periodMeta["1d"]!!.partial, day.partial)
        assertEquals(day.partial, RankEngine.showAccumulatingBanner("1d", day))
        assertTrue(RankEngine.showAccumulatingBanner("1d", day.copy(partial = true)))
    }

    @Test
    fun netflixOfficialItems_parsePosterUrlFromJson() {
        val item = data.netflix!!.countries["KR"]!!["week"]!!.first()
        assertTrue("Netflix 공식 Top 10 포스터: ${item.poster}", item.poster.startsWith("https://images.justwatch.com/poster/"))
        assertTrue(item.poster.endsWith(".jpg"))
        assertTrue(item.isNetflixOfficial)
        // 월간·연간·전 국가 모두 포스터가 채워져 온다
        val all = data.netflix!!.countries.values.flatMap { listOf(it["week"]!!, it["month"]!!, it["year"]!!).flatten() }
        assertTrue("${all.count { it.poster.isNotBlank() }}/${all.size}", all.count { it.poster.isNotBlank() } >= all.size * 8 / 10)
        // 한국 주간 Top 10 은 대부분 포스터가 채워진다(미매칭 1~2건은 이니셜 썸네일 폴백).
        val krWeek = data.netflix!!.countries["KR"]!!["week"]!!
        assertTrue(krWeek.count { it.poster.isNotBlank() } >= 8)
        // 포스터 URL 이 없거나 상대경로여도 파서는 비어 있지 않은 문자열을 보존한다
        val parsed = RankingParser.parse(
            """{"collectDay":1,"netflix":{"latestWeek":"2026-12-27","countries":{"KR":{"week":[{"rank":1,"title":"X","poster":"https://images.justwatch.com/poster/1/s332/x.jpg"}]}}}}"""
        )
        assertEquals("https://images.justwatch.com/poster/1/s332/x.jpg", parsed.netflix!!.countries["KR"]!!["week"]!!.first().poster)
    }

    @Test
    fun posterLoader_normalizesPosterUrlsToCompatibleJpeg() {
        assertEquals(
            "https://images.justwatch.com/poster/359544722/s332/the-90s-club.jpg",
            PosterLoader.normalizePosterUrl("/poster/359544722/{profile}/the-90s-club.{format}"),
        )
        assertEquals(
            "https://images.justwatch.com/poster/359544722/s332/the-90s-club.jpg",
            PosterLoader.normalizePosterUrl("//images.justwatch.com/poster/359544722/{profile}/the-90s-club.{format}"),
        )
        assertEquals(
            "https://images.justwatch.com/poster/1/s332/a.jpg",
            PosterLoader.normalizePosterUrl("http://images.justwatch.com/poster/1/s166/a.webp"),
        )
        assertEquals(
            "https://images.justwatch.com/poster/1/s332/a.jpg",
            PosterLoader.normalizePosterUrl("https://images.justwatch.com/poster/1/s166/a.avif"),
        )
        assertEquals("", PosterLoader.normalizePosterUrl(""))
        assertEquals("", PosterLoader.normalizePosterUrl("   "))
        // 실패 시 s166 축소본으로 한 번 더 시도한다
        val cands = PosterLoader.posterCandidates("https://images.justwatch.com/poster/1/s332/a.jpg")
        assertEquals(listOf("https://images.justwatch.com/poster/1/s332/a.jpg", "https://images.justwatch.com/poster/1/s166/a.jpg"), cands)
    }

    // ───────────────────────── v1.0.3 TOP 100 · 장르 보강(byGenre) ─────────────────────────

    @Test
    fun byGenre_parsesAndSuppliesGenreListWithoutTouchingMainRankings() {
        val json = """{"schema":1,"current":{"KR":{"platforms":["tvk"],"lists":{"tvk":[
            {"id":"1","title":"대탈출","year":2018,"type":"S","genres":["cmy","rly"],"poster":"p","rank":1,"platforms":["tvk"]},
            {"id":"2","title":"드라마","year":2020,"type":"S","genres":["drm"],"poster":"p","rank":2,"platforms":["tvk"]}]},
            "byGenre":{"tvk":{"rly":[
            {"id":"1","title":"대탈출","year":2018,"type":"S","genres":["cmy","rly"],"poster":"p","rank":1,"platforms":["tvk"]},
            {"id":"3","title":"무쇠소녀단","year":2024,"type":"S","genres":["rly"],"poster":"p","rank":2,"platforms":["tvk"]}]}}}}},
            "genres":[{"id":"drm","nameEn":"Drama","nameKo":"드라마"},{"id":"rly","nameEn":"Variety & Reality","nameKo":"예능·리얼리티"}]}"""
        val d = RankingParser.parse(json)
        // 기존 Top 목록은 그대로 왜곡하지 않는다
        assertEquals(2, d.current["KR"]!!["tvk"]!!.size)
        assertEquals(2, d.byGenre["KR"]!!["tvk"]!!["rly"]!!.size)
        // 장르 필터(현재)는 byGenre 장르 전용 순위를 그대로 보여 준다
        val rly = RankEngine.listFor(d, "KR", "tvk", "rly", "now")
        assertEquals(listOf("대탈출", "무쇠소녀단"), rly.items.map { it.title })
        assertEquals(listOf(1, 2), rly.items.map { it.rank })
        // byGenre 가 없는 장르는 기존 목록 필터로 폴백한다
        val drm = RankEngine.listFor(d, "KR", "tvk", "drm", "now")
        assertEquals(listOf("드라마"), drm.items.map { it.title })
        // 기간 누적 목록은 byGenre 가 아니라 기존 기간 목록을 쓴다
        val week = RankEngine.listFor(d, "KR", "tvk", "rly", "7d")
        assertTrue(week.items.isEmpty())
        assertEquals(listOf("대탈출", "무쇠소녀단"), RankEngine.genreItems(d, "KR", "tvk", "rly").map { it.title })
    }

    // ───────────────────────── v1.0.4 기간별 장르(byGenre) ─────────────────────────

    @Test
    fun v104_periodByGenre_parsesForPeriodTabs_andFallsBackWhenAbsent() {
        val json = """{"schema":1,"periodMeta":{"1d":{"days":1,"samples":1,"partial":false}},
            "current":{"KR":{"lists":{"all":[{"id":"1","title":"드라마A","genres":["drm"],"rank":1}]}}},
            "periods":{"1d":{"KR":{
              "all":[{"id":"1","title":"드라마A","genres":["drm"],"rank":1,"score":100,"samples":1}],
              "byGenre":{"all":{"rly":[
                {"id":"10","title":"예능A","genres":["rly"],"rank":1,"score":100,"samples":1},
                {"id":"11","title":"예능B","genres":["rly","cmy"],"rank":2,"score":99,"samples":1}]}}},
              "US":{"all":[{"id":"20","title":"Drama US","genres":["drm"],"rank":1,"score":100,"samples":1}]}}},
            "genres":[{"id":"drm","nameEn":"Drama","nameKo":"드라마"},{"id":"rly","nameEn":"Variety & Reality","nameKo":"예능·리얼리티"}]}"""
        val d = RankingParser.parse(json)
        // 기간 byGenre 파싱 — KR/all/rly 2개
        assertEquals(2, d.periodByGenre["1d"]!!["KR"]!!["all"]!!["rly"]!!.size)
        // byGenre 는 기간 목록(플랫폼 키)에 섞이지 않는다
        assertEquals(setOf("all"), d.periods["1d"]!!["KR"]!!.keys)
        assertEquals(1, d.periods["1d"]!!["KR"]!!["all"]!!.size)
        // 1일 + 예능·리얼리티 → 기간별 장르 목록을 그대로 보여 준다(순위·점수 유지)
        val rly = RankEngine.listFor(d, "KR", "all", "rly", "1d")
        assertEquals(TitleItem.SRC_JW, rly.sourceKind)
        assertEquals(listOf("예능A", "예능B"), rly.items.map { it.title })
        assertEquals(listOf(1, 2), rly.items.map { it.rank })
        assertFalse(rly.partial)
        // byGenre 가 없는 기간(7d)은 기존 기간 목록 필터로 폴백(비어 있음)
        assertTrue(RankEngine.listFor(d, "KR", "all", "rly", "7d").items.isEmpty())
        // byGenre 가 없는 국가(US)는 기존 기간 목록에서 장르로 걸러 폴백
        assertTrue(RankEngine.listFor(d, "US", "all", "rly", "1d").items.isEmpty())
        assertEquals(listOf("드라마A"), RankEngine.listFor(d, "KR", "all", "drm", "1d").items.map { it.title })
        // OTT별 키(all 이 아닌 tvk)는 byGenre 가 없으니 폴백
        assertTrue(RankEngine.listFor(d, "KR", "tvk", "rly", "1d").items.isEmpty())
    }

    @Test
    fun seed_v104_periodGenre_listsHave100ForKrAllGenres() {
        assumeTrue("v1.0.4 수집 데이터(기간 byGenre) 필요", data.periodByGenre.isNotEmpty())
        for (period in listOf("1d", "7d", "30d", "365d")) {
            for (g in data.genres) {
                val items = RankEngine.listFor(data, "KR", "all", g.id, period).items
                assertTrue("$period KR all ${g.id} ${items.size}", items.size >= 100)
                assertTrue("$period KR all ${g.id} 장르", items.all { it.genres.contains(g.id) })
                assertEquals("$period KR all ${g.id} 순위", (1..items.size).toList(), items.map { it.rank })
            }
        }
        // 사용자 확인 조합 — 1일 + 한국 + 전체 + 예능·리얼리티 = TOP 100
        val oneDayRly = RankEngine.listFor(data, "KR", "all", "rly", "1d").items
        assertEquals(100, oneDayRly.size)
        assertTrue(oneDayRly.all { it.genres.contains("rly") })
        // 다른 국가는 기간 byGenre 가 없어 기존 기간 목록에서 걸러 낸다
        val us = RankEngine.listFor(data, "US", "all", "rly", "1d").items
        assertTrue(us.all { it.genres.contains("rly") })
    }

    @Test
    fun seed_v103_hasTop100AndGenreBoostForEveryGenre() {
        assumeTrue("v1.0.3 수집 데이터(byGenre) 필요", data.byGenre.isNotEmpty())
        val kr = data.current["KR"]!!
        // 상위 100개 수집
        assertEquals(100, kr["all"]!!.size)
        assertEquals(100, kr["tvk"]!!.size)
        // rly 이름은 예능·리얼리티
        val rly = data.genres.first { it.id == "rly" }
        assertEquals("Variety & Reality", rly.nameEn)
        assertEquals("예능·리얼리티", rly.nameKo)
        // 티빙 + 예능·리얼리티 — 보강 목록으로 100개 이상, 모두 rly 장르
        val tvkRly = RankEngine.listFor(data, "KR", "tvk", "rly", "now").items
        assertTrue("tvk rly ${tvkRly.size}", tvkRly.size >= 100)
        assertTrue(tvkRly.all { it.genres.contains("rly") })
        // KR 전체 목록에서 12개 장르 모두 100개 이상
        for (g in data.genres) {
            val n = RankEngine.listFor(data, "KR", "all", g.id, "now").items.size
            assertTrue("KR all ${g.id} $n", n >= 100)
        }
        // 카탈로그 자체가 100개 미만인 OTT(KR 쿠팡플레이 13개)는 있는 만큼만 정직하게
        val cou = kr["cou"] ?: emptyList()
        assertTrue(cou.isNotEmpty() && cou.size < 100)
        // 기간 누적(1일·1주·1달·1년)도 각 목록 최대 100개 — KR 전체·TVING 모두 100개
        for (period in listOf("1d", "7d", "30d", "365d")) {
            assertEquals("$period KR all", 100, RankEngine.listFor(data, "KR", "all", "all", period).items.size)
            assertEquals("$period KR tvk", 100, RankEngine.listFor(data, "KR", "tvk", "all", period).items.size)
        }
        // 기간 목록은 순위 1..100 이 그대로 유지된다
        assertEquals((1..100).toList(), RankEngine.listFor(data, "KR", "all", "all", "7d").items.map { it.rank })
    }

    // ───────────────────────── v1.0.2 프로그램명 검색 ─────────────────────────

    @Test
    fun searchNormalize_ignoresCaseSpacesAndPunctuation() {
        assertEquals("missioncross2", RankEngine.normalizeSearch("  Mission: Cross 2 "))
        assertEquals("missioncross2", RankEngine.normalizeSearch("MISS ION-CROSS 2"))
        assertEquals("시그널", RankEngine.normalizeSearch("시 그널"))
        assertEquals("", RankEngine.normalizeSearch("   "))
    }

    @Test
    fun searchTitles_koreanQuery_mergesDuplicateOccurrencesAcrossOttListsAndPeriods() {
        // KR 전체 데이터에 '시그널'은 전체·OTT별·기간별 목록에 15번 등장하지만 결과는 1건으로 병합된다.
        val results = RankEngine.searchTitles(data, "KR", "시그널")
        assertEquals(1, results.size)
        val hit = results.first()
        assertEquals("시그널", hit.title)
        // 가장 높은 순위 = OTT별 1위 (전체 목록 2위보다 높음)
        assertEquals(1, hit.rank)
        assertEquals(TitleItem.SRC_JW, hit.source)
        // 모든 OTT 배지 — nfx · tvk
        assertEquals(listOf("nfx", "tvk"), hit.platforms)
        assertTrue(hit.poster.startsWith("https://images.justwatch.com/poster/"))
        assertTrue(hit.desc.isNotBlank())
        // 공백을 넣어도 같은 결과
        assertEquals(listOf("시그널"), RankEngine.searchTitles(data, "KR", "시 그널").map { it.title })
    }

    @Test
    fun searchTitles_englishQuery_caseAndSpaceInsensitive_findsNetflixOfficialTop10() {
        val results = RankEngine.searchTitles(data, "KR", "MISSION")
        assertEquals(1, results.size)
        val hit = results.first()
        assertEquals("Mission: Cross 2", hit.title)
        assertEquals(TitleItem.SRC_NF, hit.source)
        assertTrue(hit.isNetflixOfficial)
        assertEquals(listOf("nfx"), hit.platforms)
        assertEquals(1, hit.rank)
        assertTrue(hit.poster.startsWith("https://images.justwatch.com/poster/"))
        // 대소문자·공백 무시
        assertEquals(listOf("Mission: Cross 2"), RankEngine.searchTitles(data, "KR", "miss ion").map { it.title })
        // KR 데이터에는 한글 제목(JustWatch)과 영어 제목(Netflix 공식)이 함께 있어 둘 다 검색된다
        val korean = RankEngine.searchTitles(data, "KR", "굿파트너")
        assertEquals(1, korean.size)
        assertEquals(TitleItem.SRC_JW, korean.first().source)
        val english = RankEngine.searchTitles(data, "KR", "Partner")
        assertTrue(english.any { it.title == "Good Partner" && it.source == TitleItem.SRC_NF })
    }

    @Test
    fun searchTitles_mergesAllOttPlatformsForMultiplatformTitle() {
        // '문무'는 Netflix·TVING·wavve 세 OTT 목록에 모두 있다 → 배지 3개가 모두 남아야 한다.
        val results = RankEngine.searchTitles(data, "KR", "문무")
        assertEquals(1, results.size)
        val hit = results.first()
        assertEquals(listOf("nfx", "tvk", "wav"), hit.platforms)
        assertEquals(2, hit.rank)
        // 여러 OTT 목록에 있어도 카드/상세용 식별자는 하나
        assertTrue(hit.id.isNotBlank())
    }

    @Test
    fun searchTitles_scopedToSelectedCountry_andCountryDataOnly() {
        // 선택한 국가 데이터에서만 찾는다 — 미국에는 있지만 한국 데이터에는 없는 작품을 골라 확인한다(TOP 100 수집으로 후보가 바뀔 수 있어 동적으로 고른다).
        val krNorm = data.current["KR"]!!.values.flatten().map { RankEngine.normalizeSearch(it.title) }
        val usOnly = data.current["US"]!!["all"]!!.firstOrNull { it.title.length >= 5 && krNorm.none { k -> k.contains(RankEngine.normalizeSearch(it.title)) } }
        assertNotNull("US-only title", usOnly)
        val title = usOnly!!.title
        assertTrue("KR 에는 없어야 한다: $title", RankEngine.searchTitles(data, "KR", title).isEmpty())
        val us = RankEngine.searchTitles(data, "US", title)
        assertTrue(us.isNotEmpty())
        assertTrue(us.any { it.title == title })
        // 미국 1위 FROM 도 미국에서는 1위로 찾힌다
        val from = RankEngine.searchTitles(data, "US", "FROM")
        assertTrue(from.any { it.title == "FROM" && it.rank == 1 })
    }

    @Test
    fun searchTitles_emptyOrUnmatchedQuery_returnsEmptyList() {
        assertTrue(RankEngine.searchTitles(data, "KR", "").isEmpty())
        assertTrue(RankEngine.searchTitles(data, "KR", "    ").isEmpty())
        assertTrue(RankEngine.searchTitles(data, "KR", "존재하지않는작품zzz").isEmpty())
        assertTrue(RankEngine.searchTitles(data, "KR", "!!!").isEmpty())
    }
}
