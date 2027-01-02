package com.jootaanim.ottrank

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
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

/** 홈(실시간 순위) · 기간 칩 · 필터 시트 · 상세 시트 · 탭 · 배너 비겹침 · 갱신 · 기본 국가. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class MainActivityTest {

    @Before
    fun setUp() {
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun decor(act: MainActivity): View = act.window.decorView

    private fun texts(act: MainActivity): List<String> {
        val out = ArrayList<String>()
        collectTexts(decor(act), out)
        return out
    }

    private fun cardTitles(act: MainActivity): List<String> =
        findAllTags(decor(act), "rank_card_").mapNotNull { findTag(it, "title_1")?.let { t -> (t as TextView).text.toString() } }

    @Test
    fun root_isThreeLayerVerticalLayoutWithBannerSlotBetweenBodyAndTabBar() {
        val act = launchMain()
        val root = findTag(decor(act), "root_column") as LinearLayout
        assertEquals(LinearLayout.VERTICAL, root.orientation)
        assertEquals(3, root.childCount)
        assertEquals("page_host", root.getChildAt(0).tag)
        assertEquals("banner_slot", root.getChildAt(1).tag)
        assertEquals("tab_bar", root.getChildAt(2).tag)
        val lp = root.getChildAt(0).layoutParams as LinearLayout.LayoutParams
        assertEquals(1f, lp.weight)
        assertEquals(0, lp.height)
    }

    @Test
    fun home_showsHeaderPeriodChipsFilterBarAndRankCards() {
        val act = launchMain()
        val t = texts(act)
        assertTrue(t.contains("초간단OTT인기순위"))
        assertTrue(t.any { it.startsWith("업데이트 ") })
        assertTrue(t.any { it.contains("30분마다") })
        for (tag in listOf("period_now", "period_1d", "period_7d", "period_30d", "period_365d")) {
            assertNotNull(tag, findTag(decor(act), tag))
        }
        assertNotNull(findTag(decor(act), "filter_country"))
        assertNotNull(findTag(decor(act), "filter_platform"))
        assertNotNull(findTag(decor(act), "filter_genre"))
        assertNotNull(findTag(decor(act), "btn_refresh"))
        // v1.0.5 — 우측 상단 i(문의) 버튼 제거: 헤더에는 제목과 '↻ 갱신' 버튼만 오른쪽 끝에 정렬된다.
        assertNull("헤더 i 버튼 제거", findTag(decor(act), "btn_contact"))
        // 규칙 15 — 홈 화면에는 'i' 버튼은 물론 '문의' / '문의하기' 버튼도 없고, 문의·앱 정보는 설정 탭에만 둔다.
        assertFalse("홈에 문의 버튼 없음", t.any { it.contains("문의") })
        val header = findTag(decor(act), "rank_header") as LinearLayout
        assertEquals("헤더 자식 = 제목 + 갱신 버튼", 2, header.childCount)
        assertEquals("btn_refresh", header.getChildAt(header.childCount - 1).tag)
        // 순위 카드 — 1위부터 30개
        assertEquals(30, findAllTags(decor(act), "rank_card_").size)
        val firstTitle = (findTag(decor(act), "title_1") as TextView).text.toString()
        assertEquals(act.data.current["KR"]!!["all"]!!.first().title, firstTitle)
        assertTrue((findTag(decor(act), "rank_num_1") as TextView).text.toString() == "1")
        // 첫 화면 기준 안내 문구
        assertTrue(t.any { it.contains("시청률(%)") || it.contains("인기 순위와 트렌드") })
    }

    @Test
    fun periodChips_switchList_andShowNetflixOfficialOrAccumulatingBanner() {
        val act = launchMain()
        // 1주 · 전체 OTT → 눈에 띄는 누적 안내 배너(연한 블루 카드 + 정보 아이콘 + 원탭 버튼)
        clickTag(decor(act), "period_7d")
        assertEquals("7d", act.period)
        assertNotNull(findTag(decor(act), "period_banner"))
        assertNotNull(findTag(decor(act), "period_banner_icon"))
        assertEquals(
            "수집 ${act.data.collectDay}일차 · 데이터 누적 중 (${act.data.periodMeta["7d"]!!.samples}/7일)",
            textOf(findTag(decor(act), "period_banner_title")),
        )
        assertTrue(textOf(findTag(decor(act), "period_banner_body")).contains("Netflix 공식 Top 10"))
        assertEquals("Netflix 공식 보기", textOf(findTag(decor(act), "period_banner_cta")))
        assertNull("누적 배너가 있으면 기존 작은 안내 카드는 숨김", findTag(decor(act), "period_note"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("JustWatch"))

        // OTT=Netflix 로 바꾸면 1주는 Netflix 공식 Top 10 → 배너 숨기고 공식 안내만
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        assertEquals("nfx", act.platform)
        assertNull("Netflix 공식 조합에서는 누적 배너 숨김", findTag(decor(act), "period_banner"))
        val note2 = textOf(findTag(decor(act), "period_note"))
        assertTrue("Netflix 공식 안내: $note2", note2.contains("Netflix 공식 Top 10"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("Netflix Tudum Top 10"))
        val titles = cardTitles(act)
        assertTrue(titles.isNotEmpty())
        assertEquals(act.data.netflix!!.countries["KR"]!!["week"]!!.first().title, titles.first())

        // 1달 → Netflix 공식 4주 누적 (배너 없음)
        clickTag(decor(act), "period_30d")
        assertEquals(act.data.netflix!!.countries["KR"]!!["month"]!!.first().title, cardTitles(act).first())
        assertNull(findTag(decor(act), "period_banner"))
        // 1년 → Netflix 공식 52주 누적 (배너 없음)
        clickTag(decor(act), "period_365d")
        assertEquals(act.data.netflix!!.countries["KR"]!!["year"]!!.first().title, cardTitles(act).first())
        assertNull(findTag(decor(act), "period_banner"))

        // 장르를 고르면 공식 데이터 대신 누적(JustWatch) → 배너 다시 표시
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_drm")
        assertEquals("drm", act.genre)
        assertNotNull(findTag(decor(act), "period_banner"))
        assertTrue(textOf(findTag(decor(act), "period_banner_title")).contains("누적 중"))
        assertNull(findTag(decor(act), "period_note"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("JustWatch"))

        // 다시 '현재' → 배너 없음
        clickTag(decor(act), "period_now")
        assertEquals("now", act.period)
        assertNull(findTag(decor(act), "period_banner"))
        assertNull(findTag(decor(act), "period_note"))
        // 1일 — partial 값에 따라 배너 표시가 일치한다(현재 데이터: 1/1일 완료 → partial=false → 숨김)
        clickTag(decor(act), "period_1d")
        val expected1d = RankEngine.showAccumulatingBanner(
            "1d", RankEngine.listFor(act.data, act.country, act.platform, act.genre, "1d")
        )
        assertEquals(expected1d, findTag(decor(act), "period_banner") != null)
    }

    @Test
    fun periodBanner_ctaSwitchesImmediatelyToNetflixOfficial_andUpdatesPerPeriod() {
        val act = launchMain()
        // 1주(전체 OTT) → 배너 문구 확인 후 CTA
        clickTag(decor(act), "period_7d")
        val banner = findTag(decor(act), "period_banner")!!
        // 라이트 테마 배경 #EEF4FF
        assertEquals(0xFFEEF4FF.toInt(), act.palette().bannerBg)
        assertNotNull(findTag(banner, "period_banner_icon"))
        clickTag(decor(act), "period_30d")
        assertTrue(textOf(findTag(decor(act), "period_banner_title")).endsWith("(${act.data.periodMeta["30d"]!!.samples}/30일)"))
        clickTag(decor(act), "period_365d")
        assertTrue(textOf(findTag(decor(act), "period_banner_title")).endsWith("(${act.data.periodMeta["365d"]!!.samples}/365일)"))

        // 원탭 → OTT=Netflix · 장르=전체 · 기간 유지(1년) → 실제 Netflix 공식 순위
        clickTag(decor(act), "period_banner_cta")
        assertEquals("nfx", act.platform)
        assertEquals("all", act.genre)
        assertEquals("365d", act.period)
        assertEquals(MainActivity.TAB_RANK, act.tab)
        assertNull("공식 조합에서는 배너 숨김", findTag(decor(act), "period_banner"))
        assertTrue(textOf(findTag(decor(act), "period_note")).contains("Netflix 공식 Top 10"))
        assertEquals(act.data.netflix!!.countries["KR"]!!["year"]!!.first().title, cardTitles(act).first())
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("Netflix Tudum Top 10"))
    }

    @Test
    fun periodBanner_ctaFromOneDaySwitchesToWeek_andFromGenreTabOpensRankTab() {
        val act = launchMain()
        // 수집 1일차에 1일 탭이 아직 부분 누적(partial=true)인 경우를 가정
        val meta = HashMap(act.data.periodMeta)
        meta["1d"] = PeriodMeta(days = 1, samples = 1, partial = true)
        act.data = act.data.copy(periodMeta = meta)
        clickTag(decor(act), "period_1d")
        assertNotNull(findTag(decor(act), "period_banner"))
        assertEquals("수집 ${act.data.collectDay}일차 · 데이터 누적 중 (1/1일)", textOf(findTag(decor(act), "period_banner_title")))
        // 1일 → CTA 누르면 기간이 1주로 바뀌고 Netflix 공식
        clickTag(decor(act), "period_banner_cta")
        assertEquals("nfx", act.platform)
        assertEquals("all", act.genre)
        assertEquals("7d", act.period)
        assertNull(findTag(decor(act), "period_banner"))
        assertEquals(act.data.netflix!!.countries["KR"]!!["week"]!!.first().title, cardTitles(act).first())

        // 장르 트렌드 탭(전체 OTT · 1주) → 배너 표시 → CTA 누르면 실시간 순위 탭의 Netflix 공식으로 이동
        clickTag(decor(act), "tab_genre")
        clickTag(decor(act), "period_7d")
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_all")
        assertEquals(MainActivity.TAB_GENRE, act.tab)
        assertNotNull("장르 트렌드 탭 누적 배너", findTag(decor(act), "period_banner"))
        assertEquals(
            "수집 ${act.data.collectDay}일차 · 데이터 누적 중 (${act.data.periodMeta["7d"]!!.samples}/7일)",
            textOf(findTag(decor(act), "period_banner_title")),
        )
        clickTag(decor(act), "period_banner_cta")
        assertEquals(MainActivity.TAB_RANK, act.tab)
        assertEquals("nfx", act.platform)
        assertEquals("all", act.genre)
        assertEquals("7d", act.period)
        assertNull(findTag(decor(act), "period_banner"))
        assertNotNull(findTag(decor(act), "rank_card_1"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("Netflix Tudum Top 10"))
    }

    @Test
    fun periodBanner_isWideLightBlueCard_withTappableCta_andDoesNotOverlapSurroundingUi() {
        val act = launchMain()
        layoutActivity(act)
        clickTag(decor(act), "period_7d")
        layoutActivity(act)
        val page = findTag(decor(act), "rank_screen")!!
        val filter = findTag(decor(act), "filter_row")!!
        val banner = findTag(decor(act), "period_banner")!!
        val cta = findTag(decor(act), "period_banner_cta")!!
        val firstCard = findTag(decor(act), "rank_card_1")!!
        val filterRange = verticalRange(page, filter)!!
        val bannerRange = verticalRange(page, banner)!!
        val cardRange = verticalRange(page, firstCard)!!
        // 필터 아래 · 순위 목록 위 — 서로 겹치지 않는다
        assertTrue("filter ${filterRange[1]} <= banner ${bannerRange[0]}", filterRange[1] <= bannerRange[0])
        assertTrue("banner ${bannerRange[1]} <= card ${cardRange[0]}", bannerRange[1] <= cardRange[0])
        assertTrue("banner width=${banner.width}", banner.width >= act.dp(300f))
        assertTrue("banner height=${banner.height}", banner.height > act.dp(90f))
        // 원탭 버튼은 충분한 터치 높이(44dp 이상)
        assertTrue("cta height=${cta.height}", cta.height >= act.dp(44f))
        assertTrue("cta width=${cta.width}", cta.width >= act.dp(260f))
        // 제목·본문·버튼 3줄 구성이 모두 보인다
        assertNotNull(findTag(banner, "period_banner_title"))
        assertNotNull(findTag(banner, "period_banner_body"))
        assertNotNull(findTag(banner, "period_banner_cta"))
        // 장르 트렌드 탭에서도 같은 배너가 필터 아래 · 내용 위에 겹치지 않고 놓인다
        clickTag(decor(act), "tab_genre")
        layoutActivity(act)
        val genrePage = findTag(decor(act), "genre_screen")!!
        val gFilter = verticalRange(genrePage, findTag(decor(act), "filter_row")!!)!!
        val gBanner = verticalRange(genrePage, findTag(decor(act), "period_banner")!!)!!
        val gShare = verticalRange(genrePage, findTag(decor(act), "genre_share_card")!!)!!
        assertTrue("genre filter ${gFilter[1]} <= banner ${gBanner[0]}", gFilter[1] <= gBanner[0])
        assertTrue("genre banner ${gBanner[1]} <= share ${gShare[0]}", gBanner[1] <= gShare[0])
    }

    /** root 좌표계에서 v 의 [top, bottom] 범위. */
    private fun verticalRange(root: View, target: View): IntArray? {
        if (root === target) return intArrayOf(0, root.height)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i)
                val sub = verticalRange(child, target)
                if (sub != null) return intArrayOf(child.top + sub[0], child.top + sub[1])
            }
        }
        return null
    }

    private fun textOf(v: View?): String {
        val sb = StringBuilder()
        if (v != null) {
            val out = ArrayList<String>()
            collectTexts(v, out)
            sb.append(out.joinToString(" "))
        }
        return sb.toString()
    }

    @Test
    fun countryFilter_changesCountryAndList_andKeepsPlatformOnlyIfAvailable() {
        val act = launchMain()
        clickTag(decor(act), "filter_country")
        assertNotNull(findTag(decor(act), "filter_country_sheet"))
        clickTag(decor(act), "opt_country_US")
        assertEquals("US", act.country)
        assertEquals("all", act.platform)
        // 기본 국가 설정에도 저장된다
        assertEquals("US", SettingsStore(appContext()).defaultCountry())
        val first = act.data.current["US"]!!["all"]!!.first().title
        assertEquals(first, cardTitles(act).first())

        // 한국에서 TVING 선택 → 미국으로 바꾸면 TVING 이 없어 전체로 초기화
        clickTag(decor(act), "filter_country")
        clickTag(decor(act), "opt_country_KR")
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_tvk")
        assertEquals("tvk", act.platform)
        clickTag(decor(act), "filter_country")
        clickTag(decor(act), "opt_country_US")
        assertEquals("US", act.country)
        assertEquals("all", act.platform)

        // 미국에서 HBO Max 선택 가능
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_mxx")
        assertEquals("mxx", act.platform)
        assertTrue(cardTitles(act).isNotEmpty())
    }

    @Test
    fun genreFilter_filtersCardsToSelectedGenre() {
        val act = launchMain()
        clickTag(decor(act), "filter_genre")
        assertNotNull(findTag(decor(act), "filter_genre_sheet"))
        clickTag(decor(act), "opt_genre_movie")
        assertEquals("movie", act.genre)
        assertTrue(findAllTags(decor(act), "rank_card_").isNotEmpty())
        val t = texts(act)
        assertTrue(t.any { it.contains("영화") })

        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_ani")
        assertEquals("ani", act.genre)
        // 카드의 장르 표기에 '애니메이션' 이 나온다
        assertTrue(texts(act).any { it.contains("애니메이션") })
    }

    @Test
    fun detailSheet_opensFromCard_showsInfo_andCloses() {
        val act = launchMain()
        clickTag(decor(act), "rank_card_1")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        val item = act.data.current["KR"]!!["all"]!!.first()
        assertEquals(item.title, (findTag(decor(act), "detail_title") as TextView).text.toString())
        assertTrue((findTag(decor(act), "detail_rank") as TextView).text.toString().contains("1"))
        assertNotNull(findTag(decor(act), "detail_platforms"))
        assertTrue(textOf(findTag(decor(act), "detail_source")).contains("JustWatch"))
        // 닫기 버튼
        clickTag(decor(act), "detail_close")
        assertNull(findTag(decor(act), "detail_sheet"))
        // 스크림을 눌러도 닫힌다
        clickTag(decor(act), "rank_card_2")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        clickTag(decor(act), "sheet_scrim")
        assertNull(findTag(decor(act), "detail_sheet"))
        // 뒤로가기 → 시트 닫기
        clickTag(decor(act), "rank_card_1")
        act.onBackPressedDispatcher.onBackPressed()
        idle()
        assertNull(findTag(decor(act), "detail_sheet"))
    }

    @Test
    fun detailSheet_fromNetflixOfficialList_showsOfficialSource() {
        val act = launchMain()
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        clickTag(decor(act), "period_7d")
        clickTag(decor(act), "rank_card_1")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        val src = textOf(findTag(decor(act), "detail_source"))
        assertTrue("source=$src", src.contains("Netflix Tudum Top 10"))
        assertTrue(src.contains(act.data.netflix!!.latestWeek))
    }

    @Test
    fun bottomTabs_switchBetweenRankCompareGenreSettings() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        assertEquals(MainActivity.TAB_COMPARE, act.tab)
        assertNotNull(findTag(decor(act), "compare_screen"))
        assertNotNull(findTag(decor(act), "compare_platform_header"))
        assertNotNull(findTag(decor(act), "compare_country_header"))
        // OTT별 카드 — 한국은 nfx/dnp/tvk/wav/cou/wac/prv/atp
        for (pid in listOf("nfx", "dnp", "tvk", "wav", "prv", "atp")) {
            assertNotNull("compare_platform_$pid", findTag(decor(act), "compare_platform_$pid"))
            assertNotNull(findTag(decor(act), "compare_top_${pid}_1"))
        }
        // 국가별 카드 10개
        for (code in act.data.countryCodes) {
            assertNotNull(findTag(decor(act), "compare_country_$code"))
        }

        clickTag(decor(act), "tab_genre")
        assertEquals(MainActivity.TAB_GENRE, act.tab)
        assertNotNull(findTag(decor(act), "genre_screen"))
        assertNotNull(findTag(decor(act), "genre_share_card"))
        assertTrue(findAllTags(decor(act), "genre_bar_").isNotEmpty())
        assertTrue(findAllTags(decor(act), "genre_card_").isNotEmpty())

        clickTag(decor(act), "tab_settings")
        assertEquals(MainActivity.TAB_SETTINGS, act.tab)
        assertNotNull(findTag(decor(act), "settings_screen"))
        assertTrue(textOf(findTag(decor(act), "settings_data_card")).contains("30분마다"))
        assertNotNull(findTag(decor(act), "settings_default_country"))
        assertNotNull(findTag(decor(act), "btn_settings_contact"))
        assertNotNull(findTag(decor(act), "btn_settings_privacy"))
        assertEquals("v1.0.6", (findTag(decor(act), "settings_version_value") as TextView).text.toString())

        clickTag(decor(act), "tab_rank")
        assertEquals(MainActivity.TAB_RANK, act.tab)
        assertNotNull(findTag(decor(act), "rank_card_1"))
    }

    @Test
    fun compareCountryCard_switchCountryAndStaysOnCompareTab() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "compare_country_JP")
        assertEquals("JP", act.country)
        assertEquals(MainActivity.TAB_COMPARE, act.tab)
        assertNotNull(findTag(decor(act), "compare_platform_nfx"))
        // 일본에는 TVING·wavve 없음
        assertNull(findTag(decor(act), "compare_platform_tvk"))
        assertNotNull(findTag(decor(act), "compare_platform_prv"))
    }

    @Test
    fun compareTopCard_opensDetailSheet() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "compare_top_nfx_1")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        val first = act.data.current["KR"]!!["nfx"]!!.first().title
        assertEquals(first, (findTag(decor(act), "detail_title") as TextView).text.toString())
        clickTag(decor(act), "detail_close")
        assertNull(findTag(decor(act), "detail_sheet"))
    }

    @Test
    fun genreScreen_worksWithNetflixOfficialCombination_andGenreItemOpensDetail() {
        val act = launchMain()
        clickTag(decor(act), "tab_genre")
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        clickTag(decor(act), "period_7d")
        assertEquals("nfx", act.platform)
        assertEquals("7d", act.period)
        // Netflix 공식 Top 10 에는 장르가 없어 JustWatch 누적 목록으로 장르 트렌드를 계산한다
        assertNotNull(findTag(decor(act), "genre_share_card"))
        assertTrue(findAllTags(decor(act), "genre_bar_").isNotEmpty())
        val firstBar = findAllTags(decor(act), "genre_bar_").first()
        firstBar.performClick()
        idle()
        val genreCard = findAllTags(decor(act), "genre_card_").first()
        val items = findAllTags(genreCard, "genre_item_")
        assertTrue(items.isNotEmpty())
        items.first().performClick()
        idle()
        assertNotNull(findTag(decor(act), "detail_sheet"))
    }

    @Test
    fun refreshButton_usesFetcher_updatesData_andShowsToast() {
        val act = launchMain()
        val old = act.data
        val newer = old.copy(updatedAtKst = "2027-01-01 23:30", collectDay = 9)
        var calls = 0
        act.remoteFetcher = { _ -> calls++; newer }
        clickTag(decor(act), "btn_refresh")
        // Thread 가 끝날 때까지 잠시 대기
        val deadline = System.currentTimeMillis() + 3000
        while (act.data !== newer && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
            idle()
        }
        assertEquals(1, calls)
        assertEquals(9, act.data.collectDay)
        assertTrue(textOf(findTag(decor(act), "updated_line")).contains("2027-01-01 23:30"))
        assertTrue(textOf(findTag(decor(act), "updated_line")).contains("수집 9일차"))
    }

    @Test
    fun refreshFailure_keepsCurrentData() {
        val act = launchMain()
        val oldDay = act.data.collectDay
        act.remoteFetcher = { _ -> null }
        clickTag(decor(act), "btn_refresh")
        val deadline = System.currentTimeMillis() + 3000
        while (act.loading && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
            idle()
        }
        assertFalse(act.loading)
        assertEquals(oldDay, act.data.collectDay)
        assertNotNull(findTag(decor(act), "rank_card_1"))
        // 버튼은 다시 누를 수 있다
        val btn = findTag(decor(act), "btn_refresh") as TextView
        assertTrue(btn.isEnabled)
        assertEquals("↻ 갱신", btn.text.toString())
    }

    @Test
    fun offlineInitialLoad_usesSeedWhenNoCacheExists() {
        assertFalse(java.io.File(appContext().filesDir, "rankings_cache.json").exists())
        val loaded = DataRepository.loadInitial(appContext())
        assertTrue(loaded.current.isNotEmpty())
        assertEquals(loaded.updatedAtKst, seedData().updatedAtKst)
        // 망가진 캐시는 무시하고 시드로 폴백
        java.io.File(appContext().filesDir, "rankings_cache.json").writeText("{broken")
        val again = DataRepository.loadInitial(appContext())
        assertTrue(again.current.isNotEmpty())
        java.io.File(appContext().filesDir, "rankings_cache.json").delete()
    }

    @Test
    fun infoDialog_fromSettingsContact_showsContactDetailsAndActions() {
        val act = launchMain()
        // v1.0.5 — 홈 헤더의 i 버튼은 없어지고 문의·앱 정보는 설정 탭에서 연다.
        clickTag(decor(act), "tab_settings")
        clickTag(decor(act), "btn_settings_contact")
        val dialogView = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView
        assertNotNull("info dialog", dialogView)
        val out = ArrayList<String>()
        collectTexts(dialogView!!, out)
        val all = out.joinToString(" | ")
        assertTrue(all.contains("psdus"))
        assertTrue(all.contains("psdus0331@gmail.com"))
        assertTrue(all.contains("메일 보내기"))
        assertTrue(all.contains("이메일 복사"))
        assertTrue(all.contains("문의 페이지 열기"))
        assertTrue(all.contains("개인정보처리방침"))
        // 이메일 복사 버튼 → 클립보드
        findTag(dialogView, "btn_info_copy")?.performClick()
        idle()
        val cm = appContext().getSystemService(android.content.ClipboardManager::class.java)
        assertEquals("psdus0331@gmail.com", cm?.primaryClip?.getItemAt(0)?.text.toString())
    }

    @Test
    fun settingsLinks_openContactDialog() {
        val act = launchMain()
        clickTag(decor(act), "tab_settings")
        clickTag(decor(act), "btn_settings_contact")
        val dialogView = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView
        assertNotNull(dialogView)
        val out = ArrayList<String>()
        collectTexts(dialogView!!, out)
        assertTrue(out.joinToString(" | ").contains("psdus0331@gmail.com"))
    }

    @Test
    fun bannerSlot_withMockBanner_doesNotOverlapBodyOrTabBar() {
        val act = launchMain()
        layoutActivity(act)
        val body = findTag(decor(act), "page_host")!!
        val tabBar = findTag(decor(act), "tab_bar")!!
        val slot = findTag(decor(act), "banner_slot")!!
        // 배너가 없을 때(GONE) 탭바 바로 위까지 본문이 차지한다
        assertEquals(View.GONE, slot.visibility)
        val bodyBottom0 = body.bottom
        val tabTop0 = tabBar.top
        assertTrue("body bottom $bodyBottom0 <= tab top $tabTop0", bodyBottom0 <= tabTop0)

        act.showMockBanner(56)
        layoutActivity(act)
        assertEquals(View.VISIBLE, slot.visibility)
        assertTrue(slot.height >= act.dp(56f))
        assertTrue("body bottom ${body.bottom} <= slot top ${slot.top}", body.bottom <= slot.top)
        assertTrue("slot bottom ${slot.bottom} <= tab top ${tabBar.top}", slot.bottom <= tabBar.top)

        // 각 탭에서도 겹치지 않는다
        for (t in listOf("tab_compare", "tab_genre", "tab_settings")) {
            clickTag(decor(act), t)
            layoutActivity(act)
            assertTrue("$t body<=slot", body.bottom <= slot.top)
            assertTrue("$t slot<=tab", slot.bottom <= tabBar.top)
        }
    }

    @Test
    fun buttons_meetMinimumTouchHeightOnEveryTab() {
        val act = launchMain()
        layoutActivity(act)
        fun assertMin(tags: List<String>) {
            for (tag in tags) {
                val v = findTag(decor(act), tag) ?: error("missing $tag")
                assertTrue("$tag height=${v.height}", v.height >= act.dp(40f))
            }
        }
        assertMin(listOf("btn_refresh", "period_now", "period_7d", "filter_country"))
        for (t in listOf("tab_rank", "tab_compare", "tab_genre", "tab_settings")) {
            val v = findTag(decor(act), t)!!
            assertTrue("$t height=${v.height}", v.height >= act.dp(52f))
        }
        clickTag(decor(act), "tab_settings")
        layoutActivity(act)
        assertMin(listOf("settings_default_country", "btn_settings_contact", "btn_settings_privacy"))
    }

    @Test
    fun backPress_closesSheetThenGoesToRankTabThenFinishes() {
        val act = launchMain()
        clickTag(decor(act), "tab_settings")
        clickTag(decor(act), "settings_default_country")
        assertNotNull(findTag(decor(act), "filter_country_sheet"))
        act.onBackPressedDispatcher.onBackPressed()
        idle()
        assertNull(findTag(decor(act), "filter_country_sheet"))
        assertEquals(MainActivity.TAB_SETTINGS, act.tab)
        act.onBackPressedDispatcher.onBackPressed()
        idle()
        assertEquals(MainActivity.TAB_RANK, act.tab)
        act.onBackPressedDispatcher.onBackPressed()
        idle()
        assertTrue(act.isFinishing)
    }

    @Test
    fun savedState_restoresSelectionsAcrossRecreation() {
        val act = launchMain()
        clickTag(decor(act), "filter_country")
        clickTag(decor(act), "opt_country_JP")
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        clickTag(decor(act), "period_1d")
        typeSearch(act, "시그널")
        val outState = android.os.Bundle()
        act.onSaveInstanceState(outState)
        assertEquals("JP", outState.getString("country"))
        assertEquals("nfx", outState.getString("platform"))
        assertEquals("1d", outState.getString("period"))
        assertEquals("시그널", outState.getString("searchQuery"))
    }

    // ───────────────────────── v1.0.2 프로그램명 검색창 ─────────────────────────

    private fun typeSearch(act: MainActivity, query: String) {
        val input = findTag(decor(act), "search_input") as EditText
        input.setText(query)
        idle()
        layoutActivity(act)
    }

    private fun badgeTags(act: MainActivity, cardIndex: Int): List<String> {
        val flow = findTag(decor(act), "search_platforms_$cardIndex") ?: return emptyList()
        return findAllTags(flow, "badge_").map { it.tag.toString() }
    }

    @Test
    fun searchBar_isOnHome_withMagnifierPlaceholderAndHiddenClearButton() {
        val act = launchMain()
        val bar = findTag(decor(act), "search_bar")
        assertNotNull("검색창", bar)
        assertNotNull(findTag(decor(act), "search_icon"))
        val input = findTag(decor(act), "search_input") as EditText
        assertEquals("프로그램명·영화 제목 검색", input.hint.toString())
        assertEquals("", input.text.toString())
        // 입력 전에는 × 지우기 버튼이 숨겨져 있다
        assertEquals(View.GONE, findTag(decor(act), "search_clear")!!.visibility)
        // 검색창은 헤더 아래 · 기간 칩 위에 있다
        layoutActivity(act)
        val page = findTag(decor(act), "rank_screen")!!
        val header = verticalRange(page, findTag(decor(act), "rank_header")!!)!!
        val barRange = verticalRange(page, bar!!)!!
        val period = verticalRange(page, findTag(decor(act), "period_7d")!!)!!
        assertTrue("header ${header[1]} <= search ${barRange[0]}", header[1] <= barRange[0])
        assertTrue("search ${barRange[1]} <= period ${period[0]}", barRange[1] <= period[0])
        assertTrue("search height=${bar.height}", bar.height >= act.dp(48f))
    }

    @Test
    fun search_koreanQuery_mergesResults_showsAllOttBadgesAndCount_andClearRestoresBannerAndList() {
        val act = launchMain()
        // 기간 1주 → 누적 안내 배너가 보이는 상태에서 검색 시작
        clickTag(decor(act), "period_7d")
        assertNotNull(findTag(decor(act), "period_banner"))

        typeSearch(act, "시그널")
        assertEquals("시그널", act.searchQuery)
        // 필터·배너와 무관하게 국가 전체 목록에서 찾는다 — 누적 배너는 숨고 결과 건수만 작게 표시
        assertNull(findTag(decor(act), "period_banner"))
        assertNull(findTag(decor(act), "rank_card_1"))
        assertEquals("검색 결과 1건", textOf(findTag(decor(act), "search_results_count")))
        // 입력 중에는 × 지우기 버튼이 보인다
        assertEquals(View.VISIBLE, findTag(decor(act), "search_clear")!!.visibility)

        val card = findTag(decor(act), "search_result_card_0")!!
        assertEquals("시그널", (findTag(card, "search_title_0") as TextView).text.toString())
        assertEquals("최고 1위", textOf(findTag(card, "search_best_rank_0")))
        assertTrue(textOf(findTag(card, "search_source_0")).contains("JustWatch"))
        // 모든 OTT 배지 — nfx · tvk 두 개
        assertEquals(listOf("badge_nfx", "badge_tvk"), badgeTags(act, 0))
        assertNotNull(findTag(card, "poster_42257"))

        // × 버튼 → 검색어 비우고 원래의 기간/OTT/장르 순위 목록 + 누적 배너로 즉시 복귀
        clickTag(decor(act), "search_clear")
        assertEquals("", act.searchQuery)
        assertEquals("", (findTag(decor(act), "search_input") as EditText).text.toString())
        assertEquals(View.GONE, findTag(decor(act), "search_clear")!!.visibility)
        assertNull(findTag(decor(act), "search_results_count"))
        assertNotNull("누적 배너 복귀", findTag(decor(act), "period_banner"))
        assertNotNull("원래 순위 목록 복귀", findTag(decor(act), "rank_card_1"))
        assertEquals("7d", act.period)
    }

    @Test
    fun search_englishCaseInsensitive_ignoresFilters_findsNetflixOfficial_andOpensDetail() {
        val act = launchMain()
        // 필터를 걸어도 검색 중에는 국가 전체 목록에서 찾는다 (TVING·드라마 필터 + 1주)
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_tvk")
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_drm")
        clickTag(decor(act), "period_7d")
        assertEquals("tvk", act.platform)
        assertEquals("drm", act.genre)

        typeSearch(act, "MISSION")
        assertEquals("검색 결과 1건", textOf(findTag(decor(act), "search_results_count")))
        assertNull(findTag(decor(act), "period_banner"))
        val card = findTag(decor(act), "search_result_card_0")!!
        assertEquals("Mission: Cross 2", (findTag(card, "search_title_0") as TextView).text.toString())
        assertTrue(textOf(findTag(card, "search_source_0")).contains("Netflix Tudum Top 10"))
        assertEquals("최고 1위", textOf(findTag(card, "search_best_rank_0")))
        assertEquals(listOf("badge_nfx"), badgeTags(act, 0))

        // 검색 결과 카드를 누르면 기존과 같은 작품 상세 시트가 열린다
        clickTag(decor(act), "search_result_card_0")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        assertEquals("Mission: Cross 2", (findTag(decor(act), "detail_title") as TextView).text.toString())
        // 닫으면 검색어·검색 결과가 그대로 유지된다
        clickTag(decor(act), "detail_close")
        assertNull(findTag(decor(act), "detail_sheet"))
        assertEquals("MISSION", (findTag(decor(act), "search_input") as EditText).text.toString())
        assertNotNull(findTag(decor(act), "search_result_card_0"))
        // 작은 대문자/공백 무시 검색도 같은 결과
        typeSearch(act, "miss ion")
        assertEquals("Mission: Cross 2", textOf(findTag(decor(act), "search_title_0")))
    }

    @Test
    fun search_emptyResult_showsFriendlyEmptyState_andClearButtonReturnsToList() {
        val act = launchMain()
        typeSearch(act, "없는작품zzz")
        assertEquals("검색 결과 0건", textOf(findTag(decor(act), "search_results_count")))
        assertNull(findTag(decor(act), "search_result_card_0"))
        assertNotNull(findTag(decor(act), "search_empty_state"))
        assertEquals("'없는작품zzz' 검색 결과가 없어요", textOf(findTag(decor(act), "search_empty_title")))
        assertNotNull(findTag(decor(act), "search_empty_body"))
        val clearBtn = findTag(decor(act), "search_empty_clear") as TextView
        assertEquals("검색어 지우기", clearBtn.text.toString())
        assertTrue("빈 상태 버튼 터치 높이=${clearBtn.height}", clearBtn.height == 0 || clearBtn.height >= act.dp(40f))

        clickTag(decor(act), "search_empty_clear")
        assertEquals("", act.searchQuery)
        assertNull(findTag(decor(act), "search_empty_state"))
        assertNotNull(findTag(decor(act), "rank_card_1"))
        assertEquals("", (findTag(decor(act), "search_input") as EditText).text.toString())
    }

    @Test
    fun search_whitespaceOnly_showsNormalRankingList() {
        val act = launchMain()
        typeSearch(act, "   ")
        assertEquals("   ", act.searchQuery)
        assertNull(findTag(decor(act), "search_results_count"))
        assertNotNull(findTag(decor(act), "rank_card_1"))
        assertNotNull(findTag(decor(act), "basis_note"))
        clickTag(decor(act), "search_clear")
        assertEquals("", act.searchQuery)
    }

    @Test
    fun search_typingKeepsInputFocusAndSameViewInstance() {
        val act = launchMain()
        val before = findTag(decor(act), "search_input") as EditText
        before.requestFocus()
        before.setText("시")
        idle()
        val after = findTag(decor(act), "search_input") as EditText
        assertTrue("입력 중 화면 전체를 다시 그리지 않아 같은 입력창을 유지", before === after)
        assertTrue("포커스 유지", after.hasFocus())
        assertEquals("시", after.text.toString())
    }

    // ───────────────────────── v1.0.3 TOP 100 · 더 보기 · 형식 칩 · 장르 보강 ─────────────────────────

    @Test
    fun home_top100Header_andLoadMoreRevealsAll100() {
        val act = launchMain()
        assumeTrue("v1.0.3 TOP 100 시드 필요", act.data.current["KR"]!!["all"]!!.size >= 100)
        val total = act.data.current["KR"]!!["all"]!!.size
        assertEquals("KR 전체 목록은 TOP 100", 100, total)
        assertEquals("TOP 100", textOf(findTag(decor(act), "list_heading")))
        // 처음엔 30개 + '더 보기 30 / 100' 버튼
        assertEquals(30, findAllTags(decor(act), "rank_card_").size)
        val more = findTag(decor(act), "load_more") as TextView
        assertTrue("버튼 문구: ${more.text}", more.text.toString().contains("30 / 100"))
        var shown = 30
        while (findTag(decor(act), "load_more") != null) {
            clickTag(decor(act), "load_more")
            shown = minOf(shown + 30, total)
            assertEquals(shown, findAllTags(decor(act), "rank_card_").size)
        }
        assertEquals(100, findAllTags(decor(act), "rank_card_").size)
        assertNotNull("100위 카드", findTag(decor(act), "rank_card_100"))
        // 필터를 바꾸면 다시 30개부터 보여 준다
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_tvk")
        assertEquals(30, findAllTags(decor(act), "rank_card_").size)
        assertEquals("TOP 100", textOf(findTag(decor(act), "list_heading")))
    }

    @Test
    fun tvingVarietyFilter_showsAtLeast100FromGenreBoost() {
        val act = launchMain()
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_tvk")
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_rly")
        assertEquals("tvk", act.platform)
        assertEquals("rly", act.genre)
        assumeTrue("v1.0.3 장르 보강 시드 필요", act.data.byGenre.isNotEmpty())
        val expected = RankEngine.listFor(act.data, "KR", "tvk", "rly", "now").items
        assertTrue("tvk+rly ${expected.size}건", expected.size >= 100)
        assertTrue(expected.all { it.genres.contains("rly") })
        assertEquals("TOP ${expected.size}", textOf(findTag(decor(act), "list_heading")))
        // 30개씩 펼쳐 보여 준다 — '더 보기'로 100개 전부를 확인한다
        var shown = minOf(30, expected.size)
        assertEquals(shown, findAllTags(decor(act), "rank_card_").size)
        while (findTag(decor(act), "load_more") != null) {
            clickTag(decor(act), "load_more")
            shown = minOf(shown + 30, expected.size)
            assertEquals(shown, findAllTags(decor(act), "rank_card_").size)
        }
        assertEquals(expected.size, findAllTags(decor(act), "rank_card_").size)
        assertNotNull("${expected.size}위 카드", findTag(decor(act), "rank_card_${expected.size}"))
        assertTrue(texts(act).any { it.contains("예능·리얼리티") })
        // 기존 TVING Top 100 순위 목록은 그대로(왜곡 없음)
        assertEquals(100, act.data.current["KR"]!!["tvk"]!!.size)
        assertEquals(listOf(1, 2, 3), act.data.current["KR"]!!["tvk"]!!.take(3).map { it.rank })
    }

    @Test
    fun genreTrendTab_countsGenresWithinTop100_descendingWithSingleLineShares() {
        val act = launchMain()
        clickTag(decor(act), "tab_genre")
        // v1.0.5 — '전체 TOP 100' 목록 안에서 장르 태그가 붙은 작품 수를 센다(장르별 보강 목록 크기가 아님).
        val top = RankEngine.listFor(act.data, "KR", "all", RankEngine.GENRE_ALL, "now").items
        assertEquals(100, top.size)
        val expected = RankEngine.genreShares(top)
        assertTrue("장르 비중 2개 이상", expected.size >= 2)
        // 내림차순 정렬 — 같은 수면 장르 id 순
        for (i in 1 until expected.size) {
            val prev = expected[i - 1]
            val cur = expected[i]
            assertTrue("내림차순 위반 ${prev.id}=${prev.count} < ${cur.id}=${cur.count}", prev.count > cur.count || (prev.count == cur.count && prev.id < cur.id))
        }
        assertTrue("모든 막대가 같은 100 이 아니다", expected.map { it.count }.toSet().size > 1)
        assertEquals(top.count { it.genres.contains("drm") }, expected.first { it.id == "drm" }.count)
        // 모든 장르가 TOP 100 목록에서 나온 실제 개수와 일치한다
        for (g in act.data.genres) {
            val n = top.count { it.genres.contains(g.id) }
            val share = expected.firstOrNull { it.id == g.id }
            if (n == 0) {
                assertNull("목록에 없는 장르는 막대도 없다: ${g.id}", findTag(decor(act), "genre_bar_${g.id}"))
            } else {
                assertNotNull("genre_bar_${g.id}", findTag(decor(act), "genre_bar_${g.id}"))
                assertNotNull("genre_card_${g.id}", findTag(decor(act), "genre_card_${g.id}"))
                assertEquals(n, share!!.count)
                assertEquals(Math.round(n * 100f / top.size), share.percent)
            }
        }
        // 막대 순서 = 내림차순 (첫 막대가 가장 많은 장르)
        val barTags = findAllTags(decor(act), "genre_bar_").map { it.tag.toString() }
        assertEquals(expected.take(12).map { "genre_bar_${it.id}" }, barTags)

        // 오른쪽 숫자 '42개 (42%)' — 한 줄 고정 · '10 / 0' 줄바꿈/잘림 없음
        layoutActivity(act)
        val first = expected.first()
        val countTv = findTag(decor(act), "genre_count_${first.id}") as TextView
        assertEquals("${first.count}개 (${first.percent}%)", countTv.text.toString())
        assertEquals(1, countTv.maxLines)
        val layout = countTv.layout
        assertNotNull(layout)
        assertEquals("한 줄", 1, layout.lineCount)
        assertTrue("잘림: line=${layout.getLineWidth(0)} width=${countTv.width}", layout.getLineWidth(0) <= countTv.width + 0.5f)
        assertEquals("말줄임 없음", 0, layout.getEllipsisCount(0))
        assertTrue("숫자 칸 폭 ${countTv.width} >= 80dp", countTv.width >= act.dp(80f))
        // 기준 문구에 'TOP 100' 과 '비중' 의미가 드러난다
        val basis = textOf(findTag(decor(act), "genre_share_basis"))
        assertTrue("기준 문구: $basis", basis.contains("TOP 100") && basis.contains("비중"))

        // 장르별 인기 Top 3 카드도 같은 TOP 100 목록 안 작품(개수 일치)으로 만든다
        val rlyInTop = top.filter { it.genres.contains("rly") }
        val rlyTop = rlyInTop.take(3).map { it.title }
        val rlyCard = findTag(decor(act), "genre_card_rly")!!
        val rlyTitles = ArrayList<String>()
        collectTexts(rlyCard, rlyTitles)
        assertTrue("rly 카드: $rlyTitles", rlyTitles.contains("예능·리얼리티"))
        assertTrue("rly 카드 개수 표시: $rlyTitles", rlyTitles.contains("${rlyInTop.size}개"))
        for ((i, title) in rlyTop.withIndex()) {
            assertTrue("rly Top3 ${i + 1}위 '$title': $rlyTitles", rlyTitles.contains(title))
        }
        assertEquals(rlyTop.size, findAllTags(rlyCard, "genre_item_rly_").size)
        // TVING 선택 시에도 TOP 100 기준 내림차순(예능·리얼리티 8개 등)
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_tvk")
        val tvingTop = RankEngine.listFor(act.data, "KR", "tvk", RankEngine.GENRE_ALL, "now").items
        val tvingExpected = RankEngine.genreShares(tvingTop)
        val tvingBars = findAllTags(decor(act), "genre_bar_").map { it.tag.toString() }
        assertEquals(tvingExpected.take(12).map { "genre_bar_${it.id}" }, tvingBars)
        val rlyTv = tvingExpected.first { it.id == "rly" }
        assertEquals(tvingTop.count { it.genres.contains("rly") }, rlyTv.count)
        assertTrue("TVING 예능 수 ${rlyTv.count}", rlyTv.count < 100)
    }

    @Test
    fun metaLine_showsFormatChipSeparateFromGenre_onCardsSearchAndDetail() {
        val act = launchMain()
        val first = act.data.current["KR"]!!["all"]!!.first()
        // 카드 메타 줄 — 형식 칩(TV/영화)이 장르와 분리되어 보인다
        val chip = findTag(decor(act), "format_chip_1") as TextView
        assertEquals(if (first.isMovie) "영화" else "TV", chip.text.toString())
        val cardTexts = ArrayList<String>()
        collectTexts(findTag(decor(act), "rank_card_1")!!, cardTexts)
        assertFalse("카드에 '시리즈'가 형식으로 표기되지 않는다: $cardTexts", cardTexts.contains("시리즈"))
        assertTrue(cardTexts.contains("TV") || cardTexts.contains("영화"))
        // 상세 시트에도 같은 형식 칩
        clickTag(decor(act), "rank_card_1")
        val detailChip = findTag(decor(act), "detail_format_chip") as TextView
        assertEquals(chip.text.toString(), detailChip.text.toString())
        clickTag(decor(act), "detail_close")
        // 검색 결과 카드에도 같은 형식 칩
        val input = findTag(decor(act), "search_input") as EditText
        input.setText(first.title)
        idle()
        assertNotNull(findTag(decor(act), "search_result_card_0"))
        val searchChip = findTag(decor(act), "search_format_chip_0") as TextView
        assertEquals(chip.text.toString(), searchChip.text.toString())
        val searchTexts = ArrayList<String>()
        collectTexts(findTag(decor(act), "search_result_card_0")!!, searchTexts)
        assertFalse(searchTexts.contains("시리즈"))
    }

    // ───────────────────────── v1.0.4 100위 한 줄 · 1일+장르 100개 · 규칙 14 ─────────────────────────

    @Test
    fun v104_rank100_isSingleLineAndNotClipped() {
        val act = launchMain()
        assumeTrue("TOP 100 시드 필요", act.data.current["KR"]!!["all"]!!.size >= 100)
        while (findTag(decor(act), "load_more") != null) clickTag(decor(act), "load_more")
        layoutActivity(act)
        val tv99 = findTag(decor(act), "rank_num_99") as TextView
        val tv100 = findTag(decor(act), "rank_num_100") as TextView
        assertEquals("100", tv100.text.toString())
        for (tv in listOf(tv99, tv100)) {
            assertEquals("${tv.text} maxLines", 1, tv.maxLines)
            val layout = tv.layout
            assertNotNull("${tv.text} layout", layout)
            assertEquals("${tv.text} lineCount", 1, layout.lineCount)
            assertFalse("${tv.text} 두 줄로 접힘", layout.lineCount > 1)
            assertTrue(
                "${tv.text} 잘림: line=${layout.getLineWidth(0)} width=${tv.width}",
                layout.getLineWidth(0) <= tv.width + 0.5f
            )
            assertEquals("${tv.text} ellipsis", 0, layout.getEllipsisCount(0))
            assertTrue("${tv.text} 숫자 영역 폭 ${tv.width}", tv.width >= act.dp(38f))
        }
        val slot = findTag(decor(act), "rank_num_100_slot")!!
        assertTrue("100위 슬롯 폭 ${slot.width}", slot.width >= act.dp(38f))
        assertEquals(act.dp(40f), slot.width)
        // 99·100위 카드 모두 존재
        assertNotNull(findTag(decor(act), "rank_card_99"))
        assertNotNull(findTag(decor(act), "rank_card_100"))
    }

    @Test
    fun v104_oneDayVariety_showsTop100_fromPeriodByGenre() {
        val act = launchMain()
        assumeTrue("v1.0.4 기간 byGenre 시드 필요", act.data.periodByGenre.isNotEmpty())
        clickTag(decor(act), "period_1d")
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_rly")
        assertEquals("1d", act.period)
        assertEquals("all", act.platform)
        assertEquals("rly", act.genre)
        val items = RankEngine.listFor(act.data, "KR", "all", "rly", "1d").items
        assertEquals(100, items.size)
        assertTrue(items.all { it.genres.contains("rly") })
        assertEquals("TOP 100", textOf(findTag(decor(act), "list_heading")))
        assertEquals(30, findAllTags(decor(act), "rank_card_").size)
        val more = findTag(decor(act), "load_more") as TextView
        assertTrue("더 보기 문구: ${more.text}", more.text.toString().contains("30 / 100"))
        while (findTag(decor(act), "load_more") != null) {
            clickTag(decor(act), "load_more")
        }
        assertEquals(100, findAllTags(decor(act), "rank_card_").size)
        assertNotNull(findTag(decor(act), "rank_card_100"))
        val expectedBanner = RankEngine.showAccumulatingBanner(
            "1d", RankEngine.listFor(act.data, "KR", "all", "rly", "1d")
        )
        assertEquals(expectedBanner, findTag(decor(act), "period_banner") != null)
    }

    @Test
    fun v104_settings_shareAndDeveloperApps_atVeryTop_withExactIntents() {
        val act = launchMain()
        clickTag(decor(act), "tab_settings")
        layoutActivity(act)
        val page = findTag(decor(act), "settings_screen") as ViewGroup
        val shareCard = findTag(decor(act), "settings_share_card")!!
        val shareRange = verticalRange(page, shareCard)!!
        val countryRange = verticalRange(page, findTag(decor(act), "settings_country_card")!!)!!
        assertTrue("공유 카드 ${shareRange[0]}~${shareRange[1]} 가 기본 국가 카드 ${countryRange[0]} 위", shareRange[1] <= countryRange[0])
        // 설정 탭의 첫 번째 카드
        var firstCardTag: String? = null
        for (i in 0 until page.childCount) {
            val c = page.getChildAt(i)
            val tg = c.tag?.toString() ?: ""
            if (tg.startsWith("settings_")) {
                firstCardTag = tg
                break
            }
        }
        assertEquals("settings_share_card", firstCardTag)
        assertTrue(textOf(shareCard).contains("앱 공유하기"))
        assertTrue(textOf(shareCard).contains("개발자의 다른 앱 보기"))
        val shareBtn = findTag(decor(act), "btn_settings_share")!!
        val devBtn = findTag(decor(act), "btn_settings_other_apps")!!
        assertTrue("share height ${shareBtn.height}", shareBtn.height >= act.dp(40f))
        assertTrue("dev height ${devBtn.height}", devBtn.height >= act.dp(40f))

        // 앱 공유하기 → ACTION_SEND · text/plain · 앱 이름 + 플레이스토어 링크
        shareBtn.performClick()
        idle()
        val chooser = org.robolectric.Shadows.shadowOf(act).nextStartedActivity
        assertNotNull("공유 시트 인텐트", chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull("공유 대상 인텐트", send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertEquals("text/plain", send.type)
        val shared = send.getStringExtra(Intent.EXTRA_TEXT) ?: ""
        assertTrue("공유 문구: $shared", shared.contains("초간단OTT인기순위"))
        assertTrue("공유 링크: $shared", shared.contains("https://play.google.com/store/apps/details?id=com.jootaanim.ottrank"))

        // 개발자의 다른 앱 보기 → ACTION_VIEW · https://jootaanim.github.io/
        devBtn.performClick()
        idle()
        val view = org.robolectric.Shadows.shadowOf(act).nextStartedActivity
        assertNotNull("다른 앱 보기 인텐트", view)
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals("https://jootaanim.github.io/", view.data.toString())
    }
}
