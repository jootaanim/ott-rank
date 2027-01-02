package com.jootaanim.ottrank

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.TextView
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.0.7 — 연도별 과거 순위 조회.
 *
 *  - 기간 칩 줄 오른쪽 끝에 컴팩트 `연도 ▾` 드롭다운 버튼(같은 한 줄 · 추가 행 없음).
 *  - 누르면 아래로 펼쳐지는 목록: `현재 (실시간·기간)` + 아카이브 연도(`2027년`, `2028년` … 최신순).
 *  - 연도를 고르면 `2027년 연간 누적 순위 · N일 기록` 부제와 함께 그 해의 연간 누적 TOP 100 목록.
 *  - 연도 아카이브 JSON(history/yearly/{YYYY}.json) 파싱 · 오류/다시 시도 · 10개 언어.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class V107YearlyArchiveTest {

    private val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")

    @Before
    fun setUp() {
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun decor(act: MainActivity): View = act.window.decorView

    private fun textsOf(root: View): List<String> {
        val out = ArrayList<String>()
        collectTexts(root, out)
        return out
    }

    private fun textOf(root: View, tag: String): String =
        (findTag(root, tag) as TextView).text.toString()

    private fun localized(tag: String): Context {
        val base = appContext()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    /** 연도 아카이브 JSON(history/yearly/{YYYY}.json)을 실제 파일과 같은 모양으로 만든다. */
    private fun archiveJson(
        year: Int,
        days: Int,
        from: String,
        to: String,
        partial: Boolean,
        titles: List<String>,
        nfxTitles: List<String> = titles.take(2),
    ): String {
        fun itemList(titles: List<String>, prefix: String): JSONArray {
            val arr = JSONArray()
            for ((i, t) in titles.withIndex()) {
                arr.put(
                    JSONObject()
                        .put("id", "$prefix$i")
                        .put("title", t)
                        .put("year", 2024)
                        .put("type", "S")
                        .put("genres", JSONArray().put("drm"))
                        .put("poster", "")
                        .put("platforms", JSONArray().put("nfx"))
                        .put("rank", i + 1)
                        .put("score", maxOf(1, 100 - i * 2))
                        .put("samples", days)
                        .put("delta", 0)
                        .put("isNew", false)
                )
            }
            return arr
        }
        val kr = JSONObject()
            .put("all", itemList(titles, "a"))
            .put("nfx", itemList(nfxTitles, "n"))
            .put(
                "byGenre",
                JSONObject().put(
                    "all",
                    JSONObject().put("drm", itemList(titles.take(3), "g")),
                )
            )
        val us = JSONObject().put("all", itemList(titles.map { "US $it" }, "u"))
        val root = JSONObject()
            .put("schema", 1)
            .put("kind", "yearly_archive")
            .put("year", year)
            .put("days", days)
            .put("from", from)
            .put("to", to)
            .put("partial", partial)
            .put(
                "countries",
                JSONArray()
                    .put(JSONObject().put("code", "KR").put("nameEn", "South Korea").put("nameKo", "한국"))
                    .put(JSONObject().put("code", "US").put("nameEn", "United States").put("nameKo", "미국"))
            )
            .put(
                "platforms",
                JSONArray()
                    .put(JSONObject().put("id", "all").put("name", "ALL").put("color", "#1F6FEB"))
                    .put(JSONObject().put("id", "nfx").put("name", "Netflix").put("color", "#E50914"))
            )
            .put("genres", JSONArray().put(JSONObject().put("id", "drm").put("nameEn", "Drama").put("nameKo", "드라마")))
            .put("periodMeta", JSONObject().put("year", JSONObject().put("days", days).put("samples", days).put("partial", partial)))
            .put("periods", JSONObject().put("year", JSONObject().put("KR", kr).put("US", us)))
        return root.toString()
    }

    // ───────────────────────── 시드 · 드롭다운 ─────────────────────────

    @Test
    fun seed_hasArchiveYearsAndMeta() {
        val act = launchMain()
        assertTrue("archiveYears: ${act.data.archiveYears}", act.data.archiveYears.contains(2027))
        val meta = act.data.archiveMeta["2027"]
        assertNotNull("archiveMeta[2027]", meta)
        assertEquals(2, meta!!.days)
        assertEquals("2027-01-01", meta.from)
        assertEquals("2027-01-02", meta.to)
        assertTrue(meta.partial)
        assertEquals(listOf(2027), RankEngine.archiveYearOptions(act.data))
        // RankingParser 가 연도 아카이브 메타를 읽는다
        assertEquals("1.0.7", act.getString(R.string.app_version_label).removePrefix("v"))
    }

    @Test
    fun yearDropdownIsClosedByDefault_andCompactInlineWithPeriodChips() {
        val act = launchMain()
        layoutActivity(act)
        val btn = findTag(decor(act), "btn_year")
        assertNotNull("연도 ▾ 버튼", btn)
        assertEquals("연도 ▾", (btn as TextView).text.toString())
        assertNull("기본은 닫힘", findTag(decor(act), "year_dropdown"))
        // 기간 칩 줄과 같은 줄(period_year_row) 안 — 추가 행이 생기지 않는다
        val row = findTag(decor(act), "period_year_row")
        assertNotNull("period_year_row", row)
        val periodRow = findTag(decor(act), "period_row")
        assertNotNull("period_row", periodRow)
        assertTrue("기간 칩은 같은 줄", runCatching { btn.parent === row }.getOrDefault(false) || runCatching { periodRow!!.parent === row }.getOrDefault(false))
        // 버튼은 한 줄 높이(40dp)로 컴팩트
        assertEquals(act.dp(40f), btn.height)
        // 기간 칩은 실시간 모드에서 적용 중(현재 강조)
        assertEquals(act.period, "now")
        assertEquals(1f, findTag(decor(act), "period_now")!!.alpha, 0.001f)
    }

    @Test
    fun tappingYearButton_opensDropdownBelow_withNowAndYearsDescending() {
        val act = launchMain()
        layoutActivity(act)
        clickTag(decor(act), "btn_year")
        layoutActivity(act)
        val panel = findTag(decor(act), "year_dropdown")
        assertNotNull("눌렀을 때 아래로 펼쳐진다", panel)
        assertTrue("버튼 아래에 펼쳐진다", absTop(act, "year_dropdown") >= absTop(act, "btn_year"))
        val now = findTag(decor(act), "year_option_now")
        assertNotNull("현재 옵션", now)
        assertTrue(textOf(decor(act), "year_option_now_label").contains("현재"))
        val y2027 = findTag(decor(act), "year_option_2027")
        assertNotNull("2027년 옵션", y2027)
        assertEquals("2027년", textOf(decor(act), "year_option_2027_label"))
        assertEquals("2일 기록", textOf(decor(act), "year_option_2027_sub"))
        // 순서: 현재 → 연도(최신순)
        val options = findAllTags(decor(act), "year_option_")
            .filter { it.tag == "year_option_now" || Regex("year_option_\\d{4}").matches(it.tag.toString()) }
            .map { it.tag.toString() }
        assertEquals(listOf("year_option_now", "year_option_2027"), options)
        // 현재가 선택 표시(이미 실시간)
        assertTrue(now!!.isSelected)
        assertFalse(y2027!!.isSelected)
    }

    @Test
    fun multipleYears_listedDescending() {
        val act = launchMain()
        act.data = act.data.copy(
            archiveYears = listOf(2027, 2028),
            archiveMeta = mapOf(
                "2028" to ArchiveMeta(5, "2028-01-01", "2028-01-05", true),
                "2027" to ArchiveMeta(365, "2027-01-01", "2027-12-31", false),
            ),
        )
        act.render()
        clickTag(decor(act), "btn_year")
        val options = findAllTags(decor(act), "year_option_")
            .filter { it.tag == "year_option_now" || Regex("year_option_\\d{4}").matches(it.tag.toString()) }
            .map { it.tag.toString() }
        assertEquals(listOf("year_option_now", "year_option_2028", "year_option_2027"), options)
        assertEquals("365일 기록", textOf(decor(act), "year_option_2027_sub"))
        assertEquals("5일 기록", textOf(decor(act), "year_option_2028_sub"))
    }

    // ───────────────────────── 연도 선택 → 아카이브 ─────────────────────────

    @Test
    fun selecting2027_showsAnnualArchiveView() {
        val act = launchMain()
        assumeTrue("365일 누적 시드 필요", act.data.periods["365d"]?.get("KR")?.get("all")?.isNotEmpty() == true)
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        assertEquals(2027, act.archiveYear)
        assertNull("선택하면 드롭다운은 닫힌다", findTag(decor(act), "year_dropdown"))
        assertEquals("2027년 ▾", textOf(decor(act), "btn_year"))
        // 부제: 2027년 연간 누적 순위 · 2일 기록
        assertEquals("2027년 연간 누적 순위 · 2일 기록", textOf(decor(act), "archive_subtitle"))
        assertEquals("2027-01-01 ~ 2027-01-02 · 누적 중", textOf(decor(act), "archive_range"))
        // 목록은 그 해의 연간 누적(현재 데이터의 365일 누적과 같은 해라 동일)
        val expected = act.data.periods["365d"]!!["KR"]!!["all"]!!.first().title
        assertTrue("1위 카드: ${textsOf(findTag(decor(act), "rank_card_1")!!)}", textsOf(findTag(decor(act), "rank_card_1")!!).contains(expected))
        assertEquals("TOP 100", textOf(decor(act), "list_heading"))
        // 기간 칩은 흐려지고(누르면 실시간 복귀), 연도 버튼이 강조 표시
        assertTrue(findTag(decor(act), "period_now")!!.alpha < 0.6f)
        assertTrue(findTag(decor(act), "period_1d")!!.alpha < 0.6f)
        assertEquals("now", act.period)
    }

    @Test
    fun archiveRespectsCountryPlatformGenreFilters() {
        val act = launchMain()
        assumeTrue("365일 누적 시드 필요", act.data.periods["365d"]?.get("KR")?.get("nfx")?.isNotEmpty() == true)
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")

        // OTT = Netflix
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        assertEquals("nfx", act.platform)
        val nfxFirst = act.data.periods["365d"]!!["KR"]!!["nfx"]!!.first().title
        assertTrue(
            "Netflix 1위: ${textsOf(findTag(decor(act), "rank_card_1")!!)}",
            textsOf(findTag(decor(act), "rank_card_1")!!).contains(nfxFirst),
        )
        assertEquals("2027", act.archiveYear?.toString())

        // 국가 = 미국 · OTT = 전체
        clickTag(decor(act), "filter_country")
        clickTag(decor(act), "opt_country_US")
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_all")
        val usFirst = act.data.periods["365d"]!!["US"]!!["all"]!!.first().title
        assertTrue(
            "미국 1위: ${textsOf(findTag(decor(act), "rank_card_1")!!)}",
            textsOf(findTag(decor(act), "rank_card_1")!!).contains(usFirst),
        )

        // 한국 · 전체 · 장르 예능·리얼리티 → 기간별 장르 목록(byGenre) TOP 100
        clickTag(decor(act), "filter_country")
        clickTag(decor(act), "opt_country_KR")
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_rly")
        val rly = act.data.periodByGenre["365d"]!!["KR"]!!["all"]!!["rly"]!!
        assertEquals(100, rly.size)
        assertEquals("TOP 100", textOf(decor(act), "list_heading"))
        assertTrue(
            "예능 1위: ${textsOf(findTag(decor(act), "rank_card_1")!!)}",
            textsOf(findTag(decor(act), "rank_card_1")!!).contains(rly.first().title),
        )
    }

    @Test
    fun tappingPeriodChip_exitsArchive_toLivePeriod() {
        val act = launchMain()
        assumeTrue("1일 누적 시드 필요", act.data.periods["1d"]?.get("KR")?.get("all")?.isNotEmpty() == true)
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        assertNotNull(findTag(decor(act), "archive_subtitle"))
        // 아카이브에서 '1일' 칩 → 연도 아카이브 닫고 실시간 1일 순위
        clickTag(decor(act), "period_1d")
        assertNull(act.archiveYear)
        assertEquals("1d", act.period)
        assertEquals("연도 ▾", textOf(decor(act), "btn_year"))
        assertNull(findTag(decor(act), "archive_subtitle"))
        val first1d = act.data.periods["1d"]!!["KR"]!!["all"]!!.first().title
        assertTrue(textsOf(findTag(decor(act), "rank_card_1")!!).contains(first1d))
        assertEquals(1f, findTag(decor(act), "period_1d")!!.alpha, 0.001f)
    }

    @Test
    fun dropdownNowOption_returnsToLiveRanking() {
        val act = launchMain()
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        assertEquals(2027, act.archiveYear)
        clickTag(decor(act), "btn_year")
        // 아카이브 선택 중에는 '현재'가 선택 표시가 아니고 2027년이 선택 표시
        assertFalse(findTag(decor(act), "year_option_now")!!.isSelected)
        assertTrue(findTag(decor(act), "year_option_2027")!!.isSelected)
        clickTag(decor(act), "year_option_now")
        assertNull(act.archiveYear)
        assertEquals("now", act.period)
        assertNull(findTag(decor(act), "year_dropdown"))
        assertNull(findTag(decor(act), "archive_subtitle"))
        assertEquals("연도 ▾", textOf(decor(act), "btn_year"))
        assertNotNull(findTag(decor(act), "rank_card_1"))
    }

    // ───────────────────────── 원격 아카이브 · 오류 · 다시 시도 ─────────────────────────

    @Test
    fun remoteArchiveFetcher_parsesAndSwitchesYears() {
        val act = launchMain()
        val json2028 = archiveJson(2028, 3, "2028-01-01", "2028-01-03", partial = true, titles = listOf("Y2028 A", "Y2028 B", "Y2028 C"))
        act.data = act.data.copy(
            archiveYears = listOf(2028, 2027),
            archiveMeta = mapOf(
                "2028" to ArchiveMeta(3, "2028-01-01", "2028-01-03", true),
                "2027" to ArchiveMeta(2, "2027-01-01", "2027-01-02", false),
            ),
        )
        act.yearlyFetcher = { year -> if (year == 2028) RankingParser.parse(json2028) else null }
        act.render()

        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2028")
        assertEquals(2028, act.archiveYear)
        assertEquals("2028년 연간 누적 순위 · 3일 기록", textOf(decor(act), "archive_subtitle"))
        assertEquals("2028-01-01 ~ 2028-01-03 · 누적 중", textOf(decor(act), "archive_range"))
        assertEquals("2028년 ▾", textOf(decor(act), "btn_year"))
        assertTrue(textsOf(findTag(decor(act), "rank_card_1")!!).contains("Y2028 A"))
        assertEquals("TOP 3", textOf(decor(act), "list_heading"))

        // 2028 아카이브에서 OTT=Netflix → 2028 아카이브의 nfx 목록
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        assertTrue(textsOf(findTag(decor(act), "rank_card_1")!!).contains("Y2028 A"))
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_all")

        // 2027 로 다시 전환 — fetcher 가 null 이면 올해(2027) 폴백으로 현재 데이터의 365일 누적을 보여 준다
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        assertEquals(2027, act.archiveYear)
        assertEquals("2027년 연간 누적 순위 · 2일 기록", textOf(decor(act), "archive_subtitle"))
        assertTrue(findTag(decor(act), "archive_error") == null)
    }

    @Test
    fun archiveError_showsRetryButton_andRetryLoads() {
        val act = launchMain()
        val json2026 = archiveJson(2026, 5, "2026-01-01", "2026-01-05", partial = false, titles = listOf("Y2026 A", "Y2026 B"))
        var calls = 0
        act.data = act.data.copy(
            archiveYears = listOf(2027, 2026),
            archiveMeta = mapOf("2026" to ArchiveMeta(5, "2026-01-01", "2026-01-05", false)),
        )
        act.yearlyFetcher = { year ->
            calls++
            if (year == 2026 && calls >= 2) RankingParser.parse(json2026) else null
        }
        act.render()
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2026")
        assertEquals(2026, act.archiveYear)
        assertNotNull("오류 카드", findTag(decor(act), "archive_error"))
        assertEquals("2026년 순위를 불러오지 못했어요", textOf(decor(act), "archive_error_title"))
        assertEquals("인터넷 연결을 확인하고 다시 시도해 주세요.", textOf(decor(act), "archive_error_body"))
        assertNull(findTag(decor(act), "rank_card_1"))
        // 다시 시도 → 성공
        clickTag(decor(act), "archive_retry")
        assertEquals(2, calls)
        assertEquals("2026년 연간 누적 순위 · 5일 기록", textOf(decor(act), "archive_subtitle"))
        // 지난해 아카이브는 partial=false → '누적 중' 표시 없음
        assertEquals("2026-01-01 ~ 2026-01-05", textOf(decor(act), "archive_range"))
        assertTrue(textsOf(findTag(decor(act), "rank_card_1")!!).contains("Y2026 A"))
        assertNull(findTag(decor(act), "archive_error"))
    }

    @Test
    fun archiveLoading_showsLoadingCard() {
        val act = launchMain()
        act.archiveYear = 2026
        act.archiveLoading = true
        act.render()
        assertNotNull(findTag(decor(act), "archive_loading"))
        assertEquals("2026년 순위를 불러오는 중…", textOf(decor(act), "archive_loading_title"))
        assertNull(findTag(decor(act), "rank_card_1"))
        // 실시간으로 돌아가면 로딩 카드 사라짐
        act.archiveLoading = false
        act.selectLiveRanking()
        assertNull(act.archiveYear)
        assertNull(findTag(decor(act), "archive_loading"))
        assertNotNull(findTag(decor(act), "rank_card_1"))
    }

    @Test
    fun archiveSearch_searchesArchiveYear_andLabelsYear() {
        val act = launchMain()
        assumeTrue("365일 누적 시드 필요", act.data.periods["365d"]?.get("KR")?.get("all")?.isNotEmpty() == true)
        val archiveFirst = act.data.periods["365d"]!!["KR"]!!["all"]!!.first()
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")

        val input = findTag(decor(act), "search_input") as android.widget.EditText
        input.setText(archiveFirst.title)
        idle()
        val count = textOf(decor(act), "search_results_count")
        assertTrue("검색 결과에 연도 표시: $count", count.endsWith(" · 2027년"))
        assertNotNull(findTag(decor(act), "search_result_card_0"))
        assertTrue(textsOf(findTag(decor(act), "search_result_card_0")!!).any { it.contains(archiveFirst.title) })

        // 검색어를 지우면 아카이브 목록으로 복귀
        clickTag(decor(act), "search_clear")
        assertNotNull(findTag(decor(act), "archive_subtitle"))
        assertEquals(2027, act.archiveYear)
    }

    @Test
    fun archiveState_survivesRecreation() {
        val act = launchMain()
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        val out = android.os.Bundle()
        act.onSaveInstanceState(out)
        assertEquals(2027, out.getInt("archiveYear"))
    }

    // ───────────────────────── 파서 · 엔진 ─────────────────────────

    @Test
    fun rankingParser_readsYearlyArchiveFileShape() {
        val json = archiveJson(2028, 3, "2028-01-01", "2028-01-03", partial = true, titles = listOf("A", "B", "C", "D"))
        val parsed = RankingParser.parse(json)
        assertEquals("2028-01-01", parsed.archiveFrom)
        assertEquals("2028-01-03", parsed.archiveTo)
        val meta = parsed.periodMeta[RankEngine.ARCHIVE_PERIOD]
        assertNotNull(meta)
        assertEquals(3, meta!!.days)
        assertTrue(meta.partial)
        assertTrue(RankEngine.hasArchive(parsed))
        val res = RankEngine.archiveListFor(parsed, "KR", "all", "all")
        assertEquals(listOf("A", "B", "C", "D"), res.items.map { it.title })
        assertEquals(1, res.items.first().rank)
        assertEquals(3, res.items.first().samples)
        // byGenre(장르별 연간 목록)
        val drm = RankEngine.archiveListFor(parsed, "KR", "all", "drm")
        assertEquals(listOf("A", "B", "C"), drm.items.map { it.title })
        // 장르 목록이 없는 국가는 기존처럼 목록을 걸러 보여 준다
        val usAll = RankEngine.archiveListFor(parsed, "US", "all", "all")
        assertEquals(4, usAll.items.size)
        // OTT별 목록
        assertEquals(2, RankEngine.archiveListFor(parsed, "KR", "nfx", "all").items.size)
    }

    @Test
    fun archiveEngin_archiveYearOptionsAndDays() {
        val data = seedData()
        assertEquals(listOf(2027), RankEngine.archiveYearOptions(data))
        assertEquals(2, RankEngine.archiveDays(data, 2027))
        assertNull(RankEngine.archiveDays(data, 2030))
        // archiveYears 가 비어 있는 옛 데이터는 updatedAtKst 의 해로 폴백
        val legacy = data.copy(archiveYears = emptyList(), updatedAtKst = "2028-03-01 10:00")
        assertEquals(listOf(2028), RankEngine.archiveYearOptions(legacy))
    }

    // ───────────────────────── 레이아웃 · 다국어 ─────────────────────────

    @Test
    fun korean360dp_periodChipsAndYearButtonFitOnOneRowWithoutScrolling() {
        val act = launchMain()
        layoutActivity(act)
        val scroll = findTag(decor(act), "period_row") as HorizontalScrollView
        val inner = scroll.getChildAt(0)
        assertTrue(
            "기간 칩 5개가 연도 버튼과 같은 줄에서 다 보인다 (inner=${inner.width} scroll=${scroll.width})",
            inner.width <= scroll.width,
        )
        val btn = findTag(decor(act), "btn_year")!!
        assertTrue("연도 버튼이 화면 안에 들어온다", btn.right <= act.resources.displayMetrics.widthPixels)
        // 아카이브 선택 상태('2027년 ▾' 로 길어짐)도 한 줄에 들어온다
        clickTag(decor(act), "btn_year")
        clickTag(decor(act), "year_option_2027")
        layoutActivity(act)
        val scroll2 = findTag(decor(act), "period_row") as HorizontalScrollView
        val btn2 = findTag(decor(act), "btn_year")!!
        assertEquals("2027년 ▾", (btn2 as TextView).text.toString())
        assertTrue("2027년 선택 시에도 화면 안", btn2.right <= act.resources.displayMetrics.widthPixels)
        assertTrue("버튼이 기간 칩을 가리지 않는다", scroll2.right <= btn2.left)
    }

    @Test
    fun allTenLocales_haveArchiveStrings() {
        for (tag in locales) {
            val c = localized(tag)
            for (id in listOf(
                R.string.year_label, R.string.year_value, R.string.year_option_now, R.string.year_days_recorded,
                R.string.archive_subtitle, R.string.archive_range, R.string.archive_accumulating,
                R.string.archive_loading, R.string.archive_load_failed, R.string.archive_load_failed_body,
                R.string.btn_retry,
            )) {
                assertTrue("blank $tag ${c.getString(id)}", c.getString(id).isNotBlank())
            }
            assertTrue(c.getString(R.string.year_value, 2027).contains("2027"))
            assertTrue(c.getString(R.string.archive_subtitle, c.getString(R.string.year_value, 2027), 2).contains("2027"))
            assertTrue(c.getString(R.string.year_days_recorded, 2).contains("2"))
        }
        // 대표 언어 표기
        assertEquals("연도", localized("ko").getString(R.string.year_label))
        assertEquals("2027년", localized("ko").getString(R.string.year_value, 2027))
        assertEquals("Year", localized("en").getString(R.string.year_label))
        assertEquals("2027", localized("en").getString(R.string.year_value, 2027))
        assertEquals("2027年", localized("ja").getString(R.string.year_value, 2027))
        assertEquals("2027年", localized("zh-TW").getString(R.string.year_value, 2027))
        assertEquals("2027", localized("de").getString(R.string.year_value, 2027))
        assertEquals("2027", localized("vi").getString(R.string.year_value, 2027))
        // 번역된 것들은 영어 기본값과 달라야 한다
        for (tag in listOf("ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")) {
            assertFalse("year_label translated $tag", localized(tag).getString(R.string.year_label) == "Year")
            assertFalse("archive_accumulating translated $tag", localized(tag).getString(R.string.archive_accumulating) == "Accumulating")
        }
    }

    @Test
    fun englishLocale_showsEnglishYearDropdownAndArchive() {
        val c = localized("en")
        val act = launchMain()
        // 로케일을 바꾼 컨텍스트로 문자열만 확인(화면 렌더는 기본 로케일)
        assertEquals("Year ▾", c.getString(R.string.year_label) + " ▾")
        assertEquals("Now (live · period)", c.getString(R.string.year_option_now))
        val sub = c.getString(R.string.archive_subtitle, c.getString(R.string.year_value, 2027), 2)
        assertEquals("2027 annual ranking · 2 days recorded", sub)
        assertNotNull(act)
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private fun absTop(act: MainActivity, tag: String): Int {
        fun offset(v: View, target: View): Int? {
            if (v === target) return 0
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) {
                    val c = v.getChildAt(i)
                    val sub = offset(c, target)
                    if (sub != null) return c.top + sub
                }
            }
            return null
        }
        val target = findTag(act.window.decorView, tag) ?: error("missing $tag")
        return offset(act.window.decorView, target) ?: 0
    }
}
