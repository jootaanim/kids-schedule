package com.jootaanim.kidsschedule

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * 상단 요일 묶음 탭 계산 순수 로직.
 *
 * 탭마다 화면 태그·선택 상태에 쓰는 고정 슬롯 번호가 있다.
 *  - 0: 오늘(SEG_TODAY)
 *  - 1: 기본 월·화, 2: 기본 수~금, 3: 기본 토·일
 *  - 5, 6, …: 사용자가 추가한 탭(추가 순서대로)
 *  - 4: 전체(SEG_ALL)
 * 기본 설정일 때 기존 5탭(오늘 | 월·화 | 수~금 | 토·일 | 전체)의 순서·태그가 그대로 유지된다.
 */
object ScheduleTabs {
    const val SLOT_TODAY = 0
    const val SLOT_MON_TUE = 1
    const val SLOT_WED_FRI = 2
    const val SLOT_SAT_SUN = 3
    const val SLOT_ALL = 4
    const val SLOT_CUSTOM_BASE = 5

    private val DEFAULT_SLOTS = mapOf(
        "tab_mon_tue" to SLOT_MON_TUE,
        "tab_wed_fri" to SLOT_WED_FRI,
        "tab_sat_sun" to SLOT_SAT_SUN,
    )

    enum class Kind { TODAY, DAY_TAB, ALL }

    data class VisibleTab(
        val slot: Int,
        val kind: Kind,
        val tab: DayTab? = null,
        /** 토·일 표시 설정을 반영한 실제 표시 요일(1=월 … 7=일, 오름차순). */
        val days: List<Int> = emptyList(),
    )

    fun slotOf(settings: ScheduleSettings, tabId: String): Int? {
        DEFAULT_SLOTS[tabId]?.let { return it }
        val customs = settings.dayTabs.filter { it.id !in DEFAULT_DAY_TAB_IDS }
        val idx = customs.indexOfFirst { it.id == tabId }
        return if (idx >= 0) SLOT_CUSTOM_BASE + idx else null
    }

    /** 지금 화면에 보여 줄 탭 목록(왼쪽→오른쪽 순서). */
    fun visibleTabs(settings: ScheduleSettings, showWeekend: Boolean): List<VisibleTab> {
        val out = ArrayList<VisibleTab>()
        if (settings.showTodayTab) {
            out.add(VisibleTab(SLOT_TODAY, Kind.TODAY))
        }
        for (t in settings.dayTabs) {
            val days = t.visibleDays(showWeekend)
            if (days.isEmpty()) continue
            val slot = slotOf(settings, t.id) ?: continue
            out.add(VisibleTab(slot, Kind.DAY_TAB, t, days))
        }
        if (settings.showAllTab) {
            val days = if (showWeekend) (1..7).toList() else (1..5).toList()
            out.add(VisibleTab(SLOT_ALL, Kind.ALL, days = days))
        }
        return out
    }

    /** 지금 선택할 수 없는 탭이 됐을 때 돌아갈 슬롯 — 오늘 → 전체 → 첫 탭 순. */
    fun fallbackSlot(settings: ScheduleSettings, showWeekend: Boolean): Int {
        val visible = visibleTabs(settings, showWeekend)
        visible.firstOrNull { it.kind == Kind.TODAY }?.let { return it.slot }
        visible.firstOrNull { it.kind == Kind.ALL }?.let { return it.slot }
        return visible.firstOrNull()?.slot ?: SLOT_TODAY
    }

    /**
     * 앱을 처음 열 때 기본 선택 슬롯 — 오늘 요일이 포함된 첫 번째 요일 묶음 탭.
     * 매칭되는 탭이 없으면 오늘 → 전체 순으로 폴백한다.
     */
    fun defaultSlotForToday(settings: ScheduleSettings, showWeekend: Boolean, todayDow: Int): Int {
        val visible = visibleTabs(settings, showWeekend)
        visible.firstOrNull { it.kind == Kind.DAY_TAB && todayDow in it.days }?.let { return it.slot }
        return fallbackSlot(settings, showWeekend)
    }

    /** 슬롯에 해당하는 요일들이 그 주(월요일 기준)에서 갖는 날짜 목록. 오늘·전체는 호출하는 쪽에서 처리한다. */
    fun datesForTabDays(days: List<Int>, monday: LocalDate): List<LocalDate> =
        days.map { monday.plusDays((it - 1).toLong()) }

    /** 슬롯의 표시 이름(오늘·전체·요일 탭 모두). 보이지 않는 슬롯이면 null. */
    fun labelForSlot(ctx: Context, settings: ScheduleSettings, showWeekend: Boolean, slot: Int): String? {
        val entry = visibleTabs(settings, showWeekend).firstOrNull { it.slot == slot } ?: return null
        return when (entry.kind) {
            Kind.TODAY -> ctx.getString(R.string.seg_today)
            Kind.ALL -> ctx.getString(R.string.seg_all)
            Kind.DAY_TAB -> dayTabLabel(ctx, entry.tab!!)
        }
    }
}

/** 요일 짧은 이름(현재 컨텍스트 로케일 기준 — 위젯에서도 안전하게 쓰도록 AppLocale 에 의존하지 않는다). */
fun weekdayShortIn(ctx: Context, dow: Int): String {
    val locale: Locale = ctx.resources.configuration.locales.get(0)
    return DayOfWeek.of(dow).getDisplayName(TextStyle.SHORT, locale)
}

/** 요일 요약 문자열(예: “월·수·금”). */
fun daySummaryLabel(ctx: Context, days: Collection<Int>): String =
    days.filter { it in 1..7 }.sorted().joinToString("·") { weekdayShortIn(ctx, it) }

/**
 * 요일 탭 표시 이름 — 사용자가 정한 이름이 있으면 그것,
 * 기본 프리셋(월·화 / 수~금 / 토·일)은 기존 번역 이름, 그 밖에는 요일 요약(월·수·금)을 자동으로 만든다.
 */
fun dayTabLabel(ctx: Context, tab: DayTab): String {
    tab.customName?.takeIf { it.isNotBlank() }?.let { return it }
    val defaultRes = when (tab.id) {
        "tab_mon_tue" -> R.string.seg_mon_tue
        "tab_wed_fri" -> R.string.seg_wed_fri
        "tab_sat_sun" -> R.string.seg_sat_sun
        else -> 0
    }
    val defaultDays = when (tab.id) {
        "tab_mon_tue" -> setOf(1, 2)
        "tab_wed_fri" -> setOf(3, 4, 5)
        "tab_sat_sun" -> setOf(6, 7)
        else -> null
    }
    if (defaultRes != 0 && defaultDays != null && tab.days == defaultDays) {
        return ctx.getString(defaultRes)
    }
    return daySummaryLabel(ctx, tab.days)
}
