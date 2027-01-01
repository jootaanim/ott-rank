package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 1탭 — 실시간 순위(홈).
 * 상단: 앱 제목 · 마지막 업데이트 · 갱신 버튼 · 문의 버튼
 * 기간 칩 한 줄 + 국가/OTT/장르 필터 + 순위 카드 목록 + 기준 안내.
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
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f)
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
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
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
    addBlock(col, header, bottomDp = 14f)

    // ── 기간 칩 ──
    addBlock(col, periodChips(), bottomDp = 10f)

    // ── 필터 바 ──
    addBlock(col, filterRow(showPlatform = true, showGenre = true), bottomDp = 12f)

    // ── 목록 ──
    val result = RankEngine.listFor(data, country, platform, genre, period)

    if (result.sourceKind == TitleItem.SRC_NF) {
        val week = data.netflix?.latestWeek ?: ""
        addBlock(
            col,
            noteCard(getString(R.string.note_netflix_week, week), tagName = "period_note"),
            bottomDp = 10f,
        )
    } else if (period != RankEngine.P_NOW && result.partial) {
        addBlock(
            col,
            noteCard(
                getString(R.string.note_partial, data.collectDay, result.samples, result.days),
                tagName = "period_note",
            ),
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
        styledText("TOP ${result.items.size}", 12f, p.textMuted, bold = true),
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    listHead.addView(
        styledText(
            getString(if (result.sourceKind == TitleItem.SRC_NF) R.string.source_netflix else R.string.source_justwatch),
            11f, p.textMuted, medium = true
        ).apply { tag = "list_source" },
    )
    addBlock(col, listHead)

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
        addBlock(col, empty, bottomDp = 8f)
    } else {
        val limit = 30
        for (item in result.items.take(limit)) {
            val view = rankCard(item, "rank_card_${item.rank}") { showDetail(item) }
            addBlock(col, view, bottomDp = 10f)
        }
    }

    addBlock(
        col,
        styledText(getString(R.string.note_basis), 11.5f, p.textMuted).apply {
            setLineSpacing(0f, 1.25f)
            setPadding(dp(2f), dp(4f), dp(2f), 0)
            tag = "basis_note"
        },
        topDp = 4f,
    )
    return col
}
