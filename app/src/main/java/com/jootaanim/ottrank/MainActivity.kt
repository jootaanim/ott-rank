package com.jootaanim.ottrank

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import java.util.Locale

class MainActivity : AppCompatActivity() {

    internal lateinit var settingsStore: SettingsStore
    internal lateinit var data: RankingData

    internal var tab: Int = TAB_RANK
    internal var period: String = RankEngine.P_NOW
    internal var country: String = "KR"
    internal var platform: String = RankEngine.PLATFORM_ALL
    internal var genre: String = RankEngine.GENRE_ALL
    internal var loading: Boolean = false
    internal var bannerLoaded: Boolean = false
    /** 프로그램명 검색어(입력 중이면 필터와 무관하게 국가 전체 목록에서 검색). */
    internal var searchQuery: String = ""
    /** 순위 목록을 한 번에 보여 줄 개수 — '더 보기'로 30개씩 늘려 TOP 100까지 본다. */
    internal var rankVisibleCount: Int = RANK_PAGE_SIZE
    /** 현재 순위 목록의 국가·OTT·장르·기간 키 — 바뀌면 보이는 개수를 30개로 되돌린다. */
    internal var rankListKey: String = ""

    // 연도별 과거 순위(v1.0.7) — null 이면 실시간·기간 순위, 값이 있으면 그 해의 연간 누적 아카이브
    internal var archiveYear: Int? = null
    internal var archiveLoading: Boolean = false
    internal var archiveError: Boolean = false
    /** 연도 드롭다운이 아래로 펼쳐진 상태. */
    internal var yearMenuOpen: Boolean = false
    /** 이번 실행에서 내려받아 둔 연도별 아카이브(연도 → 데이터). */
    internal val archiveCache = HashMap<Int, RankingData>()
    /** 테스트에서 연도 아카이브 내려받기를 흉내 낼 때 쓴다(연도 → 데이터, null 이면 실패). */
    internal var yearlyFetcher: ((Int) -> RankingData?)? = null

    // 오버레이(작품 상세 · 필터 선택) 상태
    internal var sheetKind: String? = null
    internal var sheetItem: TitleItem? = null

    // 검색창 · 검색 결과 호스트(부분 갱신용 — 입력 중 포커스를 잃지 않게 화면 전체를 다시 그리지 않는다)
    internal var searchInput: EditText? = null
    internal var searchClearButton: TextView? = null
    internal var rankBodyHost: LinearLayout? = null
    internal var browseControlsView: View? = null

    internal lateinit var root: LinearLayout
    internal lateinit var pageHost: FrameLayout
    internal lateinit var bannerSlot: FrameLayout
    internal lateinit var bannerAdContainer: FrameLayout
    internal lateinit var bannerTopLine: View
    internal lateinit var tabBar: LinearLayout
    internal var bannerAdView: AdView? = null
    internal val tabViews = ArrayList<TextView>()
    /** v1.0.5 — 하단 탭바 아이콘 · 탭 컨테이너(선택 시 강조 알약 배경). */
    internal val tabIcons = ArrayList<ImageView>()
    internal val tabItems = ArrayList<LinearLayout>()
    internal var refreshButton: TextView? = null

    private var insetTop = 0
    private var insetBottom = 0
    internal val handler = Handler(Looper.getMainLooper())

