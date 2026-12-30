package com.jootaanim.kidsschedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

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
        val trimmed = name.trim().take(20)
        return data.copy(
            settings = data.settings.copy(
                categories = data.settings.categories.map {
                    if (it.id == categoryId) it.copy(customName = trimmed.ifEmpty { null }) else it
                }
            )
        )
    }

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
