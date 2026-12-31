package com.jootaanim.kidsschedule

import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** 메인 ‘시간표’ 화면 — 헤더(제목·주 이동·세그먼트) + 병렬 시간표 그리드 + 범례. */
internal fun MainActivity.buildScheduleScreen(): View {
    val d = data
    val hidden = hiddenCategories
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "schedule_screen"
        setPadding(dp(14f), dp(8f), dp(14f), dp(16f))
    }

    // ── 1행: 앱 제목 + 공유 버튼 ──
    val rowA = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    rowA.addView(
        styledText(getString(R.string.app_name), 19f, col(R.color.text_primary), bold = true).apply {
            tag = "screen_title"
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    val share = pillButton(
        text = getString(R.string.share_button),
        textColor = col(R.color.indigo),
        bg = col(R.color.indigo_soft),
        strokeColor = col(R.color.indigo_border),
        tag = "btn_share",
        heightDp = 32f,
        radiusDp = 11f,
        sizeSp = 12.5f,
        hPadDp = 12f,
    )
    share.setOnClickListener { showShareDialog() }
    rowA.addView(share)
    col.addView(rowA, matchWrap())

    // ── 2행: 주간 기간 + 이전/이번 주/다음 ──
    val rowB = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    rowB.addView(
        styledText(Formats.weekRange(weekStart), 14.5f, col(R.color.text_secondary), bold = true).apply {
            tag = "week_range"
        },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    fun navBtn(text: String, tag: String, onClick: () -> Unit): TextView = pillButton(
        text = text,
        textColor = col(R.color.text_primary),
        bg = col(R.color.card),
        strokeColor = col(R.color.card_stroke),
        tag = tag,
        heightDp = 30f,
        radiusDp = 10f,
        sizeSp = 12.5f,
        hPadDp = 10f,
    ).apply { setOnClickListener { onClick() } }
    rowB.addView(navBtn("‹", "btn_prev_week") { shiftWeek(-1) })
    rowB.addView(
        navBtn(getString(R.string.btn_this_week), "btn_this_week") { goThisWeek() },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(5f)
            rightMargin = dp(5f)
        },
    )
    rowB.addView(navBtn("›", "btn_next_week") { shiftWeek(1) })
    col.addView(rowB, matchWrap().apply { topMargin = dp(4f) })

    // ── 3행: 세그먼트 탭 — 토·일 표시 ON: 오늘/월·화/수~금/토·일/전체(5개), OFF: 오늘/월·화/수~금/전체(4개) ──
    val segRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        // 글씨 크기가 탭마다 달라져도(자동 축소) 모두 같은 높이·같은 줄에 가지런히 놓이도록
        // 기준선(베이스라인) 맞춤을 끈다.
        isBaselineAligned = false
        tag = "segment_row"
    }
    val segs = visibleSegments()
    // 탭이 360dp 폰 폭 한 줄에 들어가도록 글자가 길면 자동으로 글씨를 줄인다(줄바꿈·잘림 없음).
    val segPresetPx = floatArrayOf(12.5f, 12f, 11.5f, 11f, 10.5f, 10f, 9.5f, 9f, 8.5f, 8f)
        .map { TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, it, resources.displayMetrics).toInt() }
        .toIntArray()
    for ((pos, seg) in segs.withIndex()) {
        val selected = seg == segment
        val pill = pillButton(
            text = segmentTitle(seg),
            textColor = col(if (selected) R.color.white else R.color.text_secondary),
            bg = col(if (selected) R.color.indigo else R.color.card),
            strokeColor = if (selected) 0 else col(R.color.card_stroke),
            tag = "seg_$seg",
            heightDp = 34f,
            radiusDp = 12f,
            sizeSp = 12.5f,
            hPadDp = 3f,
        ).apply {
            maxLines = 1
            minLines = 1
            setHorizontallyScrolling(false)
            ellipsize = null
            setAutoSizeTextTypeUniformWithPresetSizes(segPresetPx, TypedValue.COMPLEX_UNIT_PX)
        }
        pill.setOnClickListener { selectSegment(seg) }
        segRow.addView(
            pill,
            LinearLayout.LayoutParams(0, dp(34f), 1f).apply { leftMargin = if (pos == 0) 0 else dp(3f) },
        )
    }
    col.addView(segRow, matchWrap().apply { topMargin = dp(8f) })

    // ── 4행: 시간표 그리드 카드들 ──
    val today = AppClock.today()
    val nowMin = AppClock.nowMinutes()
    val groups = gridDayGroups()
    for ((gi, group) in groups.withIndex()) {
        val grid = TimetableGridView(this).apply {
            data = d
            days = group
            hiddenCategories = hidden
            todayDate = today
            nowMinutes = nowMin
            tag = "timetable_grid_$gi"
            onEventTap = { ev -> showEventEditor(ev) }
            onSlotTap = { date, child, slot -> showEventEditor(null, date, child.id, slot) }
        }
        grids.add(grid)
        col.addView(grid, matchWrap().apply { topMargin = if (gi == 0) dp(10f) else dp(8f) })
    }

    // ── 5행: 범례(탭하면 카테고리 표시·숨김) — 기본 5종 + 사용자가 추가한 카테고리 ──
    val legend = FlowLayout(this, 10f, 4f).apply { tag = "legend" }
    for (cat in d.settings.categories) {
        val id = cat.id
        val isHidden = id in hidden
        val name = categoryDisplayName(this, d, id)
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            tag = "legend_$id"
            alpha = if (isHidden) 0.38f else 1f
            contentDescription = getString(R.string.legend_toggle_hint) + ": " + name
            setOnClickListener { toggleCategory(id) }
        }
        val sw = View(this).apply {
            background = rounded(col(categoryBgRes(d, id)), 3f, 1f, col(categoryLineRes(d, id)))
            tag = "legend_swatch_$id"
        }
        item.addView(sw, LinearLayout.LayoutParams(dp(10f), dp(10f)))
        item.addView(
            styledText(
                name,
                10.5f,
                col(if (isHidden) R.color.text_faint else R.color.text_secondary),
                medium = !isHidden,
            ).apply { setPadding(dp(4f), 0, 0, 0) }
        )
        legend.addView(item)
    }
    col.addView(legend, matchWrap().apply { topMargin = dp(8f) })

    // ── 6행: 사용 안내 ──
    col.addView(
        styledText(getString(R.string.schedule_hint), 10f, col(R.color.text_muted)).apply {
            tag = "schedule_hint"
        },
        matchWrap().apply { topMargin = dp(4f) },
    )
    return col
}

/** 세그먼트(논리 인덱스)의 탭 라벨. */
internal fun MainActivity.segmentTitle(seg: Int): String = getString(
    when (seg) {
        MainActivity.SEG_TODAY -> R.string.seg_today
        MainActivity.SEG_MON_TUE -> R.string.seg_mon_tue
        MainActivity.SEG_WED_FRI -> R.string.seg_wed_fri
        MainActivity.SEG_SAT_SUN -> R.string.seg_sat_sun
        else -> R.string.seg_all
    }
)
