package com.jootaanim.kidsschedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** 한 아이 컬럼 안에서 겹치는 일정을 나눠 놓은 결과. */
data class PlacedEvent(
    val event: ScheduleEvent,
    val lane: Int,
    val laneCount: Int,
    /** 표시 범위 위쪽으로 잘렸는지 (일정이 표시 시작 시각보다 먼저 시작). */
    val clipTop: Boolean,
    /** 표시 범위 아래쪽으로 잘렸는지. */
    val clipBottom: Boolean,
)

/**
 * 시간표 계산 순수 로직(시계·안드로이드 리소스에 의존하지 않는다).
 */
object ScheduleLogic {

    /** 그 날짜가 속한 주의 월요일. */
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** 월요일부터 일요일까지 7일. */
    fun weekDates(monday: LocalDate): List<LocalDate> =
        (0..6).map { monday.plusDays(it.toLong()) }

    /** 월요일부터 금요일까지 5일(주말 숨김 시 ‘전체’ 보기). */
    fun weekdayDates(monday: LocalDate): List<LocalDate> =
        (0..4).map { monday.plusDays(it.toLong()) }

    /** 표시 범위(분) 안의 30분 칸 수. */
    fun rowCount(dayStartMin: Int, dayEndMin: Int): Int {
        val span = (dayEndMin - dayStartMin).coerceAtLeast(ScheduleSettings.STEP_MIN)
        return (span + ScheduleSettings.STEP_MIN - 1) / ScheduleSettings.STEP_MIN
    }

    /** 특정 날짜의 일정(숨긴 카테고리 제외, 시작 시각 순). */
    fun eventsOn(
        data: KidsScheduleData,
        date: LocalDate,
        hiddenCategories: Set<String> = emptySet(),
    ): List<ScheduleEvent> {
        val childIds = data.children.map { it.id }.toSet()
        return data.events
            .filter { it.childId in childIds && it.categoryId !in hiddenCategories && it.occursOn(date) }
            .sortedWith(compareBy({ it.startMin }, { it.endMin }, { it.title }, { it.id }))
    }

    /** 특정 날짜·아이의 일정(시작 시각 순). */
    fun eventsForChildOn(
        data: KidsScheduleData,
        childId: String,
        date: LocalDate,
        hiddenCategories: Set<String> = emptySet(),
    ): List<ScheduleEvent> =
        eventsOn(data, date, hiddenCategories).filter { it.childId == childId }

    /** 겹치는 일정에 레인(가로 칸)을 배정하고 표시 범위로 잘라 낸다. */
    fun placeEvents(
        events: List<ScheduleEvent>,
        rangeStartMin: Int,
        rangeEndMin: Int,
    ): List<PlacedEvent> {
        val visible = events
            .filter { it.endMin > rangeStartMin && it.startMin < rangeEndMin && it.endMin > it.startMin }
            .sortedWith(compareBy({ it.startMin }, { it.endMin }, { it.id }))
        if (visible.isEmpty()) return emptyList()

        // 겹침 연결 그룹(클러스터)으로 나누고, 각 클러스터 안에서 그리디하게 레인을 배정한다.
        val out = ArrayList<PlacedEvent>(visible.size)
        var cluster = ArrayList<Pair<ScheduleEvent, Int>>()
        var laneEnds = ArrayList<Int>()
        var clusterEnd = Int.MIN_VALUE

        fun flush() {
            if (cluster.isEmpty()) return
            val laneCount = laneEnds.size
            for ((ev, lane) in cluster) {
                out.add(
                    PlacedEvent(
                        event = ev,
                        lane = lane,
                        laneCount = laneCount,
                        clipTop = ev.startMin < rangeStartMin,
                        clipBottom = ev.endMin > rangeEndMin,
                    )
                )
            }
            cluster = ArrayList()
            laneEnds = ArrayList()
            clusterEnd = Int.MIN_VALUE
        }

        for (ev in visible) {
            if (cluster.isNotEmpty() && ev.startMin >= clusterEnd) flush()
            var assigned = -1
            for (i in laneEnds.indices) {
                if (laneEnds[i] <= ev.startMin) {
                    assigned = i
                    break
                }
            }
            if (assigned < 0) {
                assigned = laneEnds.size
                laneEnds.add(ev.endMin)
            } else {
                laneEnds[assigned] = ev.endMin
            }
            cluster.add(ev to assigned)
            clusterEnd = maxOf(clusterEnd, ev.endMin)
        }
        flush()
        return out.sortedWith(compareBy({ it.event.startMin }, { it.lane }))
    }

    /** 빨간 현재 시간 가로줄이 보일 조건 — 오늘 날짜이고 표시 범위 안(양 끝 포함)일 때. */
    fun isNowLineVisible(nowMinute: Int, dayStartMin: Int, dayEndMin: Int): Boolean =
        nowMinute in dayStartMin..dayEndMin

