package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.RANK_PAGE_SIZE
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 1탭 — 실시간 순위(홈).
 * 상단: 앱 제목 · 마지막 업데이트 · 갱신 버튼 · 문의 버튼
 * 프로그램명 검색창 → 기간 칩 한 줄 + 국가/OTT/장르 필터 + (검색 결과 또는 순위 카드 목록) + 기준 안내.
 */
internal fun MainActivity.buildRankScreen(): View {
    val p = palette()
    val col = pageColumn("rank_screen")

    // ── 헤더 ──
    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        tag = "rank_header"
    }
    val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    titleCol.addView(
        styledText(getString(R.string.app_name), 21f, p.text, bold = true).apply { tag = "app_title" },
        matchWrap(),
    )
    titleCol.addView(
        styledText(getString(R.string.header_sub), 12f, p.textSecondary).apply {
            setPadding(0, dp(3f), 0, 0)
        },
        matchWrap(),
    )
    titleCol.addView(
        styledText(
            getString(R.string.updated_at, data.updatedAtKst) + " · " +
                getString(R.string.collect_day, data.collectDay),
            11f, p.textMuted, medium = true
        ).apply {
            setPadding(0, dp(3f), 0, 0)
            tag = "updated_line"
        },
        matchWrap(),
    )
    header.addView(titleCol, LinearLayout.LayoutParams(0, WRAP, 1f))

    val refresh = TextView(this).apply {
        text = if (loading) getString(R.string.refreshing) else getString(R.string.btn_refresh)
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        setTextColor(p.accent)
        typeface = boldTypeface()
        includeFontPadding = false
        background = rippleBg(p.accentSoft, 20f, p.ripple)
        isClickable = true
        isFocusable = true
        minimumHeight = dp(40f)
        minimumWidth = dp(52f)
        setPadding(dp(12f), 0, dp(12f), 0)
        isEnabled = !loading
        tag = "btn_refresh"
        setOnClickListener { refresh() }
    }
    refreshButton = refresh
    header.addView(
        refresh,
        LinearLayout.LayoutParams(WRAP, dp(40f)).apply { rightMargin = dp(6f) }
    )

    val infoBtn = TextView(this).apply {
        text = "i"
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setTextColor(p.accent)
        typeface = boldTypeface()
        includeFontPadding = false
        background = rippleBg(p.accentSoft, 20f, p.ripple)
        isClickable = true
        isFocusable = true
        minimumHeight = dp(40f)
        minimumWidth = dp(40f)
        tag = "btn_contact"
        setOnClickListener { showInfoDialog() }
    }
    header.addView(infoBtn, LinearLayout.LayoutParams(dp(40f), dp(40f)))
    addBlock(col, header, bottomDp = 12f)

    // ── 프로그램명 검색창 (v1.0.2) ──
    addBlock(col, searchBar(), bottomDp = 10f)

    // ── 기간 칩 · 필터 바 (검색 중에는 접어 검색 결과가 키보드 위에서도 넓게 보이게 한다) ──
    val controls = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "browse_controls"
    }
    addBlock(controls, periodChips(), bottomDp = 10f)
    addBlock(controls, filterRow(showPlatform = true, showGenre = true), bottomDp = 12f)
    browseControlsView = controls
    addBlock(col, controls)

    // ── 본문(검색 중이면 검색 결과, 아니면 기존 순위 목록 + 배너) ──
    val host = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "rank_body_host"
    }
    rankBodyHost = host
    addBlock(col, host)
    buildRankBody(host)
    updateSearchChrome()
    return col
}

// ───────────────────────── 검색창 ─────────────────────────

internal fun MainActivity.searchBar(): View {
    val p = palette()
    val bar = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rippleBg(p.card, 16f, p.ripple, 1.2f, p.divider)
        setPadding(dp(13f), 0, dp(8f), 0)
        minimumHeight = dp(52f)
        tag = "search_bar"
    }
    val icon = ImageView(this).apply {
        setImageResource(R.drawable.ic_search)
        setColorFilter(p.textMuted)
        contentDescription = getString(R.string.search_icon_desc)
        tag = "search_icon"
    }
    bar.addView(icon, LinearLayout.LayoutParams(dp(20f), dp(20f)).apply { rightMargin = dp(9f) })

    val input = EditText(this).apply {
        hint = getString(R.string.search_placeholder)
        setHintTextColor(p.textMuted)
        setTextColor(p.text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = mediumTypeface()
        includeFontPadding = false
        isSingleLine = true
        inputType = android.text.InputType.TYPE_CLASS_TEXT
        imeOptions = EditorInfo.IME_ACTION_SEARCH
        setBackgroundColor(0x00000000)
        setPadding(0, 0, 0, 0)
        minimumHeight = dp(48f)
        tag = "search_input"
        setText(searchQuery)
        setSelection(text.length)
    }
    input.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            onSearchTextChanged(s?.toString() ?: "")
        }
    })
    searchInput = input
    bar.addView(input, LinearLayout.LayoutParams(0, WRAP, 1f))

    val clear = TextView(this).apply {
        text = "×"
        contentDescription = getString(R.string.search_clear)
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setTextColor(p.textSecondary)
        typeface = boldTypeface()
        includeFontPadding = false
        background = rippleBg(p.chipBg, 16f, p.ripple)
        isClickable = true
        isFocusable = true
        minimumWidth = dp(34f)
        minimumHeight = dp(34f)
        tag = "search_clear"
        visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
        setOnClickListener { clearSearch() }
    }
    searchClearButton = clear
    bar.addView(
        clear,
        LinearLayout.LayoutParams(dp(34f), dp(34f)).apply { leftMargin = dp(6f) }
    )
    return bar
}

