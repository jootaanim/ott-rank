package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** 작품 상세 · 필터 선택(국가/OTT/장르) 하단 시트. */

internal fun MainActivity.openFilterSheet(kind: String) {
    sheetKind = "filter_$kind"
    sheetItem = null
    render()
}

internal fun MainActivity.showDetail(item: TitleItem) {
    sheetKind = "detail"
    sheetItem = item
    render()
}

internal fun MainActivity.dismissSheet() {
    if (sheetKind == null) return
    sheetKind = null
    sheetItem = null
    render()
}

internal fun MainActivity.buildSheetOverlay(kind: String): View {
    return when {
        kind == "detail" -> buildDetailSheet()
        kind.startsWith("filter_") -> buildFilterSheet(kind.removePrefix("filter_"))
        else -> sheetShell("sheet_unknown", View(this))
    }
}

// ───────────────────────── 작품 상세 ─────────────────────────

private fun MainActivity.buildDetailSheet(): View {
    val p = palette()
    val raw = sheetItem
    if (raw == null) {
        val empty = styledText(getString(R.string.empty_title), 14f, p.textSecondary)
        return sheetShell("detail_sheet", empty)
    }
    val item = RankEngine.enrich(data, country, raw)
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "detail_sheet_content"
    }

    val top = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }
    top.addView(
        posterThumb(item, 88f, 124f, 14f),
        LinearLayout.LayoutParams(dp(88f), dp(124f)),
    )
    val info = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14f), 0, 0, 0)
    }
    info.addView(
        styledText(getString(R.string.detail_title), 11f, p.textMuted, bold = true).apply {
            setPadding(0, 0, 0, dp(4f))
        },
    )
    info.addView(
        styledText(item.title, 18f, p.text, bold = true).apply {
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.05f)
            tag = "detail_title"
        },
        matchWrap(),
    )
    val meta = ArrayList<String>()
    if (item.year > 0) meta.add(item.year.toString())
    meta.add(getString(if (item.isMovie) R.string.type_movie else R.string.type_series))
    info.addView(
        styledText(meta.joinToString(" · "), 12.5f, p.textSecondary).apply {
            setPadding(0, dp(5f), 0, 0)
        },
        matchWrap(),
    )
    val rankRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8f), 0, 0)
    }
    rankRow.addView(
        styledText(getString(R.string.detail_rank_value, item.rank), 13f, p.accent, bold = true).apply {
            background = rounded(p.accentSoft, 8f)
            setPadding(dp(8f), dp(3f), dp(8f), dp(3f))
            includeFontPadding = false
            tag = "detail_rank"
        },
    )
    rankRow.addView(
        styledText(deltaText(item), 13f, deltaColor(item), bold = true).apply {
            setPadding(dp(8f), 0, 0, 0)
            tag = "detail_delta"
        },
    )
    info.addView(rankRow, matchWrap())
    val stats = ArrayList<String>()
    if (item.score > 0) stats.add("${getString(R.string.label_trend_score)} ${item.score}")
    if (item.views > 0) stats.add("${getString(R.string.label_views)} ${formatCount(item.views)}")
    if (item.hours > 0) stats.add("${getString(R.string.label_hours)} ${formatCount(item.hours)}")
    if (item.weeks > 0) stats.add(getString(R.string.label_weeks_top10, item.weeks))
    if (stats.isNotEmpty()) {
        info.addView(
            styledText(stats.joinToString("\n"), 12f, p.textSecondary, medium = true).apply {
                setPadding(0, dp(8f), 0, 0)
                setLineSpacing(dp(2f).toFloat(), 1.15f)
            },
            matchWrap(),
        )
    }
    top.addView(info, LinearLayout.LayoutParams(0, WRAP, 1f))
    col.addView(top, matchWrap())

    // 장르
    if (item.genres.isNotEmpty()) {
        col.addView(
            styledText(getString(R.string.detail_genres), 11.5f, p.textMuted, bold = true).apply {
                setPadding(0, dp(14f), 0, dp(6f))
            },
        )
        val flow = FlowLayout(this, 6f, 6f).apply { tag = "detail_genres" }
        for (g in item.genres) {
            flow.addView(
                TextView(this).apply {
                    text = getString(RankEngine.genreLabelRes(g))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(p.textSecondary)
                    includeFontPadding = false
                    background = rounded(p.chipBg, 10f)
                    setPadding(dp(9f), dp(5f), dp(9f), dp(5f))
                }
            )
        }
        col.addView(flow, matchWrap())
    }

    // 제공 OTT
    col.addView(
        styledText(getString(R.string.detail_platforms), 11.5f, p.textMuted, bold = true).apply {
            setPadding(0, dp(12f), 0, dp(6f))
        },
    )
    val platFlow = FlowLayout(this, 6f, 6f).apply { tag = "detail_platforms" }
    if (item.platforms.isEmpty()) {
        platFlow.addView(
            TextView(this).apply {
                text = getString(R.string.detail_no_platform)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(p.textSecondary)
                includeFontPadding = false
                background = rounded(p.chipBg, 8f)
                setPadding(dp(9f), dp(5f), dp(9f), dp(5f))
            }
        )
    } else {
        for (pid in item.platforms) {
            platFlow.addView(platformBadge(pid, 11.5f))
        }
    }
    col.addView(platFlow, matchWrap())

    // 줄거리
    if (item.desc.isNotBlank()) {
        col.addView(
            styledText(item.desc, 13f, p.textSecondary).apply {
                setLineSpacing(0f, 1.3f)
                setPadding(0, dp(14f), 0, 0)
                tag = "detail_desc"
            },
            matchWrap(),
        )
    }

    // 출처
    val sourceText = if (item.source == TitleItem.SRC_NF) {
        getString(R.string.source_netflix) + " · " + getString(R.string.note_netflix_week, data.netflix?.latestWeek ?: "")
    } else {
        getString(R.string.source_justwatch)
    }
    col.addView(
        styledText("${getString(R.string.label_source)} · $sourceText", 11f, p.textMuted).apply {
            setPadding(0, dp(14f), 0, 0)
            tag = "detail_source"
        },
        matchWrap(),
    )

    val close = pillButton(
        text = getString(R.string.btn_close),
        textColor = p.accent,
        bg = p.accentSoft,
        tag = "detail_close",
        heightDp = 52f,
        radiusDp = 14f,
        sizeSp = 15f,
        hPadDp = 10f,
        rippleColor = p.ripple,
    )
    close.setOnClickListener { dismissSheet() }
    col.addView(close, LinearLayout.LayoutParams(MATCH, dp(52f)).apply { topMargin = dp(16f) })

    return sheetShell("detail_sheet", col)
}

