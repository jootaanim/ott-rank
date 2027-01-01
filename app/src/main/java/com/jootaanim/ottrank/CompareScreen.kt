package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 2탭 — OTT 비교.
 * ① 선택한 국가에서 OTT별 1~3위 하이라이트 카드
 * ② 국가별 1위 비교(각 나라의 전체 1위 + OTT별 1위)
 */
internal fun MainActivity.buildCompareScreen(): View {
    val p = palette()
    val col = pageColumn("compare_screen")
    val c = data.countries.firstOrNull { it.code == country }
    val countryName = c?.let { "${it.flag()} ${it.displayName(isKo())}" } ?: country

    addBlock(
        col,
        sectionHeader(
            getString(R.string.tab_compare),
            getString(R.string.updated_at, data.updatedAtKst) + " · " + countryName
        ),
        bottomDp = 12f,
    )
    addBlock(col, filterRow(showPlatform = false, showGenre = false), bottomDp = 16f)

    // ── ① OTT별 1~3위 ──
    addBlock(col, styledText(getString(R.string.compare_platform_title), 16f, p.text, bold = true).apply {
        setPadding(dp(2f), 0, dp(2f), dp(10f))
        tag = "compare_platform_header"
    })

    val byPlatform = RankEngine.topByPlatform(data, country)
    if (byPlatform.isEmpty()) {
        addBlock(col, noteCard(getString(R.string.compare_no_data), tagName = "compare_empty", accent = false), bottomDp = 16f)
    }
    for ((plat, list) in byPlatform) {
        val card = cardBox(18f, 14f).apply { tag = "compare_platform_${plat.id}" }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2f), 0, dp(2f), dp(10f))
        }
        head.addView(platformBadge(plat.id, 11.5f))
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(styledText("TOP 3", 11f, p.textMuted, bold = true))
        card.addView(head, matchWrap())

        val top = list.take(3)
        if (top.isNotEmpty()) {
            val first = top[0]
            val firstRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rippleBg(p.cardAlt, 14f, p.ripple)
                setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
                isClickable = true
                isFocusable = true
                tag = "compare_top_${plat.id}_1"
                setOnClickListener { showDetail(first) }
            }
            firstRow.addView(
                posterThumb(first, 44f, 62f, 9f),
                LinearLayout.LayoutParams(dp(44f), dp(62f))
            )
            val fmid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10f), 0, 0, 0)
            }
            fmid.addView(
                styledText("1  ${first.title}", 14.5f, p.text, bold = true).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                },
                matchWrap(),
            )
            val fmeta = ArrayList<String>()
            if (first.year > 0) fmeta.add(first.year.toString())
            fmeta.add(getString(if (first.isMovie) R.string.type_movie else R.string.type_series))
            first.genres.firstOrNull()?.let { fmeta.add(getString(RankEngine.genreLabelRes(it))) }
            fmid.addView(
                styledText(fmeta.joinToString(" · "), 11.5f, p.textSecondary).apply { setPadding(0, dp(3f), 0, 0) },
                matchWrap(),
            )
            firstRow.addView(fmid, LinearLayout.LayoutParams(0, WRAP, 1f))
            firstRow.addView(
                styledText(deltaText(first), 12f, deltaColor(first), bold = true),
            )
            card.addView(firstRow, matchWrap())
        }
        for ((i, item) in top.drop(1).withIndex()) {
            val rank = i + 2
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6f), dp(10f), dp(6f), dp(2f))
                isClickable = true
                isFocusable = true
                tag = "compare_top_${plat.id}_$rank"
                setOnClickListener { showDetail(item) }
            }
            row.addView(
                styledText("$rank", 13f, p.textMuted, bold = true).apply {
                    gravity = Gravity.CENTER
                    width = dp(24f)
                },
                LinearLayout.LayoutParams(dp(26f), WRAP),
            )
            row.addView(
                styledText(item.title, 13.5f, p.text, medium = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(4f) },
            )
            row.addView(
                styledText(deltaText(item), 11.5f, deltaColor(item), bold = true).apply {
                    setPadding(dp(8f), 0, dp(4f), 0)
                },
            )
            card.addView(row, matchWrap())
        }
        addBlock(col, card, bottomDp = 10f)
    }

    // ── ② 국가별 1위 비교 ──
    addBlock(
        col,
        styledText(getString(R.string.compare_country_title), 16f, p.text, bold = true).apply {
            setPadding(dp(2f), dp(12f), dp(2f), dp(10f))
            tag = "compare_country_header"
        },
    )
    for (cc in data.countries) {
        val card = cardBox(18f, 14f).apply {
            isClickable = true
            isFocusable = true
            tag = "compare_country_${cc.code}"
            background = rippleBg(if (cc.code == country) p.accentSoft else p.card, 18f, p.ripple)
            setOnClickListener { selectCountry(cc.code) }
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(
            styledText("${cc.flag()} ${cc.displayName(isKo())}", 14.5f, p.text, bold = true),
            LinearLayout.LayoutParams(0, WRAP, 1f),
        )
        head.addView(styledText(cc.code, 11f, p.textMuted, bold = true))
        card.addView(head, matchWrap())

        val overall = data.current[cc.code]?.get(RankEngine.PLATFORM_ALL)?.firstOrNull()
        if (overall != null) {
            val firstRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10f), 0, dp(4f))
            }
            val medal = TextView(this).apply {
                text = "1"
                gravity = Gravity.CENTER
                includeFontPadding = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(0xFFFFFFFF.toInt())
                typeface = boldTypeface()
                background = circleDrawable(p.gold)
            }
            firstRow.addView(medal, LinearLayout.LayoutParams(dp(24f), dp(24f)))
            firstRow.addView(
                styledText(overall.title, 14.5f, p.text, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(8f), 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
            card.addView(firstRow, matchWrap())
        }

        // OTT별 1위 칩
        val flow = FlowLayout(this, 6f, 6f).apply {
            setPadding(0, dp(6f), 0, 0)
            tag = "compare_chips_${cc.code}"
        }
        for (p2 in data.platforms) {
            if (p2.id == RankEngine.PLATFORM_ALL) continue
            val first = data.current[cc.code]?.get(p2.id)?.firstOrNull() ?: continue
            val chip = TextView(this).apply {
                text = "${p2.name} · ${first.title}"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(p.textSecondary)
                includeFontPadding = false
                background = rounded(p.chipBg, 10f)
                setPadding(dp(8f), dp(5f), dp(8f), dp(5f))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            flow.addView(chip)
        }
        card.addView(flow, matchWrap())
        addBlock(col, card, bottomDp = 10f)
    }
    return col
}
