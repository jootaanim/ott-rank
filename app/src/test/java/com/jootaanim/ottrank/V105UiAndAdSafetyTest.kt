package com.jootaanim.ottrank

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.ads.RequestConfiguration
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
import java.io.File

/**
 * v1.0.5 — 하단 탭바(아이콘 + 큰 글자 + 선택 강조 알약) · 홈 우측 상단 i/문의 버튼 제거(규칙 15) ·
 * 규칙 13(MAX_AD_CONTENT_RATING_G 를 MobileAds.initialize 직전에 설정).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class V105UiAndAdSafetyTest {

    @Before
    fun setUp() {
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun decor(act: MainActivity): View = act.window.decorView

    private val tabKeys = listOf("rank", "compare", "genre", "settings")
    private val tabTags = listOf("tab_rank", "tab_compare", "tab_genre", "tab_settings")

    // ───────────────────────── 하단 탭바: 아이콘 · 큰 글자 · 선택 강조 ─────────────────────────

    @Test
    fun v105_bottomTabs_haveVectorIcons_aboveLargerLabels_andClearActivePill() {
        val act = launchMain()
        layoutActivity(act)
        val tabBar = findTag(decor(act), "tab_bar") as LinearLayout
        assertEquals(4, tabBar.childCount)

        // ① 탭마다 24dp 아이콘(벡터) + 라벨
        for (key in tabKeys) {
            val item = findTag(decor(act), "tab_$key") as LinearLayout
            assertEquals(LinearLayout.VERTICAL, item.orientation)
            val icon = findTag(item, "tab_icon_$key") as ImageView
            assertNotNull("$key 아이콘 drawable", icon.drawable)
            assertEquals(act.dp(24f), icon.width)
            assertEquals(act.dp(24f), icon.height)
            val label = findTag(item, "tab_label_$key") as TextView
            assertEquals(1, label.maxLines)
            assertTrue("$key 라벨이 아이콘 아래", label.top >= icon.top)
        }

        // ② 라벨 글자 크기가 이전 11.5sp 보다 크다 (한국어 13.5sp)
        val scaled = act.resources.displayMetrics.scaledDensity
        val rankLabel = findTag(decor(act), "tab_label_rank") as TextView
        assertEquals("실시간 순위", rankLabel.text.toString())
        assertTrue("탭 글자 ${rankLabel.textSize}px >= 13sp", rankLabel.textSize >= 13f * scaled)
        for (key in tabKeys) {
            val label = findTag(decor(act), "tab_label_$key") as TextView
            val layout = label.layout
            assertNotNull(layout)
            assertEquals("$key 한 줄", 1, layout.lineCount)
            assertEquals("$key 말줄임 없음", 0, layout.getEllipsisCount(0))
            assertTrue(
                "$key 잘림: line=${layout.getLineWidth(0)} width=${label.width}",
                layout.getLineWidth(0) <= label.width + 0.5f,
            )
            assertTrue("$key 탭 높이 ${(findTag(decor(act), "tab_$key") as View).height} >= 60dp",
                (findTag(decor(act), "tab_$key") as View).height >= act.dp(60f))
        }

        // ③ 선택된 탭(실시간 순위)은 강조색 + 굵게 + 강조 알약 배경, 나머지는 회색 + 보통 굵기
        val light = AppThemes.LIGHT
        assertEquals(light.accent, rankLabel.currentTextColor)
        assertTrue("선택 탭 굵게", rankLabel.typeface.isBold)
        for (key in listOf("compare", "genre", "settings")) {
            val label = findTag(decor(act), "tab_label_$key") as TextView
            assertEquals(light.textSecondary, label.currentTextColor)
            assertFalse("$key 선택 아님", label.typeface.isBold)
        }
        fun fillOf(item: LinearLayout): Int =
            ((item.background as GradientDrawable).color?.defaultColor ?: 0)
        val rankItem = findTag(decor(act), "tab_rank") as LinearLayout
        val compareItem = findTag(decor(act), "tab_compare") as LinearLayout
        assertEquals("선택 탭 알약 = accentSoft", light.accentSoft, fillOf(rankItem))
        assertEquals("비선택 탭 배경 투명", 0, fillOf(compareItem))

        // ④ 다른 탭을 누르면 강조 표시가 그 탭으로 옮겨 간다
        clickTag(decor(act), "tab_compare")
        layoutActivity(act)
        val compareLabel = findTag(decor(act), "tab_label_compare") as TextView
        val rankLabel2 = findTag(decor(act), "tab_label_rank") as TextView
        assertEquals(light.accent, compareLabel.currentTextColor)
        assertTrue(compareLabel.typeface.isBold)
        assertEquals(light.textSecondary, rankLabel2.currentTextColor)
        assertEquals(light.accentSoft, fillOf(compareItem))
        assertEquals(0, fillOf(rankItem))
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS-w360dp-h640dp-xxhdpi")
    fun v105_tabsFitOneLineInEnglish() = assertTabsOneLineNoClip()

    @Test
    @Config(sdk = [35], qualifiers = "de-w360dp-h640dp-xxhdpi")
    fun v105_tabsFitOneLineInGerman() = assertTabsOneLineNoClip()

    @Test
    @Config(sdk = [35], qualifiers = "in-w360dp-h640dp-xxhdpi")
    fun v105_tabsFitOneLineInIndonesian() = assertTabsOneLineNoClip()

    @Test
    @Config(sdk = [35], qualifiers = "vi-w360dp-h640dp-xxhdpi")
    fun v105_tabsFitOneLineInVietnamese() = assertTabsOneLineNoClip()

    private fun assertTabsOneLineNoClip() {
        val act = launchMain()
        layoutActivity(act)
        val scaled = act.resources.displayMetrics.scaledDensity
        for (key in tabKeys) {
            val label = findTag(decor(act), "tab_label_$key") as TextView
            val layout = label.layout
            assertNotNull("$key layout", layout)
            assertEquals("$key '${label.text}' 한 줄", 1, layout.lineCount)
            assertEquals("$key 말줄임 없음", 0, layout.getEllipsisCount(0))
            assertTrue(
                "$key '${label.text}' 잘림: line=${layout.getLineWidth(0)} width=${label.width}",
                layout.getLineWidth(0) <= label.width + 0.5f,
            )
            assertTrue("$key 글자 크기 ${label.textSize}px >= 9.5sp", label.textSize >= 9.5f * scaled - 0.5f)
            assertTrue("$key 글자 크기 <= 13.5sp", label.textSize <= 13.5f * scaled + 0.5f)
        }
    }

    // ───────────────────────── 홈 상단 i · 문의 버튼 제거 (규칙 15) ─────────────────────────

    @Test
    fun v105_homeHeader_hasNoInfoOrContactButton_onlyRefreshAlignedRight() {
        val act = launchMain()
        layoutActivity(act)
        assertNull(findTag(decor(act), "btn_contact"))
        val texts = ArrayList<String>()
        collectTexts(decor(act), texts)
        assertFalse("홈 화면에 '문의' 문구/버튼 없음: $texts", texts.any { it.contains("문의") })
        assertFalse("홈 화면에 i 버튼 없음", texts.any { it == "i" })
        val header = findTag(decor(act), "rank_header") as LinearLayout
        assertEquals(2, header.childCount)
        val refresh = header.getChildAt(1)
        assertEquals("btn_refresh", refresh.tag)
        // 갱신 버튼이 헤더 오른쪽 끝에 정렬된다
        assertEquals(header.width, refresh.right)
        // 문의·앱 정보는 설정 탭에만 남아 있다
        clickTag(decor(act), "tab_settings")
        assertNotNull(findTag(decor(act), "btn_settings_contact"))
    }

    // ───────────────────────── 규칙 13 — MAX_AD_CONTENT_RATING_G ─────────────────────────

    @Test
    fun rule13_requestConfiguration_locksMaxAdContentRatingToG() {
        assertEquals("G", RequestConfiguration.MAX_AD_CONTENT_RATING_G)
        assertEquals("G", AdSafety.MAX_CONTENT_RATING)
        val config = AdSafety.requestConfiguration()
        assertEquals("G", config.maxAdContentRating)
    }

    @Test
    fun rule13_requestConfigurationIsSetImmediatelyBeforeInitialize() {
        val calls = ArrayList<String>()
        AdSafety.configureThenInitialize(
            applyConfig = { cfg -> calls.add("setRequestConfiguration:${cfg.maxAdContentRating}") },
            initialize = { calls.add("MobileAds.initialize") },
        )
        assertEquals(listOf("setRequestConfiguration:G", "MobileAds.initialize"), calls)
    }

    @Test
    fun rule13_mainActivitySetsRequestConfigurationBeforeSingleInitializeCall() {
        val src = readSource("app/src/main/java/com/jootaanim/ottrank/MainActivity.kt")
        assertEquals(
            "MobileAds.initialize 는 setupBanner 의 딱 한 곳",
            1,
            Regex("MobileAds\\.initialize\\(").findAll(src).count(),
        )
        assertTrue(
            "AdSafety.configureThenInitialize 로 감싸 initialize 직전에 G 등급을 설정",
            src.contains("AdSafety.configureThenInitialize(initialize = { MobileAds.initialize(this) {} })"),
        )
        assertFalse(
            "MainActivity 가 RequestConfiguration 을 직접 설정하지 않는다(AdSafety 한 곳에서만)",
            src.contains("MobileAds.setRequestConfiguration("),
        )
        val ad = readSource("app/src/main/java/com/jootaanim/ottrank/AdSafety.kt")
        assertTrue(ad.contains("RequestConfiguration.MAX_AD_CONTENT_RATING_G"))
        assertTrue(ad.contains(".setMaxAdContentRating(MAX_CONTENT_RATING)"))
        val iSet = ad.indexOf("applyConfig(configuration)")
        val iInit = ad.indexOf("initialize()")
        assertTrue("applyConfig → initialize 순서", iSet in 0 until iInit)
    }

    private fun readSource(rel: String): String {
        val cwd = File("").absoluteFile
        val roots = listOf(cwd, cwd.parentFile ?: cwd)
        for (r in roots) {
            val f = File(r, rel)
            if (f.isFile) return f.readText(Charsets.UTF_8)
        }
        error("source not found: $rel (cwd=$cwd)")
    }
}
