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
 * v1.0.7 — 연도별 과거 순위 조회 UI.
 *
 *  - [periodAndYearRow]  : 기간 칩 줄(왼쪽, 가로 스크롤) + 컴팩트 `연도 ▾` 드롭다운 버튼(오른쪽 끝) — 같은 한 줄(추가 행 없음).
 *  - [yearDropdownButton]: 닫힌 상태 `연도 ▾` / 연도를 고르면 `2027년 ▾`(강조).
 *  - [yearDropdownPanel] : 버튼을 누르면 아래로 펼쳐지는 선택 목록 — `현재 (실시간·기간)` + 아카이브 연도(내림차순).
 *  - [buildArchiveBody]  : 선택한 해의 연간 누적 순위 — `2027년 연간 누적 순위 · 2일 기록` 부제 + TOP 100 목록.
 */

/** 기간 칩 줄과 연도 드롭다운 버튼을 한 줄에 나란히 둔다. */
internal fun MainActivity.periodAndYearRow(): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        tag = "period_year_row"
    }
    row.addView(periodChips(), LinearLayout.LayoutParams(0, WRAP, 1f))
    row.addView(
        yearDropdownButton(),
        LinearLayout.LayoutParams(WRAP, dp(40f)).apply { leftMargin = dp(6f) },
    )
    return row
}

/** 컴팩트 연도 드롭다운 버튼 — `연도 ▾`(닫힘 기본) 또는 선택한 연도 `2027년 ▾`. */
internal fun MainActivity.yearDropdownButton(): View {
    val p = palette()
    val year = archiveYear
    val label = if (year != null) getString(R.string.year_value, year) else getString(R.string.year_label)
    return TextView(this).apply {
        text = "$label ▾"
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        includeFontPadding = false
        typeface = if (year != null || yearMenuOpen) boldTypeface() else mediumTypeface()
        setTextColor(
            when {
                year != null -> p.onAccent
                yearMenuOpen -> p.accent
                else -> p.textSecondary
            }
        )
        background = when {
            year != null -> rounded(p.accent, 18f)
            yearMenuOpen -> rounded(p.accentSoft, 18f, 1.2f, p.accent)
            else -> rounded(p.chipBg, 18f)
        }
        isClickable = true
        isFocusable = true
        minimumHeight = dp(40f)
        setPadding(dp(10f), 0, dp(10f), 0)
        tag = "btn_year"
        contentDescription = getString(R.string.year_label)
        setOnClickListener { toggleYearMenu() }
    }
}

/** 눌렀을 때 아래로 펼쳐지는 연도 선택 목록 — `현재 (실시간·기간)` + 아카이브 연도(최신순). */
internal fun MainActivity.yearDropdownPanel(): View {
    val p = palette()
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(p.card, 16f, 1.2f, p.divider)
        setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
        clipToOutline = true
        tag = "year_dropdown"
    }
    col.addView(
        yearOptionRow(
            tagName = "year_option_now",
            label = getString(R.string.year_option_now),
            sub = null,
            selected = archiveYear == null,
            onClick = { selectLiveRanking() },
        ),
        LinearLayout.LayoutParams(MATCH, dp(48f)).apply { bottomMargin = dp(2f) },
    )
    for (y in archiveYearOptions()) {
        val days = RankEngine.archiveDays(data, y)
        val sub = if (days != null && days > 0) getString(R.string.year_days_recorded, days) else null
        col.addView(
            yearOptionRow(
                tagName = "year_option_$y",
                label = getString(R.string.year_value, y),
                sub = sub,
                selected = archiveYear == y,
                onClick = { selectArchiveYear(y) },
            ),
            LinearLayout.LayoutParams(MATCH, dp(48f)).apply { bottomMargin = dp(2f) },
        )
    }
    return col
}