    /** 범위 안에서 현재 시각이 놓이는 세로 비율(0f = 시작, 1f = 종료). */
    fun nowLineFraction(nowMinute: Int, dayStartMin: Int, dayEndMin: Int): Float {
        val span = (dayEndMin - dayStartMin).coerceAtLeast(1)
        return ((nowMinute - dayStartMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    /** “2:10” 형태의 시각 문자열(오전/오후 구분 없는 12시간제, 시간표 표기용). */
    fun clock(minute: Int): String {
        if (minute == 1440) return "12:00"
        val m = ((minute % 1440) + 1440) % 1440
        val h = m / 60
        val mm = m % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12:" + mm.toString().padStart(2, '0')
    }

    /** “13:00” 형태의 24시간제 표기(설정·편집 화면용). */
    fun clock24(minute: Int): String {
        if (minute == 1440) return "24:00"
        val m = ((minute % 1440) + 1440) % 1440
        val h = m / 60
        val mm = m % 60
        return h.toString().padStart(2, '0') + ":" + mm.toString().padStart(2, '0')
    }

    /** 칸 라벨 “1:00~1:30”. */
    fun slotLabel(startMin: Int, endMin: Int, startFmt: String, endFmt: String, joinFmt: String): String =
        joinFmt.format(clock(startMin), clock(endMin))
}

/** 데이터 변경 헬퍼(저장은 호출하는 쪽에서 한다). */
object ScheduleMutations {

    fun upsertEvent(data: KidsScheduleData, event: ScheduleEvent): KidsScheduleData {
        val idx = data.events.indexOfFirst { it.id == event.id }
        val events = if (idx >= 0) {
            data.events.toMutableList().also { it[idx] = event }
        } else {
            data.events + event
        }
        return data.copy(events = events)
    }

    fun deleteEvent(data: KidsScheduleData, eventId: String): KidsScheduleData =
        data.copy(events = data.events.filterNot { it.id == eventId })

    fun nextChildId(data: KidsScheduleData): String {
        var n = 1
        val used = data.children.map { it.id }.toSet()
        while ("c$n" in used) n++
        return "c$n"
    }

    /** 새 아이 추가(최대 4명). 색상은 기존 아이가 안 쓴 팔레트 색을 우선 고른다. */
    fun addChild(data: KidsScheduleData): KidsScheduleData? {
        if (data.children.size >= ScheduleSettings.MAX_CHILDREN) return null
        val usedColors = data.children.map { it.colorIndex }.toSet()
        val color = AVATAR_COLORS.indices.firstOrNull { it !in usedColors } ?: (data.children.size % AVATAR_COLORS.size)
        return data.copy(children = data.children + Child(id = nextChildId(data), customName = null, colorIndex = color))
    }

    fun renameChild(data: KidsScheduleData, childId: String, name: String): KidsScheduleData {
        val trimmed = name.trim().take(20)
        return data.copy(children = data.children.map {
            if (it.id == childId) it.copy(customName = trimmed.ifEmpty { null }) else it
        })
    }

    fun setChildColor(data: KidsScheduleData, childId: String, colorIndex: Int): KidsScheduleData {
        val c = ((colorIndex % AVATAR_COLORS.size) + AVATAR_COLORS.size) % AVATAR_COLORS.size
        return data.copy(children = data.children.map { if (it.id == childId) it.copy(colorIndex = c) else it })
    }

    /** 아이 삭제(최소 1명 유지). 그 아이의 일정도 함께 삭제한다. */
    fun deleteChild(data: KidsScheduleData, childId: String): KidsScheduleData? {
        if (data.children.size <= ScheduleSettings.MIN_CHILDREN) return null
        return data.copy(
            children = data.children.filterNot { it.id == childId },
            events = data.events.filterNot { it.childId == childId },
        )
    }

    fun renameCategory(data: KidsScheduleData, categoryId: String, name: String): KidsScheduleData {
        val trimmed = normalizeCategoryName(name)
        return data.copy(
            settings = data.settings.copy(
                categories = data.settings.categories.map {
                    if (it.id == categoryId) it.copy(customName = trimmed.ifEmpty { null }) else it
                }
            )
        )
    }

    /** 카테고리 이름 정리 — 앞뒤 공백 제거, 연속 공백 하나로, 최대 길이로 제한. */
    fun normalizeCategoryName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(ScheduleSettings.CATEGORY_NAME_MAX)

    /** 새 카테고리 이름 검사 결과. */
    enum class CategoryNameError { EMPTY_NAME, DUPLICATE_NAME, LIMIT_REACHED }

    /**
     * 새 카테고리 이름 검사.
     * @param existingNames 화면에 보이는 기존 카테고리 이름(기본 카테고리의 언어별 이름 포함 — 호출하는 쪽에서 넘긴다).
     */
    fun checkNewCategory(
        data: KidsScheduleData,
        rawName: String,
        existingNames: Collection<String> = emptyList(),
    ): CategoryNameError? {
        val name = normalizeCategoryName(rawName)
        if (name.isEmpty()) return CategoryNameError.EMPTY_NAME
        if (data.settings.categories.size >= ScheduleSettings.MAX_CATEGORIES) return CategoryNameError.LIMIT_REACHED
        val normalized = name.lowercase(Locale.ROOT)
        val allNames = existingNames + data.settings.categories.mapNotNull { it.customName }
        if (allNames.any { normalizeCategoryName(it).lowercase(Locale.ROOT) == normalized }) {
            return CategoryNameError.DUPLICATE_NAME
        }
        return null
    }

    /** 다음 커스텀 카테고리 id — 아직 쓰지 않는 가장 작은 `custom_N`. */
    fun nextCategoryId(data: KidsScheduleData): String {
        val used = data.settings.categories.map { it.id }.toSet()
        var n = 1
        while ("custom_$n" in used) n++
        return "custom_$n"
    }

    /**
     * 새 커스텀 카테고리 추가(이름 + 팔레트 색). 빈 이름·중복·개수 초과면 null.
     * 기본 5종은 그대로 두고 뒤에 추가한다.
     */
    fun addCategory(
        data: KidsScheduleData,
        rawName: String,
        colorKey: String,
        existingNames: Collection<String> = emptyList(),
    ): KidsScheduleData? {
        if (checkNewCategory(data, rawName, existingNames) != null) return null
        val name = normalizeCategoryName(rawName)
        val paletteKey = colorKey.takeIf { it in CATEGORY_PALETTE_KEYS } ?: "other"
        val category = Category(id = nextCategoryId(data), customName = name, colorKey = paletteKey)
        return data.copy(settings = data.settings.copy(categories = data.settings.categories + category))
    }

    /**
     * 카테고리 삭제 — 기본 5종·사용자가 추가한 카테고리 모두 삭제할 수 있다.
     * 그 카테고리의 일정은 다른 카테고리([reassignTargetFor])로 옮기고,
     * 마지막 1개만 남는 경우에는 삭제하지 않고 데이터를 그대로 돌려준다.
     */
    fun deleteCategory(
        data: KidsScheduleData,
        categoryId: String,
        reassignTo: String? = null,
    ): KidsScheduleData {
        val target = data.settings.categories.firstOrNull { it.id == categoryId } ?: return data
        val remaining = data.settings.categories.filterNot { it.id == categoryId }
        if (remaining.isEmpty()) return data
        val to = reassignTargetFor(data, categoryId, reassignTo) ?: return data
        val removedDefaults = if (target.id in CATEGORY_IDS) data.settings.removedDefaultIds + target.id else data.settings.removedDefaultIds
        return data.copy(
            events = data.events.map { if (it.categoryId == categoryId) it.copy(categoryId = to) else it },
            settings = data.settings.copy(
                categories = remaining,
                removedDefaultIds = removedDefaults,
            ),
        )
    }

    /**
     * [categoryId]를 삭제할 때 그 카테고리의 일정이 옮겨 갈 카테고리 id.
     * 명시한 [reassignTo](남아 있는 다른 카테고리) → 기본 ‘기타 일정’(other) → ‘학교·방과후’(school) → 남은 첫 카테고리 순.
     * 남는 카테고리가 없으면 null.
     */
    fun reassignTargetFor(
        data: KidsScheduleData,
        categoryId: String,
        reassignTo: String? = null,
    ): String? {
        val remaining = data.settings.categories.filterNot { it.id == categoryId }
        if (remaining.isEmpty()) return null
        return reassignTo?.takeIf { it != categoryId && remaining.any { c -> c.id == it } }
            ?: remaining.firstOrNull { it.id == "other" }?.id
            ?: remaining.firstOrNull { it.id == "school" }?.id
            ?: remaining.first().id
    }

    /**
     * 카테고리 색상 변경 — 기본 5종·커스텀 카테고리 모두 팔레트의 어떤 색으로든 바꿀 수 있다.
     * 기본 카테고리를 자기 기본색(id 와 같은 키)으로 되돌리면 colorKey 를 null 로 저장한다.
     */
    fun setCategoryColor(data: KidsScheduleData, categoryId: String, colorKey: String): KidsScheduleData {
        if (colorKey !in CATEGORY_PALETTE_KEYS) return data
        val cat = data.settings.categories.firstOrNull { it.id == categoryId } ?: return data
        val stored = if (!cat.isCustom && colorKey == categoryId) null else colorKey
        if (cat.colorKey == stored) return data
        return data.copy(
            settings = data.settings.copy(
                categories = data.settings.categories.map {
                    if (it.id == categoryId) it.copy(colorKey = stored) else it
                }
            )
        )
    }

    /** 카테고리 색상 팔레트 키를 고를 때 쓰는 표시 이름 리소스(접근성·안내용). */
    fun paletteNameRes(key: String): Int = when (key) {
        "school" -> R.string.palette_school
        "study" -> R.string.palette_study
        "online" -> R.string.palette_online
        "sport" -> R.string.palette_sport
        "other" -> R.string.palette_other
        "rose" -> R.string.palette_rose
        "violet" -> R.string.palette_violet
        "teal" -> R.string.palette_teal
        "sky" -> R.string.palette_sky
        else -> R.string.palette_lime
    }

    // ───────────── 요일 묶음 탭 관리 ─────────────

    /** 요일 탭 추가·수정 검증 결과. */
    enum class DayTabError { EMPTY_DAYS, LIMIT_REACHED, NOT_FOUND }

    fun normalizeDayTabName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(ScheduleSettings.DAY_TAB_NAME_MAX)

    /** 다음 사용자 추가 요일 탭 id — 아직 쓰지 않는 가장 작은 `tab_custom_N`. */
    fun nextDayTabId(data: KidsScheduleData): String {
        val used = data.settings.dayTabs.map { it.id }.toSet()
        var n = 1
        while ("tab_custom_$n" in used) n++
        return "tab_custom_$n"
    }

    private fun cleanDays(days: Collection<Int>): Set<Int> = days.filter { it in 1..7 }.toSet()

    fun checkDayTab(data: KidsScheduleData, days: Collection<Int>): DayTabError? {
        if (cleanDays(days).isEmpty()) return DayTabError.EMPTY_DAYS
        return null
    }

    /** 새 요일 묶음 탭 추가(이름은 비워도 됨 — 비우면 요일 요약 자동). 실패 시 null. */
    fun addDayTab(data: KidsScheduleData, rawName: String, days: Collection<Int>): KidsScheduleData? {
        val d = cleanDays(days)
        if (d.isEmpty()) return null
        if (data.settings.dayTabs.size >= ScheduleSettings.MAX_DAY_TABS) return null
        val name = normalizeDayTabName(rawName).ifEmpty { null }
        val tab = DayTab(id = nextDayTabId(data), customName = name, days = d)
        return data.copy(settings = data.settings.copy(dayTabs = data.settings.dayTabs + tab))
    }

    /** 기존 요일 탭의 이름·요일 수정. 요일이 비어 있거나 없는 id 면 null. */
    fun updateDayTab(data: KidsScheduleData, tabId: String, rawName: String, days: Collection<Int>): KidsScheduleData? {
        val d = cleanDays(days)
        if (d.isEmpty()) return null
        if (data.settings.dayTabs.none { it.id == tabId }) return null
        val name = normalizeDayTabName(rawName).ifEmpty { null }
        return data.copy(
            settings = data.settings.copy(
                dayTabs = data.settings.dayTabs.map {
                    if (it.id == tabId) it.copy(customName = name, days = d) else it
                }
            )
        )
    }

    fun renameDayTab(data: KidsScheduleData, tabId: String, rawName: String): KidsScheduleData {
        if (data.settings.dayTabs.none { it.id == tabId }) return data
        val name = normalizeDayTabName(rawName).ifEmpty { null }
        return data.copy(
            settings = data.settings.copy(
                dayTabs = data.settings.dayTabs.map { if (it.id == tabId) it.copy(customName = name) else it }
            )
        )
    }

    fun deleteDayTab(data: KidsScheduleData, tabId: String): KidsScheduleData =
        data.copy(settings = data.settings.copy(dayTabs = data.settings.dayTabs.filterNot { it.id == tabId }))

    fun setShowTodayTab(data: KidsScheduleData, show: Boolean): KidsScheduleData =
        data.copy(settings = data.settings.copy(showTodayTab = show))

    fun setShowAllTab(data: KidsScheduleData, show: Boolean): KidsScheduleData =
        data.copy(settings = data.settings.copy(showAllTab = show))

    /** 표시 범위 변경. 30분 단위로 맞추고 종료는 시작보다 최소 2시간 뒤여야 한다. */
    fun setDayRange(data: KidsScheduleData, startMin: Int, endMin: Int): KidsScheduleData? {
        val s = snapToStep(startMin)
        val e = snapToStep(endMin)
        if (s < 0 || e > 24 * 60 || e - s < ScheduleSettings.MIN_RANGE_MIN) return null
        return data.copy(settings = data.settings.copy(dayStartMin = s, dayEndMin = e))
    }

    fun snapToStep(minute: Int): Int {
        val step = ScheduleSettings.STEP_MIN
        val clamped = minute.coerceIn(0, 24 * 60)
        return ((clamped + step / 2) / step) * step
    }
}
