package com.jootaanim.kidsschedule

import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * 새 카테고리(이름 + 기존 팔레트 색) 추가 다이얼로그.
 * 일정 추가·편집 화면의 카테고리 영역 `+ 추가` 칩과 설정 화면의 `+ 카테고리 추가` 버튼에서 연다.
 * [onAdded] 는 새로 만든 커스텀 카테고리 id 를 받는다.
 */
internal fun MainActivity.showAddCategoryDialog(onAdded: (String) -> Unit = {}) {
    if (data.settings.categories.size >= ScheduleSettings.MAX_CATEGORIES) {
        toast(getString(R.string.err_category_limit, ScheduleSettings.MAX_CATEGORIES))
        return
    }
    var selectedColor = defaultNewCategoryColorKey(data)

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22f), dp(8f), dp(22f), dp(4f))
    }
    box.addView(
        styledText(getString(R.string.dialog_rename_cat_title), 12.5f, col(R.color.text_secondary), bold = true).apply {
            setPadding(dp(2f), 0, 0, dp(6f))
        }
    )
    val nameEdit = EditText(this).apply {
        hint = getString(R.string.cat_name_hint)
        setSingleLine(true)
        tag = "dialog_add_cat_name_input"
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(col(R.color.text_primary))
        setHintTextColor(col(R.color.text_muted))
        setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        background = rounded(col(R.color.fill), 12f)
    }
    box.addView(nameEdit, matchWrap())

    box.addView(
        styledText(getString(R.string.child_color), 12.5f, col(R.color.text_secondary), bold = true).apply {
            setPadding(dp(2f), dp(14f), 0, dp(8f))
        }
    )
    val colorRow = FlowLayout(this, 8f, 8f).apply {
        tag = "dialog_add_cat_colors"
    }
    val colorChips = LinkedHashMap<String, TextView>()
    fun refreshColors() {
        for ((key, chip) in colorChips) {
            val sel = key == selectedColor
            chip.text = if (sel) "✓" else ""
            chip.setTextColor(col(categoryFgRes(key)))
            chip.typeface = boldTypeface()
            chip.background = rounded(
                col(categoryBgRes(key)),
                13f,
                if (sel) 2.5f else 1f,
                col(if (sel) R.color.indigo else categoryLineRes(key)),
            )
            chip.contentDescription = getString(ScheduleMutations.paletteNameRes(key))
            chip.isSelected = sel
        }
    }
    for (key in CATEGORY_PALETTE_KEYS) {
        val chip = TextView(this).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            tag = "cat_color_$key"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            // FlowLayout 은 LayoutParams 크기를 쓰지 않으므로 최소 크기로 칩 정사각형을 만든다.
            minWidth = dp(42f)
            minHeight = dp(42f)
            setOnClickListener { selectedColor = key; refreshColors() }
        }
        colorChips[key] = chip
        colorRow.addView(chip, LinearLayout.LayoutParams(dp(42f), dp(42f)))
    }
    refreshColors()
    box.addView(colorRow, matchWrap())

    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(R.string.dialog_add_category_title)
        .setView(box)
        .setPositiveButton(R.string.btn_save, null)
        .setNegativeButton(R.string.btn_cancel, null)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val raw = nameEdit.text.toString()
            when (ScheduleMutations.checkNewCategory(data, raw, existingCategoryNames())) {
                ScheduleMutations.CategoryNameError.EMPTY_NAME -> {
                    toast(getString(R.string.err_category_required))
                    return@setOnClickListener
                }
                ScheduleMutations.CategoryNameError.DUPLICATE_NAME -> {
                    toast(getString(R.string.err_category_duplicate))
                    return@setOnClickListener
                }
                ScheduleMutations.CategoryNameError.LIMIT_REACHED -> {
                    toast(getString(R.string.err_category_limit, ScheduleSettings.MAX_CATEGORIES))
                    return@setOnClickListener
                }
                null -> Unit
            }
            val next = ScheduleMutations.addCategory(data, raw, selectedColor, existingCategoryNames())
                ?: return@setOnClickListener
            val newId = next.settings.categories.last().id
            saveData(next)
            toast(getString(R.string.toast_category_added))
            dialog.dismiss()
            onAdded(newId)
        }
    }
    dialog.show()
}

/** 현재 앱에 표시되는 모든 카테고리 이름(기본 카테고리의 언어별 이름 포함) — 중복 이름 검사용. */
internal fun MainActivity.existingCategoryNames(): List<String> =
    data.settings.categories.map { categoryDisplayName(this, data, it.id) }

/** 새 카테고리 기본 색 — 커스텀 카테고리가 아직 안 쓰는 팔레트 색 우선, 다 쓰면 순서대로 돌아가며. */
internal fun defaultNewCategoryColorKey(data: KidsScheduleData): String {
    val custom = data.settings.customCategories
    val used = custom.map { it.paletteKey }.toSet()
    return CATEGORY_PALETTE_KEYS.firstOrNull { it !in used }
        ?: CATEGORY_PALETTE_KEYS[custom.size % CATEGORY_PALETTE_KEYS.size]
}

/**
 * 카테고리 색상 변경 다이얼로그 — 기본 5종·커스텀 카테고리 모두 팔레트 10색 중에서 고른다.
 * 색상 칩을 누르면 즉시 저장·화면 갱신되고(시간표 블록·범례·편집기 칩·설정 목록), 현재 색에는 체크(✓)가 표시된다.
 * 설정 화면의 카테고리 행 ‘색상’ 버튼이나 색 견본을 눌러 연다.
 */
internal fun MainActivity.showCategoryColorDialog(categoryId: String) {
    if (data.settings.categories.none { it.id == categoryId }) return
    var selectedColor = data.settings.category(categoryId).paletteKey

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22f), dp(8f), dp(22f), dp(4f))
    }
    box.addView(
        styledText(
            getString(R.string.category_color_dialog_hint, categoryDisplayName(this, data, categoryId)),
            12.5f, col(R.color.text_secondary), bold = true,
        ).apply { setPadding(dp(2f), 0, 0, dp(10f)) }
    )

    val grid = FlowLayout(this, 10f, 10f).apply { tag = "dialog_cat_colors" }
    val chips = LinkedHashMap<String, TextView>()
    fun refreshChips() {
        for ((key, chip) in chips) {
            val sel = key == selectedColor
            chip.text = if (sel) "✓" else ""
            chip.setTextColor(col(categoryFgRes(key)))
            chip.typeface = boldTypeface()
            chip.background = rounded(
                col(categoryBgRes(key)),
                13f,
                if (sel) 2.5f else 1f,
                col(if (sel) R.color.indigo else categoryLineRes(key)),
            )
            chip.contentDescription = getString(ScheduleMutations.paletteNameRes(key))
            chip.isSelected = sel
        }
    }
    for (key in CATEGORY_PALETTE_KEYS) {
        val chip = TextView(this).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            tag = "cat_color_option_$key"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            minWidth = dp(44f)
            minHeight = dp(44f)
            setOnClickListener {
                if (key != selectedColor) {
                    selectedColor = key
                    saveData(ScheduleMutations.setCategoryColor(data, categoryId, key))
                    toast(getString(R.string.toast_category_color_changed))
                    render()
                }
                refreshChips()
            }
        }
        chips[key] = chip
        grid.addView(chip, LinearLayout.LayoutParams(dp(44f), dp(44f)))
    }
    refreshChips()
    box.addView(grid, matchWrap())

    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.category_color_title)
        .setView(box)
        .setNegativeButton(R.string.btn_close, null)
        .show()
}
