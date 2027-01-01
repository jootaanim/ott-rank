package com.jootaanim.ottrank

/**
 * 초간단OTT인기순위 팔레트 — 라이트 · 다크 2종(시스템 모드에 따른다).
 * 깔끔한 모던 핀테크 스타일: 넓은 여백, 둥근 카드, 절제된 강조색.
 */
data class ThemePalette(
    val isDark: Boolean,
    val bg: Int,
    val bgAlt: Int,
    val card: Int,
    val cardAlt: Int,
    val text: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val accent: Int,
    val accentSoft: Int,
    val onAccent: Int,
    /** 기간 누적 안내 배너 배경(#EEF4FF 계열)과 옅은 테두리. */
    val bannerBg: Int,
    val bannerStroke: Int,
    val divider: Int,
    val chipBg: Int,
    val ripple: Int,
    val up: Int,
    val down: Int,
    val isNew: Int,
    val gold: Int,
    val silver: Int,
    val bronze: Int,
)

object AppThemes {
    val LIGHT = ThemePalette(
        isDark = false,
        bg = 0xFFF4F6FA.toInt(),
        bgAlt = 0xFFFFFFFF.toInt(),
        card = 0xFFFFFFFF.toInt(),
        cardAlt = 0xFFF7F9FC.toInt(),
        text = 0xFF0B1220.toInt(),
        textSecondary = 0xFF44505F.toInt(),
        textMuted = 0xFF8A94A3.toInt(),
        accent = 0xFF1F6FEB.toInt(),
        accentSoft = 0xFFE7F0FF.toInt(),
        onAccent = 0xFFFFFFFF.toInt(),
        bannerBg = 0xFFEEF4FF.toInt(),
        bannerStroke = 0xFFD3E2FF.toInt(),
        divider = 0xFFE3E8EE.toInt(),
        chipBg = 0xFFEDF1F6.toInt(),
        ripple = 0x141F6FEB,
        up = 0xFFE5484D.toInt(),
        down = 0xFF2F6BFF.toInt(),
        isNew = 0xFF0E9F6E.toInt(),
        gold = 0xFFF2B01E.toInt(),
        silver = 0xFF9AA4B2.toInt(),
        bronze = 0xFFC98A5E.toInt(),
    )

    val DARK = ThemePalette(
        isDark = true,
        bg = 0xFF0F1114.toInt(),
        bgAlt = 0xFF1A1D23.toInt(),
        card = 0xFF1E2229.toInt(),
        cardAlt = 0xFF232830.toInt(),
        text = 0xFFF5F7FA.toInt(),
        textSecondary = 0xFFB3BCC8.toInt(),
        textMuted = 0xFF7A8592.toInt(),
        accent = 0xFF6AA6FF.toInt(),
        accentSoft = 0xFF1B2A44.toInt(),
        onAccent = 0xFF061124.toInt(),
        bannerBg = 0xFF16263E.toInt(),
        bannerStroke = 0xFF26405F.toInt(),
        divider = 0xFF2B3038.toInt(),
        chipBg = 0xFF262B33.toInt(),
        ripple = 0x22FFFFFF,
        up = 0xFFFF6B6B.toInt(),
        down = 0xFF6AA6FF.toInt(),
        isNew = 0xFF34D399.toInt(),
        gold = 0xFFFFC94D.toInt(),
        silver = 0xFFB6C0CC.toInt(),
        bronze = 0xFFD9A77F.toInt(),
    )

    fun forNight(isNight: Boolean): ThemePalette = if (isNight) DARK else LIGHT
}
