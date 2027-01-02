package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** 화면 공용 UI 조각 — 기간 칩 · 필터 · 순위 카드 · 포스터 썸네일. */

internal fun MainActivity.addBlock(col: LinearLayout, v: View, topDp: Float = 0f, bottomDp: Float = 0f) {
    col.addView(
        v,
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(topDp)
            bottomMargin = dp(bottomDp)
        }
    )
}

internal fun MainActivity.pageColumn(tag: String): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(20f), dp(14f), dp(20f), dp(28f))
    this.tag = tag
}

internal fun MainActivity.sectionHeader(title: String, sub: String? = null, subTag: String? = null): View {
    val p = palette()
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(styledText(title, 22f, p.text, bold = true))
    if (!sub.isNullOrBlank()) {
        // v1.0.6 — 부제(업데이트 · 국가 · 기준 기간)는 360dp 폭에서 어떤 언어든 한 줄로 들어가게
        // 한 줄 고정 + 필요하면 9~12sp 로 자동 축소한다(줄바꿈·잘림 0건).
        col.addView(
            styledText(sub, 12f, p.textSecondary).apply {
                setPadding(0, dp(4f), 0, 0)
                maxLines = 1
                setHorizontallyScrolling(false)
                ellipsize = TextUtils.TruncateAt.END
                TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    this, 9, 12, 1, TypedValue.COMPLEX_UNIT_SP
                )
                if (subTag != null) tag = subTag
            },
            matchWrap(),
        )
    }
    return col
}

/** 기간 칩 한 줄: 현재 | 1일 | 1주 | 1달 | 1년 (v1.0.7 — 연도 아카이브를 보는 중에는 흐리게 표시, 누르면 그 기간의 실시간 순위로 복귀) */
internal fun MainActivity.periodChips(): View {
    val p = palette()
    val archiveMode = archiveYear != null
    val scroll = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        tag = "period_row"
    }
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    for (pid in RankEngine.PERIODS) {
        val selected = !archiveMode && pid == period
        val tv = TextView(this).apply {
            text = getString(RankEngine.periodLabelRes(pid))
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            includeFontPadding = false
            typeface = if (selected) boldTypeface() else mediumTypeface()
            setTextColor(if (selected) p.onAccent else p.textSecondary)
            background = if (selected) rounded(p.accent, 18f) else rounded(p.chipBg, 18f)
            // 연도 아카이브를 보는 중에는 기간 칩은 적용되지 않는다 — 흐리게 보이고 누르면 실시간으로 돌아온다.
            alpha = if (archiveMode) 0.45f else 1f
            isClickable = true
            isFocusable = true
            minimumHeight = dp(40f)
            minimumWidth = dp(42f)
            setPadding(dp(8f), 0, dp(8f), 0)
            tag = "period_$pid"
            setOnClickListener {
                if (archiveMode) selectPeriodFromArchive(pid) else selectPeriod(pid)
            }
        }
        row.addView(tv, LinearLayout.LayoutParams(WRAP, dp(40f)).apply { rightMargin = dp(4f) })
    }
    scroll.addView(row, FrameLayout.LayoutParams(WRAP, WRAP))
    return scroll
}