// ───────────────────────── 본문 (검색 결과 / 순위 목록) ─────────────────────────

internal fun MainActivity.buildRankBody(host: LinearLayout) {
    val p = palette()
    val query = searchQuery.trim()
    if (query.isNotEmpty()) {
        buildSearchBody(host, query)
        return
    }

    // ── 기존 순위 목록 ──
    val result = RankEngine.listFor(data, country, platform, genre, period)

    if (result.sourceKind == TitleItem.SRC_NF) {
        val week = data.netflix?.latestWeek ?: ""
        addBlock(
            host,
            noteCard(getString(R.string.note_netflix_week, week), tagName = "period_note"),
            bottomDp = 10f,
        )
    } else if (RankEngine.showAccumulatingBanner(period, result)) {
        addBlock(
            host,
            periodAccumBanner(result),
            bottomDp = 10f,
        )
    }

    // 목록 머리: TOP N · 출처
    val listHead = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2f), 0, dp(2f), dp(8f))
    }
    listHead.addView(
        styledText("TOP ${result.items.size}", 12f, p.textMuted, bold = true).apply { tag = "list_heading" },
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    listHead.addView(
        styledText(
            getString(if (result.sourceKind == TitleItem.SRC_NF) R.string.source_netflix else R.string.source_justwatch),
            11f, p.textMuted, medium = true
        ).apply { tag = "list_source" },
    )
    addBlock(host, listHead)

    if (result.items.isEmpty()) {
        val empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16f), dp(44f), dp(16f), dp(44f))
            tag = "empty_state"
        }
        empty.addView(styledText(getString(R.string.empty_title), 16f, p.text, bold = true))
        empty.addView(
            styledText(getString(R.string.empty_body), 13f, p.textSecondary).apply {
                setPadding(0, dp(6f), 0, 0)
                gravity = Gravity.CENTER_HORIZONTAL
            },
            matchWrap(),
        )
        addBlock(host, empty, bottomDp = 8f)
    } else {
        // v1.0.3 — TOP 100 수집에 맞춰 처음 30개를 보여 주고, '더 보기'로 30개씩 펼쳐 100개까지 본다.
        val listKey = "$country|$platform|$genre|$period"
        if (listKey != rankListKey) {
            rankListKey = listKey
            rankVisibleCount = RANK_PAGE_SIZE
        }
        val total = result.items.size
        val shown = minOf(rankVisibleCount, total)
        for (item in result.items.take(shown)) {
            val view = rankCard(item, "rank_card_${item.rank}") { showDetail(item) }
            addBlock(host, view, bottomDp = 10f)
        }
        if (shown < total) {
            val more = TextView(this).apply {
                text = getString(R.string.load_more, shown, total)
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(p.accent)
                typeface = boldTypeface()
                includeFontPadding = false
                background = rippleBg(p.accentSoft, 14f, p.ripple)
                isClickable = true
                isFocusable = true
                minimumHeight = dp(46f)
                tag = "load_more"
                setOnClickListener {
                    rankVisibleCount = minOf(shown + RANK_PAGE_SIZE, total)
                    renderRankBody()
                }
            }
            addBlock(host, more, bottomDp = 10f)
        }
    }

    addBlock(
        host,
        styledText(getString(R.string.note_basis), 11.5f, p.textMuted).apply {
            setLineSpacing(0f, 1.25f)
            setPadding(dp(2f), dp(4f), dp(2f), 0)
            tag = "basis_note"
        },
        topDp = 4f,
    )
}

