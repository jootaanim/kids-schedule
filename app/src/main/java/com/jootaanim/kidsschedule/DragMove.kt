package com.jootaanim.kidsschedule

import java.time.LocalDate

/**
 * 드래그로 일정 블록을 다른 시간·요일로 옮길 때의 순수 계산.
 *  - 스냅: 15분 단위
 *  - 시작 시각은 표시 범위(dayStartMin..dayEndMin) 안에서 일정 길이(duration)가 통째로 들어오도록 클램프
 *  - 기존 일정 길이 유지, 셔틀 승차·하차 시각은 이동한 차이(delta)만큼 함께 이동(0~23:59 밖이면 클램프)
 */
object EventDrag {

    const val SNAP_MIN = 15

    data class MoveResult(
        val data: KidsScheduleData,
        val event: ScheduleEvent,
        val moved: Boolean,
        val pickupClamped: Boolean,
        val dropoffClamped: Boolean,
        val startMin: Int,
        val endMin: Int,
        val targetDate: LocalDate,
    )

    /** 15분 단위로 반올림해 범위 [rangeStart, rangeEnd - duration] 안으로 클램프한다. */
    fun snapStart(rawMinute: Float, duration: Int, rangeStart: Int, rangeEnd: Int): Int {
        val dur = duration.coerceAtLeast(ScheduleSettings.MIN_EVENT_MIN)
        val maxStart = (rangeEnd - dur).coerceAtLeast(rangeStart)
        val snapped = (Math.round(rawMinute / SNAP_MIN) * SNAP_MIN)
        return snapped.coerceIn(rangeStart, maxOf(rangeStart, maxStart))
    }

    /**
     * 일정을 [targetDate]의 [rawStartMin] 근처로 옮긴다.
     * 매주 반복 일정이면: 옮긴 요일이 이미 반복 요일에 포함되어 있으면 반복 요일은 그대로 두고 시각만 바꾸고,
     * 포함되지 않으면 그 요일 하나로 반복 요일을 바꾼다(다른 날로 이동). 특정 날짜 일정은 날짜를 바꾼다.
     * 대상 일정이 없으면 null.
     */
    fun move(
        data: KidsScheduleData,
        eventId: String,
        targetDate: LocalDate,
        rawStartMin: Int,
        rangeStartMin: Int,
        rangeEndMin: Int,
    ): MoveResult? {
        val ev = data.events.firstOrNull { it.id == eventId } ?: return null
        val duration = (ev.endMin - ev.startMin).coerceAtLeast(ScheduleSettings.MIN_EVENT_MIN)
        val start = snapStart(rawStartMin.toFloat(), duration, rangeStartMin, rangeEndMin)
        return applyMove(data, ev, targetDate, start, duration, rangeStartMin, rangeEndMin)
    }

    /**
     * 이미 15분 단위로 맞춰진 시작 시각([startMin])으로 옮긴다(드래그 미리보기가 계산한 값을 그대로 적용).
     * 시작 시각은 표시 범위 안에서 길이가 통째로 들어오도록 한 번 더 클램프한다.
     */
    fun moveTo(
        data: KidsScheduleData,
        eventId: String,
        targetDate: LocalDate,
        startMin: Int,
        rangeStartMin: Int,
        rangeEndMin: Int,
    ): MoveResult? {
        val ev = data.events.firstOrNull { it.id == eventId } ?: return null
        val duration = (ev.endMin - ev.startMin).coerceAtLeast(ScheduleSettings.MIN_EVENT_MIN)
        val maxStart = (rangeEndMin - duration).coerceAtLeast(rangeStartMin)
        val start = startMin.coerceIn(rangeStartMin, maxOf(rangeStartMin, maxStart))
        return applyMove(data, ev, targetDate, start, duration, rangeStartMin, rangeEndMin)
    }

    private fun applyMove(
        data: KidsScheduleData,
        ev: ScheduleEvent,
        targetDate: LocalDate,
        start: Int,
        duration: Int,
        rangeStartMin: Int,
        rangeEndMin: Int,
    ): MoveResult {
        val end = start + duration
        val dow = targetDate.dayOfWeek.value

        val newWeekdays: Set<Int>
        val newDate: String?
        if (ev.isWeekly) {
            newWeekdays = if (dow in ev.weekdays) ev.weekdays else setOf(dow)
            newDate = null
        } else {
            newWeekdays = emptySet()
            newDate = targetDate.toString()
        }

        val delta = start - ev.startMin
        var pickupClamped = false
        var dropoffClamped = false
        val newPickup = ev.pickupMin?.let { p ->
            val shifted = p + delta
            val clamped = shifted.coerceIn(0, MAX_MINUTE)
            if (clamped != shifted) pickupClamped = true
            clamped
        }
        val newDropoff = ev.dropoffMin?.let { p ->
            val shifted = p + delta
            val clamped = shifted.coerceIn(0, MAX_MINUTE)
            if (clamped != shifted) dropoffClamped = true
            clamped
        }

        val updated = ev.copy(
            weekdays = newWeekdays,
            oneOffDate = newDate,
            startMin = start,
            endMin = end,
            pickupMin = newPickup,
            dropoffMin = newDropoff,
        )
        val moved = updated != ev
        val nextData = if (moved) ScheduleMutations.upsertEvent(data, updated) else data
        return MoveResult(
            data = nextData,
            event = updated,
            moved = moved,
            pickupClamped = pickupClamped,
            dropoffClamped = dropoffClamped,
            startMin = start,
            endMin = end,
            targetDate = targetDate,
        )
    }

    /** 하루의 마지막 분(23:59). 승차/하차 시각은 이 범위 안으로 클램프한다. */
    const val MAX_MINUTE = 24 * 60 - 1
}