/** 국가 · OTT · 장르 선택 버튼 3개 */
internal fun MainActivity.filterRow(showPlatform: Boolean = true, showGenre: Boolean = true): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        tag = "filter_row"
    }
    val c = data.countries.firstOrNull { it.code == country }
    val countryText = if (c != null) "${c.flag()} ${c.displayName(isKo())}" else country
    val platformText = RankEngine.platformName(data, platform, getString(R.string.filter_all))
    val genreText = getString(RankEngine.genreLabelRes(genre))

    fun filterButton(label: String, value: String, tagName: String, weight: Float, valueSp: Float = 13f, onClick: () -> Unit): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = rippleBg(p.card, 14f, p.ripple, 1.2f, p.divider)
            setPadding(dp(12f), 0, dp(10f), 0)
            isClickable = true
            isFocusable = true
            minimumHeight = dp(54f)
            this.tag = tagName
            setOnClickListener { onClick() }
        }
        col.addView(styledText(label, 10.5f, p.textMuted, medium = true))
        val v = styledText("$value ▾", valueSp, p.text, bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2f), 0, 0)
            tag = "${tagName}_value"
        }
        col.addView(v, matchWrap())
        return col
    }

    // v1.0.3 — 필터 값이 길어도('예능·리얼리티', 'Coupang Play' 등) 잘리지 않게
    // 실제 글자 폭을 재서 칩 너비를 나누고, 다 안 들어가면 값 글자 크기를 단계적으로 줄인다.
    val density = resources.displayMetrics.density
    val scaled = resources.displayMetrics.scaledDensity
    fun valueWidthDp(text: String, sp: Float): Float {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.typeface = boldTypeface()
        paint.textSize = sp * scaled
        return paint.measureText("$text ▾") / density
    }
    val chipPadDp = 22f
    val values = ArrayList<String>()
    values.add(countryText)
    if (showPlatform) values.add(platformText)
    if (showGenre) values.add(genreText)
    val availableDp = resources.displayMetrics.widthPixels / density - 40f - 8f * (values.size - 1)
    var valueSp = 13f
    fun neededWidths(sp: Float): List<Float> = values.map { maxOf(46f, valueWidthDp(it, sp) + chipPadDp) }
    var widths = neededWidths(valueSp)
    while (valueSp > 9.5f && widths.sum() > availableDp) {
        valueSp -= 0.5f
        widths = neededWidths(valueSp)
    }
    var wi = 0
    val countryWeight = widths[wi++]
    val platformWeight = if (showPlatform) widths[wi++] else 1f
    val genreWeight = if (showGenre) widths[wi++] else 1f

    val countryBtn = filterButton(getString(R.string.filter_country), countryText, "filter_country", countryWeight, valueSp) {
        openFilterSheet("country")
    }
    row.addView(countryBtn, LinearLayout.LayoutParams(0, dp(56f), countryWeight))
    if (showPlatform) {
        val btn = filterButton(getString(R.string.filter_platform), platformText, "filter_platform", platformWeight, valueSp) {
            openFilterSheet("platform")
        }
        row.addView(btn, LinearLayout.LayoutParams(0, dp(56f), platformWeight).apply { leftMargin = dp(8f) })
    }
    if (showGenre) {
        val btn = filterButton(getString(R.string.filter_genre), genreText, "filter_genre", genreWeight, valueSp) {
            openFilterSheet("genre")
        }
        row.addView(btn, LinearLayout.LayoutParams(0, dp(56f), genreWeight).apply { leftMargin = dp(8f) })
    }
    return row
}

/**
 * 눈에 띄는 기간 누적 안내 배너 — 연한 블루(#EEF4FF) 라운드 카드 + 정보 아이콘.
 *  제목: 수집 N일차 · 데이터 누적 중 (n/M일)
 *  본문: 아직 기간 데이터가 쌓이는 중이라 … Netflix 공식 Top 10 에서 바로 볼 수 있어요.
 *  원탭 버튼: Netflix 공식 보기 → OTT=Netflix · 장르=전체(1일이면 1주)로 즉시 전환.
 */
internal fun MainActivity.periodAccumBanner(result: RankResult): View {
    val p = palette()
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(p.bannerBg, 16f, 1f, p.bannerStroke)
        setPadding(dp(14f), dp(13f), dp(14f), dp(13f))
        tag = "period_banner"
    }
    val head = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val icon = TextView(this).apply {
        text = "i"
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(0xFFFFFFFF.toInt())
        typeface = boldTypeface()
        includeFontPadding = false
        background = circleDrawable(p.accent)
        tag = "period_banner_icon"
    }
    head.addView(icon, LinearLayout.LayoutParams(dp(20f), dp(20f)).apply { rightMargin = dp(7f) })
    head.addView(
        styledText(
            getString(R.string.period_banner_title, data.collectDay, result.samples, result.days),
            13.5f, p.accent, bold = true
        ).apply {
            setLineSpacing(0f, 1.1f)
            tag = "period_banner_title"
        },
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    box.addView(head, matchWrap())
    box.addView(
        styledText(getString(R.string.period_banner_body), 12.5f, p.textSecondary).apply {
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp(7f), 0, 0)
            tag = "period_banner_body"
        },
        matchWrap(),
    )
    val cta = pillButton(
        text = getString(R.string.period_banner_cta),
        textColor = p.onAccent,
        bg = p.accent,
        tag = "period_banner_cta",
        heightDp = 46f,
        radiusDp = 12f,
        sizeSp = 14f,
        hPadDp = 12f,
        rippleColor = 0x33FFFFFF,
    )
    cta.setOnClickListener { showNetflixOfficial() }
    box.addView(cta, LinearLayout.LayoutParams(MATCH, dp(46f)).apply { topMargin = dp(12f) })
    return box
}

