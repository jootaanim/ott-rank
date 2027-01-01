package com.jootaanim.ottrank

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL

/**
 * 포스터 이미지 가벼운 로더 — 메모리 LRU 캐시 + 백그라운드 다운로드.
 * 테스트(Robolectric) 환경에서는 네트워크를 타지 않고, 앱은 색상 썸네일(이니셜)을 그대로 보여 준다.
 */
object PosterLoader {
    private val cache = LruCache<String, Bitmap>(80)
    private val main = Handler(Looper.getMainLooper())

    fun load(url: String, imageView: ImageView) {
        if (url.isBlank() || DataRepository.isTestEnvironment()) {
            imageView.setImageDrawable(null)
            return
        }
        val hit = cache.get(url)
        if (hit != null) {
            imageView.setImageBitmap(hit)
            return
        }
        imageView.tag = url
        imageView.setImageDrawable(null)
        Thread {
            val bmp = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", "SimpleOttRank/1.0")
                }
                try {
                    if (conn.responseCode in 200..299) BitmapFactory.decodeStream(conn.inputStream) else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (bmp != null) {
                cache.put(url, bmp)
                main.post {
                    if (imageView.tag == url) imageView.setImageBitmap(bmp)
                }
            }
        }.start()
    }
}
