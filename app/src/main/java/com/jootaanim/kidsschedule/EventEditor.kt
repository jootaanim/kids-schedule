package com.jootaanim.kidsschedule

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/**
 * 일정 추가·편집 다이얼로그.
 * 빈 칸을 누르면 [prefillDate]·[prefillChildId]·[prefillSlotMin] 이 채워진 채로, 블록을 누르면 [existing] 값으로 연다.
 */
internal fun MainActivity.showEventEditor(
    existing: ScheduleEvent? = null,
    prefillDate: LocalDate? = null,
    prefillChildId: String? = null,
    prefillSlotMin: Int? = null,
) {
    if (data.children.isEmpty()) return
    val isEdit = existing != null

    var childId = existing?.childId?.takeIf { id -> data.children.any { it.id == id } }
        ?: prefillChildId?.takeIf { id -> data.children.any { it.id == id } }
        ?: data.children.first().id
    var categoryId = existing?.categoryId?.takeIf { id -> data.settings.categories.any { it.id == id } }
        ?: data.settings.categories.firstOrNull()?.id ?: "school"
    var weekly = existing?.isWeekly ?: true
    var oneOffDate = existing?.oneOffDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: prefillDate ?: AppClock.today()
    val weekdays = HashSet<Int>()
    if (existing != null && existing.isWeekly) weekdays.addAll(existing.weekdays)
    if (weekdays.isEmpty()) weekdays.add(oneOffDate.dayOfWeek.value)
    var startMin = existing?.startMin ?: prefillSlotMin ?: (15 * 60)
    var endMin = existing?.endMin ?: ((startMin + 60).coerceAtMost(23 * 60 + 30))
    if (endMin <= startMin) endMin = (startMin + 30).coerceAtMost(23 * 60 + 30)
    var pickupMin = existing?.pickupMin
    var dropoffMin = existing?.dropoffMin

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22f), dp(4f), dp(22f), dp(4f))
    }

    lateinit var refreshUi: () -> Unit

    fun labelText(res: Int): TextView =
        styledText(getString(res), 12.5f, col(R.color.text_secondary), bold = true).apply {
            setPadding(dp(2f), dp(10f), 0, dp(6f))
        }

    // ── 일정명 ──
    box.addView(labelText(R.string.field_title))
    val titleEdit = EditText(this).apply {
        setText(existing?.title ?: "")
        hint = getString(R.string.field_title_hint)
        setSingleLine(true)
        tag = "edit_title"
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(col(R.color.text_primary))
        setHintTextColor(col(R.color.text_muted))
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        background = rounded(col(R.color.fill), 12f)
    }
    box.addView(titleEdit, matchWrap())

    // ── 아이 선택 ──
    box.addView(labelText(R.string.field_child))
    val childRow = FlowLayout(this, 6f, 6f)
    val childChips = ArrayList<Pair<TextView, String>>()
    for ((i, child) in data.children.withIndex()) {
        val chip = pillButton(
            text = childDisplayName(this, data, child),
            textColor = col(R.color.text_secondary),
            bg = col(R.color.fill),
            tag = "edit_child_$i",
            heightDp = 36f,
            radiusDp = 11f,
            sizeSp = 13f,
        )
        chip.setOnClickListener { childId = child.id; refreshUi() }
        childChips.add(chip to child.id)
        childRow.addView(chip)
    }
    box.addView(childRow, matchWrap())

    // ── 카테고리 선택(기본 5종 + 사용자가 추가한 카테고리 + ‘+ 추가’) ──
    box.addView(labelText(R.string.field_category))
    val catRow = FlowLayout(this, 6f, 6f)
    val catChips = ArrayList<Pair<TextView, String>>()
    fun rebuildCategoryChips() {
        catRow.removeAllViews()
        catChips.clear()
        for (cat in data.settings.categories) {
            val id = cat.id
            val chip = pillButton(
                text = categoryDisplayName(this, data, id),
                textColor = col(R.color.text_secondary),
                bg = col(R.color.fill),
                tag = "edit_cat_$id",
                heightDp = 36f,
                radiusDp = 11f,
                sizeSp = 13f,
            )
            chip.setOnClickListener { categoryId = id; refreshUi() }
            catChips.add(chip to id)
            catRow.addView(chip)
        }
        val addChip = pillButton(
            text = getString(R.string.btn_add_category),
            textColor = col(R.color.indigo),
            bg = col(R.color.indigo_soft),
            strokeColor = col(R.color.indigo_border),
            tag = "edit_cat_add",
            heightDp = 36f,
            radiusDp = 11f,
            sizeSp = 13f,
        )
        addChip.setOnClickListener {
            showAddCategoryDialog { newId ->
                categoryId = newId
                rebuildCategoryChips()
                refreshUi()
                // 편집기 뒤의 시간표·범례도 새 카테고리를 바로 반영한다.
                render()
            }
        }
        catRow.addView(addChip)
    }
    rebuildCategoryChips()
    box.addView(catRow, matchWrap())

    // ── 반복 ──
    box.addView(labelText(R.string.field_repeat))
    val repeatRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val chipWeekly = pillButton(
        text = getString(R.string.repeat_weekly), textColor = col(R.color.text_secondary), bg = col(R.color.fill),
        tag = "edit_repeat_weekly", heightDp = 36f, radiusDp = 11f, sizeSp = 13f, hPadDp = 4f,
    )
    val chipOnce = pillButton(
        text = getString(R.string.repeat_once), textColor = col(R.color.text_secondary), bg = col(R.color.fill),
        tag = "edit_repeat_once", heightDp = 36f, radiusDp = 11f, sizeSp = 13f, hPadDp = 4f,
    )
    chipWeekly.setOnClickListener { weekly = true; refreshUi() }
    chipOnce.setOnClickListener { weekly = false; refreshUi() }
    repeatRow.addView(chipWeekly, LinearLayout.LayoutParams(0, dp(36f), 1f))
    repeatRow.addView(chipOnce, LinearLayout.LayoutParams(0, dp(36f), 1f).apply { leftMargin = dp(6f) })
    box.addView(repeatRow, matchWrap())

    // ── 요일(매주 반복) ──
    val weekRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        tag = "edit_weekday_row"
    }
    val dayChips = HashMap<Int, TextView>()
    for (dow in 1..7) {
        val chip = TextView(this).apply {
            text = Formats.weekdayNarrow(DayOfWeek.of(dow))
            gravity = Gravity.CENTER
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            tag = "edit_day_$dow"
            setOnClickListener {
                if (!weekdays.add(dow)) weekdays.remove(dow)
                refreshUi()
            }
        }
        dayChips[dow] = chip
        weekRow.addView(chip, LinearLayout.LayoutParams(0, dp(36f), 1f).apply { leftMargin = if (dow == 1) 0 else dp(4f) })
    }
    val weekdayLabel = labelText(R.string.field_weekdays).apply { tag = "edit_weekday_label" }
    box.addView(weekdayLabel)
    box.addView(weekRow, matchWrap())

    // ── 날짜(특정 날짜만) ──
    val dateBox = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "edit_date_container"
    }
    dateBox.addView(labelText(R.string.field_date))
    val dateBtn = pillButton(
        text = Formats.fullDate(oneOffDate), textColor = col(R.color.indigo), bg = col(R.color.indigo_soft),
        strokeColor = col(R.color.indigo_border), tag = "edit_date", heightDp = 42f, radiusDp = 12f, sizeSp = 14f,
    )
    dateBtn.setOnClickListener {
        DatePickerDialog(this, { _, y, m, d ->
            oneOffDate = LocalDate.of(y, m + 1, d)
            refreshUi()
        }, oneOffDate.year, oneOffDate.monthValue - 1, oneOffDate.dayOfMonth).show()
    }
    dateBox.addView(dateBtn, matchWrap())
    box.addView(dateBox, matchWrap())

    // ── 시작·종료 시각 ──
    val timeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val startCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    startCol.addView(labelText(R.string.field_start))
    val startBtn = pillButton(
        text = Formats.clock24(startMin), textColor = col(R.color.indigo), bg = col(R.color.indigo_soft),
        strokeColor = col(R.color.indigo_border), tag = "edit_start", heightDp = 42f, radiusDp = 12f, sizeSp = 15f,
    )
    startBtn.setOnClickListener {
        TimePickerDialog(this, { _, h, m ->
            startMin = h * 60 + m
            refreshUi()
        }, startMin / 60, startMin % 60, true).show()
    }
    startCol.addView(startBtn, matchWrap())
    val endCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    endCol.addView(labelText(R.string.field_end))
    val endBtn = pillButton(
        text = Formats.clock24(endMin), textColor = col(R.color.indigo), bg = col(R.color.indigo_soft),
        strokeColor = col(R.color.indigo_border), tag = "edit_end", heightDp = 42f, radiusDp = 12f, sizeSp = 15f,
    )
    endBtn.setOnClickListener {
        TimePickerDialog(this, { _, h, m ->
            endMin = h * 60 + m
            refreshUi()
        }, (endMin / 60) % 24, endMin % 60, true).show()
    }
    endCol.addView(endBtn, matchWrap())
    timeRow.addView(startCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    timeRow.addView(endCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8f) })
    box.addView(timeRow, matchWrap())

    // ── 승차·하차 시각(선택) ──
    val pickupBtn = pillButton(
        text = getString(R.string.value_none), textColor = col(R.color.text_secondary), bg = col(R.color.fill),
        tag = "edit_pickup_btn", heightDp = 34f, radiusDp = 11f, sizeSp = 13f,
    )
    pickupBtn.setOnClickListener {
        val cur = pickupMin ?: startMin
        TimePickerDialog(this, { _, h, m ->
            pickupMin = h * 60 + m
            refreshUi()
        }, (cur / 60) % 24, cur % 60, true).show()
    }
    val pickupClear = pillButton(
        text = "✕", textColor = col(R.color.red_now), bg = col(R.color.fill),
        tag = "edit_pickup_clear", heightDp = 34f, radiusDp = 11f, sizeSp = 13f, hPadDp = 10f,
    )
    pickupClear.setOnClickListener { pickupMin = null; refreshUi() }
    box.addView(timeWithClearRow(R.string.field_pickup, pickupBtn, pickupClear), matchWrap())

    val dropoffBtn = pillButton(
        text = getString(R.string.value_none), textColor = col(R.color.text_secondary), bg = col(R.color.fill),
        tag = "edit_dropoff_btn", heightDp = 34f, radiusDp = 11f, sizeSp = 13f,
    )
    dropoffBtn.setOnClickListener {
        val cur = dropoffMin ?: endMin
        TimePickerDialog(this, { _, h, m ->
            dropoffMin = h * 60 + m
            refreshUi()
        }, (cur / 60) % 24, cur % 60, true).show()
    }
    val dropoffClear = pillButton(
        text = "✕", textColor = col(R.color.red_now), bg = col(R.color.fill),
        tag = "edit_dropoff_clear", heightDp = 34f, radiusDp = 11f, sizeSp = 13f, hPadDp = 10f,
    )
    dropoffClear.setOnClickListener { dropoffMin = null; refreshUi() }
    box.addView(timeWithClearRow(R.string.field_dropoff, dropoffBtn, dropoffClear), matchWrap())

    // ── 메모 ──
    box.addView(labelText(R.string.field_memo))
    val memoEdit = EditText(this).apply {
        setText(existing?.memo ?: "")
        hint = getString(R.string.field_memo_hint)
        tag = "edit_memo"
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(col(R.color.text_primary))
        setHintTextColor(col(R.color.text_muted))
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        minLines = 2
        gravity = Gravity.TOP
        background = rounded(col(R.color.fill), 12f)
    }
    box.addView(memoEdit, matchWrap())

    refreshUi = {
        for ((chip, id) in childChips) {
            val sel = id == childId
            chip.setTextColor(col(if (sel) R.color.white else R.color.text_secondary))
            chip.background = if (sel) rounded(col(R.color.indigo), 11f) else rounded(col(R.color.fill), 11f)
        }
        for ((chip, id) in catChips) {
            val sel = id == categoryId
            chip.setTextColor(col(if (sel) categoryFgRes(data, id) else R.color.text_secondary))
            chip.background = if (sel) rounded(col(categoryBgRes(data, id)), 11f, 1.2f, col(categoryLineRes(data, id))) else rounded(col(R.color.fill), 11f)
        }
        for ((chip, sel) in listOf(chipWeekly to weekly, chipOnce to !weekly)) {
            chip.setTextColor(col(if (sel) R.color.indigo else R.color.text_secondary))
            chip.background = if (sel) rounded(col(R.color.indigo_soft), 11f, 1.2f, col(R.color.indigo_border)) else rounded(col(R.color.fill), 11f)
        }
        val weekVisible = if (weekly) View.VISIBLE else View.GONE
        weekRow.visibility = weekVisible
        weekdayLabel.visibility = weekVisible
        dateBox.visibility = if (weekly) View.GONE else View.VISIBLE
        dateBtn.text = Formats.fullDate(oneOffDate)
        for ((dow, chip) in dayChips) {
            val sel = dow in weekdays
            chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f)
            chip.setTextColor(col(if (sel) R.color.white else R.color.text_secondary))
            chip.typeface = if (sel) boldTypeface() else mediumTypeface()
            chip.background = if (sel) rounded(col(R.color.indigo), 11f) else rounded(col(R.color.fill), 11f)
        }
        startBtn.text = Formats.clock24(startMin)
        endBtn.text = Formats.clock24(endMin)
        pickupBtn.text = pickupMin?.let { Formats.clock24(it) } ?: getString(R.string.value_none)
        pickupBtn.setTextColor(col(if (pickupMin != null) R.color.indigo else R.color.text_secondary))
        pickupClear.visibility = if (pickupMin != null) View.VISIBLE else View.GONE
        dropoffBtn.text = dropoffMin?.let { Formats.clock24(it) } ?: getString(R.string.value_none)
        dropoffBtn.setTextColor(col(if (dropoffMin != null) R.color.indigo else R.color.text_secondary))
        dropoffClear.visibility = if (dropoffMin != null) View.VISIBLE else View.GONE
    }
    refreshUi()

    val scroll = ScrollView(this).apply {
        tag = "editor_scroll"
        addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    val builder = MaterialAlertDialogBuilder(this)
        .setTitle(if (isEdit) R.string.editor_title_edit else R.string.editor_title_add)
        .setView(scroll)
        .setPositiveButton(R.string.btn_save, null)
        .setNegativeButton(R.string.btn_cancel, null)
    if (isEdit) builder.setNeutralButton(R.string.btn_delete, null)

    val dialog: AlertDialog = builder.create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val t = titleEdit.text.toString().trim()
            if (t.isEmpty()) {
                toast(getString(R.string.err_title_required))
                return@setOnClickListener
            }
            if (endMin <= startMin) {
                toast(getString(R.string.err_time_order))
                return@setOnClickListener
            }
            if (weekly && weekdays.isEmpty()) {
                toast(getString(R.string.err_no_weekday))
                return@setOnClickListener
            }
            val event = ScheduleEvent(
                id = existing?.id ?: ("e_" + System.currentTimeMillis().toString(36) + "_" + Random.nextInt(1000, 9999)),
                childId = childId,
                categoryId = categoryId,
                title = t.take(40),
                weekdays = if (weekly) weekdays.toSet() else emptySet(),
                oneOffDate = if (weekly) null else oneOffDate.toString(),
                startMin = startMin,
                endMin = endMin,
                pickupMin = pickupMin,
                dropoffMin = dropoffMin,
                memo = memoEdit.text.toString().trim().take(200),
            )
            saveData(ScheduleMutations.upsertEvent(data, event))
            dialog.dismiss()
            render()
            toast(getString(if (isEdit) R.string.toast_event_updated else R.string.toast_event_added))
        }
        if (isEdit && existing != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.dismiss()
                confirmDeleteEvent(existing)
            }
        }
    }
    dialog.show()
}

private fun MainActivity.timeWithClearRow(labelRes: Int, valueBtn: TextView, clearBtn: TextView): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(
        styledText(getString(labelRes), 13f, col(R.color.text_primary), medium = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    row.addView(valueBtn)
    row.addView(
        clearBtn,
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(6f)
        },
    )
    row.setPadding(0, dp(8f), 0, 0)
    return row
}

internal fun MainActivity.confirmDeleteEvent(event: ScheduleEvent) {
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.dialog_delete_event_title)
        .setMessage(getString(R.string.dialog_delete_event_msg, event.title))
        .setPositiveButton(R.string.btn_delete) { _, _ ->
            saveData(ScheduleMutations.deleteEvent(data, event.id))
            render()
            toast(getString(R.string.toast_event_deleted))
        }
        .setNegativeButton(R.string.btn_cancel, null)
        .show()
}