/** 안내 카드(누적 중 · Netflix 공식 · 기준 안내) */
internal fun MainActivity.noteCard(text: String, tagName: String = "period_note", accent: Boolean = true): View {
    val p = palette()
    val tv = styledText(text, 12.5f, if (accent) p.accent else p.textSecondary, medium = true).apply {
        setLineSpacing(0f, 1.2f)
    }
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(if (accent) p.accentSoft else p.cardAlt, 14f)
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        this.tag = tagName
    }
    box.addView(tv, matchWrap())
    return box
}

/** 작품의 색상 썸네일 위에 포스터를 덮어쓴다. (테스트·오프라인에서는 색상 썸네일만 보인다) */
internal fun MainActivity.posterThumb(item: TitleItem, wDp: Float = 54f, hDp: Float = 78f, radiusDp: Float = 10f): View {
    val p = palette()
    val pair = posterColors(item.title)
    val frame = FrameLayout(this).apply {
        background = rounded(pair[0], radiusDp)
        clipToOutline = true
        tag = "poster_${item.id}"
    }
    val grad = View(this).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(pair[0], pair[1]),
        ).apply { cornerRadius = dp(radiusDp).toFloat() }
    }
    frame.addView(grad, FrameLayout.LayoutParams(MATCH, MATCH))
    val letter = styledText(item.title.trim().take(1).uppercase(Locale.getDefault()), hDp / 3.6f, 0xFFFFFFFF.toInt(), bold = true).apply {
        gravity = Gravity.CENTER
    }
    frame.addView(letter, FrameLayout.LayoutParams(MATCH, MATCH))
    val img = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        tag = "poster_image_${item.id}"
    }
    frame.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
    PosterLoader.load(item.poster, img)
    return frame
}

private val POSTER_PAIRS = listOf(
    intArrayOf(0xFF5B8DEF.toInt(), 0xFF2F5FD0.toInt()),
    intArrayOf(0xFF7C5CFC.toInt(), 0xFF4B2ED8.toInt()),
    intArrayOf(0xFFF26B8A.toInt(), 0xFFC93B63.toInt()),
    intArrayOf(0xFFF59E0B.toInt(), 0xFFD97706.toInt()),
    intArrayOf(0xFF10B981.toInt(), 0xFF0E8A63.toInt()),
    intArrayOf(0xFF0EA5E9.toInt(), 0xFF0369A1.toInt()),
    intArrayOf(0xFFEF4444.toInt(), 0xFFB91C1C.toInt()),
    intArrayOf(0xFF8B5CF6.toInt(), 0xFF5B21B6.toInt()),
    intArrayOf(0xFF14B8A6.toInt(), 0xFF0F766E.toInt()),
    intArrayOf(0xFFEC4899.toInt(), 0xFF9D174D.toInt()),
)

internal fun posterColors(title: String): IntArray {
    val h = abs(title.hashCode())
    return POSTER_PAIRS[h % POSTER_PAIRS.size]
}

internal fun parseHexColor(hex: String, fallback: Int = 0xFF1F6FEB.toInt()): Int = try {
    Color.parseColor(hex)
} catch (_: Throwable) {
    fallback
}

/** OTT 배지 — 플랫폼 고유 색 바탕에 흰 글씨. */
internal fun MainActivity.platformBadge(platformId: String, sizeSp: Float = 10f): TextView {
    val p = palette()
    val color = parseHexColor(RankEngine.platformColor(data, platformId), p.accent)
    val name = data.platforms.firstOrNull { it.id == platformId }?.name ?: platformId
    return TextView(this).apply {
        text = name
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(0xFFFFFFFF.toInt())
        typeface = boldTypeface()
        includeFontPadding = false
        gravity = Gravity.CENTER
        background = rounded(color, 6f)
        setPadding(dp(6f), dp(2.5f), dp(6f), dp(2.5f))
        tag = "badge_$platformId"
    }
}

