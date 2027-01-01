package com.jootaanim.ottrank

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 규칙 #12 — Android 15+(targetSdk 36) edge-to-edge 상·하단 시스템바 · 키보드(IME) 안전 여백 검증.
 *
 * 실기기와 같은 현실적인 WindowInsets(상태바 36dp · 디스플레이 컷아웃 8dp · 내비게이션바 48dp)을
 * 루트 뷰에 주입해
 *  - 상단: statusBars ∪ displayCutout(더 큰 쪽)만큼 내용이 내려와 제목·검색창이 상태바에 가리지 않는지
 *  - 하단: navigationBars ∪ ime 만큼 패딩이 잡혀 탭바·배너·본문이 시스템바/키보드와 겹치지 않는지
 *  - 밝은 배경에서 어두운 시스템바 아이콘(isAppearanceLight*)이 켜지는지
 *  - 중복 패딩이 없는지
 * 를 모든 탭에서 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class WindowInsetsTest {

    private val screenW = 1080
    private val screenH = 1920 // 360×640dp @ xxhdpi (density 3)

    @Before
    fun setUp() {
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun dp(act: MainActivity, v: Float): Int = act.dp(v)

    private fun root(act: MainActivity): View = findTag(act.window.decorView, "root_column")!!

    private fun applyInsets(
        act: MainActivity,
        statusTopDp: Int = 36,
        cutoutTopDp: Int = 8,
        navBottomDp: Int = 48,
        imeBottomDp: Int = 0,
    ) {
        val d = act.resources.displayMetrics.density
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (statusTopDp * d).toInt(), 0, 0))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(0, (cutoutTopDp * d).toInt(), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (navBottomDp * d).toInt()))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (imeBottomDp * d).toInt()))
            .build()
        ViewCompat.dispatchApplyWindowInsets(root(act), insets)
        idle()
        layoutActivity(act, screenW, screenH)
        idle()
    }

    /** decor 기준 절대 좌표(offset). */
    private fun offsetIn(rootView: View, target: View): Pair<Int, Int>? {
        if (rootView === target) return 0 to 0
        if (rootView is ViewGroup) {
            for (i in 0 until rootView.childCount) {
                val child = rootView.getChildAt(i)
                val sub = offsetIn(child, target)
                if (sub != null) return (child.left + sub.first) to (child.top + sub.second)
            }
        }
        return null
    }

    private fun topOf(act: MainActivity, tag: String): Int =
        offsetIn(act.window.decorView, findTag(act.window.decorView, tag) ?: error("missing $tag"))!!.second

    private fun bottomOf(act: MainActivity, tag: String): Int {
        val v = findTag(act.window.decorView, tag) ?: error("missing $tag")
        return offsetIn(act.window.decorView, v)!!.second + v.height
    }

    private fun typeSearch(act: MainActivity, query: String) {
        val input = findTag(act.window.decorView, "search_input") as EditText
        input.setText(query)
        idle()
        layoutActivity(act, screenW, screenH)
    }

    // ───────────────────────── 상단: statusBars ∪ displayCutout ─────────────────────────

    @Test
    fun topInset_statusBar36_cutout8_pushesTitleAndSearchBarBelowStatusBar_andNoDoublePadding() {
        val act = launchMain()
        applyInsets(act)

        val r = root(act)
        assertEquals("top padding = max(statusBar 36dp, cutout 8dp)", dp(act, 36f), r.paddingTop)
        assertEquals(dp(act, 36f), act.appliedInsetTopPx())
        assertEquals("bottom padding = navigationBar 48dp", dp(act, 48f), r.paddingBottom)
        assertEquals(dp(act, 48f), act.appliedInsetBottomPx())

        // 헤더 제목 · 검색창이 상태바 아래에서 시작한다
        assertTrue("app title top=${topOf(act, "app_title")}", topOf(act, "app_title") >= dp(act, 36f))
        val searchBar = findTag(act.window.decorView, "search_bar")!!
        val sbTop = offsetIn(act.window.decorView, searchBar)!!.second
        assertTrue("search bar top=$sbTop", sbTop >= dp(act, 36f))
        assertTrue("search bar height=${searchBar.height}", searchBar.height >= dp(act, 48f))
        assertNotNull(findTag(act.window.decorView, "search_input"))

        // 하단 탭바는 내비게이션바(48dp) 위에 완전히 올라와 있다
        val tabBottom = bottomOf(act, "tab_bar")
        assertTrue("tab bar bottom=$tabBottom <= ${screenH - dp(act, 48f)}", tabBottom <= screenH - dp(act, 48f) + 1)

        // 같은 insets 를 두 번 적용해도 패딩이 두 배가 되지 않는다
        applyInsets(act)
        assertEquals("no double top padding", dp(act, 36f), r.paddingTop)
        assertEquals("no double bottom padding", dp(act, 48f), r.paddingBottom)
    }

    @Test
    fun topInset_whenCutoutIsTallerThanStatusBar_usesCutout() {
        val act = launchMain()
        applyInsets(act, statusTopDp = 36, cutoutTopDp = 44, navBottomDp = 48)
        assertEquals("max(36, 44) = 44dp", dp(act, 44f), root(act).paddingTop)
        assertTrue("app title top=${topOf(act, "app_title")}", topOf(act, "app_title") >= dp(act, 44f))
    }

    // ───────────────────────── 하단: navigationBars ∪ ime ─────────────────────────

    @Test
    fun bottomInset_appliesOnEveryTab_andKeepsTabBarAboveNavBar() {
        val act = launchMain()
        applyInsets(act)
        val expectedBottom = screenH - dp(act, 48f)
        for (tag in listOf("tab_rank", "tab_compare", "tab_genre", "tab_settings")) {
            clickTag(act.window.decorView, tag)
            idle()
            layoutActivity(act, screenW, screenH)
            val r = root(act)
            assertEquals("$tag top padding", dp(act, 36f), r.paddingTop)
            assertEquals("$tag bottom padding", dp(act, 48f), r.paddingBottom)
            val tabBottom = bottomOf(act, "tab_bar")
            assertTrue("$tag tab bar bottom=$tabBottom <= $expectedBottom", tabBottom <= expectedBottom + 1)
            // 본문(page_host)은 탭바 위에서 끝난다
            val pageBottom = bottomOf(act, "page_host")
            assertTrue("$tag page bottom=$pageBottom <= tab top", pageBottom <= topOf(act, "tab_bar") + 1)
            // 각 탭의 첫 화면 내용은 상태바 아래에서 시작한다
            val page = findTag(act.window.decorView, "page_host") as ViewGroup
            assertTrue("$tag page host top=${offsetIn(act.window.decorView, page)!!.second}", offsetIn(act.window.decorView, page)!!.second >= dp(act, 36f))
        }
    }

    @Test
    fun bottomInset_bannerSlot_tabBar_andNavBar_doNotOverlap() {
        val act = launchMain()
        applyInsets(act)
        act.showMockBanner(56)
        idle()
        layoutActivity(act, screenW, screenH)

        val pageBottom = bottomOf(act, "page_host")
        val bannerTop = topOf(act, "banner_slot")
        val bannerBottom = bottomOf(act, "banner_slot")
        val tabTop = topOf(act, "tab_bar")
        val tabBottom = bottomOf(act, "tab_bar")
        assertTrue("page $pageBottom <= banner $bannerTop", pageBottom <= bannerTop + 1)
        assertTrue("banner $bannerBottom <= tab $tabTop", bannerBottom <= tabTop + 1)
        assertTrue("tab $tabBottom <= nav top ${screenH - dp(act, 48f)}", tabBottom <= screenH - dp(act, 48f) + 1)
    }

    @Test
    fun keyboardIme300dp_shrinksBodyAboveKeyboard_andSearchInputAndResultsStayVisible() {
        val act = launchMain()
        applyInsets(act)
        typeSearch(act, "시그널")
        assertNotNull(findTag(act.window.decorView, "search_result_card_0"))

        // 키보드 높이 300dp → 하단 패딩은 navigationBar(48dp)가 아니라 ime(300dp)와 합집합 = 300dp
        applyInsets(act, statusTopDp = 36, cutoutTopDp = 8, navBottomDp = 48, imeBottomDp = 300)
        val r = root(act)
        assertEquals("ime bottom padding", dp(act, 300f), r.paddingBottom)
        assertEquals(dp(act, 300f), act.appliedInsetBottomPx())
        assertEquals("status top unchanged with ime", dp(act, 36f), r.paddingTop)

        val keyboardTop = screenH - dp(act, 300f)
        val pageBottom = bottomOf(act, "page_host")
        assertTrue("page host bottom $pageBottom <= keyboard top $keyboardTop", pageBottom <= keyboardTop + 1)
        val tabBottom = bottomOf(act, "tab_bar")
        assertTrue("tab bar bottom $tabBottom <= keyboard top $keyboardTop", tabBottom <= keyboardTop + 1)

        // 검색창과 첫 검색 결과 상단이 키보드·상태바와 겹치지 않는다
        val searchBar = findTag(act.window.decorView, "search_bar")!!
        val sbTop = offsetIn(act.window.decorView, searchBar)!!.second
        val sbBottom = sbTop + searchBar.height
        assertTrue("search bar top $sbTop >= status inset", sbTop >= dp(act, 36f))
        assertTrue("search bar bottom $sbBottom <= page bottom $pageBottom", sbBottom <= pageBottom)
        val cardTop = topOf(act, "search_result_card_0")
        assertTrue("result card top $cardTop >= search bar bottom $sbBottom", cardTop >= sbBottom)
        assertTrue("result card top $cardTop < page bottom $pageBottom", cardTop < pageBottom)

        // 키보드가 내려가면 하단 패딩이 내비게이션바(48dp)로 돌아온다
        applyInsets(act, statusTopDp = 36, cutoutTopDp = 8, navBottomDp = 48, imeBottomDp = 0)
        assertEquals(dp(act, 48f), root(act).paddingBottom)
        assertEquals(dp(act, 48f), act.appliedInsetBottomPx())
    }

    @Test
    fun keyboardImeVisible_whileOnOtherTabs_keepsNavPaddingFallback() {
        val act = launchMain()
        clickTag(act.window.decorView, "tab_compare")
        applyInsets(act, statusTopDp = 36, cutoutTopDp = 8, navBottomDp = 48, imeBottomDp = 300)
        assertEquals("ime(300) > nav(48) → 300dp", dp(act, 300f), root(act).paddingBottom)
        // 키보드가 없을 때는 nav 48dp
        applyInsets(act, statusTopDp = 36, cutoutTopDp = 8, navBottomDp = 48, imeBottomDp = 0)
        assertEquals(dp(act, 48f), root(act).paddingBottom)
        // 내비게이션바가 얇은 기기(24dp)
        applyInsets(act, statusTopDp = 32, cutoutTopDp = 0, navBottomDp = 24, imeBottomDp = 0)
        assertEquals(dp(act, 32f), root(act).paddingTop)
        assertEquals(dp(act, 24f), root(act).paddingBottom)
        assertTrue("tab bar bottom=${bottomOf(act, "tab_bar")}", bottomOf(act, "tab_bar") <= screenH - dp(act, 24f) + 1)
        // 제스처 내비게이션(0dp)
        applyInsets(act, statusTopDp = 32, cutoutTopDp = 0, navBottomDp = 0, imeBottomDp = 0)
        assertEquals(0, root(act).paddingBottom)
    }

    // ───────────────────────── 시스템바 아이콘 · edge-to-edge ─────────────────────────

    @Test
    fun lightBackground_setsDarkStatusAndNavigationBarIcons() {
        val act = launchMain()
        applyInsets(act)
        val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
        assertTrue("밝은 배경 → 어두운 상태바 아이콘", ctrl.isAppearanceLightStatusBars)
        assertTrue("밝은 배경 → 어두운 내비게이션바 아이콘", ctrl.isAppearanceLightNavigationBars)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-night-xxhdpi")
    fun darkBackground_usesLightSystemBarIcons() {
        val act = launchMain()
        applyInsets(act)
        val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
        assertTrue("어두운 배경 → 밝은 상태바 아이콘", !ctrl.isAppearanceLightStatusBars)
        assertTrue("어두운 배경 → 밝은 내비게이션바 아이콘", !ctrl.isAppearanceLightNavigationBars)
    }

    @Test
    fun edgeToEdge_contentDrawsBehindSystemBars_withPaddingInsteadOfFitsSystemWindows() {
        val act = launchMain()
        applyInsets(act)
        // 루트 컬럼은 화면 전체(0..1920)를 차지하고, 그 안쪽 패딩으로만 시스템바를 피한다 (중복 패딩·이중 여백 없음)
        val r = root(act) as LinearLayout
        assertEquals(LinearLayout.VERTICAL, r.orientation)
        assertEquals(screenH, r.height)
        assertEquals(dp(act, 36f), r.paddingTop)
        assertEquals(dp(act, 48f), r.paddingBottom)
        assertEquals(0, r.paddingLeft)
        assertEquals(0, r.paddingRight)
        // 콘텐츠 최상단은 상태바 바로 아래, 최하단 탭바는 내비게이션바 바로 위
        val pageTop = topOf(act, "page_host")
        assertEquals(dp(act, 36f), pageTop)
        assertNull("검색 결과가 없을 때는 search_results_count 가 없다", findTag(act.window.decorView, "search_results_count"))
        val tabBar = findTag(act.window.decorView, "tab_bar") as View
        val tabOffset = offsetIn(act.window.decorView, tabBar)!!
        assertEquals(screenH - dp(act, 48f), tabOffset.second + tabBar.height)
    }
}
