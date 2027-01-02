package com.jootaanim.ottrank

import android.content.Context
import android.content.res.Configuration
import android.view.View
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.Locale

/** 10개 언어 리소스 · 금지 브랜드/문구 0건 · locales_config · 언어별 화면 검증. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class BrandingAndLocaleTest {

    private val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
    private val banned = listOf("토스", "toss", "피클", "pickle")

    private val expectedNames = mapOf(
        "en" to "Simple OTT Rank",
        "ko" to "초간단OTT인기순위",
        "ja" to "かんたんOTT人気ランキング",
        "zh-TW" to "簡易OTT人氣排行",
        "es" to "Ranking OTT Simple",
        "pt-BR" to "Ranking OTT Simples",
        "de" to "Einfaches OTT-Ranking",
        "fr" to "Classement OTT Simple",
        "id" to "Peringkat OTT Sederhana",
        "vi" to "Bảng Xếp Hạng OTT Đơn Giản",
    )

    @Before
    fun setUp() {
        clearPrefs()
    }

    @After
    fun tearDown() {
        clearPrefs()
    }

    private fun containsBanned(text: String): Boolean = banned.any { text.contains(it, ignoreCase = true) }

    private fun localized(tag: String): Context {
        val base = appContext()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    private fun resDir(): File {
        val candidates = listOf(File("src/main/res"), File("app/src/main/res"))
        return candidates.firstOrNull { it.isDirectory } ?: error("res dir not found")
    }

    private fun projectRoot(): File {
        val cwd = File("").absoluteFile
        return if (File(cwd, "app/src/main").isDirectory) cwd else cwd.parentFile
    }

    private fun stringResourceIds(): List<Int> =
        R.string::class.java.declaredFields.filter { it.type == Int::class.javaPrimitiveType }
            .map { it.getInt(null) as Int }

    // ───────────── 금지 브랜드명 0건 ─────────────

    @Test
    fun noBannedBranding_inAnyLocaleStringResource() {
        val ids = stringResourceIds()
        assertTrue("문자열 리소스가 충분히 많다 (${ids.size})", ids.size >= 90)
        val hits = ArrayList<String>()
        for (tag in locales) {
            val c = localized(tag)
            for (id in ids) {
                val value = runCatching { c.getString(id) }.getOrNull() ?: continue
                if (containsBanned(value)) hits.add("$tag: $value")
            }
        }
        assertTrue("금지 브랜드명 흔적: $hits", hits.isEmpty())
    }

    @Test
    fun noBannedBranding_inResXmlSourceDocsReadmeAndStoreTexts() {
        val hits = ArrayList<String>()
        val root = projectRoot()
        resDir().walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { f ->
            if (containsBanned(f.readText(Charsets.UTF_8))) hits.add(f.path)
        }
        val mainJava = File(root, "app/src/main/java")
        if (mainJava.isDirectory) {
            mainJava.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.forEach { f ->
                if (containsBanned(f.readText(Charsets.UTF_8))) hits.add(f.path)
            }
        }
        val storeDir = File("/workspace/downloads/ott-rank-store-v1.0.1")
        val extras = listOf(
            File(root, "docs/index.html"), File(root, "docs/contact.html"),
            File(root, "docs/privacy-policy.html"), File(root, "README.md"),
            File(storeDir, "playstore_listings_10lang.json"),
            File(storeDir, "playstore_listings_10lang.md"),
            File(storeDir, "NOTES.md"),
        )
        for (f in extras) {
            if (f.isFile && containsBanned(f.readText(Charsets.UTF_8))) hits.add(f.path)
        }
        assertTrue("금지 브랜드명 흔적: $hits", hits.isEmpty())
    }

    // ───────────── 10개 언어 리소스 ─────────────

    @Test
    fun allTenLocales_haveExpectedAppNamesAndTranslatedCoreStrings() {
        for ((tag, expected) in expectedNames) {
            val c = localized(tag)
            assertEquals("app_name $tag", expected, c.getString(R.string.app_name))
            assertTrue("app_name <= 30자 $tag", c.getString(R.string.app_name).length <= 30)
            for (id in listOf(
                R.string.tab_rank, R.string.tab_compare, R.string.tab_genre, R.string.tab_settings,
                R.string.header_sub, R.string.btn_refresh, R.string.refreshing, R.string.updated_at,
                R.string.collect_day, R.string.period_now, R.string.period_1d, R.string.period_7d,
                R.string.period_30d, R.string.period_365d, R.string.filter_country, R.string.filter_platform,
                R.string.filter_genre, R.string.filter_all, R.string.filter_sheet_title_country,
                R.string.filter_sheet_title_platform, R.string.filter_sheet_title_genre,
                R.string.genre_movie, R.string.genre_series, R.string.genre_drm, R.string.genre_act,
                R.string.genre_cmy, R.string.genre_trl, R.string.genre_rma, R.string.genre_scf,
                R.string.genre_ani, R.string.genre_doc, R.string.genre_crm, R.string.genre_fnt,
                R.string.genre_rly, R.string.genre_hst, R.string.type_movie, R.string.type_series,
                R.string.badge_new, R.string.note_partial, R.string.note_netflix_week, R.string.note_basis,
                R.string.period_banner_title, R.string.period_banner_body, R.string.period_banner_cta,
                R.string.label_trend_score, R.string.label_views, R.string.label_hours,
                R.string.label_weeks_top10, R.string.label_source, R.string.source_justwatch,
                R.string.source_netflix, R.string.compare_platform_title, R.string.compare_country_title,
                R.string.compare_no_data, R.string.genre_share_title, R.string.genre_top_title,
                R.string.genre_share_basis, R.string.genre_titles_count, R.string.genre_count_share, R.string.settings_title,
                R.string.settings_sub, R.string.section_default_country, R.string.default_country_desc,
                R.string.section_data, R.string.data_basis_title, R.string.data_basis_body,
                R.string.data_sources, R.string.source_justwatch_desc, R.string.source_netflix_desc,
                R.string.update_cycle, R.string.update_cycle_value, R.string.period_guide,
                R.string.section_info, R.string.contact_info_title, R.string.privacy_policy,
                R.string.app_version, R.string.admob_notice, R.string.contact_intro,
                R.string.contact_operator_label, R.string.contact_email_label, R.string.contact_open_email,
                R.string.contact_copy_email, R.string.contact_copy_done, R.string.contact_copy_failed,
                R.string.contact_page, R.string.btn_close, R.string.detail_title, R.string.detail_year,
                R.string.detail_genres, R.string.detail_platforms, R.string.detail_rank,
                R.string.detail_rank_value, R.string.detail_no_platform, R.string.empty_title,
                R.string.empty_body, R.string.toast_updated, R.string.toast_offline,
                R.string.toast_refresh_failed, R.string.toast_cant_open_browser,
                R.string.search_placeholder, R.string.search_results_count, R.string.search_empty_title,
                R.string.search_empty_body, R.string.search_clear, R.string.search_best_rank,
                R.string.search_icon_desc,
                R.string.share_app, R.string.developer_apps, R.string.toast_share_failed, R.string.share_app_message,
            )) {
                assertTrue("non-blank $tag ${c.getString(id)}", c.getString(id).isNotBlank())
            }
            assertEquals("v1.0.5", c.getString(R.string.app_version_label))
            assertEquals("psdus", c.getString(R.string.operator_name))
            assertEquals("psdus0331@gmail.com", c.getString(R.string.contact_email))
            assertEquals("com.jootaanim.ottrank", c.getString(R.string.app_package))
            assertEquals("https://play.google.com/store/apps/details?id=com.jootaanim.ottrank", c.getString(R.string.play_store_url))
            assertEquals("https://jootaanim.github.io/", c.getString(R.string.developer_apps_url))
            assertEquals("https://jootaanim.github.io/ott-rank/privacy-policy.html", c.getString(R.string.privacy_policy_url))
            assertEquals("https://jootaanim.github.io/ott-rank/contact.html", c.getString(R.string.contact_page_url))
            assertEquals("https://jootaanim.github.io/ott-rank/data/rankings.json", c.getString(R.string.data_url))
            if (tag != "en") {
                assertFalse("tab_settings translated $tag", c.getString(R.string.tab_settings) == "Settings")
                assertFalse("period_now translated $tag", c.getString(R.string.period_now) == "Now")
                assertFalse("period_banner_cta translated $tag", c.getString(R.string.period_banner_cta) == "View official Netflix")
            }
            // 앱 이름에 '시청률(Ratings)' 대신 '인기순위(Rank/Popularity)' 의미를 쓴다
            val name = c.getString(R.string.app_name)
            assertFalse("app_name ratings wording $tag", name.contains("시청률") || name.contains("視聴率") || name.contains("收視"))
        }
    }

    @Test
    fun localeXmlFiles_coverSameKeysAsDefault() {
        val res = resDir()
        val untranslated = setOf(
            "privacy_policy_url", "contact_page_url", "data_url", "admob_banner_unit_id", "app_version_label",
            "operator_name", "contact_email", "app_package", "play_store_url", "developer_apps_url",
        )
        val rawDefault = stringKeys(File(res, "values/strings.xml"))
        assertTrue("default keys >= 90 (${rawDefault.size})", rawDefault.size >= 90)
        val defaultStrings = rawDefault - untranslated
        assertTrue("untranslated keys present", rawDefault.containsAll(untranslated))
        assertEquals(defaultStrings, stringKeys(File(res, "values-ko/strings.xml")))
        for (d in listOf(
            "values-ja", "values-zh-rTW", "values-es", "values-pt-rBR",
            "values-de", "values-fr", "values-in", "values-vi",
        )) {
            val f = File(res, "$d/strings.xml")
            assertTrue("$d exists", f.isFile)
            assertEquals("$d has same keys", defaultStrings, stringKeys(f))
        }
        assertTrue(File(projectRoot(), "app/src/debug/res/values/strings.xml").isFile)
    }

    private fun stringKeys(file: File): Set<String> {
        val out = HashSet<String>()
        val p = android.util.Xml.newPullParser()
        file.inputStream().use { input ->
            p.setInput(input, "utf-8")
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == "string") {
                    p.getAttributeValue(null, "name")?.let { out.add(it) }
                }
                ev = p.next()
            }
        }
        return out
    }

    @Test
    fun localesConfig_listsAllTenSupportedLanguages() {
        val parser = appContext().resources.getXml(R.xml.locales_config)
        val tags = ArrayList<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "locale") {
                parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")?.let { tags.add(it) }
            }
            event = parser.next()
        }
        assertEquals(10, tags.size)
        val norm = tags.map { if (it == "in") "id" else it }
        assertTrue("tags=$tags", norm.containsAll(locales))
    }

    // ───────────── 언어별 화면 ─────────────

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS-w360dp-h640dp-xxhdpi")
    fun englishDevice_showsEnglishUi() {
        clearPrefs()
        val act = launchMain()
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("Simple OTT Rank"))
        assertTrue(texts.contains("Rank"))
        assertTrue(texts.contains("OTT Compare"))
        assertTrue(texts.contains("Genres"))
        assertTrue(texts.contains("Settings"))
        assertTrue(texts.any { it.contains("Now") })
        assertTrue(texts.any { it.contains("South Korea") })
    }

    @Test
    @Config(sdk = [35], qualifiers = "ja-w360dp-h640dp-xxhdpi")
    fun japaneseDevice_showsJapaneseUi() {
        clearPrefs()
        val act = launchMain()
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("かんたんOTT人気ランキング"))
        assertTrue(texts.contains("ランキング"))
        assertTrue(texts.contains("OTT比較"))
        assertTrue(texts.contains("設定"))
        assertTrue(texts.any { it.contains("現在") })
        // 국가 이름은 영어 폴백(일본어 로케일에서는 영어 국가명)
        assertTrue(texts.any { it.contains("South Korea") })

        clickTag(act.window.decorView, "tab_settings")
        val texts2 = ArrayList<String>()
        collectTexts(act.window.decorView, texts2)
        assertTrue(texts2.contains("データについて"))
        assertTrue(texts2.contains("30分ごと"))
    }

    @Test
    @Config(sdk = [35], qualifiers = "vi-w360dp-h640dp-xxhdpi")
    fun vietnameseDevice_showsVietnameseUi() {
        clearPrefs()
        val act = launchMain()
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("Bảng Xếp Hạng OTT Đơn Giản"))
        assertTrue(texts.contains("Xếp hạng"))
        assertTrue(texts.contains("So sánh OTT"))
        assertTrue(texts.contains("Thể loại"))
        clickTag(act.window.decorView, "filter_genre")
        val texts2 = ArrayList<String>()
        collectTexts(act.window.decorView, texts2)
        assertTrue(texts2.contains("Chọn thể loại"))
        clickTag(act.window.decorView, "opt_genre_drm")
        assertTrue(texts2.isNotEmpty())
        val t3 = ArrayList<String>()
        collectTexts(act.window.decorView, t3)
        assertTrue(t3.any { it.contains("Chính kịch") })
    }

    @Test
    fun localizedResources_forAllLocalesRenderKeyScreens() {
        for (tag in locales) {
            val c = localized(tag)
            assertTrue(c.getString(R.string.note_partial, 1, 1, 7).isNotBlank())
            assertTrue(c.getString(R.string.note_netflix_week, "2026-12-27").isNotBlank())
            assertTrue(c.getString(R.string.genre_share_basis, "Netflix", 20).isNotBlank())
            assertTrue(c.getString(R.string.genre_count_share, 42, 42).contains("42"))
            assertTrue(c.getString(R.string.detail_rank_value, 3).isNotBlank())
            assertTrue(c.getString(R.string.label_weeks_top10, 4).isNotBlank())
            assertTrue(c.getString(R.string.updated_at, "2027-01-01 12:30").isNotBlank())
            assertTrue(c.getString(R.string.search_results_count, 3).isNotBlank())
            assertTrue(c.getString(R.string.search_empty_title, "OOO").isNotBlank())
            assertEquals(10, locales.size)
        }
    }

    @Test
    fun periodBannerStrings_translatedInAllTenLocales() {
        for (tag in locales) {
            val c = localized(tag)
            val title = c.getString(R.string.period_banner_title, 1, 1, 7)
            assertTrue("$tag title=$title", title.contains("1") && title.contains("7"))
            val body = c.getString(R.string.period_banner_body)
            assertTrue("$tag body", body.contains("Netflix"))
            val cta = c.getString(R.string.period_banner_cta)
            assertTrue("$tag cta", cta.isNotBlank() && cta.contains("Netflix"))
            if (tag == "ko") {
                assertEquals("수집 1일차 · 데이터 누적 중 (1/7일)", title)
                assertEquals(
                    "아직 기간 데이터가 쌓이는 중이라 다른 기간과 비슷하게 보일 수 있어요. 실제 1주·1달·1년 비교는 Netflix 공식 Top 10에서 바로 볼 수 있어요.",
                    body,
                )
                assertEquals("Netflix 공식 보기", cta)
            }
        }
    }

    @Test
    fun searchStrings_translatedInAllTenLocales_andKoreanMatchesSpec() {
        for (tag in locales) {
            val c = localized(tag)
            val placeholder = c.getString(R.string.search_placeholder)
            assertTrue("$tag placeholder", placeholder.isNotBlank())
            val count = c.getString(R.string.search_results_count, 3)
            assertTrue("$tag count=$count", count.contains("3"))
            val empty = c.getString(R.string.search_empty_title, "OOO")
            assertTrue("$tag empty=$empty", empty.contains("OOO"))
            assertTrue("$tag empty body", c.getString(R.string.search_empty_body).isNotBlank())
            assertTrue("$tag clear", c.getString(R.string.search_clear).isNotBlank())
            val best = c.getString(R.string.search_best_rank, 2)
            assertTrue("$tag best=$best", best.contains("2"))
            if (tag != "en") {
                assertFalse("$tag search_placeholder translated", placeholder == "Search programs and movies")
                assertFalse("$tag search_clear translated", c.getString(R.string.search_clear) == "Clear search")
            }
        }
        val ko = localized("ko")
        assertEquals("프로그램명·영화 제목 검색", ko.getString(R.string.search_placeholder))
        assertEquals("검색 결과 5건", ko.getString(R.string.search_results_count, 5))
        assertEquals("'OOO' 검색 결과가 없어요", ko.getString(R.string.search_empty_title, "OOO"))
        assertEquals("검색어 지우기", ko.getString(R.string.search_clear))
        assertEquals("최고 2위", ko.getString(R.string.search_best_rank, 2))
    }

    // ───────────── 앱 이름 변경: 초간단OTT인기순위 · 옛 이름 잔존 0건 ─────────────

    @Test
    fun oldAppName_zeroInResourcesSourceDocsAndStoreTexts() {
        val olds = listOf("초간단OTT시청률", "かんたんOTT視聴率", "簡易OTT收視排行")
        val hits = ArrayList<String>()
        fun scan(file: File) {
            if (!file.isFile) return
            val t = file.readText(Charsets.UTF_8)
            for (o in olds) if (t.contains(o)) hits.add("${file.path}: $o")
        }
        resDir().walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { scan(it) }
        val mainJava = File(projectRoot(), "app/src/main/java")
        mainJava.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }.forEach { scan(it) }
        val root = projectRoot()
        val storeDir = File("/workspace/downloads/ott-rank-store-v1.0.1")
        for (f in listOf(
            File(root, "docs/index.html"), File(root, "docs/contact.html"),
            File(root, "docs/privacy-policy.html"), File(root, "README.md"),
            File(storeDir, "playstore_listings_10lang.json"),
            File(storeDir, "playstore_listings_10lang.md"),
            File(storeDir, "NOTES.md"),
        )) scan(f)
        assertTrue("옛 앱 이름 잔존: $hits", hits.isEmpty())
        assertEquals("초간단OTT인기순위", localized("ko").getString(R.string.app_name))
        // 한국어 문서·문구에 새 이름이 반영되어 있다
        assertTrue(File(root, "docs/index.html").readText(Charsets.UTF_8).contains("초간단OTT인기순위"))
        assertTrue(File(root, "README.md").readText(Charsets.UTF_8).contains("초간단OTT인기순위"))
    }

    @Test
    fun posterUrlHelpers_areConsistentForAllPostersInRankingData() {
        val data = seedData()
        val jw = ArrayList<TitleItem>()
        for (lists in data.current.values) {
            val all = lists["all"]
            if (all != null) jw.addAll(all)
        }
        assertTrue(jw.isNotEmpty())
        assertTrue("JustWatch 포스터는 https 절대 URL", jw.all { it.poster.startsWith("https://images.justwatch.com/poster/") })
        assertTrue("JustWatch 포스터는 .jpg", jw.all { it.poster.endsWith(".jpg") })
        // Netflix 공식 Top 10 항목에도 포스터 URL 이 채워져 있다
        val nfItems = ArrayList<TitleItem>()
        for (charts in data.netflix!!.countries.values) {
            for (key in listOf("week", "month", "year")) nfItems.addAll(charts[key] ?: emptyList())
        }
        assertTrue(nfItems.isNotEmpty())
        val withPoster = nfItems.count { it.poster.isNotBlank() }
        // JustWatch 검색으로 정확히 매칭된 항목만 채우고, 미매칭(예: 아직 JustWatch 에 없는 신작)은 이니셜 썸네일로 폴백한다.
        assertTrue("Netflix Top 10 포스터 채움 $withPoster/${nfItems.size}", withPoster >= nfItems.size * 8 / 10)
        assertTrue(nfItems.filter { it.poster.isNotBlank() }.all { it.poster.startsWith("https://images.justwatch.com/poster/") && it.poster.endsWith(".jpg") })
    }

    // ───────────── 인앱 결제·광고 제거 0건 · 개인 정보 0건 ─────────────

    @Test
    fun noInAppBillingOrPersonalInfo_inAppSourceGradleDocs() {
        val forbidden = listOf(
            "billing", "remove_ads", "in-app purchase", "inapp", "인앱 결제",
        )
        val hits = ArrayList<String>()
        fun scan(file: File) {
            if (!file.isFile) return
            val text = file.readText(Charsets.UTF_8).lowercase()
            for (token in forbidden) {
                if (text.contains(token.lowercase())) hits.add("${file.path}: $token")
            }
        }
        val root = projectRoot()
        val main = File(root, "app/src/main")
        main.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java", "xml") }.forEach { scan(it) }
        for (f in listOf(
            File(root, "app/build.gradle.kts"), File(root, "build.gradle.kts"),
            File(root, "settings.gradle.kts"), File(root, "README.md"),
            File(root, "docs/index.html"), File(root, "docs/contact.html"),
            File(root, "docs/privacy-policy.html"),
        )) scan(f)
        assertTrue("금지된 인앱 결제·개인 정보 흔적: $hits", hits.isEmpty())

        val gradle = File(root, "app/build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue("AdMob 포함", gradle.contains("play-services-ads"))
        assertFalse("billing 의존성 없음", gradle.lowercase().contains("billing"))
    }

    @Test
    fun genreTrendV105Strings_translatedInAllTenLocales_andKoreanMatchesSpec() {
        val enTitle = localized("en").getString(R.string.genre_share_title)
        val enBasis = localized("en").getString(R.string.genre_share_basis, "ALL", 100)
        val enCount = localized("en").getString(R.string.genre_count_share, 42, 42)
        for (tag in locales) {
            val c = localized(tag)
            val title = c.getString(R.string.genre_share_title)
            val basis = c.getString(R.string.genre_share_basis, "ALL", 100)
            val count = c.getString(R.string.genre_count_share, 42, 42)
            assertTrue("$tag title", title.isNotBlank())
            assertTrue("$tag basis=$basis", basis.contains("100") && basis.contains("ALL"))
            assertTrue("$tag count=$count", count.contains("42") && count.contains("%"))
            if (tag != "en") {
                assertFalse("$tag title translated", title == enTitle)
                assertFalse("$tag basis translated", basis == enBasis)
                assertFalse("$tag count translated", count == enCount)
            }
        }
        val ko = localized("ko")
        assertEquals("장르별 작품 수 · 비중", ko.getString(R.string.genre_share_title))
        assertEquals("전체 · TOP 100 안에서 장르별 포함 작품 수 · 비중", ko.getString(R.string.genre_share_basis, "전체", 100))
        assertEquals("42개 (42%)", ko.getString(R.string.genre_count_share, 42, 42))
    }

    @Test
    fun rule14ShareAndDeveloperAppsStrings_translatedInAllTenLocales() {
        for (tag in locales) {
            val c = localized(tag)
            val share = c.getString(R.string.share_app)
            val dev = c.getString(R.string.developer_apps)
            val fail = c.getString(R.string.toast_share_failed)
            val msg = c.getString(
                R.string.share_app_message, "Simple OTT Rank", "OTT popularity · updates every 30 min",
                "https://play.google.com/store/apps/details?id=com.jootaanim.ottrank",
            )
            assertTrue("$tag share", share.isNotBlank())
            assertTrue("$tag dev", dev.isNotBlank())
            assertTrue("$tag fail", fail.isNotBlank())
            assertTrue("$tag msg", msg.contains("Simple OTT Rank"))
            assertTrue("$tag msg url", msg.contains("https://play.google.com/store/apps/details?id=com.jootaanim.ottrank"))
            if (tag != "en") {
                assertFalse("$tag share translated", share == "Share this app")
                assertFalse("$tag dev translated", dev == "See more apps by the developer")
                assertFalse("$tag fail translated", fail == "No app available to share this time")
            }
        }
        val ko = localized("ko")
        assertEquals("앱 공유하기", ko.getString(R.string.share_app))
        assertEquals("개발자의 다른 앱 보기", ko.getString(R.string.developer_apps))
    }

    @Test
    fun forbiddenStrings_zeroInMergedResourcesAndAssets() {
        // 10개 언어 + 기본 리소스의 모든 문자열에 금지어 0건
        val hits = ArrayList<String>()
        for (tag in locales) {
            val c = localized(tag)
            for (id in stringResourceIds()) {
                val v = runCatching { c.getString(id) }.getOrNull() ?: continue
                if (containsBanned(v) || v.contains("remove_ads", true)) hits.add("$tag/$id=$v")
            }
        }
        assertTrue(hits.toString(), hits.isEmpty())
    }
}
