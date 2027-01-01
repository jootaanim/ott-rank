package com.jootaanim.ottrank

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
 * Robolectric API 35 · 1080×1920(360×640dp xxhdpi)에서 검수용 스크린샷을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/ott-rank-v1.0.1/screenshots/
 *  01_home_light.png · 02_home_week_banner_light.png · 03_home_netflix_week_after_cta.png
 *  04_compare.png · 05_genre_banner_light.png · 06_detail.png · 07_filter_country.png
 *  08_settings.png · 09_filter_genre.png · 10_home_dark.png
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
                File("/workspace/downloads/ott-rank-v1.0.1/screenshots")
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

        // 01 — 실시간 순위 홈(현재 · 기간 칩 · 국가/OTT/장르 필터 · 순위 카드)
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
