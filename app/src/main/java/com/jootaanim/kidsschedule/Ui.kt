package com.jootaanim.kidsschedule

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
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

fun Context.isNight(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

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
    rippleColor: Int = col(R.color.ripple),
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

/** 둥근 흰 카드 배경. */
fun Context.cardBackground(radiusDp: Float = 22f, stroke: Boolean = true): GradientDrawable =
    rounded(
        col(R.color.card),
        radiusDp,
        if (stroke) 1f else 0f,
        if (stroke) col(R.color.card_stroke) else 0,
    )

fun Context.matchWrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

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

fun Context.pillButton(
    text: String,
    textColor: Int,
    bg: Int,
    strokeColor: Int = 0,
    tag: String? = null,
    heightDp: Float = 34f,
    radiusDp: Float = 12f,
    sizeSp: Float = 13f,
    hPadDp: Float = 12f,
): TextView = TextView(this).apply {
    this.text = text
    gravity = Gravity.CENTER
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(textColor)
    typeface = boldTypeface()
    includeFontPadding = false
    isClickable = true
    isFocusable = true
    background = rippleBg(bg, radiusDp, strokeWidthDp = if (strokeColor != 0) 1f else 0f, strokeColor = strokeColor)
    if (tag != null) this.tag = tag
    minimumHeight = dp(heightDp)
    setPadding(dp(hPadDp), 0, dp(hPadDp), 0)
}

/** 팔레트 키 → 배경/글자/선 색상. 기본 카테고리 id 도 그대로 팔레트 키로 쓴다(총 10색). */
fun categoryBgRes(id: String): Int = when (id) {
    "school" -> R.color.cat_school_bg
    "study" -> R.color.cat_study_bg
    "online" -> R.color.cat_online_bg
    "sport" -> R.color.cat_sport_bg
    "rose" -> R.color.cat_rose_bg
    "violet" -> R.color.cat_violet_bg
    "teal" -> R.color.cat_teal_bg
    "sky" -> R.color.cat_sky_bg
    "lime" -> R.color.cat_lime_bg
    else -> R.color.cat_other_bg
}

fun categoryFgRes(id: String): Int = when (id) {
    "school" -> R.color.cat_school_fg
    "study" -> R.color.cat_study_fg
    "online" -> R.color.cat_online_fg
    "sport" -> R.color.cat_sport_fg
    "rose" -> R.color.cat_rose_fg
    "violet" -> R.color.cat_violet_fg
    "teal" -> R.color.cat_teal_fg
    "sky" -> R.color.cat_sky_fg
    "lime" -> R.color.cat_lime_fg
    else -> R.color.cat_other_fg
}

fun categoryLineRes(id: String): Int = when (id) {
    "school" -> R.color.cat_school_line
    "study" -> R.color.cat_study_line
    "online" -> R.color.cat_online_line
    "sport" -> R.color.cat_sport_line
    "rose" -> R.color.cat_rose_line
    "violet" -> R.color.cat_violet_line
    "teal" -> R.color.cat_teal_line
    "sky" -> R.color.cat_sky_line
    "lime" -> R.color.cat_lime_line
    else -> R.color.cat_other_line
}

/** 카테고리 id(기본 또는 커스텀) → 실제 색상(커스텀은 저장한 팔레트 색 키로 매핑). */
fun categoryBgRes(data: KidsScheduleData, categoryId: String): Int =
    categoryBgRes(data.settings.category(categoryId).paletteKey)

fun categoryFgRes(data: KidsScheduleData, categoryId: String): Int =
    categoryFgRes(data.settings.category(categoryId).paletteKey)

fun categoryLineRes(data: KidsScheduleData, categoryId: String): Int =
    categoryLineRes(data.settings.category(categoryId).paletteKey)

fun categoryDefaultNameRes(id: String): Int = when (id) {
    "school" -> R.string.cat_school
    "study" -> R.string.cat_study
    "online" -> R.string.cat_online
    "sport" -> R.string.cat_sport
    else -> R.string.cat_other
}

fun avatarColor(colorIndex: Int): Int =
    AVATAR_COLORS[((colorIndex % AVATAR_COLORS.size) + AVATAR_COLORS.size) % AVATAR_COLORS.size]

/** 아이 표시 이름 — 사용자가 정한 이름이 있으면 그것, 없으면 언어별 기본 이름(첫째/둘째 …). */
fun childDisplayName(ctx: Context, data: KidsScheduleData, child: Child): String {
    child.customName?.takeIf { it.isNotBlank() }?.let { return it }
    val names = ctx.resources.getStringArray(R.array.default_child_names)
    val index = data.children.indexOfFirst { it.id == child.id }
    return names.getOrElse(index.coerceAtLeast(0)) { names.last() }
}

/** 카테고리 표시 이름 — 사용자가 바꾼 이름이 있으면 그것, 없으면 언어별 기본 이름. */
fun categoryDisplayName(ctx: Context, data: KidsScheduleData, categoryId: String): String {
    data.settings.category(categoryId).customName?.takeIf { it.isNotBlank() }?.let { return it }
    return ctx.getString(categoryDefaultNameRes(categoryId))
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