// ───────────────────────── 필터 선택 ─────────────────────────

private fun MainActivity.buildFilterSheet(kind: String): View {
    val p = palette()
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    val titleRes: Int
    val tagPrefix: String
    val options: List<Triple<String, String, Boolean>>  // id, label, selected
    when (kind) {
        "country" -> {
            titleRes = R.string.filter_sheet_title_country
            tagPrefix = "opt_country_"
            options = data.countries.map { c ->
                Triple(c.code, "${c.flag()} ${c.displayName(isKo())}", c.code == country)
            }
        }
        "platform" -> {
            titleRes = R.string.filter_sheet_title_platform
            tagPrefix = "opt_platform_"
            options = RankEngine.availablePlatforms(data, country).map { pl ->
                val label = if (pl.id == RankEngine.PLATFORM_ALL) getString(R.string.filter_all) else pl.name
                Triple(pl.id, label, pl.id == platform)
            }
        }
        else -> {
            titleRes = R.string.filter_sheet_title_genre
            tagPrefix = "opt_genre_"
            options = RankEngine.genreOptions(data).map { g ->
                Triple(g, getString(RankEngine.genreLabelRes(g)), g == genre)
            }
        }
    }
    val sheetTag = "filter_${kind}_sheet"

    col.addView(
        styledText(getString(titleRes), 17f, p.text, bold = true).apply {
            setPadding(dp(2f), 0, dp(2f), dp(10f))
            tag = "${sheetTag}_title"
        },
    )

    val list = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "${sheetTag}_list"
    }
    for ((id, label, selected) in options) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rippleBg(if (selected) p.accentSoft else 0x00000000, 14f, p.ripple)
            minimumHeight = dp(48f)
            setPadding(dp(12f), 0, dp(12f), 0)
            isClickable = true
            isFocusable = true
            this.tag = "$tagPrefix$id"
            this.isSelected = selected
            setOnClickListener {
                when (kind) {
                    "country" -> selectCountry(id)
                    "platform" -> selectPlatform(id)
                    else -> selectGenre(id)
                }
            }
        }
        row.addView(
            styledText(label, 15f, if (selected) p.accent else p.text, bold = selected).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, WRAP, 1f),
        )
        if (selected) {
            row.addView(styledText("✓", 16f, p.accent, bold = true))
        }
        list.addView(row, LinearLayout.LayoutParams(MATCH, dp(48f)).apply { bottomMargin = dp(2f) })
    }

    val scroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        tag = "${sheetTag}_scroll"
    }
    scroll.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    col.addView(scroll, LinearLayout.LayoutParams(MATCH, dp(400f)))

    return sheetShell(sheetTag, col)
}
