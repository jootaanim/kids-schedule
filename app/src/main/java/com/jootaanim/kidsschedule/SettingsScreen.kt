package com.jootaanim.kidsschedule

import android.content.res.ColorStateList
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat

/** ‘설정’ 화면 — 아이 관리, 표시 범위, 카테고리 이름, 언어, 데이터, 정보. */
internal fun MainActivity.buildSettingsScreen(): View {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        tag = "settings_screen"
        setPadding(dp(16f), dp(10f), dp(16f), dp(24f))
    }
    col.addView(
        styledText(getString(R.string.tab_settings), 22f, col(R.color.text_primary), bold = true).apply {
            tag = "settings_title"
        },
        matchWrap(),
    )
    col.addView(
        styledText(getString(R.string.settings_subtitle), 12.5f, col(R.color.text_secondary)).apply {
            setPadding(0, dp(4f), 0, 0)
        },
        matchWrap(),
    )

    col.addView(buildKidsCard(), matchWrap().apply { topMargin = dp(12f) })
    col.addView(buildDisplayHoursCard(), matchWrap().apply { topMargin = dp(10f) })
    col.addView(buildWeekendCard(), matchWrap().apply { topMargin = dp(10f) })
    col.addView(buildCategoriesCard(), matchWrap().apply { topMargin = dp(10f) })
    col.addView(buildLanguageCard(), matchWrap().apply { topMargin = dp(10f) })
    col.addView(buildDataCard(), matchWrap().apply { topMargin = dp(10f) })
    col.addView(buildInfoCard(), matchWrap().apply { topMargin = dp(10f) })
    return col
}

private fun MainActivity.sectionCard(title: String, tag: String): LinearLayout {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground(20f)
        setPadding(dp(16f), dp(16f), dp(16f), dp(16f))
        this.tag = tag
    }
    card.addView(
        styledText(title, 16f, col(R.color.text_primary), bold = true).apply {
            setPadding(0, 0, 0, dp(6f))
        }
    )
    return card
}

private fun MainActivity.hintText(text: String, tag: String? = null): TextView =
    styledText(text, 11.5f, col(R.color.text_muted)).apply {
        setLineSpacing(0f, 1.25f)
        if (tag != null) this.tag = tag
    }

private fun MainActivity.cardDivider(): View = View(this).apply {
    setBackgroundColor(col(R.color.divider))
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)).apply {
        topMargin = dp(10f)
        bottomMargin = dp(10f)
    }
}

private fun MainActivity.smallPill(text: String, tag: String, tint: Int, onClick: () -> Unit): TextView =
    pillButton(
        text = text,
        textColor = tint,
        bg = col(R.color.fill),
        tag = tag,
        heightDp = 28f,
        radiusDp = 9f,
        sizeSp = 11.5f,
        hPadDp = 9f,
    ).apply { setOnClickListener { onClick() } }

// ───────────────────────── 아이 관리 ─────────────────────────

private fun MainActivity.buildKidsCard(): View {
    val card = sectionCard(getString(R.string.section_kids), "settings_kids_card")
    card.addView(hintText(getString(R.string.kids_hint)))
    for ((i, child) in data.children.withIndex()) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            tag = "child_row_$i"
        }
        row.setPadding(0, dp(10f), 0, 0)
        val dot = View(this).apply {
            background = circleDrawable(avatarColor(child.colorIndex))
            tag = "child_color_dot_$i"
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(12f), dp(12f)))
        row.addView(
            styledText(childDisplayName(this, data, child), 15f, col(R.color.text_primary), bold = true).apply {
                tag = "child_name_$i"
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(7f), 0, dp(4f), 0)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        val rename = smallPill(getString(R.string.child_rename), "btn_rename_child_$i", col(R.color.text_secondary)) {
            requestRenameChild(child)
        }
        val color = smallPill(getString(R.string.child_color), "btn_color_child_$i", col(R.color.text_secondary)) {
            cycleChildColor(child)
        }
        val del = smallPill(getString(R.string.btn_delete), "btn_delete_child_$i", col(R.color.red_now)) {
            requestDeleteChild(child)
        }
        row.addView(rename)
        row.addView(color, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(4f) })
        row.addView(del, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(4f) })
        card.addView(row, matchWrap())
    }
    val canAdd = data.children.size < ScheduleSettings.MAX_CHILDREN
    val add = pillButton(
        text = getString(R.string.btn_add_child),
        textColor = if (canAdd) col(R.color.indigo) else col(R.color.text_faint),
        bg = if (canAdd) col(R.color.indigo_soft) else col(R.color.fill),
        strokeColor = if (canAdd) col(R.color.indigo_border) else 0,
        tag = "btn_add_child",
        heightDp = 36f,
        radiusDp = 11f,
        sizeSp = 13f,
    )
    add.setOnClickListener { addChild() }
    card.addView(add, matchWrap().apply { topMargin = dp(12f) })
    return card
}

