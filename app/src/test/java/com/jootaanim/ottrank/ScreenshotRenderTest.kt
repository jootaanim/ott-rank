package com.jootaanim.ottrank

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric API 35 · 1080×1920(360×640dp xxhdpi)에서 검수용 스크린샷을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/ott-rank-v1.0.7/screenshots/
 *
 * v1.0.7 — `01_year_dropdown_closed.png` (기간 칩 줄 오른쪽 끝의 컴팩트 `연도 ▾` — 추가 행 없음) ·
 * `02_year_dropdown_open.png` (눌러서 아래로 펼쳐진 연도 목록: 현재 (실시간·기간) + 2027년 (2일 기록)) ·
 * `03_archive_2027.png` (2027년 선택 — `2027년 연간 누적 순위 · 2일 기록` + 연간 TOP 100) ·
 * `04_archive_2027_netflix.png` (2027년 · OTT=Netflix).
 *
 * v1.0.6 — `01_compare_now.png` (OTT 비교 · 현재 기준) · `02_compare_1d.png` (OTT 비교 · 1일 기준) ·
 * `03_compare_7d.png` (OTT 비교 · 1주 기준 + 누적 안내) · `04_settings.png` (규칙 16 — 헤더 부제 없는 설정 탭).
 *
 * v1.0.5 — `01_home.png` (우측 상단 i 버튼 제거 + 아이콘 있는 새 하단 탭바),
 * `02_genre_trend.png` (전체 TOP 100 기준 장르별 작품 수·비중 내림차순 막대 + 한 줄 숫자 + 새 탭바).
 *
 * v1.0.2 — 실기기와 같은 WindowInsets(statusBar 36dp · displayCutout 8dp · navigationBar 48dp)을 루트에
 * 주입하고, `_sim` 파일은 그 위에 시스템바(시계·신호·배터리·3버튼)를 시뮬레이션해 그려 겹침을 눈으로 검수한다.
 *  01_home_with_search_sim.png · 02_search_results_sim.png · 03_search_empty_sim.png
 *  04_home_netflix_banner_sim.png · 05_home_netflix_official_sim.png
 * 기존 회귀 확인용 스크린샷(01_home_light … 11_home_week_banner_dark)도 함께 생성한다.
 *
 * `SCREENSHOT_POSTER_DIR` 환경 변수가 있고 그 안에 `<posterId>.jpg` 파일이 있으면
 * 실제로 내려받아 디코딩한 JustWatch 포스터를 썸네일에 그려 넣는다(없으면 색상+이니셜 썸네일).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotRenderTest {

    private val outDir: File
        get() {
            val env = System.getenv("SCREENSHOT_OUT_DIR")
            val candidates = listOfNotNull(
                env?.takeIf { it.isNotBlank() }?.let { File(it) },
                File("/workspace/downloads/ott-rank-v1.0.7/screenshots")
                    .takeIf { File("/workspace/downloads").isDirectory },
                File("build/screenshots"),
            )
            for (dir in candidates) {
                if (dir.isDirectory || dir.mkdirs()) return dir
            }
            return File("build/screenshots").apply { mkdirs() }
        }

    @Before
    fun setUp() {
        clearPrefs()
        PosterLoader.clearCache()
        installLocalPosterProvider()
    }

    @After
    fun tearDown() {
        PosterLoader.testBitmapProvider = null
        PosterLoader.clearCache()
        clearPrefs()
    }

    /** 로컬에 내려받아 둔 실제 포스터 JPEG 을 디코딩해 썸네일에 주입한다(검수용, 선택). */
    private fun installLocalPosterProvider() {
        val dir = System.getenv("SCREENSHOT_POSTER_DIR")?.takeIf { it.isNotBlank() }?.let { File(it) } ?: return
        println("POSTER_PROVIDER dir=${dir.absolutePath} exists=${dir.isDirectory} files=${dir.listFiles()?.size}")
        if (!dir.isDirectory) return
        val pattern = Regex("/poster/(\\d+)/")
        val memo = HashMap<String, Bitmap?>()
        PosterLoader.testBitmapProvider = { url ->
            val id = pattern.find(url)?.groupValues?.getOrNull(1) ?: ""
            if (id.isEmpty()) {
                null
            } else if (memo.containsKey(id)) {
                memo[id]
            } else {
                val f = File(dir, "$id.jpg")
                val bmp = if (!f.isFile) {
                    println("POSTER_PROVIDER missing ${f.name}")
                    null
                } else {
                    val bytes = f.readBytes()
                    val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                    if (decoded == null) println("POSTER_PROVIDER decode-null ${f.name} ${bytes.size}b")
                    decoded
                }
                memo[id] = bmp
                bmp
            }
        }
    }

    private fun idle(rounds: Int = 3) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun layoutFull(act: MainActivity) {
        val decor = act.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, 1080, 1920)
        idle()
    }

    private fun findRoot(act: MainActivity): View = findTag(act.window.decorView, "root_column")!!

    /** 실기기와 같은 시스템바 여백(statusBar 36dp + displayCutout 8dp, navigationBar 48dp)을 루트에 주입한다. */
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
        ViewCompat.dispatchApplyWindowInsets(findRoot(act), insets)
        idle()
        layoutFull(act)
    }

    /** 검수용 — 시스템바 영역(위 36dp 상태바 · 아래 48dp 3버튼 내비게이션바)에 실제처럼 시계·버튼을 그린다. */
    private fun drawSimulatedSystemBars(canvas: Canvas, statusDp: Int = 36, navDp: Int = 48) {
        val d = 3f // xxhdpi
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val statusH = statusDp * d
        val navH = navDp * d
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(25, 31, 40) }
        val faint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 25, 31, 40); strokeWidth = 1f * d }
        canvas.drawLine(0f, statusH, w, statusH, faint)
        canvas.drawLine(0f, h - navH, w, h - navH, faint)
        val clock = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 31, 40); textSize = 14f * d; typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("15:36", 20f * d, statusH * 0.68f, clock)
        val right = w - 22f * d
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 1.6f * d
        canvas.drawRoundRect(right - 22f * d, statusH * 0.40f, right, statusH * 0.70f, 3f * d, 3f * d, ink)
        ink.style = Paint.Style.FILL
        canvas.drawRect(right - 20f * d, statusH * 0.45f, right - 6f * d, statusH * 0.65f, ink)
        canvas.drawRect(right + 0.5f * d, statusH * 0.50f, right + 2.5f * d, statusH * 0.60f, ink)
        val bars = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(25, 31, 40) }
        for (i in 0..3) {
            val bx = right - (52f - i * 5f) * d
            val bh = (4f + i * 2.2f) * d
            canvas.drawRect(bx, statusH * 0.70f - bh, bx + 3.2f * d, statusH * 0.70f, bars)
        }
        val navInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(60, 66, 76); style = Paint.Style.STROKE; strokeWidth = 2.2f * d
        }
        val cy = h - navH / 2f
        val r = 8.5f * d
        val tx = w * 0.25f
        val path = Path().apply {
            moveTo(tx - r, cy - r); lineTo(tx - r, cy + r); lineTo(tx + r, cy); close()
        }
        canvas.drawPath(path, navInk)
        canvas.drawCircle(w * 0.5f, cy, r, navInk)
        val sx = w * 0.75f
        canvas.drawRoundRect(sx - r, cy - r, sx + r, cy + r, 2f * d, 2f * d, navInk)
    }

    private fun captureBitmap(act: MainActivity, simulateBars: Boolean = false): Bitmap {
        layoutFull(act)
        val decor = act.window.decorView
        val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        decor.draw(canvas)
        if (simulateBars) drawSimulatedSystemBars(canvas)
        return bmp
    }

    private fun save(bmp: Bitmap, name: String): File {
        val file = File(outDir, name)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        assertTrue(file.length() > 15_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
        return file
    }

    private fun typeSearch(act: MainActivity, query: String) {
        val input = findTag(act.window.decorView, "search_input") as EditText
        input.setText(query)
        idle()
        layoutFull(act)
    }

    private fun absTop(act: MainActivity, tag: String): Int {
        fun offset(v: View, target: View): Int? {
            if (v === target) return 0
            if (v is ViewGroup) {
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

    // ───────────────────────── v1.0.2 검수용 시뮬레이션 스크린샷 ─────────────────────────

    @Test
    fun renderV102_simScreens_withSystemBarsAndSearch() {
        val act = launchMain()
        idle()
        applyInsets(act)

        // 01 — 홈 + 프로그램명 검색창(돋보기 아이콘 · 플레이스홀더) + 상/하단 시스템바
        assertNotNull(findTag(act.window.decorView, "search_bar"))
        assertNotNull(findTag(act.window.decorView, "search_icon"))
        assertNotNull(findTag(act.window.decorView, "search_input"))
        assertTrue("제목이 상태바(36dp) 아래: ${absTop(act, "app_title")}", absTop(act, "app_title") >= 36 * 3)
        save(captureBitmap(act, simulateBars = true), "01_home_with_search_sim.png")

        // 02 — '시그널' 검색 결과 (실제 포스터 + OTT 배지 nfx·tvk + 최고 순위/출처 + × 버튼)
        typeSearch(act, "시그널")
        assertEquals("검색 결과 1건", textOfTag(act, "search_results_count"))
        assertNotNull(findTag(act.window.decorView, "search_result_card_0"))
        assertEquals(View.VISIBLE, findTag(act.window.decorView, "search_clear")!!.visibility)
        assertTrue("검색 카드가 검색창 아래: ${absTop(act, "search_result_card_0")}", absTop(act, "search_result_card_0") > absTop(act, "search_bar"))
        save(captureBitmap(act, simulateBars = true), "02_search_results_sim.png")

        // 02-b — 검색 결과 카드를 눌렀을 때 작품 상세 시트가 열리고 닫힌다(기존 상세 화면 회귀 없음)
        clickTag(act.window.decorView, "search_result_card_0")
        assertNotNull(findTag(act.window.decorView, "detail_sheet"))
        assertEquals("시그널", (findTag(act.window.decorView, "detail_title") as android.widget.TextView).text.toString())
        clickTag(act.window.decorView, "detail_close")
        assertNull(findTag(act.window.decorView, "detail_sheet"))

        // 03 — 검색 결과 없음 (친절한 빈 상태 + '검색어 지우기' 버튼)
        typeSearch(act, "없는작품zzz")
        assertEquals("검색 결과 0건", textOfTag(act, "search_results_count"))
        assertNotNull(findTag(act.window.decorView, "search_empty_state"))
        assertNotNull(findTag(act.window.decorView, "search_empty_clear"))
        save(captureBitmap(act, simulateBars = true), "03_search_empty_sim.png")

        // 빈 상태의 '검색어 지우기' → 원래 순위 목록 복귀 → 1주 선택 시 기존 누적 안내 배너 그대로 표시
        clickTag(act.window.decorView, "search_empty_clear")
        assertNull(findTag(act.window.decorView, "search_empty_state"))
        assertNotNull(findTag(act.window.decorView, "rank_card_1"))
        clickTag(act.window.decorView, "period_7d")
        assertNotNull(findTag(act.window.decorView, "period_banner"))
        assertNotNull(findTag(act.window.decorView, "period_banner_cta"))
        save(captureBitmap(act, simulateBars = true), "04_home_netflix_banner_sim.png")

        // 05 — 'Netflix 공식 보기' 원탭 CTA → Netflix 공식 Top 10 (실제 포스터 · 배너 숨김)
        clickTag(act.window.decorView, "period_banner_cta")
        assertEquals("nfx", act.platform)
        assertEquals("7d", act.period)
        assertNull(findTag(act.window.decorView, "period_banner"))
        assertNotNull(findTag(act.window.decorView, "period_note"))
        assertNotNull(findTag(act.window.decorView, "rank_card_1"))
        save(captureBitmap(act, simulateBars = true), "05_home_netflix_official_sim.png")
    }

    // ───────────────────────── v1.0.6 검수용 시뮬레이션 스크린샷 ─────────────────────────

    @Test
    fun renderV106_simScreens_comparePeriodAndSettings() {
        val act = launchMain()
        idle()
        applyInsets(act)
        assumeTrue("기간 누적 시드 필요", act.data.periods["1d"]?.get("KR")?.get("nfx")?.isNotEmpty() == true)

        // 01 — OTT 비교 · 현재 기준: 국가 선택 아래 기간 칩(현재 선택) + 부제 '… · 🇰🇷 대한민국 · 현재'
        clickTag(act.window.decorView, "tab_compare")
        idle()
        layoutFull(act)
        assertEquals("현재", textOfTag(act, "period_now"))
        assertNotNull(findTag(act.window.decorView, "compare_subtitle"))
        assertTrue(textOfTag(act, "compare_subtitle").endsWith(" · 현재"))
        assertEquals(
            act.data.current["KR"]!!["nfx"]!!.first().title,
            (findTag(act.window.decorView, "compare_top_nfx_1") as ViewGroup).let { row ->
                findAllTexts(row).firstOrNull { it.startsWith("1  ") }?.removePrefix("1  ")
            },
        )
        save(captureBitmap(act, simulateBars = true), "01_compare_now.png")

        // 02 — OTT 비교 · 1일 기준: 두 섹션 모두 data.periods["1d"] 에서 읽는다
        clickTag(act.window.decorView, "period_1d")
        idle()
        layoutFull(act)
        assertEquals("1d", act.period)
        assertEquals(MainActivity.TAB_COMPARE, act.tab)
        assertTrue(textOfTag(act, "compare_subtitle").endsWith(" · 1일"))
        val p1d = act.data.periods["1d"]!!["KR"]!!
        val first1d = p1d["nfx"]!!.first().title
        val rowTexts = findAllTexts(findTag(act.window.decorView, "compare_top_nfx_1") as ViewGroup)
        assertTrue("1일 기준 OTT별 1위: $rowTexts", rowTexts.any { it.contains(first1d) })
        val countryJp = findAllTexts(findTag(act.window.decorView, "compare_country_JP") as ViewGroup)
        assertTrue("1일 기준 일본 1위: $countryJp", countryJp.any { it.contains(act.data.periods["1d"]!!["JP"]!!["all"]!!.first().title) })
        save(captureBitmap(act, simulateBars = true), "02_compare_1d.png")

        // 03 — OTT 비교 · 1주 기준(누적 중): 부제 '1주' + 누적 안내 + 1주 누적 목록
        clickTag(act.window.decorView, "period_7d")
        idle()
        layoutFull(act)
        assertTrue(textOfTag(act, "compare_subtitle").endsWith(" · 1주"))
        assertNotNull("1주 누적 안내", findTag(act.window.decorView, "compare_period_note"))
        val first7d = act.data.periods["7d"]!!["KR"]!!["nfx"]!!.first().title
        val row7d = findAllTexts(findTag(act.window.decorView, "compare_top_nfx_1") as ViewGroup)
        assertTrue("1주 기준 OTT별 1위: $row7d", row7d.any { it.contains(first7d) })
        save(captureBitmap(act, simulateBars = true), "03_compare_7d.png")

        // 04 — 설정 탭(규칙 16): 헤더 부제 없이 '설정' 제목만, 공유 카드가 제일 위
        clickTag(act.window.decorView, "tab_settings")
        idle()
        layoutFull(act)
        val texts = ArrayList<String>()
        collectTexts(decor(act), texts)
        assertTrue(texts.contains("설정"))
        assertFalse("설정 헤더 부제 제거", texts.any { it == "앱 설정" })
        save(captureBitmap(act, simulateBars = true), "04_settings.png")
    }

    // ───────────────────────── v1.0.7 검수용 시뮬레이션 스크린샷 ─────────────────────────

    @Test
    fun renderV107_simScreens_yearDropdownAndArchive() {
        val act = launchMain()
        idle()
        applyInsets(act)
        assumeTrue("연도 아카이브 시드 필요", act.data.archiveYears.contains(2027))
        assumeTrue("365일 누적 시드 필요", act.data.periods["365d"]?.get("KR")?.get("all")?.isNotEmpty() == true)

        // 01 — 닫힌 상태: 기간 칩 줄 오른쪽 끝의 컴팩트 `연도 ▾` (추가 행 없음)
        assertNotNull(findTag(act.window.decorView, "btn_year"))
        assertEquals("연도 ▾", textOfTag(act, "btn_year"))
        assertNull("닫힘 상태에는 목록이 없다", findTag(act.window.decorView, "year_dropdown"))
        assertNotNull(findTag(act.window.decorView, "rank_card_1"))
        save(captureBitmap(act, simulateBars = true), "01_year_dropdown_closed.png")

        // 02 — 눌러서 아래로 펼친 연도 목록: `현재 (실시간·기간)` + `2027년 (2일 기록)`
        clickTag(act.window.decorView, "btn_year")
        layoutFull(act)
        assertNotNull(findTag(act.window.decorView, "year_dropdown"))
        assertNotNull(findTag(act.window.decorView, "year_option_now"))
        assertNotNull(findTag(act.window.decorView, "year_option_2027"))
        assertEquals("2027년", textOfTag(act, "year_option_2027_label"))
        assertEquals("2일 기록", textOfTag(act, "year_option_2027_sub"))
        save(captureBitmap(act, simulateBars = true), "02_year_dropdown_open.png")

        // 03 — 2027년 선택: `2027년 연간 누적 순위 · 2일 기록` + 연간 누적 TOP 100 목록
        clickTag(act.window.decorView, "year_option_2027")
        layoutFull(act)
        assertEquals("2027년 ▾", textOfTag(act, "btn_year"))
        assertEquals("2027년 연간 누적 순위 · 2일 기록", textOfTag(act, "archive_subtitle"))
        assertEquals("TOP 100", textOfTag(act, "list_heading"))
        assertNotNull(findTag(act.window.decorView, "rank_card_1"))
        val firstArchive = act.data.periods["365d"]!!["KR"]!!["all"]!!.first().title
        assertTrue(
            "2027년 1위($firstArchive) 카드",
            findAllTexts(findTag(act.window.decorView, "rank_card_1") as ViewGroup).any { it.contains(firstArchive) },
        )
        save(captureBitmap(act, simulateBars = true), "03_archive_2027.png")

        // 04 — 2027년 · OTT=Netflix: 연간 넷플릭스 순위
        clickTag(act.window.decorView, "filter_platform")
        clickTag(act.window.decorView, "opt_platform_nfx")
        layoutFull(act)
        assertEquals("2027", act.archiveYear?.toString())
        assertNotNull(findTag(act.window.decorView, "archive_subtitle"))
        save(captureBitmap(act, simulateBars = true), "04_archive_2027_netflix.png")

        // 05 — 기간 칩을 누르면 아카이브가 닫히고 실시간 순위로 복귀
        clickTag(act.window.decorView, "period_now")
        layoutFull(act)
        assertNull(act.archiveYear)
        assertEquals("연도 ▾", textOfTag(act, "btn_year"))
        assertNull(findTag(act.window.decorView, "archive_subtitle"))
    }

    private fun decor(act: MainActivity): View = act.window.decorView

    private fun findAllTexts(root: View): List<String> {
        val out = ArrayList<String>()
        collectTexts(root, out)
        return out
    }

    // ───────────────────────── v1.0.5 검수용 시뮬레이션 스크린샷 ─────────────────────────

    @Test
    fun renderV105_simScreens_homeAndGenreTrend() {
        val act = launchMain()
        idle()
        applyInsets(act)
        assumeTrue("TOP 100 시드 필요", act.data.current["KR"]!!["all"]!!.size >= 100)

        // 01 — 홈: 우측 상단 i(문의) 버튼 없음 + 아이콘 있는 새 하단 탭바
        assertNull("i 버튼 제거", findTag(act.window.decorView, "btn_contact"))
        for (k in listOf("rank", "compare", "genre", "settings")) {
            assertNotNull("탭 아이콘 $k", findTag(act.window.decorView, "tab_icon_$k"))
        }
        save(captureBitmap(act, simulateBars = true), "01_home.png")

        // 02 — 장르 트렌드: 전체 TOP 100 기준 장르별 작품 수·비중 내림차순 막대(72·30·29…5) + 한 줄 숫자('72개 (72%)') + 새 탭바
        clickTag(act.window.decorView, "tab_genre")
        idle()
        layoutFull(act)
        val expected = RankEngine.genreShares(act.data.current["KR"]!!["all"]!!)
        val first = expected.first()
        val count = findTag(act.window.decorView, "genre_count_${first.id}") as android.widget.TextView
        assertEquals("${first.count}개 (${first.percent}%)", count.text.toString())
        assertEquals("한 줄", 1, count.maxLines)
        // 막대 카드가 화면 위쪽에서 시작하도록 살짝 스크롤해 12개 막대를 모두 담는다
        scrollToTag(act, "genre_share_card")
        save(captureBitmap(act, simulateBars = true), "02_genre_trend.png")
    }

    // ───────────────────────── v1.0.4 검수용 시뮬레이션 스크린샷 ─────────────────────────

    @Test
    fun renderV104_simScreens_oneDayVariety100AndSettingsShareTop() {
        val act = launchMain()
        idle()
        applyInsets(act)
        assumeTrue("v1.0.3 TOP 100 시드 필요", act.data.current["KR"]!!["all"]!!.size >= 100)

        // 01 — 한국 + 전체 + 1일 + 예능·리얼리티 → TOP 100 (v1.0.4 기간별 장르 목록)
        assumeTrue("v1.0.4 기간 byGenre 시드 필요", act.data.periodByGenre.isNotEmpty())
        clickTag(act.window.decorView, "period_1d")
        clickTag(act.window.decorView, "filter_genre")
        clickTag(act.window.decorView, "opt_genre_rly")
        assertEquals("1d", act.period)
        assertEquals("rly", act.genre)
        val items = RankEngine.listFor(act.data, "KR", "all", "rly", "1d").items
        assertEquals(100, items.size)
        assertEquals("TOP 100", textOfTag(act, "list_heading"))
        assertNotNull(findTag(act.window.decorView, "load_more"))
        save(captureBitmap(act, simulateBars = true), "01_one_day_variety_top_sim.png")

        // 02 — ‘더 보기’로 100위까지 펼친 뒤 99·100위 카드(세 자리 순위 한 줄·잘림 없음)를 화면에 담는다
        while (findTag(act.window.decorView, "load_more") != null) {
            clickTag(act.window.decorView, "load_more")
        }
        assertEquals(100, findAllTags(act.window.decorView, "rank_card_").size)
        scrollToTag(act, "rank_card_99")
        assertNotNull(findTag(act.window.decorView, "rank_num_99"))
        assertNotNull(findTag(act.window.decorView, "rank_num_100"))
        save(captureBitmap(act, simulateBars = true), "02_rank99_100_sim.png")

        // 03 — 설정 탭 제일 상단: 앱 공유하기 · 개발자의 다른 앱 보기 카드
        clickTag(act.window.decorView, "tab_settings")
        idle()
        layoutFull(act)
        val page = findTag(act.window.decorView, "settings_screen") as ViewGroup
        val shareCard = findTag(act.window.decorView, "settings_share_card")!!
        val countryCard = findTag(act.window.decorView, "settings_country_card")!!
        val shareTop = absTop(act, "settings_share_card")
        val countryTop = absTop(act, "settings_country_card")
        assertTrue("공유 카드($shareTop)가 기본 국가 카드($countryTop) 위", shareTop < countryTop)
        assertNotNull(findTag(shareCard, "btn_settings_share"))
        assertNotNull(findTag(shareCard, "btn_settings_other_apps"))
        assertEquals("settings_share_card", page.getChildAt(1).tag?.toString())
        save(captureBitmap(act, simulateBars = true), "03_settings_share_top_sim.png")
    }

    // ───────────────────────── v1.0.3 검수용 시뮬레이션 스크린샷 ─────────────────────────

    /** 장르 트렌드 탭에서 대상 뷰가 화면 위쪽에 오도록 스크롤한다. */
    private fun scrollToTag(act: MainActivity, tag: String) {
        layoutFull(act)
        val scroll = findTag(act.window.decorView, "page_scroll") as? android.widget.ScrollView ?: return
        val target = findTag(act.window.decorView, tag) ?: return
        var y = 0
        var v: View? = target
        while (v != null && v !== scroll) {
            y += v.top
            v = v.parent as? View
        }
        scroll.scrollTo(0, maxOf(0, y - 14 * 3))
        idle()
        layoutFull(act)
    }

    @Test
    fun renderV103_simScreens_top100TvingVarietyAndGenreTab() {
        val act = launchMain()
        idle()
        assumeTrue("v1.0.3 TOP 100 시드 필요", act.data.current["KR"]!!["all"]!!.size >= 100)
        assumeTrue("v1.0.3 장르 보강(byGenre) 시드 필요", act.data.byGenre.isNotEmpty())
        applyInsets(act)

        // 03 — 홈 + 검색창 + WindowInsets(36/8/48dp) 회귀 없음 + TOP 100 헤더 + 첫 30개/더 보기
        assertEquals("TOP 100", textOfTag(act, "list_heading"))
        assertNotNull(findTag(act.window.decorView, "search_bar"))
        assertNotNull(findTag(act.window.decorView, "search_input"))
        assertNotNull(findTag(act.window.decorView, "load_more"))
        assertTrue("제목이 상태바(36dp) 아래: ${absTop(act, "app_title")}", absTop(act, "app_title") >= 36 * 3)
        save(captureBitmap(act, simulateBars = true), "03_home_with_search_sim.png")

        // 01 — 한국 + TVING + 예능·리얼리티 필터 → 100건(TOP 100), 첫 30개와 더 보기 버튼
        clickTag(act.window.decorView, "filter_platform")
        clickTag(act.window.decorView, "opt_platform_tvk")
        clickTag(act.window.decorView, "filter_genre")
        clickTag(act.window.decorView, "opt_genre_rly")
        assertEquals("tvk", act.platform)
        assertEquals("rly", act.genre)
        val expected = RankEngine.listFor(act.data, "KR", "tvk", "rly", "now").items
        assertTrue("tvk+rly ${expected.size}건", expected.size >= 100)
        assertEquals("TOP ${expected.size}", textOfTag(act, "list_heading"))
        assertEquals(minOf(30, expected.size), findAllTags(act.window.decorView, "rank_card_").size)
        if (expected.size > 30) assertNotNull("더 보기 버튼", findTag(act.window.decorView, "load_more"))
        save(captureBitmap(act, simulateBars = true), "01_tving_variety_sim.png")

        // 02 — 장르 트렌드 탭(TVING) — 장르별 작품 수 막대·카드(12개 장르 모두 100개 이상)
        clickTag(act.window.decorView, "tab_genre")
        assertNotNull(findTag(act.window.decorView, "genre_bar_rly"))
        assertNotNull(findTag(act.window.decorView, "genre_card_rly"))
        save(captureBitmap(act, simulateBars = true), "02_genre_tab_top_sim.png")
        // 예능·리얼리티 카드(100개 · Top 3)가 보이도록 스크롤한 장르 트렌드 탭
        scrollToTag(act, "genre_card_rly")
        save(captureBitmap(act, simulateBars = true), "02_genre_tab_sim.png")
    }

    private fun textOfTag(act: MainActivity, tag: String): String {
        val v = findTag(act.window.decorView, tag) as? android.widget.TextView ?: return ""
        return v.text.toString()
    }

    // ───────────────────────── 기존 회귀 확인용 스크린샷 ─────────────────────────

    @Test
    fun renderStoreScreens_light() {
        val act = launchMain()
        idle()

        // 01 — 실시간 순위 홈(검색창 · 현재 · 기간 칩 · 국가/OTT/장르 필터 · 순위 카드)
        save(captureBitmap(act), "01_home_light.png")

        // 02 — 1주 · 전체 OTT: 눈에 띄는 기간 누적 안내 배너 + Netflix 공식 보기 버튼
        clickTag(act.window.decorView, "period_7d")
        assertTrue(findTag(act.window.decorView, "period_banner") != null)
        save(captureBitmap(act), "02_home_week_banner_light.png")

        // 03 — 'Netflix 공식 보기' 클릭 직후: OTT=Netflix · 전체 · 1주, 공식 Top 10 + 포스터(배너 숨김)
        clickTag(act.window.decorView, "period_banner_cta")
        assertEquals("nfx", act.platform)
        assertEquals("all", act.genre)
        assertEquals("7d", act.period)
        assertTrue(findTag(act.window.decorView, "period_banner") == null)
        save(captureBitmap(act), "03_home_netflix_week_after_cta.png")

        // 다시 기본(전체/현재)으로
        clickTag(act.window.decorView, "filter_platform")
        clickTag(act.window.decorView, "opt_platform_all")
        clickTag(act.window.decorView, "period_now")

        // 04 — OTT 비교 탭
        clickTag(act.window.decorView, "tab_compare")
        save(captureBitmap(act), "04_compare.png")

        // 05 — 장르 트렌드 탭(전체 OTT · 1주 → 누적 안내 배너 + 장르 비중)
        clickTag(act.window.decorView, "tab_genre")
        clickTag(act.window.decorView, "period_7d")
        assertTrue(findTag(act.window.decorView, "period_banner") != null)
        save(captureBitmap(act), "05_genre_banner_light.png")

        // 06 — 작품 상세 시트
        clickTag(act.window.decorView, "tab_rank")
        clickTag(act.window.decorView, "period_now")
        clickTag(act.window.decorView, "rank_card_1")
        save(captureBitmap(act), "06_detail.png")
        clickTag(act.window.decorView, "detail_close")

        // 07 — 국가 선택 필터 시트
        clickTag(act.window.decorView, "filter_country")
        save(captureBitmap(act), "07_filter_country.png")
        clickTag(act.window.decorView, "sheet_scrim")

        // 08 — 설정 · 데이터 안내
        clickTag(act.window.decorView, "tab_settings")
        save(captureBitmap(act), "08_settings.png")

        // 09 — 장르 필터 시트(장르 선택 화면)
        clickTag(act.window.decorView, "tab_rank")
        clickTag(act.window.decorView, "filter_genre")
        save(captureBitmap(act), "09_filter_genre.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-night-xxhdpi")
    fun renderStoreScreens_dark() {
        val act = launchMain()
        idle()
        val dark = captureBitmap(act)
        save(dark, "10_home_dark.png")
        assertTrue(
            dark.getPixel(30, 900) == Color.rgb(0x0F, 0x11, 0x14) ||
                dark.getPixel(1050, 900) == Color.rgb(0x0F, 0x11, 0x14)
        )
        // 다크 모드에서도 1주 누적 배너가 보인다
        clickTag(act.window.decorView, "period_7d")
        assertTrue(findTag(act.window.decorView, "period_banner") != null)
        save(captureBitmap(act), "11_home_week_banner_dark.png")
    }
}
