package com.jootaanim.ottrank

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * 포스터 이미지 가벼운 로더 — 메모리 LRU 캐시 + 백그라운드 다운로드.
 *
 *  - URL 정규화: JustWatch 포스터 템플릿(`{profile}`/`{format}`) · 상대경로 · `http://` 를
 *    `https://images.justwatch.com/poster/<id>/s332/<slug>.jpg` 형태로 맞춘다.
 *    (실측: s332·s166 모두 `Content-Type: image/jpeg` — BitmapFactory 가 모든 지원 버전에서 읽는 포맷)
 *  - 다운로드: 브라우저형 User-Agent + `Accept: image/jpeg,...` 로 받아 바이트로 읽은 뒤
 *    `BitmapFactory.decodeByteArray` 로 디코딩한다. 실패하면 s166 축소본·`.jpg` 후보로 재시도.
 *  - 실패해도 앱은 색상 썸네일(이니셜)을 그대로 보여 준다.
 *  - 테스트(Robolectric)에서는 네트워크를 타지 않는다. `testBitmapProvider` 가 있으면 그걸 사용한다.
 */
object PosterLoader {
    private val cache = LruCache<String, Bitmap>(120)
    private val main = Handler(Looper.getMainLooper())
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private const val MAX_POSTER_BYTES = 6 * 1024 * 1024
    private const val POSTER_HOST = "https://images.justwatch.com"

    /** 검수용 — Robolectric 스크린샷 테스트에서 미리 내려받아 디코딩한 비트맵을 주입한다. */
    @Volatile
    internal var testBitmapProvider: ((String) -> Bitmap?)? = null

    /** 테스트에서 메모리 캐시를 비운다. */
    internal fun clearCache() {
        cache.evictAll()
    }

    fun load(url: String, imageView: ImageView) {
        val primary = normalizePosterUrl(url)
        if (primary.isEmpty()) {
            imageView.setImageDrawable(null)
            return
        }
        val hit = cache.get(primary)
        if (hit != null) {
            imageView.setImageBitmap(hit)
            return
        }
        testBitmapProvider?.let { provider ->
            imageView.setImageDrawable(null)
            val bmp = provider(primary)
            if (bmp != null) {
                cache.put(primary, bmp)
                imageView.setImageBitmap(bmp)
            }
            return
        }
        if (DataRepository.isTestEnvironment()) {
            imageView.setImageDrawable(null)
            return
        }
        val token = primary
        imageView.tag = token
        imageView.setImageDrawable(null)
        Thread {
            var bmp: Bitmap? = null
            for (candidate in posterCandidates(primary)) {
                bmp = downloadBitmap(candidate)
                if (bmp != null) break
            }
            if (bmp != null) {
                cache.put(token, bmp)
                main.post {
                    if (imageView.tag == token) imageView.setImageBitmap(bmp)
                }
            }
        }.start()
    }

    /** 템플릿·상대경로·http URL 을 BitmapFactory 호환(JPEG) 절대 URL 로 보정한다. */
    internal fun normalizePosterUrl(raw: String): String {
        var u = raw.trim()
        if (u.isEmpty()) return ""
        if (u.startsWith("//")) {
            u = "https:" + u
        } else if (u.startsWith("/")) {
            u = POSTER_HOST + u
        }
        if (u.startsWith("http://", ignoreCase = true)) {
            u = "https://" + u.substring("http://".length)
        }
        u = u.replace("{profile}", "s332").replace("{format}", "jpg")
        // 예전 캐시(s166)도 고해상도 s332 로 올려 요청한다(실패 시 s166 재시도).
        u = u.replace("/s166/", "/s332/")
        // JustWatch 포스터는 s332/s166 프로필의 .jpg 만 요청한다(실측 image/jpeg 200).
        val lower = u.lowercase(Locale.ROOT)
        if (lower.startsWith(POSTER_HOST) && (lower.endsWith(".avif") || lower.endsWith(".webp") || lower.endsWith(".png"))) {
            u = u.substring(0, u.lastIndexOf('.')) + ".jpg"
        }
        return u
    }

    /** 기본 URL 이 실패하면 s332→s166 축소본으로 한 번 더 시도한다. */
    internal fun posterCandidates(normalized: String): List<String> {
        val out = ArrayList<String>()
        out.add(normalized)
        val smaller = normalized.replace("/s332/", "/s166/")
        if (smaller != normalized) out.add(smaller)
        return out
    }

    private fun downloadBitmap(url: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "image/jpeg,image/webp,image/png,image/*;q=0.8,*/*;q=0.5")
            }
            if (conn.responseCode !in 200..299) return null
            val type = conn.contentType.orEmpty().lowercase(Locale.ROOT)
            if (type.startsWith("text/") || type.contains("json")) return null
            val bytes = conn.inputStream.use { input ->
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(chunk)
                    if (n <= 0) break
                    buf.write(chunk, 0, n)
                    if (buf.size() > MAX_POSTER_BYTES) return null
                }
                buf.toByteArray()
            }
            if (bytes.isEmpty()) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