/** 검색 결과 — 필터(기간/OTT/장르)와 무관하게 선택 국가 전체(JustWatch 현재·누적 + Netflix 공식 Top 10)에서 찾는다. */
private fun MainActivity.buildSearchBody(host: LinearLayout, query: String) {
    val p = palette()
    val results = RankEngine.searchTitles(data, country, query)

    // 결과 건수 — 작게 표시
    addBlock(
        host,
        styledText(getString(R.string.search_results_count, results.size), 12f, p.textMuted, bold = true)
            .apply {
                setPadding(dp(2f), 0, dp(2f), dp(8f))
                tag = "search_results_count"
            },
    )

    if (results.isEmpty()) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(p.card, 18f)
            setPadding(dp(20f), dp(34f), dp(20f), dp(26f))
            tag = "search_empty_state"
        }
        box.addView(
            styledText(getString(R.string.search_empty_title, query), 16f, p.text, bold = true).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                tag = "search_empty_title"
            },
            matchWrap(),
        )
        box.addView(
            styledText(getString(R.string.search_empty_body), 13f, p.textSecondary).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(7f), 0, 0)
                tag = "search_empty_body"
            },
            matchWrap(),
        )
        val clearBtn = pillButton(
            text = getString(R.string.search_clear),
            textColor = p.accent,
            bg = p.accentSoft,
            tag = "search_empty_clear",
            heightDp = 48f,
            radiusDp = 14f,
            sizeSp = 14.5f,
            hPadDp = 16f,
            rippleColor = p.ripple,
        )
        clearBtn.setOnClickListener { clearSearch() }
        box.addView(clearBtn, LinearLayout.LayoutParams(MATCH, dp(48f)).apply { topMargin = dp(16f) })
        addBlock(host, box)
    } else {
        for ((idx, item) in results.withIndex()) {
            addBlock(
                host,
                searchResultCard(item, idx) { showDetail(item) },
                bottomDp = 10f,
            )
        }
    }
}

/**
 * 검색 결과 카드 — 포스터 · 제목 · 최고 순위/출처 · 모든 OTT 배지를 보여 주고 누르면 작품 상세가 열린다.
 */
internal fun MainActivity.searchResultCard(item: TitleItem, index: Int, onClick: (() -> Unit)? = null): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rippleBg(p.card, 18f, p.ripple)
        setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        clipToOutline = true
        isClickable = onClick != null
        isFocusable = onClick != null
        tag = "search_result_card_$index"
        if (onClick != null) setOnClickListener { onClick() }
    }
    val medal = when (item.rank) {
        1 -> p.gold
        2 -> p.silver
        3 -> p.bronze
        else -> 0
    }
    val rankView = TextView(this).apply {
        text = item.rank.toString()
        gravity = Gravity.CENTER
        includeFontPadding = false
        if (medal != 0) {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(0xFFFFFFFF.toInt())
            typeface = boldTypeface()
            background = circleDrawable(medal)
        } else {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(p.textMuted)
            typeface = boldTypeface()
        }
        tag = "search_rank_num_$index"
    }
    row.addView(rankView, LinearLayout.LayoutParams(dp(32f), dp(32f)).apply { gravity = Gravity.CENTER_VERTICAL })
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
            tag = "search_title_$index"
        },
        matchWrap(),
    )
    mid.addView(
        metaLine(item, 11.5f, includeGenre = true, chipTag = "search_format_chip_$index"),
        matchWrap().apply { topMargin = dp(3f) },
    )

    // 모든 OTT 배지 — 좋아하는 작품이 어느 OTT에든 있으면 검색되므로 등장한 OTT 전부를 보여 준다.
    val badgeFlow = FlowLayout(this, 4f, 4f).apply {
        setPadding(0, dp(6f), 0, 0)
        tag = "search_platforms_$index"
    }
    if (item.platforms.isEmpty()) {
        badgeFlow.addView(
            TextView(this).apply {
                text = getString(R.string.detail_no_platform)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(p.textSecondary)
                includeFontPadding = false
                background = rounded(p.chipBg, 6f)
                setPadding(dp(6f), dp(2.5f), dp(6f), dp(2.5f))
            }
        )
    } else {
        for (pid in item.platforms) {
            badgeFlow.addView(platformBadge(pid))
        }
    }
    mid.addView(badgeFlow, matchWrap())

    // 최고 순위 · 출처
    val infoRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(7f), 0, 0)
    }
    infoRow.addView(
        styledText(getString(R.string.search_best_rank, item.rank), 11f, p.accent, bold = true).apply {
            tag = "search_best_rank_$index"
        },
    )
    infoRow.addView(
        styledText(" · ", 11f, p.textMuted, medium = true),
    )
    infoRow.addView(
        styledText(
            getString(if (item.source == TitleItem.SRC_NF) R.string.source_netflix else R.string.source_justwatch),
            11f, p.textMuted, medium = true
        ).apply { tag = "search_source_$index" },
    )
    mid.addView(infoRow, matchWrap())

    row.addView(mid, LinearLayout.LayoutParams(0, WRAP, 1f))
    return row
}
