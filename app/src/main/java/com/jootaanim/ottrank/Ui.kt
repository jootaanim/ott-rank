package com.jootaanim.ottrank

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun Context.col(res: Int): Int = ContextCompat.getColor(this, res)

fun Context.rounded(
    fill: Int,
    radiusDp: Float,
    strokeWidthDp: Float = 0f,
    strokeColor: Int = 0,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = dp(radiusDp).toFloat()
    setColor(fill)
    if (strokeWidthDp > 0f) setStroke(dp(strokeWidthDp), strokeColor)
}

fun Context.circleDrawable(fill: Int, strokeWidthDp: Float = 0f, strokeColor: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (strokeWidthDp > 0f) setStroke(dp(strokeWidthDp), strokeColor)
    }

fun Context.rippleBg(
    fill: Int,
    radiusDp: Float,
    rippleColor: Int,
    strokeWidthDp: Float = 0f,
    strokeColor: Int = 0,
): RippleDrawable {
    val mask = rounded(0xFFFFFFFF.toInt(), radiusDp)
    return RippleDrawable(ColorStateList.valueOf(rippleColor), rounded(fill, radiusDp, strokeWidthDp, strokeColor), mask)
}

fun Context.boldTypeface(): Typeface = Typeface.create("sans-serif", Typeface.BOLD)

fun Context.mediumTypeface(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun Context.regularTypeface(): Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

fun Context.styledText(
    text: String,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
    medium: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    typeface = when {
        bold -> boldTypeface()
        medium -> mediumTypeface()
        else -> regularTypeface()
    }
    includeFontPadding = false
    letterSpacing = -0.02f
}

fun Context.matchWrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

/** 큰 둥근 버튼(터치 영역 기본 52dp 이상). */
fun Context.pillButton(
    text: String,
    textColor: Int,
    bg: Int,
    strokeColor: Int = 0,
    tag: String? = null,
    heightDp: Float = 52f,
    radiusDp: Float = 16f,
    sizeSp: Float = 15.5f,
    hPadDp: Float = 14f,
    bold: Boolean = true,
    rippleColor: Int = 0x1F000000,
    strokeWidthDp: Float = 1.5f,
): TextView = TextView(this).apply {
    this.text = text
    gravity = Gravity.CENTER
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(textColor)
    typeface = if (bold) boldTypeface() else mediumTypeface()
    includeFontPadding = false
    isClickable = true
    isFocusable = true
    background = rippleBg(bg, radiusDp, rippleColor, if (strokeColor != 0) strokeWidthDp else 0f, strokeColor)
    if (tag != null) this.tag = tag
    minimumHeight = dp(heightDp)
    minimumWidth = dp(52f)
    setPadding(dp(hPadDp), 0, dp(hPadDp), 0)
}

fun View.setMarginParams(left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) {
    val lp = layoutParams
    if (lp is LinearLayout.LayoutParams) {
        lp.setMargins(left, top, right, bottom)
        layoutParams = lp
    } else if (lp is android.widget.FrameLayout.LayoutParams) {
        lp.setMargins(left, top, right, bottom)
        layoutParams = lp
    }
}

/** 자식 뷰를 가로로 배치하다 폭이 넘치면 다음 줄로 넘기는 가벼운 플로우 레이아웃. */
class FlowLayout(context: Context) : ViewGroup(context) {
    var hGapPx: Int = 0
    var vGapPx: Int = 0

    constructor(context: Context, hGapDp: Float, vGapDp: Float) : this(context) {
        hGapPx = context.dp(hGapDp)
        vGapPx = context.dp(vGapDp)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var y = paddingTop
        var rowHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            child.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            val cw = child.measuredWidth
            val ch = child.measuredHeight
            if (x > 0 && x + cw > width) {
                x = 0
                y += rowHeight + vGapPx
                rowHeight = 0
            }
            x += cw + hGapPx
            rowHeight = maxOf(rowHeight, ch)
        }
        val totalH = if (childCount == 0) paddingTop + paddingBottom else y + rowHeight + paddingBottom
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(totalH, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l - paddingLeft - paddingRight
        var x = 0
        var y = paddingTop
        var rowHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            val cw = child.measuredWidth
            val ch = child.measuredHeight
            if (x > 0 && x + cw > width) {
                x = 0
                y += rowHeight + vGapPx
                rowHeight = 0
            }
            child.layout(paddingLeft + x, y, paddingLeft + x + cw, y + ch)
            x += cw + hGapPx
            rowHeight = maxOf(rowHeight, ch)
        }
    }
}