internal fun MainActivity.deltaColor(item: TitleItem): Int {
    val p = palette()
    return when {
        item.source == TitleItem.SRC_NF -> p.textMuted
        item.isNew -> p.isNew
        item.delta == null -> p.textMuted
        item.delta > 0 -> p.up
        item.delta < 0 -> p.down
        else -> p.textMuted
    }
}

internal fun MainActivity.deltaText(item: TitleItem): String = RankEngine.deltaLabel(item)

internal fun formatCount(v: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(v)

/** 카드 한 장(둥근 흰 카드) */
internal fun MainActivity.cardBox(radiusDp: Float = 18f, padDp: Float = 14f, fill: Int? = null): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = rounded(fill ?: palette().card, radiusDp)
    setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
    clipToOutline = true
}

/** 형식(TV/영화)을 장르와 구분해 보여 주는 작은 회색 칩 — v1.0.3. */
internal fun MainActivity.formatChip(item: TitleItem, tagName: String? = null): TextView {
    val p = palette()
    return TextView(this).apply {
        text = getString(if (item.isMovie) R.string.type_movie else R.string.type_series)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setTextColor(p.textSecondary)
        typeface = boldTypeface()
        includeFontPadding = false
        background = rounded(p.chipBg, 6f)
        setPadding(dp(6f), dp(2.5f), dp(6f), dp(2.5f))
        if (tagName != null) tag = tagName
    }
}

/**
 * 메타 줄 — [형식 칩 TV/영화] + 연도 · 장르(선택).
 * 예: [TV] 2016 · 범죄  /  [영화] 2022 · 다큐멘터리 — 형식과 장르가 한눈에 구분된다.
 */
internal fun MainActivity.metaLine(item: TitleItem, textSizeSp: Float, includeGenre: Boolean, chipTag: String? = null): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(formatChip(item, chipTag))
    val parts = ArrayList<String>()
    if (item.year > 0) parts.add(item.year.toString())
    if (includeGenre) item.genres.firstOrNull()?.let { parts.add(getString(RankEngine.genreLabelRes(it))) }
    if (parts.isNotEmpty()) {
        row.addView(
            styledText(parts.joinToString(" · "), textSizeSp, p.textSecondary).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(5f) },
        )
    }
    return row
}

/**
 * 순위 숫자 슬롯(v1.0.4) — 세 자리 순위(`100`)도 두 줄로 접히거나 잘리지 않게
 * 40dp 폭 고정 슬롯 + 한 줄 고정 + 9~15sp 자동 축소로 표시한다. 1~3위는 32dp 메달 원형 그대로.
 */
internal fun MainActivity.rankNumberSlot(rank: Int, tagName: String): View {
    val p = palette()
    val medal = when (rank) {
        1 -> p.gold
        2 -> p.silver
        3 -> p.bronze
        else -> 0
    }
    val tv = TextView(this).apply {
        text = rank.toString()
        gravity = Gravity.CENTER
        includeFontPadding = false
        maxLines = 1
        setHorizontallyScrolling(false)
        if (medal != 0) {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(0xFFFFFFFF.toInt())
            typeface = boldTypeface()
            background = circleDrawable(medal)
        } else {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(p.textMuted)
            typeface = boldTypeface()
            // 한 줄 안에서 글자 크기를 9~15sp 로 자동 조절 — 글자 크기 설정이 커도 100 이 잘리지 않는다.
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, 9, 15, 1, TypedValue.COMPLEX_UNIT_SP)
        }
        tag = tagName
    }
    val slot = FrameLayout(this).apply { tag = "${tagName}_slot" }
    slot.addView(
        tv,
        FrameLayout.LayoutParams(
            if (medal != 0) dp(32f) else MATCH,
            if (medal != 0) dp(32f) else MATCH,
            Gravity.CENTER,
        ),
    )
    return slot
}

