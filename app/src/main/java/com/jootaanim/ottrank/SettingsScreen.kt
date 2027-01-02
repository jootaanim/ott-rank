package com.jootaanim.ottrank

import com.jootaanim.ottrank.MainActivity.Companion.MATCH
import com.jootaanim.ottrank.MainActivity.Companion.WRAP

import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

/** 4탭 — 설정 · 정보: 기본 국가, 데이터 안내(출처·산출 기준·갱신 주기), 문의하기·개인정보처리방침. */
internal fun MainActivity.buildSettingsScreen(): View {
    val p = palette()
    val col = pageColumn("settings_screen")

    // 규칙 16 — 설정 헤더의 회색 부제('앱 설정') 없이 제목만 깔끔하게 둔다.
    addBlock(col, sectionHeader(getString(R.string.settings_title)), bottomDp = 14f)

    // ── 규칙 14 — 앱 공유하기 · 개발자의 다른 앱 보기 (설정 탭 제일 상단 첫 카드) ──
    val shareCard = cardBox(18f, 6f).apply { tag = "settings_share_card" }
    shareCard.addView(linkRow(getString(R.string.share_app), "btn_settings_share") { shareApp() })
    shareCard.addView(dividerView(), LinearLayout.LayoutParams(MATCH, dp(1f)))
    shareCard.addView(
        linkRow(getString(R.string.developer_apps), "btn_settings_other_apps") { openDeveloperApps() }
    )
    addBlock(col, shareCard, bottomDp = 16f)

    // ── 기본 국가 ──
    val countryCard = cardBox(18f, 16f).apply { tag = "settings_country_card" }
    countryCard.addView(styledText(getString(R.string.section_default_country), 15f, p.text, bold = true))
    countryCard.addView(
        styledText(getString(R.string.default_country_desc), 12f, p.textSecondary).apply {
            setPadding(0, dp(4f), 0, 0)
            setLineSpacing(0f, 1.2f)
        },
        matchWrap(),
    )
    val cc = data.countries.firstOrNull { it.code == country }
    val countryValue = cc?.let { "${it.flag()} ${it.displayName(isKo())}" } ?: country
    val countryBtn = styledText("$countryValue ▾", 14.5f, p.accent, bold = true).apply {
        gravity = Gravity.CENTER
        background = rippleBg(p.accentSoft, 14f, p.ripple)
        isClickable = true
        isFocusable = true
        minimumHeight = dp(52f)
        tag = "settings_default_country"
        setOnClickListener { openFilterSheet("country") }
    }
    countryCard.addView(
        countryBtn,
        LinearLayout.LayoutParams(MATCH, dp(52f)).apply { topMargin = dp(12f) },
    )
    addBlock(col, countryCard, bottomDp = 16f)

    // ── 데이터 안내 ──
    addBlock(col, styledText(getString(R.string.section_data), 16f, p.text, bold = true).apply {
        setPadding(dp(2f), 0, dp(2f), dp(10f))
    })
    val dataCard = cardBox(18f, 16f).apply { tag = "settings_data_card" }
    dataCard.addView(styledText(getString(R.string.data_basis_title), 15f, p.text, bold = true))
    dataCard.addView(
        styledText(getString(R.string.data_basis_body), 12.5f, p.textSecondary).apply {
            setPadding(0, dp(6f), 0, 0)
            setLineSpacing(0f, 1.3f)
        },
        matchWrap(),
    )
    dataCard.addView(dividerView(), LinearLayout.LayoutParams(MATCH, dp(1f)).apply { topMargin = dp(14f); bottomMargin = dp(10f) })

    dataCard.addView(styledText(getString(R.string.data_sources), 12f, p.textMuted, bold = true).apply {
        setPadding(0, dp(2f), 0, dp(4f))
    })
    dataCard.addView(sourceRow("JustWatch", getString(R.string.source_justwatch_desc)))
    dataCard.addView(sourceRow("Netflix Tudum Top 10", getString(R.string.source_netflix_desc)))

    dataCard.addView(dividerView(), LinearLayout.LayoutParams(MATCH, dp(1f)).apply { topMargin = dp(12f); bottomMargin = dp(10f) })

    val cycleRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(36f)
    }
    cycleRow.addView(
        styledText(getString(R.string.update_cycle), 13f, p.textSecondary, medium = true),
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    cycleRow.addView(
        styledText(getString(R.string.update_cycle_value), 13f, p.text, bold = true).apply {
            tag = "update_cycle_value"
        },
    )
    dataCard.addView(cycleRow, matchWrap())

    val dayRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(36f)
        tag = "settings_collect_day"
    }
    dayRow.addView(
        styledText(getString(R.string.collect_day, data.collectDay), 13f, p.textSecondary, medium = true),
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    dayRow.addView(styledText(data.updatedAtKst, 12f, p.textMuted, medium = true))
    dataCard.addView(dayRow, matchWrap())

    dataCard.addView(
        styledText(getString(R.string.period_guide), 12f, p.textSecondary).apply {
            setPadding(0, dp(10f), 0, 0)
            setLineSpacing(0f, 1.3f)
        },
        matchWrap(),
    )
    addBlock(col, dataCard, bottomDp = 16f)

    // ── 정보 ──
    addBlock(col, styledText(getString(R.string.section_info), 16f, p.text, bold = true).apply {
        setPadding(dp(2f), 0, dp(2f), dp(10f))
    })
    val infoCard = cardBox(18f, 6f).apply { tag = "settings_info_card" }
    infoCard.addView(linkRow(getString(R.string.contact_info_title), "btn_settings_contact") { showInfoDialog() })
    infoCard.addView(dividerView(), LinearLayout.LayoutParams(MATCH, dp(1f)))
    infoCard.addView(linkRow(getString(R.string.privacy_policy), "btn_settings_privacy") { openPrivacyPolicy() })
    infoCard.addView(dividerView(), LinearLayout.LayoutParams(MATCH, dp(1f)))
    val verRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(52f)
        setPadding(dp(12f), 0, dp(12f), 0)
    }
    verRow.addView(
        styledText(getString(R.string.app_version), 14.5f, p.text, medium = true),
        LinearLayout.LayoutParams(0, WRAP, 1f),
    )
    verRow.addView(
        styledText(getString(R.string.app_version_label), 13.5f, p.textSecondary, bold = true).apply {
            tag = "settings_version_value"
        },
    )
    infoCard.addView(verRow, matchWrap())
    addBlock(col, infoCard, bottomDp = 10f)

    addBlock(
        col,
        styledText(getString(R.string.admob_notice), 11.5f, p.textMuted).apply {
            setLineSpacing(0f, 1.25f)
            setPadding(dp(4f), dp(4f), dp(4f), 0)
            tag = "admob_notice"
        },
    )
    return col
}

internal fun MainActivity.sourceRow(name: String, desc: String): View {
    val p = palette()
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(5f), 0, dp(5f))
    }
    col.addView(styledText(name, 13f, p.text, bold = true))
    col.addView(
        styledText(desc, 11.5f, p.textMuted).apply { setPadding(0, dp(2f), 0, 0) },
        matchWrap(),
    )
    return col
}

internal fun MainActivity.dividerView(): View = View(this).apply {
    setBackgroundColor(palette().divider)
}

internal fun MainActivity.linkRow(text: String, tag: String, onClick: () -> Unit): View {
    val p = palette()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(52f)
        isClickable = true
        isFocusable = true
        this.tag = tag
        setPadding(dp(12f), 0, dp(12f), 0)
        setOnClickListener { onClick() }
    }
    row.addView(
        styledText(text, 14.5f, p.accent, bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    row.addView(styledText("›", 18f, p.textSecondary, bold = true))
    return row
}
