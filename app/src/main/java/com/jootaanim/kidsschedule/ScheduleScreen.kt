package com.jootaanim.kidsschedule

import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** 메인 ‘시간표’ 화면 — 헤더(제목·주 이동·세그먼트) + 병렬 시간표 그리드 + 범례. */
internal fun MainActivity.buildScheduleScreen(): View {
    val act = this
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

    // ── 3행: 세그먼트 탭 — 오늘(표시 시) | 요일 묶음 탭들(기본 월·화·수~금·토·일 + 사용자 추가) | 전체(표시 시) ──
    // 탭이 5개 이하면 한 줄에 균등 배치하고, 6개 이상이면 가로 스크롤로 넘쳐도 깨지지 않게 한다.
    val visibleTabs = ScheduleTabs.visibleTabs(data.settings, showWeekend)
    val manyTabs = visibleTabs.size > 5
    val segRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        // 글씨 크기가 탭마다 달라져도(자동 축소) 모두 같은 높이·같은 줄에 가지런히 놓이도록
        // 기준선(베이스라인) 맞춤을 끈다.
        isBaselineAligned = false
        tag = "segment_row"
    }
    // 탭이 360dp 폰 폭 한 줄에 들어가도록 글자가 길면 자동으로 글씨를 줄인다(줄바꿈·잘림 없음).
    val segPresetPx = floatArrayOf(12.5f, 12f, 11.5f, 11f, 10.5f, 10f, 9.5f, 9f, 8.5f, 8f)
        .map { TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, it, resources.displayMetrics).toInt() }
        .toIntArray()
    for ((pos, entry) in visibleTabs.withIndex()) {
        val selected = entry.slot == segment
        val label = when (entry.kind) {
            ScheduleTabs.Kind.TODAY -> getString(R.string.seg_today)
            ScheduleTabs.Kind.ALL -> getString(R.string.seg_all)
            ScheduleTabs.Kind.DAY_TAB -> dayTabLabel(this, entry.tab!!)
        }
        val pill = pillButton(
            text = label,
            textColor = col(if (selected) R.color.white else R.color.text_secondary),
            bg = col(if (selected) R.color.indigo else R.color.card),
            strokeColor = if (selected) 0 else col(R.color.card_stroke),
            tag = "seg_${entry.slot}",
            heightDp = 34f,
            radiusDp = 12f,
            sizeSp = 12.5f,
            hPadDp = if (manyTabs) 12f else 3f,
        ).apply {
            maxLines = 1
            minLines = 1
            setHorizontallyScrolling(false)
            ellipsize = null
            if (!manyTabs) {
                setAutoSizeTextTypeUniformWithPresetSizes(segPresetPx, TypedValue.COMPLEX_UNIT_PX)
            } else {
                minWidth = dp(64f)
            }
        }
        pill.setOnClickListener { selectSegment(entry.slot) }
        if (manyTabs) {
            segRow.addView(
                pill,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)).apply {
                    leftMargin = if (pos == 0) 0 else dp(4f)
                },
            )
        } else {
            segRow.addView(
                pill,
                LinearLayout.LayoutParams(0, dp(34f), 1f).apply { leftMargin = if (pos == 0) 0 else dp(3f) },
            )
        }
    }
    if (manyTabs) {
        val segScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            tag = "segment_scroll"
            addView(segRow, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)))
        }
        col.addView(segScroll, matchWrap().apply { topMargin = dp(8f) })
    } else {
        col.addView(segRow, matchWrap().apply { topMargin = dp(8f) })
    }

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
            onEventTap = { ev -> act.showEventEditor(ev) }
            onSlotTap = { date, child, slot -> act.showEventEditor(null, date, child.id, slot) }
            onEventMove = { ev, date, startMin -> act.moveEventByDrag(ev, date, startMin) }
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

    // ── 6행: 사용 안내 팁 카드 — 소프트 블루 카드에 한 줄에 한 동작씩 3줄로 또렷하게 ──
    val tipCard = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "schedule_hint"
        contentDescription = getString(R.string.schedule_hint)
        background = rounded(col(R.color.hint_card_bg), 12f, 1f, col(R.color.hint_card_stroke))
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
    }
    val tipRows = listOf(
        Triple("add", R.string.schedule_hint_add_label, R.string.schedule_hint_add_value),
        Triple("edit", R.string.schedule_hint_edit_label, R.string.schedule_hint_edit_value),
        Triple("move", R.string.schedule_hint_move_label, R.string.schedule_hint_move_value),
    )
    for ((i, spec) in tipRows.withIndex()) {
        val (key, labelRes, valueRes) = spec
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            tag = "schedule_hint_row_$key"
        }
        val label = styledText(getString(labelRes), 12f, col(R.color.hint_label_text), bold = true).apply {
            tag = "schedule_hint_label_$key"
            maxLines = 1
            gravity = Gravity.CENTER
            background = rounded(col(R.color.hint_label_bg), 7f)
            setPadding(dp(7f), dp(3f), dp(7f), dp(3f))
        }
        val value = styledText(getString(valueRes), 12.5f, col(R.color.hint_value_text), medium = true).apply {
            tag = "schedule_hint_value_$key"
            maxLines = 1
        }
        row.addView(label, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(
            value,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8f) },
        )
        tipCard.addView(row, matchWrap().apply { topMargin = if (i == 0) 0 else dp(6f) })
    }
    col.addView(tipCard, matchWrap().apply { topMargin = dp(8f) })
    // v1.0.12 — 배치가 끝나면 화면(배너 위 뷰포트)에 남는 세로 공간만큼 시간표 30분 칸을 키워 빈 공간을 없앤다.
    col.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> act.scheduleTimetableRefit() }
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
