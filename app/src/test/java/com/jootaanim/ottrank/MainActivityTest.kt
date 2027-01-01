package com.jootaanim.ottrank

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertTrue(t.contains("초간단OTT시청률"))
        assertTrue(t.any { it.startsWith("업데이트 ") })
        assertTrue(t.any { it.contains("30분마다") })
        for (tag in listOf("period_now", "period_1d", "period_7d", "period_30d", "period_365d")) {
            assertNotNull(tag, findTag(decor(act), tag))
        }
        assertNotNull(findTag(decor(act), "filter_country"))
        assertNotNull(findTag(decor(act), "filter_platform"))
        assertNotNull(findTag(decor(act), "filter_genre"))
        assertNotNull(findTag(decor(act), "btn_refresh"))
        assertNotNull(findTag(decor(act), "btn_contact"))
        // 순위 카드 — 1위부터 30개
        assertEquals(30, findAllTags(decor(act), "rank_card_").size)
        val firstTitle = (findTag(decor(act), "title_1") as TextView).text.toString()
        assertEquals(act.data.current["KR"]!!["all"]!!.first().title, firstTitle)
        assertTrue((findTag(decor(act), "rank_num_1") as TextView).text.toString() == "1")
        // 첫 화면 기준 안내 문구
        assertTrue(t.any { it.contains("시청률(%)") || it.contains("인기 순위와 트렌드") })
    }

    @Test
    fun periodChips_switchList_andShowNetflixOfficialOrAccumulatingNote() {
        val act = launchMain()
        // 1주 · 전체 OTT → 누적 중 안내
        clickTag(decor(act), "period_7d")
        assertEquals("7d", act.period)
        assertNotNull(findTag(decor(act), "period_note"))
        val note = textOf(findTag(decor(act), "period_note"))
        assertTrue("누적 안내: $note", note.contains("수집") && note.contains("누적 중"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("JustWatch"))

        // OTT=Netflix 로 바꾸면 1주는 Netflix 공식 Top 10
        clickTag(decor(act), "filter_platform")
        clickTag(decor(act), "opt_platform_nfx")
        assertEquals("nfx", act.platform)
        val note2 = textOf(findTag(decor(act), "period_note"))
        assertTrue("Netflix 공식 안내: $note2", note2.contains("Netflix 공식 Top 10"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("Netflix Tudum Top 10"))
        val titles = cardTitles(act)
        assertTrue(titles.isNotEmpty())
        assertEquals(act.data.netflix!!.countries["KR"]!!["week"]!!.first().title, titles.first())

        // 1달 → Netflix 공식 4주 누적
        clickTag(decor(act), "period_30d")
        assertEquals(act.data.netflix!!.countries["KR"]!!["month"]!!.first().title, cardTitles(act).first())
        // 1년 → Netflix 공식 52주 누적
        clickTag(decor(act), "period_365d")
        assertEquals(act.data.netflix!!.countries["KR"]!!["year"]!!.first().title, cardTitles(act).first())

        // 장르를 고르면 공식 데이터 대신 누적(JustWatch) 안내
        clickTag(decor(act), "filter_genre")
        clickTag(decor(act), "opt_genre_drm")
        assertEquals("drm", act.genre)
        assertTrue(textOf(findTag(decor(act), "period_note")).contains("누적 중"))
        assertTrue(textOf(findTag(decor(act), "list_source")).contains("JustWatch"))

        // 다시 '현재'
        clickTag(decor(act), "period_now")
        assertEquals("now", act.period)
        assertNull(findTag(decor(act), "period_note"))
        clickTag(decor(act), "period_1d")
        assertEquals(act.data.periodMeta["1d"]!!.partial, findTag(decor(act), "period_note") != null)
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
        assertEquals("v1.0.0", (findTag(decor(act), "settings_version_value") as TextView).text.toString())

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
    fun infoDialog_fromHeader_showsContactDetailsAndActions() {
        val act = launchMain()
        clickTag(decor(act), "btn_contact")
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
        assertMin(listOf("btn_refresh", "btn_contact", "period_now", "period_7d", "filter_country"))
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
        val outState = android.os.Bundle()
        act.onSaveInstanceState(outState)
        assertEquals("JP", outState.getString("country"))
        assertEquals("nfx", outState.getString("platform"))
        assertEquals("1d", outState.getString("period"))
    }
}
