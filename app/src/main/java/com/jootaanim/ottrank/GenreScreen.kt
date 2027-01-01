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
 * 3탭 — 장르 트렌드.
 * 선택한 국가·OTT·기간의 목록에서 장르 비중 막대 그래프와 장르별 Top 3 를 보여 준다.
 * (Netflix 공식 Top 10 에는 장르 정보가 없어, 그 조합에서는 JustWatch 장르 데이터를 쓴다.)
 */
internal fun MainActivity.buildGenreScreen(): View {
    val p = palette()
    val col = pageColumn("genre_screen")
    val c = data.countries.firstOrNull { it.code == country }
    val countryName = c?.let { "${it.flag()} ${it.displayName(isKo())}" } ?: country

    addBlock(
        col,
        sectionHeader(
            getString(R.string.tab_genre),
            getString(R.string.updated_at, data.updatedAtKst) + " · " + countryName
        ),
        bottomDp = 12f,
    )
    addBlock(col, periodChips(), bottomDp = 10f)
    addBlock(col, filterRow(showPlatform = true, showGenre = false), bottomDp = 12f)

    // 장르 정보가 있는 목록(JustWatch)을 바탕으로 계산
    val res0 = RankEngine.listFor(data, country, platform, RankEngine.GENRE_ALL, period)
    val res = if (res0.sourceKind == TitleItem.SRC_NF) {
        val meta = data.periodMeta[period]
        val base = data.periods[period]?.get(country)?.get(platform) ?: emptyList()
        RankResult(base, TitleItem.SRC_JW, meta?.partial ?: true, meta?.samples ?: 0, meta?.days ?: 0)
    } else res0

    // 장르 트렌드는 Netflix 공식 Top 10 에 장르 정보가 없어 JustWatch 누적 목록으로 계산하므로,
    // 그 목록이 아직 쌓이는 중이면(partial) 홈 탭과 같은 누적 안내 배너를 보여 준다.
    if (RankEngine.showAccumulatingBanner(period, res)) {
        addBlock(col, periodAccumBanner(res), bottomDp = 10f)
    }

    val items = res.items
    if (items.isEmpty()) {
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
            },
            matchWrap(),
        )
        addBlock(col, empty)
    } else {
        // v1.0.3 — 장르별 목록(byGenre 보강 포함) 기준: 장르마다 최소 100개(실제 제공 작품 한도 내)를 보여 준다.
        val genreItems = data.genres.map { g -> g.id to RankEngine.genreItems(data, country, platform, g.id, period) }
            .filter { it.second.isNotEmpty() }
        val counts: List<Pair<String, Int>> = if (genreItems.isNotEmpty()) {
            genreItems.map { it.first to it.second.size }
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        } else {
            RankEngine.genreCounts(items)
        }
        val itemsByGenre: Map<String, List<TitleItem>> = genreItems.toMap()

        // ── 장르별 작품 수 막대 ──
        val shareCard = cardBox(18f, 16f).apply { tag = "genre_share_card" }
        shareCard.addView(styledText(getString(R.string.genre_share_title), 16f, p.text, bold = true))
        val platName = RankEngine.platformName(data, platform, getString(R.string.filter_all))
        shareCard.addView(
            styledText(getString(R.string.genre_share_basis, platName, counts.size), 11.5f, p.textMuted).apply {
                setPadding(0, dp(4f), 0, dp(10f))
            },
            matchWrap(),
        )
        val maxCount = counts.maxOfOrNull { it.second } ?: 1
        for ((gid, count) in counts.take(12)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(5f), 0, dp(5f))
                tag = "genre_bar_$gid"
            }
            row.addView(
                styledText(getString(RankEngine.genreLabelRes(gid)), 12.5f, p.textSecondary, medium = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(dp(104f), WRAP),
            )
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = rounded(p.chipBg, 5f)
                clipToOutline = true
            }
            track.addView(View(this).apply { background = rounded(p.accent, 5f) }, LinearLayout.LayoutParams(0, dp(10f), count.toFloat()))
            if (maxCount - count > 0) {
                track.addView(View(this), LinearLayout.LayoutParams(0, dp(10f), (maxCount - count).toFloat()))
            }
            row.addView(
                track,
                LinearLayout.LayoutParams(0, dp(10f), 1f).apply { leftMargin = dp(8f); rightMargin = dp(8f) },
            )
            row.addView(
                styledText(count.toString(), 12f, p.text, bold = true).apply {
                    gravity = Gravity.END
                    width = dp(22f)
                },
                LinearLayout.LayoutParams(dp(24f), WRAP),
            )
            shareCard.addView(row, matchWrap())
        }
        addBlock(col, shareCard, bottomDp = 14f)

        // ── 장르별 인기 Top 3 ──
        addBlock(
            col,
            styledText(getString(R.string.genre_top_title), 16f, p.text, bold = true).apply {
                setPadding(dp(2f), dp(4f), dp(2f), dp(10f))
                tag = "genre_top_header"
            },
        )
        for ((gid, count) in counts.take(12)) {
            val gCard = cardBox(18f, 14f).apply { tag = "genre_card_$gid" }
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2f), 0, dp(2f), dp(6f))
            }
            head.addView(
                styledText(getString(RankEngine.genreLabelRes(gid)), 15f, p.text, bold = true),
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
            head.addView(
                styledText(getString(R.string.genre_titles_count, count), 11.5f, p.textMuted, medium = true),
            )
            gCard.addView(head, matchWrap())

            val top3 = (itemsByGenre[gid] ?: items.filter { it.genres.contains(gid) }).take(3)
            for ((idx, item) in top3.withIndex()) {
                val rowRank = idx + 1
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4f), dp(8f), dp(4f), dp(2f))
                    isClickable = true
                    isFocusable = true
                    tag = "genre_item_${gid}_$rowRank"
                    setOnClickListener { showDetail(item) }
                }
                val medal = when (rowRank) {
                    1 -> p.gold
                    2 -> p.silver
                    else -> p.bronze
                }
                val num = TextView(this).apply {
                    text = rowRank.toString()
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(0xFFFFFFFF.toInt())
                    typeface = boldTypeface()
                    background = circleDrawable(medal)
                }
                row.addView(num, LinearLayout.LayoutParams(dp(22f), dp(22f)))
                row.addView(
                    styledText(item.title, 13.5f, p.text, medium = true).apply {
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(8f) },
                )
                row.addView(
                    styledText(deltaText(item), 11.5f, deltaColor(item), bold = true).apply {
                        setPadding(dp(6f), 0, dp(4f), 0)
                    },
                )
                gCard.addView(row, matchWrap())
            }
            addBlock(col, gCard, bottomDp = 10f)
        }
    }

    addBlock(
        col,
        styledText(getString(R.string.note_basis), 11.5f, p.textMuted).apply {
            setLineSpacing(0f, 1.25f)
            setPadding(dp(2f), dp(4f), dp(2f), 0)
        },
        topDp = 4f,
    )
    return col
}
