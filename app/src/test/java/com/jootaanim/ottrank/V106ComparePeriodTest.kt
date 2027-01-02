package com.jootaanim.ottrank

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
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
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * v1.0.6 — `OTT 비교` 탭 기간 선택(현재 · 1일 · 1주 · 1달 · 1년) + 규칙 16(설정 헤더 부제 제거).
 *
 *  - 두 섹션(`OTT별 1~3위` · `국가별 1위 비교`)이 선택한 기간 목록(current / periods[period])에서 읽는다.
 *  - 부제에 기준(업데이트 · 국가 · 기간)을 표시하고 기간 상태는 탭 사이에서 공유된다.
 *  - 기간 데이터가 없는 국가·기간에는 빈 카드 대신 안내를 보여 준다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class V106ComparePeriodTest {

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

    private fun localized(tag: String): Context {
        val base = appContext()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    private fun subtitle(act: MainActivity): TextView =
        findTag(decor(act), "compare_subtitle") as TextView

    private fun assertCompareShowsPeriodData(act: MainActivity, period: String) {
        val code = act.country
        val expected = RankEngine.listsForPeriod(act.data, code, period)
        for ((plat, list) in RankEngine.topByPlatform(act.data, code, period)) {
            val card = findTag(decor(act), "compare_platform_${plat.id}")
            assertNotNull("compare_platform_${plat.id} ($period)", card)
            val rowTexts = textsOf(findTag(card!!, "compare_top_${plat.id}_1")!!)
            assertTrue(
                "$period ${plat.id} 1위 '${list.first().title}' 가 카드에 있어야: $rowTexts",
                rowTexts.any { it.contains(list.first().title) },
            )
        }
        for (c in act.data.countries) {
            val lists = RankEngine.listsForPeriod(act.data, c.code, period)
            val card = findTag(decor(act), "compare_country_${c.code}") ?: continue
            val cardTexts = textsOf(card)
            val overall = lists[RankEngine.PLATFORM_ALL]?.firstOrNull()
            if (overall != null) {
                assertTrue(
                    "$period ${c.code} 전체 1위 '${overall.title}' 가 카드에 있어야: $cardTexts",
                    cardTexts.any { it == overall.title },
                )
            }
            for (p in act.data.platforms) {
                if (p.id == RankEngine.PLATFORM_ALL) continue
                val first = lists[p.id]?.firstOrNull() ?: continue
                val chip = "${p.name} · ${first.title}"
                assertTrue("$period ${c.code} 칩 '$chip'", cardTexts.any { it == chip })
            }
        }
        // 현재 기준 비교 카드 1위 = data.current, 기간 기준 = data.periods
        assertEquals(expected[RankEngine.PLATFORM_ALL]?.firstOrNull()?.title, overallTitle(act, code))
    }

    /** 선택 국가 카드의 1위 제목(없으면 null). */
    private fun overallTitle(act: MainActivity, code: String): String? {
        val card = findTag(decor(act), "compare_country_$code") ?: return null
        val list = RankEngine.listsForPeriod(act.data, code, act.period)[RankEngine.PLATFORM_ALL] ?: return null
        val first = list.firstOrNull() ?: return null
        return textsOf(card).firstOrNull { it == first.title }
    }

    // ───────────────────────── 기간 칩 · 부제 ─────────────────────────

    @Test
    fun compareTab_hasPeriodChipsBelowCountrySelector_andBasisSubtitle() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        assertEquals(MainActivity.TAB_COMPARE, act.tab)

        // 기간 칩 5개가 비교 탭에도 모두 있고 현재가 선택 상태
        for (pid in RankEngine.PERIODS) {
            val chip = findTag(decor(act), "period_$pid") as? TextView ?: error("period_$pid 없음")
            if (pid == RankEngine.P_NOW) {
                assertEquals("현재", chip.text.toString())
                assertEquals(AppThemes.LIGHT.onAccent, chip.currentTextColor)
            } else {
                assertEquals(AppThemes.LIGHT.textSecondary, chip.currentTextColor)
            }
        }
        // 칩 줄은 국가 선택 줄 바로 아래에 온다
        val countryRow = findTag(decor(act), "filter_row")!!
        val periodRow = findTag(decor(act), "period_row")!!
        val page = findTag(decor(act), "compare_screen") as LinearLayout
        val idxCountry = page.indexOfChild(countryRow)
        val idxPeriod = page.indexOfChild(periodRow)
        assertTrue("국가 선택($idxCountry) 아래 기간 칩($idxPeriod)", idxPeriod > idxCountry)

        // 부제: 업데이트 · 국가 · 기준 기간
        val sub = subtitle(act)
        assertEquals("compare_subtitle", sub.tag)
        val subText = sub.text.toString()
        assertTrue(subText, subText.startsWith("업데이트 "))
        assertTrue(subText, subText.contains("대한민국") || subText.contains("South Korea"))
        assertTrue(subText, subText.endsWith(" · 현재"))
        // 현재 기준: 기존처럼 current 목록을 보여 주고 누적 안내는 없다
        assertNull(findTag(decor(act), "compare_period_note"))
        assertCompareShowsPeriodData(act, RankEngine.P_NOW)
    }

    @Test
    fun comparePeriod_1d_usesOneDayLists_forBothSections() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "period_1d")

        assertEquals("1d", act.period)
        assertEquals("기간을 바꿔도 OTT 비교 탭 유지", MainActivity.TAB_COMPARE, act.tab)
        assertTrue(subtitle(act).text.toString().endsWith(" · 1일"))
        assertCompareShowsPeriodData(act, "1d")
        // 1일은 partial=false 라 누적 안내가 붙지 않는다
        assertNull(findTag(decor(act), "compare_period_note"))

        // 선택 표시가 1일 칩으로 옮겨 간다
        val selected = findTag(decor(act), "period_1d") as TextView
        val now = findTag(decor(act), "period_now") as TextView
        assertEquals(AppThemes.LIGHT.onAccent, selected.currentTextColor)
        assertEquals(AppThemes.LIGHT.textSecondary, now.currentTextColor)
        val fill = (selected.background as GradientDrawable).color?.defaultColor ?: 0
        assertEquals(AppThemes.LIGHT.accent, fill)

        // 헤더 부제·목록 머리 태그도 그대로
        assertNotNull(findTag(decor(act), "compare_platform_header"))
        assertNotNull(findTag(decor(act), "compare_country_header"))
    }

    @Test
    fun comparePeriod_weekMonthYear_showAccumulatingNote_andPeriodData() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        for ((pid, label) in listOf("7d" to "1주", "30d" to "1달", "365d" to "1년")) {
            clickTag(decor(act), "period_$pid")
            assertEquals(pid, act.period)
            assertEquals(MainActivity.TAB_COMPARE, act.tab)
            assertTrue("$pid 부제", subtitle(act).text.toString().endsWith(" · $label"))
            val meta = act.data.periodMeta[pid]!!
            if (meta.partial) {
                val note = findTag(decor(act), "compare_period_note")
                assertNotNull("$pid 누적 안내", note)
                assertEquals(
                    "수집 ${act.data.collectDay}일차 — ${meta.samples}/${meta.days}일 누적 중",
                    textsOf(note!!).firstOrNull { it.contains("누적 중") },
                )
            }
            assertCompareShowsPeriodData(act, pid)
        }
    }

    // ───────────────────────── 탭 사이 기간 공유 ─────────────────────────

    @Test
    fun period_selectedOnRankTab_isKeptOnCompareAndGenreTabs() {
        val act = launchMain()
        clickTag(decor(act), "period_1d")
        assertEquals("1d", act.period)

        clickTag(decor(act), "tab_compare")
        assertEquals("1d", act.period)
        assertTrue(subtitle(act).text.toString().endsWith(" · 1일"))
        assertCompareShowsPeriodData(act, "1d")
        val selected = findTag(decor(act), "period_1d") as TextView
        assertEquals(AppThemes.LIGHT.onAccent, selected.currentTextColor)

        // 비교 탭에서 1주로 바꾸면 실시간 순위 탭도 1주로 돌아온다
        clickTag(decor(act), "period_7d")
        assertEquals("7d", act.period)
        clickTag(decor(act), "tab_rank")
        assertEquals("7d", act.period)
        assertNotNull("순위 탭 1주 누적 배너", findTag(decor(act), "period_banner"))
        // 1주 상태에서 장르 트렌드 탭도 1주 유지
        clickTag(decor(act), "tab_genre")
        assertNotNull(findTag(decor(act), "period_banner"))
        val chips = listOf("period_now", "period_1d", "period_7d", "period_30d", "period_365d")
        for (t in chips) assertNotNull("장르 탭 $t", findTag(decor(act), t))
    }

    @Test
    fun compareTopCard_inPeriodMode_opensDetailSheetOfThatPeriodItem() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "period_1d")
        val expected = act.data.periods["1d"]!!["KR"]!!["nfx"]!!.first()
        clickTag(decor(act), "compare_top_nfx_1")
        assertNotNull(findTag(decor(act), "detail_sheet"))
        assertEquals(expected.title, textOf(findTag(decor(act), "detail_title")))
        clickTag(decor(act), "detail_close")
        assertNull(findTag(decor(act), "detail_sheet"))
    }

    // ───────────────────────── 기간 데이터 없음 폴백 ─────────────────────────

    @Test
    fun comparePeriod_whenPeriodDataMissing_showsGracefulNoticeInsteadOfBlankCards() {
        val act = launchMain()
        act.data = act.data.copy(periods = emptyMap())
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "period_1d")

        assertEquals("1d", act.period)
        assertEquals(MainActivity.TAB_COMPARE, act.tab)
        val empty = findTag(decor(act), "compare_empty")
        assertNotNull("기간 데이터 없음 안내", empty)
        assertEquals("이 기간에는 아직 순위 데이터가 없어요", textsOf(empty!!).first())
        assertTrue("빈 OTT 카드 없음", findAllTags(decor(act), "compare_top_").isEmpty())
        // 국가 카드는 그대로 있되, 각 카드에 안내 한 줄
        for (c in act.data.countries) {
            assertNotNull(findTag(decor(act), "compare_country_${c.code}"))
            val note = findTag(decor(act), "compare_nodata_${c.code}")
            assertNotNull("${c.code} 안내", note)
            assertEquals("이 기간에는 아직 순위 데이터가 없어요", (note as TextView).text.toString())
        }
        // 현재로 돌아오면 정상 데이터
        clickTag(decor(act), "period_now")
        assertNull(findTag(decor(act), "compare_empty"))
        assertNotNull(findTag(decor(act), "compare_platform_nfx"))
        assertNull(findTag(decor(act), "compare_nodata_KR"))
    }

    @Test
    fun comparePeriod_partialCountryCoverage_onlyMissingCountriesShowNotice() {
        val act = launchMain()
        val onlyKr = mapOf("1d" to mapOf("KR" to act.data.periods["1d"]!!["KR"]!!))
        act.data = act.data.copy(periods = onlyKr)
        clickTag(decor(act), "tab_compare")
        clickTag(decor(act), "period_1d")

        assertNotNull(findTag(decor(act), "compare_platform_nfx"))
        assertNull(findTag(decor(act), "compare_nodata_KR"))
        assertNotNull(findTag(decor(act), "compare_nodata_US"))
        assertNull("데이터 없는 국가엔 1위 칩 줄 없음", findTag(decor(act), "compare_chips_US"))
        assertEquals("이 기간에는 아직 순위 데이터가 없어요", (findTag(decor(act), "compare_nodata_US") as TextView).text.toString())
    }

    // ───────────────────────── 엔진 ─────────────────────────

    @Test
    fun engine_listsForPeriod_switchesBetweenCurrentAndPeriods() {
        val data = seedData()
        assumeTrue(data.periods["1d"]?.get("KR")?.isNotEmpty() == true)
        assertEquals(data.current["KR"]!!["nfx"]!!.first().title, RankEngine.listsForPeriod(data, "KR", RankEngine.P_NOW)["nfx"]!!.first().title)
        assertEquals(data.periods["1d"]!!["KR"]!!["nfx"]!!.first().title, RankEngine.listsForPeriod(data, "KR", "1d")["nfx"]!!.first().title)
        assertTrue("없는 기간은 빈 맵", RankEngine.listsForPeriod(data, "KR", "nope").isEmpty())
        val topNow = RankEngine.topByPlatform(data, "KR")
        val top1d = RankEngine.topByPlatform(data, "KR", "1d")
        assertTrue(topNow.isNotEmpty())
        assertEquals(topNow.map { it.first.id }, top1d.map { it.first.id })
        assertEquals(data.periods["1d"]!!["KR"]!!["nfx"]!!.first().title, top1d.first { it.first.id == "nfx" }.second.first().title)
        assertTrue("모르는 기간은 빈 목록", RankEngine.topByPlatform(data, "KR", "nope").isEmpty())
    }

    // ───────────────────────── 규칙 16 — 설정 헤더 부제 제거 ─────────────────────────

    @Test
    fun rule16_settingsHeader_hasTitleOnly_noGraySubtitle() {
        val act = launchMain()
        clickTag(decor(act), "tab_settings")
        val page = findTag(decor(act), "settings_screen") as LinearLayout
        val header = page.getChildAt(0) as LinearLayout
        assertEquals("설정 헤더는 제목 한 줄", 1, header.childCount)
        val title = header.getChildAt(0) as TextView
        assertEquals("설정", title.text.toString())

        val texts = textsOf(page)
        assertFalse("설정 헤더 부제 '앱 설정' 없음: $texts", texts.any { it == "앱 설정" })
        // 제목만 봐도 알 수 있는 항목(공유 · 다른 앱 보기)에는 부제가 없다
        val shareCard = findTag(decor(act), "settings_share_card") as ViewGroup
        for (tag in listOf("btn_settings_share", "btn_settings_other_apps")) {
            val row = findTag(shareCard, tag) as ViewGroup
            // [제목, '›'] 두 개만
            assertEquals("$tag 행은 제목과 화살표만", 2, row.childCount)
        }
        // 핵심 동작 안내(기본 국가 · 데이터 안내 · AdMob 안내)는 유지
        assertTrue(texts.any { it == "앱을 열면 이 국가의 순위부터 보여 드려요." })
        assertTrue(texts.any { it.contains("30분마다") })
        assertTrue(findTag(decor(act), "admob_notice") != null)
    }

    @Test
    fun rule16_settingsSubResource_removedFromAllTenLocales() {
        for (tag in locales) {
            val c = localized(tag)
            val id = c.resources.getIdentifier("settings_sub", "string", c.packageName)
            assertEquals("$tag settings_sub 리소스 제거", 0, id)
            // 남은 설정 문자열은 그대로 번역돼 있다
            assertTrue(c.getString(R.string.settings_title).isNotBlank())
            assertTrue(c.getString(R.string.section_default_country).isNotBlank())
        }
    }

    // ───────────────────────── 10개 언어 ─────────────────────────

    @Test
    fun comparePeriodStrings_translatedInAllTenLocales() {
        val enNoData = localized("en").getString(R.string.compare_no_period_data)
        for (tag in locales) {
            val c = localized(tag)
            val noData = c.getString(R.string.compare_no_period_data)
            assertTrue("$tag compare_no_period_data", noData.isNotBlank())
            if (tag != "en") {
                assertFalse("$tag no-data translated: $noData", noData == enNoData)
            }
            for (pid in RankEngine.PERIODS) {
                assertTrue("$tag $pid", c.getString(RankEngine.periodLabelRes(pid)).isNotBlank())
            }
            assertTrue("$tag note_partial", c.getString(R.string.note_partial, 2, 2, 7).contains("2"))
        }
        val ko = localized("ko")
        assertEquals("이 기간에는 아직 순위 데이터가 없어요", ko.getString(R.string.compare_no_period_data))
        assertEquals("현재", ko.getString(R.string.period_now))
        assertEquals("1일", ko.getString(R.string.period_1d))
        assertEquals("1주", ko.getString(R.string.period_7d))
        assertEquals("1달", ko.getString(R.string.period_30d))
        assertEquals("1년", ko.getString(R.string.period_365d))
    }

    /** 부제가 360dp 폭에서 한 줄로 들어가고 잘리지 않는다(자동 축소). 기간 칩도 각각 한 줄. */
    private fun assertCompareSubtitleAndChipsFitOneLine() {
        val act = launchMain()
        clickTag(decor(act), "tab_compare")
        layoutActivity(act)
        for (pid in listOf("now", "1d", "7d", "30d", "365d")) {
            clickTag(decor(act), "period_$pid")
            layoutActivity(act)
            val sub = subtitle(act)
            val layout = sub.layout
            assertNotNull("부제 layout", layout)
            assertEquals("부제 한 줄 '${sub.text}'", 1, layout.lineCount)
            assertEquals("부제 말줄임 없음 '${sub.text}'", 0, layout.getEllipsisCount(0))
            assertTrue(
                "부제 잘림 '${sub.text}': line=${layout.getLineWidth(0)} width=${sub.width}",
                layout.getLineWidth(0) <= sub.width + 0.5f,
            )
            for (chipId in listOf("now", "1d", "7d", "30d", "365d")) {
                val chip = findTag(decor(act), "period_$chipId") as TextView
                val cl = chip.layout
                assertNotNull("칩 layout $chipId", cl)
                assertEquals("칩 한 줄 '${chip.text}'", 1, cl.lineCount)
                assertEquals("칩 말줄임 없음 '${chip.text}'", 0, cl.getEllipsisCount(0))
            }
            // 1위 카드 제목 2줄 이내 등은 기존 카드 그대로 — OTT 카드가 화면 폭을 넘지 않는다
            val platformCard = findTag(decor(act), "compare_platform_nfx")
            assertNotNull("$pid compare_platform_nfx", platformCard)
            assertTrue("카드 폭 ${platformCard!!.width} <= 화면", platformCard.width <= act.resources.displayMetrics.widthPixels)
        }
    }

    @Test
    fun compareSubtitleAndChips_fitOneLine_inKorean() = assertCompareSubtitleAndChipsFitOneLine()

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS-w360dp-h640dp-xxhdpi")
    fun compareSubtitleAndChips_fitOneLine_inEnglish() = assertCompareSubtitleAndChipsFitOneLine()

    @Test
    @Config(sdk = [35], qualifiers = "de-w360dp-h640dp-xxhdpi")
    fun compareSubtitleAndChips_fitOneLine_inGerman() = assertCompareSubtitleAndChipsFitOneLine()

    @Test
    @Config(sdk = [35], qualifiers = "fr-w360dp-h640dp-xxhdpi")
    fun compareSubtitleAndChips_fitOneLine_inFrench() = assertCompareSubtitleAndChipsFitOneLine()

    @Test
    @Config(sdk = [35], qualifiers = "vi-w360dp-h640dp-xxhdpi")
    fun compareSubtitleAndChips_fitOneLine_inVietnamese() = assertCompareSubtitleAndChipsFitOneLine()

    private fun textOf(v: View?): String = (v as? TextView)?.text?.toString() ?: ""
}