// ───────────────────────── 시간표 표시 범위 ─────────────────────────

private fun MainActivity.buildDisplayHoursCard(): View {
    val card = sectionCard(getString(R.string.section_display), "settings_display_card")
    card.addView(hintText(getString(R.string.display_hours_hint)))
    card.addView(timeRow(
        label = getString(R.string.display_start),
        value = Formats.clock24(data.settings.dayStartMin),
        valueTag = "display_start_value",
        buttonTag = "btn_display_start",
        onClick = { pickDayStart() },
    ))
    card.addView(timeRow(
        label = getString(R.string.display_end),
        value = Formats.clock24(data.settings.dayEndMin),
        valueTag = "display_end_value",
        buttonTag = "btn_display_end",
        onClick = { pickDayEnd() },
    ))
    return card
}

private fun MainActivity.timeRow(label: String, value: String, valueTag: String, buttonTag: String, onClick: () -> Unit): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(10f), 0, 0)
    }
    row.addView(
        styledText(label, 14.5f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    row.addView(
        styledText(value, 15f, col(R.color.indigo), bold = true).apply { tag = valueTag },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = dp(8f)
        },
    )
    row.addView(smallPill(getString(R.string.btn_change), buttonTag, col(R.color.indigo)) { onClick() })
    return row
}

// ───────────────────────── 주말(토·일) 표시 ─────────────────────────

/** ‘토·일 표시’ 스위치 — 기본 ON(보임). 끄면 상단 토·일 탭과 전체 탭의 토·일 열이 숨겨진다. */
private fun MainActivity.buildWeekendCard(): View {
    val card = sectionCard(getString(R.string.section_weekend), "settings_weekend_card")
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        tag = "weekend_toggle_row"
    }
    row.addView(
        styledText(getString(R.string.show_weekend_label), 14.5f, col(R.color.text_primary), bold = true).apply {
            tag = "show_weekend_label"
        },
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    val toggle = SwitchCompat(this).apply {
        isChecked = showWeekend
        tag = "switch_show_weekend"
        contentDescription = getString(R.string.show_weekend_label)
        thumbTintList = ColorStateList(states, intArrayOf(col(R.color.white), col(R.color.white)))
        trackTintList = ColorStateList(states, intArrayOf(col(R.color.indigo), col(R.color.fill_strong)))
        setOnCheckedChangeListener { _, checked -> applyShowWeekend(checked) }
    }
    row.addView(
        toggle,
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
    )
    card.addView(row, matchWrap())
    card.addView(
        hintText(getString(R.string.show_weekend_hint), "show_weekend_hint").apply {
            setPadding(0, dp(8f), 0, 0)
        },
        matchWrap(),
    )
    return card
}

// ───────────────────────── 카테고리(이름 변경·추가·삭제) ─────────────────────────

private fun MainActivity.buildCategoriesCard(): View {
    val card = sectionCard(getString(R.string.section_categories), "settings_categories_card")
    card.addView(hintText(getString(R.string.categories_hint)))
    for (cat in data.settings.categories) {
        val id = cat.id
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10f), 0, 0)
            tag = "cat_row_$id"
        }
        val sw = View(this).apply {
            background = rounded(col(categoryBgRes(data, id)), 4f, 1f, col(categoryLineRes(data, id)))
        }
        row.addView(sw, LinearLayout.LayoutParams(dp(14f), dp(14f)))
        row.addView(
            styledText(categoryDisplayName(this, data, id), 14.5f, col(categoryFgRes(data, id)), bold = true).apply {
                tag = "cat_name_$id"
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8f), 0, dp(4f), 0)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        if (!cat.isCustom && cat.customName != null) {
            row.addView(
                smallPill(getString(R.string.btn_default), "btn_default_cat_$id", col(R.color.text_secondary)) {
                    saveData(ScheduleMutations.renameCategory(data, id, ""))
                    toast(getString(R.string.toast_category_renamed))
                    render()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = dp(4f)
                },
            )
        }
        row.addView(smallPill(getString(R.string.child_rename), "btn_rename_cat_$id", col(R.color.indigo)) {
            requestRenameCategory(id)
        })
        if (cat.isCustom) {
            row.addView(
                smallPill(getString(R.string.btn_delete), "btn_delete_cat_$id", col(R.color.red_now)) {
                    requestDeleteCategory(cat)
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    leftMargin = dp(4f)
                },
            )
        }
        card.addView(row, matchWrap())
    }
    val add = pillButton(
        text = getString(R.string.btn_add_category_full),
        textColor = col(R.color.indigo),
        bg = col(R.color.indigo_soft),
        strokeColor = col(R.color.indigo_border),
        tag = "btn_add_category",
        heightDp = 36f,
        radiusDp = 11f,
        sizeSp = 13f,
    )
    add.setOnClickListener { showAddCategoryDialog { render() } }
    card.addView(add, matchWrap().apply { topMargin = dp(12f) })
    return card
}

