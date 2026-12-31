package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.time.LocalDate

/** 하루(또는 여러 날)의 요일 그룹 위치. */
data class DayGroupGeo(
    val dayIndex: Int,
    val date: LocalDate,
    val left: Float,
    val right: Float,
    val isToday: Boolean,
)

/** 한 일정 블록의 화면 위치. 테스트에서 빨간 줄·블록 위치를 확인할 때 쓴다. */
data class BlockGeo(
    val event: ScheduleEvent,
    val dayIndex: Int,
    val childIndex: Int,
    val lane: Int,
    val laneCount: Int,
    val rect: RectF,
    val clipTop: Boolean,
    val clipBottom: Boolean,
)

/** 빨간 현재 시간 가로줄의 위치 정보. */
data class NowLineGeo(
    val dayIndex: Int,
    val left: Float,
    val right: Float,
    val y: Float,
)

/**
 * 병렬 시간표 그리드 — 요일 헤더 + 아이 컬럼 헤더 + 30분 칸 격자 + 일정 블록 + 현재 시간 빨간 줄.
 *
 * 한 뷰 안에 1개 이상의 요일(각 요일 아래 아이 컬럼들)을 그린다.
 *  - “오늘” 보기: 오늘 하루
 *  - “월·화” 보기: 월·화 2일을 나란히(한 뷰)
 *  - “수~금” 보기: 수·목·금 3일을 나란히(한 뷰, 가로 스크롤 없음)
 *  - “전체” 보기: 월~일 7일을 나란히(한 뷰) — 좁은 폭에 맞춘 컴팩트 모드: 시간축 거터를 줄이고
 *    글씨 크기를 자동 축소(제목 8.5→5.5sp)해 일정 내용이 잘리지 않도록 한다
 * 빈 칸을 누르면 [onSlotTap], 일정 블록을 누르면 [onEventTap] 이 호출된다.
 */
class TimetableGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var data: KidsScheduleData? = null
        set(value) {
            field = value
            invalidate()
            updateA11y()
        }

    var days: List<LocalDate> = emptyList()
        set(value) {
            field = value
            invalidate()
            updateA11y()
        }

    var hiddenCategories: Set<String> = emptySet()
        set(value) {
            field = value
            invalidate()
            updateA11y()
        }

    /** 오늘 날짜 — 이 날짜의 요일 그룹 위에만 빨간 현재 시간 줄을 그린다. */
    var todayDate: LocalDate = AppClock.today()
        set(value) {
            field = value
            invalidate()
            updateA11y()
        }

    /** 현재 시각(자정 기준 분). null 이면 빨간 줄을 그리지 않는다. */
    var nowMinutes: Int? = null
        set(value) {
            field = value
            invalidate()
            updateA11y()
        }

    var onEventTap: ((ScheduleEvent) -> Unit)? = null
    var onSlotTap: ((LocalDate, Child, Int) -> Unit)? = null

    private val density: Float get() = resources.displayMetrics.density
    private fun dpf(v: Float): Float = v * density
    private fun dp(v: Float): Int = (v * density + 0.5f).toInt()
    private fun col(res: Int): Int = context.col(res)

    // ───────────────────────── 크기 ─────────────────────────

    private val dayStartMin: Int get() = data?.settings?.dayStartMin ?: ScheduleSettings.DEFAULT_DAY_START
    private val dayEndMin: Int get() = data?.settings?.dayEndMin ?: ScheduleSettings.DEFAULT_DAY_END
    private val rows: Int get() = ScheduleLogic.rowCount(dayStartMin, dayEndMin)

    /** 전체(7요일) 보기 — 좁은 칸에 7일을 밀어 넣는 컴팩트 모드(거터 축소·글씨 자동 축소). */
    internal val isCompactWeek: Boolean get() = days.size >= 5

    val gridTopPx: Float get() = dpf(DAY_HEADER_H + CHILD_HEADER_H)
    val rowHeightPx: Float get() = dpf(ROW_H)
    val gutterWidthPx: Float get() = dpf(if (isCompactWeek) COMPACT_GUTTER_W else GUTTER_W)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = dp(DAY_HEADER_H + CHILD_HEADER_H + ROW_H * rows)
        setMeasuredDimension(w, h)
    }

    // ───────────────────────── 기하 계산 ─────────────────────────

    internal fun dayGroups(width: Float): List<DayGroupGeo> {
        val n = days.size
        if (n <= 0 || width <= 0f) return emptyList()
        val gutter = gutterWidthPx
        val groupW = (width - gutter) / n
        return days.mapIndexed { i, date ->
            DayGroupGeo(
                dayIndex = i,
                date = date,
                left = gutter + i * groupW,
                right = gutter + (i + 1) * groupW,
                isToday = date == todayDate,
            )
        }
    }

    internal fun childRects(width: Float): List<List<RectF>> {
        val d = data ?: return emptyList()
        val groups = dayGroups(width)
        val childCount = d.children.size
        if (childCount == 0) return groups.map { emptyList() }
        return groups.map { g ->
            val colW = (g.right - g.left) / childCount
            (0 until childCount).map { c ->
                RectF(g.left + c * colW, 0f, g.left + (c + 1) * colW, 0f)
            }
        }
    }

    internal fun blocks(width: Float): List<BlockGeo> {
        val d = data ?: return emptyList()
        if (width <= 0f) return emptyList()
        val groups = dayGroups(width)
        val rects = childRects(width)
        val gridTop = gridTopPx
        val rowH = rowHeightPx
        val start = dayStartMin
        val end = dayEndMin
        val inset = dpf(if (isCompactWeek) COMPACT_BLOCK_INSET else BLOCK_INSET)
        val out = ArrayList<BlockGeo>()
        for ((gi, g) in groups.withIndex()) {
            for ((ci, child) in d.children.withIndex()) {
                val events = ScheduleLogic.eventsForChildOn(d, child.id, g.date, hiddenCategories)
                val placed = ScheduleLogic.placeEvents(events, start, end)
                val col = rects[gi][ci]
                val maxLanes = (placed.maxOfOrNull { it.laneCount } ?: 1).coerceAtLeast(1)
                val laneW = (col.right - col.left) / maxLanes
                for (p in placed) {
                    val ev = p.event
                    val left = col.left + p.lane * laneW + inset
                    val right = col.left + (p.lane + 1) * laneW - inset
                    val top = gridTop + (maxOf(ev.startMin, start) - start) / 30f * rowH + inset * 0.5f
                    val bottom = gridTop + (minOf(ev.endMin, end) - start) / 30f * rowH - inset * 0.5f
                    out.add(
                        BlockGeo(
                            event = ev,
                            dayIndex = gi,
                            childIndex = ci,
                            lane = p.lane,
                            laneCount = p.laneCount,
                            rect = RectF(left, top, right, maxOf(bottom, top + dpf(6f))),
                            clipTop = p.clipTop,
                            clipBottom = p.clipBottom,
                        )
                    )
                }
            }
        }
        return out
    }

    /** 빨간 현재 시간 가로줄의 위치. 오늘 요일이 이 뷰에 없거나 표시 범위 밖이면 null. */
    internal fun nowLineGeometry(): NowLineGeo? {
        val now = nowMinutes ?: return null
        val w = width.toFloat()
        if (w <= 0f) return null
        if (!ScheduleLogic.isNowLineVisible(now, dayStartMin, dayEndMin)) return null
        val g = dayGroups(w).firstOrNull { it.date == todayDate } ?: return null
        val y = gridTopPx + ScheduleLogic.nowLineFraction(now, dayStartMin, dayEndMin) *
            (rows * rowHeightPx)
        return NowLineGeo(dayIndex = g.dayIndex, left = g.left, right = g.right, y = y)
    }

    // ───────────────────────── 그리기 ─────────────────────────

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boldFace: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    private val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val regularFace: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

    private val night: Boolean get() = context.isNight()

    private fun weekdayHeaderBg(dow: Int): Int = if (night) {
        when (dow) {
            1 -> 0xFF343A8F.toInt(); 2 -> 0xFF4A2B2F.toInt(); 3 -> 0xFF1F4038.toInt()
            4 -> 0xFF27402C.toInt(); 5 -> 0xFF4A2E2E.toInt(); 6 -> 0xFF263654.toInt()
            else -> 0xFF4A2B2F.toInt()
        }
    } else {
        when (dow) {
            1 -> 0xFFE6E9FF.toInt(); 2 -> 0xFFFFE7E7.toInt(); 3 -> 0xFFDFF4EB.toInt()
            4 -> 0xFFE1F2DF.toInt(); 5 -> 0xFFFCE4E4.toInt(); 6 -> 0xFFE1ECFF.toInt()
            else -> 0xFFFFE4E4.toInt()
        }
    }

    private fun weekdayHeaderFg(dow: Int): Int = if (night) {
        when (dow) {
            1 -> 0xFFC9CEFF.toInt(); 2 -> 0xFFFFB3B3.toInt(); 3 -> 0xFF8BE0C6.toInt()
            4 -> 0xFFA2DCAB.toInt(); 5 -> 0xFFFFAEAA.toInt(); 6 -> 0xFFA6C6FF.toInt()
            else -> 0xFFFFB3B3.toInt()
        }
    } else {
        when (dow) {
            1 -> 0xFF3843D0.toInt(); 2 -> 0xFFD64545.toInt(); 3 -> 0xFF1B8069.toInt()
            4 -> 0xFF2F7D3A.toInt(); 5 -> 0xFFC0392B.toInt(); 6 -> 0xFF2F6FE0.toInt()
            else -> 0xFFD64545.toInt()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = data ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || days.isEmpty()) return

        val cardColor = col(R.color.card)
        val cardStroke = col(R.color.card_stroke)
        val divider = if (night) 0xFF2C2C33.toInt() else 0xFFE9ECF0.toInt()
        val altRow = if (night) 0xFF202126.toInt() else 0xFFFAFBFD.toInt()
        val gutterBg = if (night) 0xFF232429.toInt() else 0xFFF4F6F8.toInt()
        val groupLine = if (night) 0xFF454C58.toInt() else 0xFFB9C1CC.toInt()
        val childLine = if (night) 0xFF2E3038.toInt() else 0xFFE6EAEF.toInt()
        val childHeadToday = if (night) 0xFF262A52.toInt() else 0xFFEEF0FF.toInt()
        val childHeadNormal = if (night) 0xFF24252B.toInt() else 0xFFF1F3F6.toInt()
        val indigo = col(R.color.indigo)
        val indigoSoft = col(R.color.indigo_soft)
        val textPrimary = col(R.color.text_primary)
        val textSecondary = col(R.color.text_secondary)
        val textFaint = if (night) 0xFF6A7280.toInt() else 0xFFB0B8C1.toInt()
        val white = Color.WHITE
        val red = col(R.color.red_now)

        val dayHeaderH = dpf(DAY_HEADER_H)
        val childHeaderH = dpf(CHILD_HEADER_H)
        val gridTop = gridTopPx
        val gutter = gutterWidthPx
        val rowH = rowHeightPx
        val n = rows
        val groups = dayGroups(w)
        val childRects = childRects(w)

        val cardPath = Path().apply {
            addRoundRect(RectF(0f, 0f, w, h), dpf(CARD_RADIUS), dpf(CARD_RADIUS), Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(cardPath)

        // 1) 카드 바탕
        canvas.drawColor(cardColor)

        // 2) 시간 거터 배경
        canvas.drawRect(0f, 0f, gutter, h, fillPaint.apply { color = gutterBg })

        // 3) 요일 헤더 밴드 + 아이 컬럼 헤더 배경
        for ((gi, g) in groups.withIndex()) {
            val bg = if (g.isToday) indigo else weekdayHeaderBg(g.date.dayOfWeek.value)
            canvas.drawRect(g.left, 0f, g.right, dayHeaderH, fillPaint.apply { color = bg })
            val chBg = if (g.isToday) childHeadToday else childHeadNormal
            for (c in childRects[gi]) {
                canvas.drawRect(c.left, dayHeaderH, c.right, gridTop, fillPaint.apply { color = chBg })
            }
        }

        // 4) 줄무늬(홀수 칸 옅은 배경)
        for (r in 0 until n) {
            if (r % 2 == 1) {
                val y0 = gridTop + r * rowH
                canvas.drawRect(gutter, y0, w, y0 + rowH, fillPaint.apply { color = altRow })
            }
        }

        // 5) 격자선
        linePaint.style = Paint.Style.STROKE
        linePaint.color = divider
        linePaint.strokeWidth = dpf(1f)
        for (r in 0..n) {
            val y = gridTop + r * rowH
            canvas.drawLine(gutter, y, w, y, linePaint)
        }
        for ((gi, g) in groups.withIndex()) {
            for ((ci, c) in childRects[gi].withIndex()) {
                if (ci > 0) canvas.drawLine(c.left, dayHeaderH, c.left, h, linePaint)
            }
            if (gi > 0) {
                linePaint.color = groupLine
                linePaint.strokeWidth = dpf(1.4f)
                canvas.drawLine(g.left, 0f, g.left, h, linePaint)
                linePaint.color = divider
                linePaint.strokeWidth = dpf(1f)
            }
        }
        // 헤더 경계선(거터 오른쪽 + 헤더 아래)
        linePaint.color = groupLine
        linePaint.strokeWidth = dpf(1.4f)
        canvas.drawLine(gutter, 0f, gutter, h, linePaint)
        canvas.drawLine(0f, dayHeaderH, w, dayHeaderH, linePaint)
        canvas.drawLine(0f, gridTop, w, gridTop, linePaint)

        // 6) 일정 블록
        val blockList = blocks(w)
        for (b in blockList) {
            if (isCompactWeek) drawBlockCompact(canvas, b) else drawBlock(canvas, b, d)
        }

        // 7) 헤더 글자 (요일 + 오늘 배지 + 날짜 / 아이 이름)
        val compact = isCompactWeek
        val dayFont = when {
            groups.size <= 2 -> dpf(11f)
            compact -> dpf(7.5f)
            else -> dpf(9f)
        }
        // 3일(수~금)까지는 요일 전체 이름, 4일 이상(전체 7일)은 짧은 이름
        val useShortWeekday = groups.size > 3
        for ((gi, g) in groups.withIndex()) {
            val fg = if (g.isToday) white else weekdayHeaderFg(g.date.dayOfWeek.value)
            val name = if (useShortWeekday) Formats.weekdayShort(g.date.dayOfWeek) else Formats.weekdayFull(g.date.dayOfWeek)
            val dateStr = Formats.md(g.date)
            // 컴팩트(7일) 헤더는 오늘 배지가 들어갈 폭이 없어 배너 없이 인디고 배경으로 오늘을 표시한다.
            val badge = if (g.isToday && !compact) AppLocale.get(R.string.day_today_badge) else null
            val namePaint = paintFor(dayFont, fg, true)
            val datePaint = paintFor(dayFont, fg, true)
            val badgeTextPaint = paintFor(dpf(8.5f), indigo, true)
            val gap = dpf(if (compact) 1.5f else 3.5f)
            val nameW = namePaint.measureText(name)
            val dateW = datePaint.measureText(dateStr)
            val badgePadH = dpf(5f)
            val badgeTextW = if (badge != null) badgeTextPaint.measureText(badge) else 0f
            val badgeW = if (badge != null) badgeTextW + badgePadH * 2 else 0f
            val badgeH = dpf(14f)
            var total = nameW + gap + dateW + if (badge != null) gap + badgeW else 0f
            val maxW = g.right - g.left - dpf(if (compact) 1f else 6f)
            val drawBadge = badge != null && total <= maxW
            if (!drawBadge && badge != null) total = nameW + gap + dateW
            if (total > maxW) {
                // 좁은 칸이면 요일·날짜 글자를 비율에 맞춰 줄여 칸 안에 넣는다.
                val scale = (maxW / total).coerceIn(0.55f, 1f)
                namePaint.textSize = dayFont * scale
                datePaint.textSize = dayFont * scale
                total = namePaint.measureText(name) + gap + datePaint.measureText(dateStr)
            }
            var x = g.left + ((g.right - g.left) - total) / 2f
            val cy = dayHeaderH / 2f
            val baseline = cy - (namePaint.ascent() + namePaint.descent()) / 2f
            canvas.drawText(name, x, baseline, namePaint)
            x += namePaint.measureText(name) + gap
            if (drawBadge && badge != null) {
                val rect = RectF(x, cy - badgeH / 2f, x + badgeW, cy + badgeH / 2f)
                canvas.drawRoundRect(rect, badgeH / 2f, badgeH / 2f, fillPaint.apply { color = white })
                val bBase = cy - (badgeTextPaint.ascent() + badgeTextPaint.descent()) / 2f
                canvas.drawText(badge, x + badgePadH, bBase, badgeTextPaint)
                x += badgeW + gap
            }
            val dBase = cy - (datePaint.ascent() + datePaint.descent()) / 2f
            canvas.drawText(dateStr, x, dBase, datePaint)
        }

        // 거터 헤더 “시간”
        val gutterPaint = paintFor(dpf(if (compact) 6.5f else 9.5f), textSecondary, true)
        gutterPaint.textAlign = Paint.Align.CENTER
        val gBase = gridTop / 2f - (gutterPaint.ascent() + gutterPaint.descent()) / 2f
        canvas.drawText(AppLocale.get(R.string.gutter_time), gutter / 2f, gBase, gutterPaint)

        // 아이 컬럼 헤더(아바타 색 점 + 이름)
        val childCount = d.children.size
        val nameSize = when {
            compact -> dpf(7f)
            childCount >= 4 -> dpf(9.5f)
            else -> dpf(10.5f)
        }
        val dotR = dpf(if (compact) 2.5f else 3f)
        val dotGap = dpf(if (compact) 1.5f else 3f)
        val childHeaderPad = dpf(if (compact) 1.5f else 4f)
        for ((gi, g) in groups.withIndex()) {
            val nameColor = if (g.isToday) indigo else textSecondary
            for ((ci, child) in d.children.withIndex()) {
                if (ci >= childRects[gi].size) continue
                val c = childRects[gi][ci]
                val p = paintFor(nameSize, nameColor, true)
                val label = childDisplayName(context, d, child)
                val textW = p.measureText(label)
                val total = dotR * 2 + dotGap + textW
                val maxW = c.right - c.left - childHeaderPad
                val scale = if (total > maxW && total > 0f) (maxW / total).coerceIn(0.55f, 1f) else 1f
                val startX = c.left + ((c.right - c.left) - total * scale) / 2f
                val cy = dayHeaderH + childHeaderH / 2f
                canvas.drawCircle(startX + dotR * scale, cy, dotR * scale, fillPaint.apply { color = avatarColor(child.colorIndex) })
                canvas.drawText(
                    label,
                    startX + (dotR * 2 + dotGap) * scale,
                    cy - (p.ascent() + p.descent()) / 2f,
                    if (scale < 1f) paintFor(nameSize * scale, nameColor, true) else p,
                )
            }
        }

        // 시간 거터 라벨 — 일반 보기는 30분 칸마다 “1:00~1:30”, 컴팩트는 칸 시작 시각만(“1:00”).
        val slotSize = dpf(if (compact) 6.5f else 8.2f)
        val slotPaintBold = paintFor(slotSize, textPrimary, true).apply { textAlign = Paint.Align.CENTER }
        val slotPaintLight = paintFor(slotSize, textFaint, false).apply { textAlign = Paint.Align.CENTER }
        for (r in 0 until n) {
            val s = dayStartMin + r * 30
            val label = if (compact) {
                Formats.clock(s)
            } else {
                AppLocale.get(R.string.time_slot_format, Formats.clock(s), Formats.clock(s + 30))
            }
            val p = if (r % 2 == 0) slotPaintBold else slotPaintLight
            val cy = gridTop + r * rowH + rowH / 2f
            canvas.drawText(label, gutter / 2f, cy - (p.ascent() + p.descent()) / 2f, p)
        }

        // 8) 현재 시간 빨간 가로줄 + 왼쪽 끝 빨간 점
        nowLineGeometry()?.let { nl ->
            val lineH = dpf(NOW_LINE_H)
            val dotR = dpf(if (compact) 2.5f else NOW_DOT_R)
            val cx = nl.left + dpf(if (compact) 4f else 6f)
            canvas.drawRect(cx, nl.y - lineH / 2f, nl.right, nl.y + lineH / 2f, fillPaint.apply { color = red })
            canvas.drawCircle(cx, nl.y, dotR, fillPaint.apply { color = red })
        }

        canvas.restore()

        // 카드 테두리
        linePaint.color = cardStroke
        linePaint.strokeWidth = dpf(1f)
        canvas.drawRoundRect(RectF(0.5f * dpf(1f), 0.5f * dpf(1f), w - 0.5f * dpf(1f), h - 0.5f * dpf(1f)), dpf(CARD_RADIUS), dpf(CARD_RADIUS), linePaint)
    }

    private fun paintFor(size: Float, color: Int, bold: Boolean, medium: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = when {
                bold -> boldFace
                medium -> mediumFace
                else -> regularFace
            }
            textAlign = Paint.Align.LEFT
        }

    private fun drawBlock(canvas: Canvas, b: BlockGeo, d: KidsScheduleData) {
        val r = b.rect
        val bg = col(categoryBgRes(d, b.event.categoryId))
        val fg = col(categoryFgRes(d, b.event.categoryId))
        val line = col(categoryLineRes(d, b.event.categoryId))
        val radius = dpf(BLOCK_RADIUS)
        fillPaint.color = bg
        canvas.drawRoundRect(r, radius, radius, fillPaint)
        linePaint.color = line
        linePaint.strokeWidth = dpf(1f)
        canvas.drawRoundRect(r, radius, radius, linePaint)

        val laneW = r.width()
        val innerW = laneW - dpf(4f)
        if (innerW <= 0f) return
        val innerH = r.height() - dpf(2f)
        val titleSp: Float
        val timeSp: Float
        val subSp: Float
        when {
            laneW >= dpf(110f) -> { titleSp = 11f; timeSp = 9.8f; subSp = 8.8f }
            laneW >= dpf(75f) -> { titleSp = 10f; timeSp = 9f; subSp = 8.2f }
            else -> { titleSp = 9f; timeSp = 8f; subSp = 7.6f }
        }
        val titlePaint = paintFor(dpf(titleSp), fg, true).apply { textAlign = Paint.Align.CENTER }
        val timePaint = paintFor(dpf(timeSp), fg, false).apply { textAlign = Paint.Align.CENTER }
        val subPaint = paintFor(dpf(subSp), fg, false).apply { textAlign = Paint.Align.CENTER }
        timePaint.color = withAlpha(fg, 0.88f)
        subPaint.color = withAlpha(fg, 0.95f)

        val titleLineH = titlePaint.textSize * 1.18f
        val timeLineH = timePaint.textSize * 1.22f
        val subLineH = subPaint.textSize * 1.18f

        val timeLabel = Formats.eventTimeLabel(b.event.startMin, b.event.endMin, b.clipTop, b.clipBottom)
        val subLabel = Formats.pickupDropoffLabel(b.event.pickupMin, b.event.dropoffMin)

        val titleLines = breakLines(b.event.title, titlePaint, innerW, 2)
        val timeLines = if (timeLabel.isNotEmpty()) breakLines(timeLabel, timePaint, innerW, 1) else emptyList()
        val subLines = if (subLabel != null) breakLines(subLabel, subPaint, innerW, 2) else emptyList()

        fun totalHeight(t: List<String>, tm: List<String>, s: List<String>): Float =
            t.size * titleLineH + tm.size * timeLineH + s.size * subLineH

        var tLines = titleLines
        var tmLines = timeLines
        var sLines = subLines
        // 높이에 맞게 뒤에서부터 덜어 낸다: 승차/하차 → 시간 → 제목 1줄.
        while (totalHeight(tLines, tmLines, sLines) > innerH && sLines.isNotEmpty()) sLines = emptyList()
        while (totalHeight(tLines, tmLines, sLines) > innerH && tmLines.isNotEmpty() && tLines.size > 1) tmLines = emptyList()
        if (totalHeight(tLines, tmLines, sLines) > innerH && tLines.size > 1) tLines = tLines.take(1)
        if (totalHeight(tLines, tmLines, sLines) > innerH) tmLines = emptyList()
        if (totalHeight(tLines, tmLines, sLines) > innerH && sLines.isNotEmpty()) sLines = emptyList()

        val total = totalHeight(tLines, tmLines, sLines)
        var y = r.top + dpf(1f) + ((innerH - total) / 2f).coerceAtLeast(0f)
        val cx = (r.left + r.right) / 2f
        for (line in tLines) {
            canvas.drawText(line, cx, y + titleLineH / 2f - (titlePaint.ascent() + titlePaint.descent()) / 2f, titlePaint)
            y += titleLineH
        }
        for (line in tmLines) {
            canvas.drawText(line, cx, y + timeLineH / 2f - (timePaint.ascent() + timePaint.descent()) / 2f, timePaint)
            y += timeLineH
        }
        for (line in sLines) {
            canvas.drawText(line, cx, y + subLineH / 2f - (subPaint.ascent() + subPaint.descent()) / 2f, subPaint)
            y += subLineH
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (Color.alpha(color) * alpha).toInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    // ───────────────────────── 컴팩트(전체 7요일) 블록 ─────────────────────────

    private val compactMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun measureCompact(text: String, sp: Float, bold: Boolean): Float {
        compactMeasurePaint.textSize = dpf(sp)
        compactMeasurePaint.typeface = if (bold) boldFace else regularFace
        return compactMeasurePaint.measureText(text)
    }

    /** 컴팩트 블록 하나의 글자 배치(자동 축소·줄바꿈 결과). */
    internal fun compactLayoutFor(b: BlockGeo): CompactBlockLayout {
        val padH = dpf(COMPACT_BLOCK_PAD)
        val innerW = b.rect.width() - padH * 2
        val innerH = b.rect.height() - dpf(0.5f)
        return CompactBlockText.layout(
            title = b.event.title,
            timeLabel = Formats.compactTimeLabel(b.event.startMin, b.event.endMin, b.clipTop, b.clipBottom),
            subLabel = Formats.pickupDropoffLabel(b.event.pickupMin, b.event.dropoffMin),
            innerW = innerW,
            innerH = innerH,
            pxPerSp = density,
            measure = { text, sp, bold -> measureCompact(text, sp, bold) },
        )
    }

    private fun drawBlockCompact(canvas: Canvas, b: BlockGeo) {
        val r = b.rect
        val d = data ?: return
        val bg = col(categoryBgRes(d, b.event.categoryId))
        val fg = col(categoryFgRes(d, b.event.categoryId))
        val line = col(categoryLineRes(d, b.event.categoryId))
        val radius = dpf(COMPACT_BLOCK_RADIUS)
        fillPaint.color = bg
        canvas.drawRoundRect(r, radius, radius, fillPaint)
        linePaint.color = line
        linePaint.strokeWidth = dpf(0.8f)
        canvas.drawRoundRect(r, radius, radius, linePaint)

        val padH = dpf(COMPACT_BLOCK_PAD)
        val innerW = r.width() - padH * 2
        val innerH = r.height() - dpf(0.5f)
        if (innerW <= 0f || innerH <= 0f) return
        val layout = compactLayoutFor(b)
        if (layout.titleLines.isEmpty()) return

        val titlePaint = paintFor(dpf(layout.titleSp), fg, true).apply { textAlign = Paint.Align.CENTER }
        val timePaint = paintFor(dpf(layout.timeSp), withAlpha(fg, 0.88f), false).apply { textAlign = Paint.Align.CENTER }
        val subPaint = paintFor(dpf(layout.subSp), withAlpha(fg, 0.95f), false).apply { textAlign = Paint.Align.CENTER }

        val titleLineH = titlePaint.textSize * CompactBlockText.TITLE_LINE_FACTOR
        val timeLineH = timePaint.textSize * CompactBlockText.TIME_LINE_FACTOR
        val subLineH = subPaint.textSize * CompactBlockText.SUB_LINE_FACTOR
        val total = layout.titleLines.size * titleLineH + layout.timeLines.size * timeLineH + layout.subLines.size * subLineH
        var y = r.top + dpf(0.25f) + ((innerH - total) / 2f).coerceAtLeast(0f)
        val cx = (r.left + r.right) / 2f
        for (lineText in layout.titleLines) {
            canvas.drawText(lineText, cx, y + titleLineH / 2f - (titlePaint.ascent() + titlePaint.descent()) / 2f, titlePaint)
            y += titleLineH
        }
        for (lineText in layout.timeLines) {
            canvas.drawText(lineText, cx, y + timeLineH / 2f - (timePaint.ascent() + timePaint.descent()) / 2f, timePaint)
            y += timeLineH
        }
        for (lineText in layout.subLines) {
            canvas.drawText(lineText, cx, y + subLineH / 2f - (subPaint.ascent() + subPaint.descent()) / 2f, subPaint)
            y += subLineH
        }
    }

    /** 글자 폭에 맞춰 문자 단위로 줄을 나누고, 마지막 줄은 넘치면 …로 자른다. */
    private fun breakLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val out = ArrayList<String>()
        var remaining = text.trim()
        if (remaining.isEmpty() || maxWidth <= 0f) return out
        for (lineIdx in 0 until maxLines) {
            if (remaining.isEmpty()) break
            val count = paint.breakText(remaining, true, maxWidth, null)
            if (count >= remaining.length) {
                out.add(remaining)
                remaining = ""
                break
            }
            if (lineIdx == maxLines - 1) {
                out.add(ellipsize(remaining, paint, maxWidth))
                remaining = ""
                break
            }
            var take = count.coerceAtLeast(1)
            val lastSpace = remaining.substring(0, take).lastIndexOf(' ')
            if (lastSpace > 0 && take - lastSpace <= 14) take = lastSpace
            out.add(remaining.substring(0, take).trim())
            remaining = remaining.substring(take).trim()
        }
        return out
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ell = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ell) > maxWidth) end--
        return text.substring(0, end).trimEnd() + ell
    }

    // ───────────────────────── 터치 ─────────────────────────

    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (kotlin.math.abs(event.x - downX) <= dpf(12f) && kotlin.math.abs(event.y - downY) <= dpf(12f)) {
                    handleTap(event.x, event.y)
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    /** 좌표를 눌렀을 때: 블록이면 수정, 빈 칸이면 그 아이·날짜·시각으로 추가. */
    internal fun handleTap(x: Float, y: Float): Boolean {
        val d = data ?: return false
        val w = width.toFloat()
        if (w <= 0f) return false
        val hit = blocks(w).lastOrNull { it.rect.contains(x, y) }
        if (hit != null) {
            onEventTap?.invoke(hit.event)
            return true
        }
        val gridTop = gridTopPx
        val gutter = gutterWidthPx
        if (x < gutter || y < gridTop) return false
        val g = dayGroups(w).firstOrNull { x >= it.left && x < it.right } ?: return false
        val rects = childRects(w)[g.dayIndex]
        val ci = rects.indexOfFirst { x >= it.left && x < it.right }
        if (ci < 0 || ci >= d.children.size) return false
        val row = ((y - gridTop) / rowHeightPx).toInt().coerceIn(0, rows - 1)
        val slot = dayStartMin + row * ScheduleSettings.STEP_MIN
        onSlotTap?.invoke(g.date, d.children[ci], slot)
        return true
    }

    // ───────────────────────── 접근성 ─────────────────────────

    private fun updateA11y() {
        val d = data
        if (d == null || days.isEmpty()) {
            contentDescription = null
            return
        }
        val sb = StringBuilder()
        for (date in days) {
            sb.append(Formats.weekdayFull(date.dayOfWeek)).append(' ').append(Formats.md(date)).append(": ")
            val evs = ScheduleLogic.eventsOn(d, date, hiddenCategories)
            if (evs.isEmpty()) {
                sb.append("-")
            } else {
                sb.append(evs.joinToString(", ") { e ->
                    val child = d.children.firstOrNull { it.id == e.childId }
                    val name = if (child != null) childDisplayName(context, d, child) else ""
                    "$name ${e.title} ${Formats.clock(e.startMin)}-${Formats.clock(e.endMin)}"
                })
            }
            sb.append("; ")
        }
        contentDescription = sb.toString().trim()
    }

    companion object {
        const val DAY_HEADER_H = 26f
        const val CHILD_HEADER_H = 19f
        const val GUTTER_W = 42f
        const val ROW_H = 19f
        const val CARD_RADIUS = 16f
        const val BLOCK_RADIUS = 6f
        const val BLOCK_INSET = 1.5f
        const val NOW_LINE_H = 2f
        const val NOW_DOT_R = 4f

        /** 컴팩트(전체 7요일) 모드 — 360dp 폭에서 7열이 가로 스크롤 없이 들어가도록 거터·여백을 줄인다. */
        const val COMPACT_GUTTER_W = 24f
        const val COMPACT_BLOCK_INSET = 0.5f
        const val COMPACT_BLOCK_PAD = 0.25f
        const val COMPACT_BLOCK_RADIUS = 4f
    }
}