    /** 테스트에서 원격 갱신을 흉내 낼 때 쓴다. null 이면 실제 네트워크(DataRepository.fetchRemote). */
    internal var remoteFetcher: ((String) -> RankingData?)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        settingsStore = SettingsStore(this)
        data = DataRepository.loadInitial(this)
        country = settingsStore.defaultCountry().let { c ->
            if (data.countries.any { it.code == c }) c else data.countries.firstOrNull()?.code ?: "KR"
        }
        savedInstanceState?.let { st ->
            tab = st.getInt("tab", TAB_RANK).coerceIn(0, TAB_SETTINGS)
            period = st.getString("period", period) ?: period
            country = st.getString("country", country) ?: country
            platform = st.getString("platform", platform) ?: platform
            genre = st.getString("genre", genre) ?: genre
            searchQuery = st.getString("searchQuery", searchQuery) ?: searchQuery
            archiveYear = st.getInt("archiveYear", 0).takeIf { it >= 2000 }
        }
        normalizeSelection()
        // 화면 재생성(회전 등)으로 연도 아카이브가 복원되었으면 그 해의 연간 순위를 다시 읽는다.
        archiveYear?.let { y -> if (archiveCache[y] == null) assembleArchive(y) }
        setContentView(buildRoot())
        // 규칙 #12 — 상단: statusBars ∪ displayCutout, 하단: navigationBars ∪ ime.
        // 키보드가 올라오면 하단 패딩이 키보드 높이만큼 커져 검색창이 있는 본문이 키보드에 가리지 않는다.
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            insetTop = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            ).top
            insetBottom = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
            ).bottom
            applyInsetsPadding()
            WindowInsetsCompat.CONSUMED
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    sheetKind != null -> dismissSheet()
                    tab != TAB_RANK -> selectTab(TAB_RANK)
                    else -> finish()
                }
            }
        })
        applyWindowAppearance()
        render()
        setupBanner()
        if (!DataRepository.isTestEnvironment()) refresh(silent = true)
    }

    public override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
        outState.putString("period", period)
        outState.putString("country", country)
        outState.putString("platform", platform)
        outState.putString("genre", genre)
        outState.putString("searchQuery", searchQuery)
        outState.putInt("archiveYear", archiveYear ?: 0)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (bannerLoaded) bannerAdView?.resume()
    }

    override fun onPause() {
        bannerAdView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        bannerAdView?.destroy()
        bannerAdView = null
        super.onDestroy()
    }

    // ───────────────────────── 테마 · 언어 ─────────────────────────

    internal fun palette(): ThemePalette {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return AppThemes.forNight(night)
    }

    /** 한국어 로케일이면 국가 이름을 한국어로, 그 밖의 언어는 영어 이름으로 보여 준다. */
    internal fun isKo(): Boolean = Locale.getDefault().language == "ko"

    internal fun applyWindowAppearance() {
        val p = palette()
        try {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !p.isDark
            controller.isAppearanceLightNavigationBars = !p.isDark
        } catch (_: Throwable) {
        }
    }

    // ───────────────────────── 선택 상태 ─────────────────────────

    internal fun normalizeSelection() {
        if (data.countries.none { it.code == country }) {
            country = data.countries.firstOrNull()?.code ?: "KR"
        }
        if (!RankEngine.PERIODS.contains(period)) period = RankEngine.P_NOW
        val avail = RankEngine.availablePlatforms(data, country).map { it.id }
        if (!avail.contains(platform)) platform = RankEngine.PLATFORM_ALL
        if (!RankEngine.genreOptions(data).contains(genre)) genre = RankEngine.GENRE_ALL
    }

    internal fun selectTab(index: Int) {
        val next = index.coerceIn(0, TAB_SETTINGS)
        if (next == tab && sheetKind == null) return
        sheetKind = null
        sheetItem = null
        tab = next
        render()
    }

    // ───────────────────────── 프로그램명 실시간 검색 ─────────────────────────

    /** 검색창 입력이 바뀔 때마다 — 화면 전체를 다시 그리지 않고 결과 본문만 갱신해 포커스·커서를 유지한다. */
    internal fun onSearchTextChanged(next: String) {
        if (next == searchQuery) {
            updateSearchClearVisibility()
            return
        }
        searchQuery = next
        if (next.trim().isNotEmpty() && yearMenuOpen) yearMenuOpen = false
        updateSearchClearVisibility()
        updateSearchChrome()
        renderRankBody()
    }

    /**
     * 검색 중에는 기간/OTT/장르 필터가 검색 결과에 쓰이지 않으므로(국가 전체 검색)
     * 필터 컨트롤을 접어 검색창과 결과 목록 상단이 키보드 위에서도 넓게 보이게 한다.
     * 검색어를 지우면 즉시 원래 필터·기간 칩과 함께 순위 목록으로 복귀한다.
     */
    internal fun updateSearchChrome() {
        val searching = searchQuery.trim().isNotEmpty()
        browseControlsView?.visibility = if (searching) View.GONE else View.VISIBLE
    }

    /** 검색창 × 버튼 · 빈 결과의 '검색어 지우기' — 원래 기간/OTT/장르 순위 목록으로 즉시 복귀. */
    internal fun clearSearch() {
        val input = searchInput
        if (input != null && input.text.isNotEmpty()) {
            input.setText("") // TextWatcher → onSearchTextChanged("")
        } else {
            onSearchTextChanged("")
        }
    }

    internal fun updateSearchClearVisibility() {
        searchClearButton?.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
    }

    internal fun renderRankBody() {
        val host = rankBodyHost ?: return
        host.removeAllViews()
        buildRankBody(host)
    }

    internal fun selectPeriod(next: String) {
        if (!RankEngine.PERIODS.contains(next) || next == period) return
        period = next
        sheetKind = null
        render()
    }

    // ───────────────────────── 연도별 과거 순위 아카이브 (v1.0.7) ─────────────────────────

    /** 연도별 아카이브 주소 — data_url(…/data/rankings.json) 기준 …/data/history/yearly/{YYYY}.json. */
    internal fun yearlyArchiveUrl(year: Int): String =
        DataRepository.yearlyUrl(getString(R.string.data_url), year)

    /** 연도 드롭다운에 보여 줄 연도 목록(내림차순). */
    internal fun archiveYearOptions(): List<Int> = RankEngine.archiveYearOptions(data)

    /** 선택한 연도의 아카이브 데이터(아직 안 불러왔으면 null). */
    internal fun selectedArchive(): RankingData? = archiveYear?.let { archiveCache[it] }

    internal fun toggleYearMenu() {
        yearMenuOpen = !yearMenuOpen
        render()
    }

    internal fun closeYearMenu() {
        if (!yearMenuOpen) return
        yearMenuOpen = false
        render()
    }

    /** 드롭다운에서 '현재 (실시간·기간)' 선택 — 연도 아카이브를 닫고 실시간 순위로 돌아간다. */
    internal fun selectLiveRanking() {
        yearMenuOpen = false
        sheetKind = null
        if (archiveYear == null) {
            render()
            return
        }
        archiveYear = null
        archiveError = false
        archiveLoading = false
        rankListKey = ""
        render()
    }

    /** 기간 칩을 누르면 연도 아카이브를 닫고 그 기간의 실시간 순위로 돌아간다. */
    internal fun selectPeriodFromArchive(next: String) {
        yearMenuOpen = false
        sheetKind = null
        archiveYear = null
        archiveError = false
        archiveLoading = false
        if (RankEngine.PERIODS.contains(next)) period = next
        rankListKey = ""
        render()
    }

    /** 연도 선택 — 메모리 캐시 → 디스크 캐시 → 원격 순으로 연간 순위를 읽어 보여 준다. */
    internal fun selectArchiveYear(year: Int) {
        yearMenuOpen = false
        sheetKind = null
        sheetItem = null
        archiveYear = year
        archiveError = false
        rankListKey = ""
        archiveCache[year]?.let {
            archiveLoading = false
            render()
            return
        }
        assembleArchive(year)
        render()
    }

    /** 아카이브 데이터를 메모리·디스크 캐시에서 찾고, 없으면 원격에서 읽는다. */
    private fun assembleArchive(year: Int) {
        DataRepository.loadYearlyCache(this, year)?.let {
            archiveCache[year] = it
            archiveLoading = false
            archiveError = false
            return
        }
        val fetcher = yearlyFetcher
        if (fetcher != null) {
            // 테스트 훅 — 스레드 없이 즉시 호출
            val fetched = runCatching { fetcher(year) }.getOrNull()
            if (fetched != null) {
                archiveCache[year] = fetched
                archiveLoading = false
                archiveError = false
            } else {
                archiveLoading = false
                archiveError = !tryCurrentYearFallback(year)
            }
            return
        }
        if (DataRepository.isTestEnvironment()) {
            archiveLoading = false
            archiveError = !tryCurrentYearFallback(year)
            return
        }
        archiveLoading = true
        launchArchiveFetch(year)
    }

    private fun launchArchiveFetch(year: Int) {
        val url = yearlyArchiveUrl(year)
        Thread {
            val fetched = DataRepository.fetchYearlyRemote(this, url, year)
            runOnUiThread {
                if (archiveYear != year) return@runOnUiThread
                if (fetched != null) {
                    archiveCache[year] = fetched
                    archiveLoading = false
                    archiveError = false
                } else {
                    archiveLoading = false
                    archiveError = !tryCurrentYearFallback(year)
                }
                render()
            }
        }.start()
    }

    /**
     * 오프라인 폴백 — 지금 rankings.json 이 '선택한 해'의 기록만 담고 있으면(수집 시작이 그 해 안)
     * 365일 누적 목록이 곧 그 해의 연간 누적과 같다. (예: 2027년 안에서 2027년 선택)
     * 지난해 아카이브는 별도 파일이 있어야 하므로 폴백하지 않는다.
     */
    internal fun tryCurrentYearFallback(year: Int): Boolean {
        val date = data.updatedAtKst.take(10)
        val dataYear = date.take(4).toIntOrNull() ?: return false
        if (dataYear != year) return false
        val p365 = data.periods[RankEngine.P_365D] ?: return false
        if (p365.isEmpty()) return false
        val meta = data.periodMeta[RankEngine.P_365D]
        val recordedDays = meta?.samples ?: data.collectDay
        if (recordedDays <= 0) return false
        // 수집한 모든 날이 올해 안에 들어와야 365일 누적으로 그 해를 대표할 수 있다.
        val dayOfYear = try {
            java.time.LocalDate.parse(date).dayOfYear
        } catch (_: Throwable) {
            return false
        }
        if (recordedDays > dayOfYear) return false
        val firstDate = try {
            java.time.LocalDate.parse(date).minusDays((recordedDays - 1).toLong()).toString()
        } catch (_: Throwable) {
            ""
        }
        val synth = data.copy(
            periodMeta = mapOf(RankEngine.ARCHIVE_PERIOD to PeriodMeta(recordedDays, recordedDays, partial = true)),
            periods = mapOf(RankEngine.ARCHIVE_PERIOD to p365),
            periodByGenre = data.periodByGenre[RankEngine.P_365D]
                ?.let { mapOf(RankEngine.ARCHIVE_PERIOD to it) } ?: emptyMap(),
            // 아카이브 파일과 같은 순수 연간 데이터로 만든다(실시간 목록은 비워 검색·목록이 연간 것만 보게).
            current = emptyMap(),
            byGenre = emptyMap(),
            netflix = null,
            archiveFrom = firstDate,
            archiveTo = date,
        )
        archiveCache[year] = synth
        archiveError = false
        archiveLoading = false
        return true
    }

    /** 아카이브를 불러오지 못했을 때 '다시 시도'. */
    internal fun retryArchive() {
        val year = archiveYear ?: return
        archiveCache.remove(year)
        archiveError = false
        rankListKey = ""
        assembleArchive(year)
        render()
    }


    internal fun selectCountry(code: String) {
        if (data.countries.none { it.code == code }) return
        country = code
        settingsStore.setDefaultCountry(code)
        val avail = RankEngine.availablePlatforms(data, country).map { it.id }
        if (!avail.contains(platform)) platform = RankEngine.PLATFORM_ALL
        sheetKind = null
        render()
    }

    internal fun selectPlatform(id: String) {
        val avail = RankEngine.availablePlatforms(data, country).map { it.id }
        platform = if (avail.contains(id)) id else RankEngine.PLATFORM_ALL
        sheetKind = null
        render()
    }

    internal fun selectGenre(id: String) {
        genre = if (RankEngine.genreOptions(data).contains(id)) id else RankEngine.GENRE_ALL
        sheetKind = null
        render()
    }

    /**
     * 누적 안내 배너의 'Netflix 공식 보기' 원탭 동작 —
     * 즉시 OTT=Netflix · 장르=전체로 바꾸고(기간이 1일이면 1주로), 실시간 순위 탭에서
     * 실제 Netflix 공식 Top 10(주간/4주/52주)을 보여 준다.
     */
    internal fun showNetflixOfficial() {
        val avail = RankEngine.availablePlatforms(data, country).map { it.id }
        platform = if (avail.contains(RankEngine.PLATFORM_NETFLIX)) RankEngine.PLATFORM_NETFLIX else RankEngine.PLATFORM_ALL
        genre = RankEngine.GENRE_ALL
        if (period == RankEngine.P_1D) period = RankEngine.P_7D
        sheetKind = null
        sheetItem = null
        tab = TAB_RANK
        render()
    }

    // ───────────────────────── 데이터 갱신 ─────────────────────────

    internal fun refresh(silent: Boolean = false) {
        if (loading) return
        loading = true
        refreshButton?.let { it.text = getString(R.string.refreshing); it.isEnabled = false }
        val url = getString(R.string.data_url)
        Thread {
            val fetched = remoteFetcher?.invoke(url) ?: DataRepository.fetchRemote(this, url)
            runOnUiThread {
                loading = false
                refreshButton?.isEnabled = true
                if (fetched != null) {
                    data = fetched
                    normalizeSelection()
                    val selectedYear = archiveYear
                    if (selectedYear != null) {
                        // 새 데이터 기준으로 선택한 연도 아카이브를 다시 읽는다(보던 연도는 유지).
                        archiveCache.clear()
                        archiveError = false
                        archiveLoading = false
                        assembleArchive(selectedYear)
                    }
                    render()
                    if (!silent) toast(getString(R.string.toast_updated))
                } else {
                    render()
                    if (!silent) toast(getString(R.string.toast_refresh_failed))
                }
            }
        }.start()
    }

    // ───────────────────────── 렌더 ─────────────────────────

    internal fun render() {
        if (!::pageHost.isInitialized) return
        applyChrome()
        pageHost.removeAllViews()
        refreshButton = null
        searchInput = null
        searchClearButton = null
        rankBodyHost = null
        browseControlsView = null
        val content: View = when (tab) {
            TAB_COMPARE -> wrapScroll(buildCompareScreen())
            TAB_GENRE -> wrapScroll(buildGenreScreen())
            TAB_SETTINGS -> wrapScroll(buildSettingsScreen())
            else -> wrapScroll(buildRankScreen())
        }
        pageHost.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
        updateTabBar()
        sheetKind?.let { kind -> pageHost.addView(buildSheetOverlay(kind), FrameLayout.LayoutParams(MATCH, MATCH)) }
    }

    internal fun wrapScroll(content: View): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            tag = "page_scroll"
        }
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        return scroll
    }

    private fun updateTabBar() {
        val p = palette()
        for ((i, v) in tabViews.withIndex()) {
            val selected = i == tab
            v.setTextColor(if (selected) p.accent else p.textSecondary)
            v.typeface = if (selected) boldTypeface() else mediumTypeface()
            // v1.0.5 — 선택된 탭은 강조 알약 배경 + 강조색 아이콘·굵은 글자, 나머지는 회색 아이콘·글자.
            tabIcons.getOrNull(i)?.setColorFilter(if (selected) p.accent else p.textSecondary)
            tabItems.getOrNull(i)?.background =
                if (selected) rounded(p.accentSoft, 18f, 1.5f, p.accent) else rounded(0x00000000, 18f)
        }
    }

    internal fun applyChrome() {
        if (!::root.isInitialized) return
        val p = palette()
        root.setBackgroundColor(p.bg)
        pageHost.setBackgroundColor(p.bg)
        bannerSlot.setBackgroundColor(p.bgAlt)
        bannerTopLine.setBackgroundColor(p.divider)
        tabBar.background = rounded(p.bgAlt, 22f, 1f, p.divider)
        applyWindowAppearance()
        updateTabBar()
    }

    private fun applyInsetsPadding() {
        if (!::root.isInitialized) return
        root.setPadding(0, insetTop, 0, insetBottom)
    }

    /** 테스트에서 주입한 WindowInsets 값(px) — 안전 여백 검증용. */
    internal fun appliedInsetTopPx(): Int = insetTop
    internal fun appliedInsetBottomPx(): Int = insetBottom

    // ───────────────────────── 외부 연결 · 문의 ─────────────────────────

    internal fun openUrl(url: String) {
        val uri = Uri.parse(url)
        try {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: Throwable) {
                toast(getString(R.string.toast_cant_open_browser))
            }
        }
    }

    internal fun openPrivacyPolicy() = openUrl(getString(R.string.privacy_policy_url))

    // ───────────────────────── 공유 · 개발자의 다른 앱 (규칙 14) ─────────────────────────

    /** 앱 공유하기 — 시스템 공유 시트(ACTION_SEND · text/plain)로 앱 이름·소개·플레이스토어 링크를 공유한다. */
    internal fun shareApp() {
        val message = getString(
            R.string.share_app_message,
            getString(R.string.app_name),
            getString(R.string.header_sub),
            getString(R.string.play_store_url),
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
            putExtra(Intent.EXTRA_TEXT, message)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_app)))
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.toast_share_failed))
        } catch (_: Throwable) {
            toast(getString(R.string.toast_share_failed))
        }
    }

    /** 개발자의 다른 앱 보기 — ACTION_VIEW 로 통합 앱 목록 페이지를 연다. */
    internal fun openDeveloperApps() {
        val uri = Uri.parse(getString(R.string.developer_apps_url))
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.toast_cant_open_browser))
        } catch (_: Throwable) {
            toast(getString(R.string.toast_cant_open_browser))
        }
    }

    internal fun openContactPage() = openUrl(getString(R.string.contact_page_url))

    internal fun openEmailClient() {
        val email = getString(R.string.contact_email)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
        try {
            startActivity(intent)
        } catch (_: Throwable) {
            toast(getString(R.string.toast_cant_open_browser))
        }
    }

    internal fun copyEmailToClipboard() {
        try {
            val email = getString(R.string.contact_email)
            val cm = getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("email", email))
            toast(getString(R.string.contact_copy_done))
        } catch (_: Throwable) {
            toast(getString(R.string.contact_copy_failed))
        }
    }

    internal fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // ───────────────────────── 하단 광고 (Google AdMob) ─────────────────────────

    private fun setupBanner() {
        if (DataRepository.isTestEnvironment()) return
        try {
            // 규칙 13 — 18세 이상 성인 광고 제외: MobileAds.initialize 호출 '직전'에
            // 전역 RequestConfiguration 의 최대 광고 콘텐츠 등급을 전체이용가(G)로 잠근다.
            AdSafety.configureThenInitialize(initialize = { MobileAds.initialize(this) {} })
            val widthDp = resources.configuration.screenWidthDp
            val adView = AdView(this).apply {
                adUnitId = getString(R.string.admob_banner_unit_id)
                setAdSize(
                    if (widthDp > 0) AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this@MainActivity, widthDp)
                    else AdSize.BANNER
                )
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        bannerLoaded = true
                        bannerSlot.visibility = View.VISIBLE
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        bannerLoaded = false
                        bannerSlot.visibility = View.GONE
                    }
                }
            }
            bannerAdContainer.addView(
                adView,
                FrameLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER }
            )
            bannerAdView = adView
            adView.loadAd(AdRequest.Builder().build())
        } catch (_: Throwable) {
            bannerSlot.visibility = View.GONE
        }
    }

    /** 테스트용 — 실제 AdView 없이 배너 슬롯을 모의 높이로 펼쳐 비겹침 레이아웃을 검증한다. */
    internal fun showMockBanner(heightDp: Int) {
        bannerLoaded = true
        bannerAdContainer.removeAllViews()
        val mock = View(this).apply {
            tag = "mock_banner"
            layoutParams = FrameLayout.LayoutParams(MATCH, dp(heightDp.toFloat()))
        }
        bannerAdContainer.addView(mock)
        bannerSlot.visibility = View.VISIBLE
    }

    // ───────────────────────── 기본 레이아웃 (세로 3단) ─────────────────────────

    private fun buildRoot(): View {
        // [본문(weight 1)] / [배너 슬롯] / [하단 탭바] — 서로 겹치지 않는 3단 구조.
        val p = palette()
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            tag = "root_column"
        }

        pageHost = FrameLayout(this).apply {
            tag = "page_host"
            setBackgroundColor(p.bg)
        }
        root.addView(pageHost, LinearLayout.LayoutParams(MATCH, 0).apply { weight = 1f })

        bannerSlot = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(p.bgAlt)
            tag = "banner_slot"
        }
        root.addView(bannerSlot, LinearLayout.LayoutParams(MATCH, WRAP))

        bannerTopLine = View(this).apply {
            setBackgroundColor(p.divider)
            tag = "banner_top_line"
        }
        bannerSlot.addView(bannerTopLine, FrameLayout.LayoutParams(MATCH, dp(1f)).apply { gravity = Gravity.TOP })

        bannerAdContainer = FrameLayout(this).apply {
            setPadding(0, dp(4f), 0, dp(2f))
            tag = "banner_ad_container"
        }
        bannerSlot.addView(
            bannerAdContainer,
            FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(1f) }
        )

        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(p.bgAlt, 22f, 1f, p.divider)
            elevation = dp(8f).toFloat()
            clipToOutline = true
            setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
            tag = "tab_bar"
        }
        root.addView(tabBar, LinearLayout.LayoutParams(MATCH, WRAP))

        // v1.0.5 — 하단 탭바: 아이콘 + 더 큰 글자(선택 시 굵게 · 강조 알약) 로 시원하고 특징 있게.
        val tabDefs = listOf(
            TabDef(R.string.tab_rank, R.drawable.ic_tab_rank, "tab_rank", "tab_icon_rank", "tab_label_rank", TAB_RANK),
            TabDef(R.string.tab_compare, R.drawable.ic_tab_compare, "tab_compare", "tab_icon_compare", "tab_label_compare", TAB_COMPARE),
            TabDef(R.string.tab_genre, R.drawable.ic_tab_genre, "tab_genre", "tab_icon_genre", "tab_label_genre", TAB_GENRE),
            TabDef(R.string.tab_settings, R.drawable.ic_tab_settings, "tab_settings", "tab_icon_settings", "tab_label_settings", TAB_SETTINGS),
        )
        tabViews.clear()
        tabIcons.clear()
        tabItems.clear()
        // 360dp 폭에서도 10개 언어 탭 이름이 한 줄로 잘리지 않도록 실제 글자 폭을 재어
        // 13.5sp 부터 9.5sp 까지 탭별로 조금씩 줄인다(한국어·영어는 13.5sp 그대로).
        val density = resources.displayMetrics.density
        val scaled = resources.displayMetrics.scaledDensity
        val slotDp = (resources.displayMetrics.widthPixels / density - 12f) / tabDefs.size
        val maxLabelDp = slotDp - 8f
        fun labelFits(text: String, sp: Float): Boolean {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.typeface = boldTypeface()
            paint.textSize = sp * scaled
            return paint.measureText(text) / density <= maxLabelDp
        }
        for (def in tabDefs) {
            val label = getString(def.labelRes)
            var labelSp = 13.5f
            while (labelSp > 9.5f && !labelFits(label, labelSp)) labelSp -= 0.5f
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                tag = def.tag
                setOnClickListener { selectTab(def.index) }
            }
            val icon = ImageView(this).apply {
                setImageResource(def.iconRes)
                contentDescription = label
                tag = def.iconTag
            }
            item.addView(icon, LinearLayout.LayoutParams(dp(24f), dp(24f)))
            val tv = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, labelSp)
                includeFontPadding = false
                maxLines = 1
                setPadding(0, dp(3f), 0, 0)
                tag = def.labelTag
            }
            item.addView(tv, LinearLayout.LayoutParams(MATCH, WRAP))
            tabBar.addView(item, LinearLayout.LayoutParams(0, dp(64f), 1f))
            tabItems.add(item)
            tabIcons.add(icon)
            tabViews.add(tv)
        }
        return root
    }

    /** 하단 탭 정의 — v1.0.5 (아이콘 · 태그 · 순서). */
    internal data class TabDef(
        val labelRes: Int,
        val iconRes: Int,
        val tag: String,
        val iconTag: String,
        val labelTag: String,
        val index: Int,
    )

    companion object {
        const val TAB_RANK = 0
        const val TAB_COMPARE = 1
        const val TAB_GENRE = 2
        const val TAB_SETTINGS = 3

        const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
        const val RANK_PAGE_SIZE = 30
    }
}