/** 순위 카드 한 줄. */
internal fun MainActivity.rankCard(item: TitleItem, tagName: String, onClick: (() -> Unit)? = null): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rippleBg(p.card, 18f, p.ripple, if (item.rank == 1) 1.5f else 0f, p.gold)
        setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        clipToOutline = true
        isClickable = onClick != null
        isFocusable = onClick != null
        this.tag = tagName
        if (onClick != null) setOnClickListener { onClick() }
    }
    // 순위 숫자 — 1~3위는 메달 색 원형 배지, 100 같은 세 자리도 한 줄로 들어가는 40dp 슬롯
    row.addView(
        rankNumberSlot(item.rank, "rank_num_${item.rank}"),
        LinearLayout.LayoutParams(dp(40f), dp(32f)).apply { gravity = Gravity.CENTER_VERTICAL },
    )
    row.addView(
        posterThumb(item, 52f, 74f, 10f),
        LinearLayout.LayoutParams(dp(52f), dp(74f)).apply { leftMargin = dp(8f) }
    )

    val mid = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12f), 0, 0, 0)
    }
    mid.addView(
        styledText(item.title, 15f, p.text, bold = true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.05f)
            tag = "title_${item.rank}"
        },
        matchWrap(),
    )
    mid.addView(
        metaLine(item, 11.5f, includeGenre = true, chipTag = "format_chip_${item.rank}"),
        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(3f) },
    )

    // OTT 배지 + 순위 변동
    val bottom = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(6f), 0, 0)
    }
    val badges = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val plats = item.platforms.take(2)
    if (plats.isEmpty()) {
        badges.addView(
            TextView(this).apply {
                text = getString(R.string.detail_no_platform)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(p.textSecondary)
                background = rounded(p.chipBg, 6f)
                setPadding(dp(6f), dp(2.5f), dp(6f), dp(2.5f))
                includeFontPadding = false
            }
        )
    } else {
        for ((i, pid) in plats.withIndex()) {
            badges.addView(
                platformBadge(pid),
                LinearLayout.LayoutParams(WRAP, WRAP).apply { if (i > 0) leftMargin = dp(4f) }
            )
        }
    }
    bottom.addView(badges, LinearLayout.LayoutParams(0, WRAP, 1f))

    val delta = TextView(this).apply {
        text = deltaText(item)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(deltaColor(item))
        typeface = boldTypeface()
        includeFontPadding = false
        tag = "delta_${item.rank}"
    }
    bottom.addView(delta)

    mid.addView(bottom, matchWrap())

    // 트렌드 지수 · Netflix 공식 수치
    val trendParts = ArrayList<String>()
    if (item.source == TitleItem.SRC_NF) {
        if (item.views > 0) trendParts.add("${getString(R.string.label_views)} ${formatCount(item.views)}")
        if (item.weeks > 0) trendParts.add(getString(R.string.label_weeks_top10, item.weeks))
    } else {
        if (item.score > 0) trendParts.add("${getString(R.string.label_trend_score)} ${item.score}")
    }
    if (trendParts.isNotEmpty()) {
        mid.addView(
            styledText(trendParts.joinToString(" · "), 11f, p.textMuted, medium = true).apply {
                setPadding(0, dp(5f), 0, 0)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            matchWrap(),
        )
    }
    row.addView(mid, LinearLayout.LayoutParams(0, WRAP, 1f))
    return row
}

/** 하단 시트 공통 껍데기: 어두운 배경(누르면 닫힘) + 아래에서 올라오는 둥근 카드. */
internal fun MainActivity.sheetShell(tagName: String, content: View, onScrim: () -> Unit = { dismissSheet() }): View {
    val p = palette()
    val overlay = FrameLayout(this).apply { this.tag = "sheet_overlay" }
    val scrim = View(this).apply {
        setBackgroundColor(0x99000000.toInt())
        isClickable = true
        tag = "sheet_scrim"
        setOnClickListener { onScrim() }
    }
    overlay.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
    val sheet = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(p.card, 24f)
        setPadding(dp(20f), dp(10f), dp(20f), dp(20f))
        clipToOutline = true
        this.tag = tagName
    }
    val handle = View(this).apply {
        background = rounded(p.divider, 3f)
    }
    sheet.addView(handle, LinearLayout.LayoutParams(dp(40f), dp(4f)).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        bottomMargin = dp(12f)
    })
    sheet.addView(content, matchWrap())
    overlay.addView(sheet, FrameLayout.LayoutParams(MATCH, WRAP).apply { gravity = Gravity.BOTTOM })
    return overlay
}
