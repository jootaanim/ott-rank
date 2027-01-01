package com.jootaanim.ottrank

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric API 35 · 1080×1920(360×640dp xxhdpi)에서 스토어용 스크린샷을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/ott-rank-store-v1.0.0/screenshots/
 *  01_home_light.png · 02_home_netflix_week.png · 03_compare.png · 04_genre.png
 *  05_detail.png · 06_filter_country.png · 07_settings.png · 08_home_dark.png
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
                File("/workspace/downloads/ott-rank-store-v1.0.0/screenshots")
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
    }

    @After
    fun tearDown() {
        clearPrefs()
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

    private fun captureBitmap(act: MainActivity): Bitmap {
        layoutFull(act)
        val decor = act.window.decorView
        val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        decor.draw(canvas)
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

    @Test
    fun renderStoreScreens_light() {
        val act = launchMain()
        idle()

        // 01 — 실시간 순위 홈(기간 칩 · 국가/OTT/장르 필터 · 순위 카드)
        save(captureBitmap(act), "01_home_light.png")

        // 02 — Netflix · 1주: 공식 Top 10 주간 목록
        clickTag(act.window.decorView, "filter_platform")
        clickTag(act.window.decorView, "opt_platform_nfx")
        clickTag(act.window.decorView, "period_7d")
        save(captureBitmap(act), "02_home_netflix_week.png")

        // 다시 기본(전체/현재)으로
        clickTag(act.window.decorView, "filter_platform")
        clickTag(act.window.decorView, "opt_platform_all")
        clickTag(act.window.decorView, "period_now")

        // 03 — OTT 비교 탭
        clickTag(act.window.decorView, "tab_compare")
        save(captureBitmap(act), "03_compare.png")

        // 04 — 장르 트렌드 탭
        clickTag(act.window.decorView, "tab_genre")
        save(captureBitmap(act), "04_genre.png")

        // 05 — 작품 상세 시트
        clickTag(act.window.decorView, "tab_rank")
        clickTag(act.window.decorView, "rank_card_1")
        save(captureBitmap(act), "05_detail.png")
        clickTag(act.window.decorView, "detail_close")

        // 06 — 국가 선택 필터 시트
        clickTag(act.window.decorView, "filter_country")
        save(captureBitmap(act), "06_filter_country.png")
        clickTag(act.window.decorView, "sheet_scrim")

        // 07 — 설정 · 데이터 안내
        clickTag(act.window.decorView, "tab_settings")
        save(captureBitmap(act), "07_settings.png")

        // 장르 필터 시트(장르 선택 화면)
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
        save(dark, "08_home_dark.png")
        assertTrue(
            dark.getPixel(30, 900) == Color.rgb(0x0F, 0x11, 0x14) ||
                dark.getPixel(1050, 900) == Color.rgb(0x0F, 0x11, 0x14)
        )
    }
}