private fun MainActivity.yearOptionRow(
    tagName: String,
    label: String,
    sub: String?,
    selected: Boolean,
    onClick: () -> Unit,
): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rippleBg(if (selected) p.accentSoft else 0x00000000, 12f, p.ripple)
        setPadding(dp(12f), 0, dp(12f), 0)
        isClickable = true
        isFocusable = true
        this.tag = tagName
        this.isSelected = selected
        setOnClickListener { onClick() }
    }
    row.addView(
        styledText(label, 15f, if (selected) p.accent else p.text, bold = selected).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            tag = "${tagName}_label"
        },
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    if (!sub.isNullOrBlank()) {
        row.addView(
            styledText(sub, 12f, if (selected) p.accent else p.textMuted, medium = true).apply {
                setPadding(dp(8f), 0, 0, 0)
                maxLines = 1
                tag = "${tagName}_sub"
            },
        )
    }
    if (selected) {
        row.addView(
            styledText("✓", 16f, p.accent, bold = true).apply { setPadding(dp(8f), 0, 0, 0) }
        )
    }
    return row
}

// ───────────────────────── 연도 아카이브 본문 ─────────────────────────

/** 선택한 해의 연간 누적 순위 화면 — 불러오는 중 / 오류 / 목록. */
internal fun MainActivity.buildArchiveBody(host: LinearLayout, year: Int) {
    val p = palette()
    val yearLabel = getString(R.string.year_value, year)
    val archive = archiveCache[year]
    if (archive == null) {
        if (archiveLoading) {
            addBlock(
                host,
                archiveMessageCard(
                    title = getString(R.string.archive_loading, yearLabel),
                    body = null,
                    tagName = "archive_loading",
                    actionText = null,
                    onAction = null,
                ),
                bottomDp = 10f,
            )
        } else {
            addBlock(
                host,
                archiveMessageCard(
                    title = getString(R.string.archive_load_failed, yearLabel),
                    body = getString(R.string.archive_load_failed_body),
                    tagName = "archive_error",
                    actionText = getString(R.string.btn_retry),
                    onAction = { retryArchive() },
                ),
                bottomDp = 10f,
            )
        }
        return
    }

    val result = RankEngine.archiveListFor(archive, country, platform, genre)
    val meta = archive.periodMeta[RankEngine.ARCHIVE_PERIOD]
    val days = (meta?.days ?: 0).let { if (it > 0) it else archive.collectDay }
    val subtitle = getString(R.string.archive_subtitle, yearLabel, days)

    val from = archive.archiveFrom
    val to = archive.archiveTo
    val range = if (from.isNotBlank() && to.isNotBlank()) {
        val base = getString(R.string.archive_range, from, to)
        if (meta?.partial == true) base + " · " + getString(R.string.archive_accumulating) else base
    } else {
        ""
    }

    val note = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(p.accentSoft, 16f)
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        tag = "archive_note"
    }
    note.addView(
        styledText(subtitle, 13.5f, p.accent, bold = true).apply {
            setLineSpacing(0f, 1.15f)
            tag = "archive_subtitle"
        },
        matchWrap(),
    )
    if (range.isNotBlank()) {
        note.addView(
            styledText(range, 11.5f, p.textSecondary, medium = true).apply {
                setPadding(0, dp(4f), 0, 0)
                tag = "archive_range"
            },
            matchWrap(),
        )
    }
    addBlock(host, note, bottomDp = 10f)

    appendRankList(host, result, "archive:$year|$country|$platform|$genre")
}

/** 아카이브 불러오는 중 · 오류 카드. */
private fun MainActivity.archiveMessageCard(
    title: String,
    body: String?,
    tagName: String,
    actionText: String?,
    onAction: (() -> Unit)?,
): View {
    val p = palette()
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = rounded(p.card, 18f, 1.2f, p.divider)
        setPadding(dp(18f), dp(26f), dp(18f), dp(22f))
        this.tag = tagName
    }
    box.addView(
        styledText(title, 15.5f, p.text, bold = true).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            tag = "${tagName}_title"
        },
        matchWrap(),
    )
    if (!body.isNullOrBlank()) {
        box.addView(
            styledText(body, 13f, p.textSecondary).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(7f), 0, 0)
                tag = "${tagName}_body"
            },
            matchWrap(),
        )
    }
    if (actionText != null && onAction != null) {
        val btn = pillButton(
            text = actionText,
            textColor = p.onAccent,
            bg = p.accent,
            tag = "archive_retry",
            heightDp = 48f,
            radiusDp = 14f,
            sizeSp = 14.5f,
            hPadDp = 16f,
            rippleColor = 0x33FFFFFF,
        )
        btn.setOnClickListener { onAction() }
        box.addView(btn, LinearLayout.LayoutParams(MATCH, dp(48f)).apply { topMargin = dp(16f) })
    }
    return box
}