// ───────────────────────── 언어 ─────────────────────────

private fun MainActivity.buildLanguageCard(): View {
    val card = sectionCard(getString(R.string.section_language), "settings_language_card")
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4f), 0, 0)
    }
    row.addView(
        styledText(getString(R.string.language_label), 14.5f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    row.addView(
        styledText(languageDisplayName(), 13.5f, col(R.color.indigo), bold = true).apply { tag = "language_value" },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = dp(8f)
        },
    )
    row.addView(smallPill(getString(R.string.btn_change), "btn_language", col(R.color.indigo)) { showLanguageDialog() })
    card.addView(row, matchWrap())
    return card
}

/** 현재 언어 설정의 표시 이름. */
internal fun MainActivity.languageDisplayName(): String = when (currentLanguageTag()) {
    "" -> getString(R.string.language_system)
    "ko" -> "한국어"
    "en" -> "English"
    "ja" -> "日本語"
    "zh-TW" -> "繁體中文"
    "es" -> "Español"
    "pt-BR" -> "Português (Brasil)"
    "de" -> "Deutsch"
    "fr" -> "Français"
    "id" -> "Bahasa Indonesia"
    "vi" -> "Tiếng Việt"
    else -> getString(R.string.language_system)
}

// ───────────────────────── 데이터 ─────────────────────────

private fun MainActivity.buildDataCard(): View {
    val card = sectionCard(getString(R.string.section_data), "settings_data_card")
    card.addView(actionRow(
        title = getString(R.string.reseed_title),
        sub = getString(R.string.reseed_sub),
        tag = "btn_reseed_sample",
        onClick = { confirmReseedSample() },
    ))
    card.addView(cardDivider())
    card.addView(actionRow(
        title = getString(R.string.reset_title),
        sub = getString(R.string.reset_sub),
        tag = "btn_reset_all",
        tint = col(R.color.red_now),
        onClick = { confirmResetAll() },
    ))
    return card
}

private fun MainActivity.actionRow(title: String, sub: String, tag: String, tint: Int = col(R.color.text_primary), onClick: () -> Unit): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        isFocusable = true
        this.tag = tag
        background = rippleBg(col(R.color.card), 12f)
        setOnClickListener { onClick() }
    }
    row.addView(styledText(title, 14.5f, tint, bold = true))
    row.addView(
        styledText(sub, 11.5f, col(R.color.text_muted)).apply { setPadding(0, dp(3f), 0, 0) }
    )
    return row
}

// ───────────────────────── 정보 ─────────────────────────

private fun MainActivity.buildInfoCard(): View {
    val card = sectionCard(getString(R.string.section_info), "settings_info_card")
    val privacy = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        tag = "btn_privacy_policy"
        setOnClickListener { openPrivacyPolicy() }
    }
    privacy.addView(
        styledText(getString(R.string.privacy_policy), 14.5f, col(R.color.indigo), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    privacy.addView(styledText("›", 16f, col(R.color.text_muted), bold = true))
    card.addView(privacy, matchWrap())
    card.addView(cardDivider())

    val versionRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    versionRow.addView(
        styledText(getString(R.string.app_version), 14.5f, col(R.color.text_primary), bold = true),
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
    )
    versionRow.addView(
        styledText(getString(R.string.app_version_label), 14f, col(R.color.text_secondary), bold = true).apply {
            tag = "app_version"
        }
    )
    card.addView(versionRow, matchWrap())
    card.addView(cardDivider())
    card.addView(hintText(getString(R.string.local_only_notice), "local_only_notice"))
    card.addView(
        hintText(getString(R.string.admob_notice), "admob_notice").apply {
            setPadding(0, dp(8f), 0, 0)
        }
    )
    return card
}
