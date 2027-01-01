package com.jootaanim.ottrank

import android.content.Context
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 데이터 로드 — ① 내려받은 최신 캐시 ② 앱에 넣은 오프라인 초기 데이터(assets/seed_rankings.json) 순.
 * 30분마다 갱신되는 원격 rankings.json(GitHub Pages)을 받아 캐시해 둔다.
 */
object DataRepository {
    const val SEED_ASSET = "seed_rankings.json"
    private const val CACHE_FILE = "rankings_cache.json"

    fun isTestEnvironment(): Boolean =
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.MODEL.contains("robolectric", ignoreCase = true)

    fun loadSeed(context: Context): RankingData {
        val text = context.assets.open(SEED_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return RankingParser.parse(text)
    }

    /** 앱 시작 시: 네트워크로 받아 둔 캐시가 있으면 그것을, 없으면 오프라인 초기 데이터를 쓴다. */
    fun loadInitial(context: Context): RankingData {
        try {
            val cache = File(context.filesDir, CACHE_FILE)
            if (cache.isFile && cache.length() > 1000) {
                val parsed = runCatching { RankingParser.parse(cache.readText(Charsets.UTF_8)) }.getOrNull()
                if (parsed != null && parsed.current.isNotEmpty()) return parsed
            }
        } catch (_: Throwable) {
        }
        return loadSeed(context)
    }

    /** 원격 rankings.json 내려받기(성공 시 캐시 파일에 저장). 실패하면 null. */
    fun fetchRemote(context: Context, url: String, timeoutMs: Int = 10000): RankingData? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SimpleOttRank/1.0")
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = RankingParser.parse(body)
            if (parsed.current.isEmpty()) return null
            runCatching {
                val tmp = File(context.filesDir, "$CACHE_FILE.tmp")
                tmp.writeText(body, Charsets.UTF_8)
                tmp.renameTo(File(context.filesDir, CACHE_FILE))
            }
            parsed
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}

/** 기본 국가 설정(SharedPreferences). */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultCountry(): String = prefs.getString(KEY_DEFAULT_COUNTRY, "KR") ?: "KR"

    fun setDefaultCountry(code: String) {
        prefs.edit().putString(KEY_DEFAULT_COUNTRY, code).apply()
    }

    companion object {
        const val PREFS_NAME = "ottrank_settings"
        const val KEY_DEFAULT_COUNTRY = "default_country"
    }
}
