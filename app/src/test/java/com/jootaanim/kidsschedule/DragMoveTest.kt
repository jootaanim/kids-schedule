package com.jootaanim.kidsschedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * v1.0.8 — 드래그 이동 순수 로직(EventDrag) 검증.
 *  15분 스냅 · 표시 범위 클램프 · 길이 유지 · 요일/날짜 변경 · 셔틀 승차/하차 동반 이동 · 영속 저장
 */
class DragMoveTest {

    private val mon = LocalDate.of(2026, 12, 28)
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)
    private val rangeStart = 13 * 60
    private val rangeEnd = 21 * 60 + 30

    private fun event(
        id: String = "e1",
        weekdays: Set<Int> = setOf(1),
        oneOff: String? = null,
        start: Int = 16 * 60,
        end: Int = 17 * 60,
        pickup: Int? = null,
        dropoff: Int? = null,
    ) = ScheduleEvent(
        id = id, childId = "c1", categoryId = "study", title = "수학학원",
        weekdays = weekdays, oneOffDate = oneOff, startMin = start, endMin = end,
        pickupMin = pickup, dropoffMin = dropoff,
    )

    private fun data(vararg events: ScheduleEvent) = KidsScheduleData(events = events.toList())

    // ───────────── 스냅 · 클램프 ─────────────

    @Test
    fun snapStart_roundsTo15Minutes_andClampsInsideRangeKeepingDuration() {
        assertEquals(15 * 60 + 15, EventDrag.snapStart(15 * 60 + 22f, 60, rangeStart, rangeEnd))
        assertEquals(15 * 60 + 30, EventDrag.snapStart(15 * 60 + 23f, 60, rangeStart, rangeEnd))
        assertEquals(15 * 60, EventDrag.snapStart(15 * 60 + 7f, 60, rangeStart, rangeEnd))
        // 위로 넘치면 시작(13:00)으로 클램프
        assertEquals(rangeStart, EventDrag.snapStart(12 * 60.toFloat(), 60, rangeStart, rangeEnd))
        assertEquals(rangeStart, EventDrag.snapStart(400f, 60, rangeStart, rangeEnd))
        // 아래로 넘치면 종료(21:30)에서 길이를 뺀 시각으로 클램프 — 일정이 범위 밖으로 나가지 않는다
        val start = EventDrag.snapStart(23 * 60 + 45f, 60, rangeStart, rangeEnd)
        assertEquals(rangeEnd - 60, start)
        assertEquals(rangeEnd, start + 60)
        // 일정 길이가 표시 범위보다 길어도 시작은 범위 시작
        assertEquals(rangeStart, EventDrag.snapStart(18 * 60f, 24 * 60, rangeStart, rangeEnd))
    }

    // ───────────── 요일 · 날짜 이동 ─────────────

    @Test
    fun weeklyEvent_movedToAnotherDay_changesWeekday_keepsDuration() {
        val d = data(event(weekdays = setOf(1), start = 16 * 60, end = 17 * 60))
        val res = EventDrag.move(d, "e1", tue, 15 * 60 + 23, rangeStart, rangeEnd)!!
        assertTrue(res.moved)
        assertEquals(setOf(2), res.event.weekdays)
        assertNull(res.event.oneOffDate)
        assertEquals(15 * 60 + 30, res.event.startMin)
        assertEquals(16 * 60 + 30, res.event.endMin)
        assertEquals(60, res.event.endMin - res.event.startMin)
        assertEquals(res.event, res.data.events.first { it.id == "e1" })
    }

    @Test
    fun weeklyEvent_movedWithinSameDay_onlyTimeChanges() {
        val d = data(event(weekdays = setOf(1), start = 16 * 60, end = 17 * 60))
        val res = EventDrag.move(d, "e1", mon, 18 * 60 + 4, rangeStart, rangeEnd)!!
        assertTrue(res.moved)
        assertEquals(setOf(1), res.event.weekdays)
        assertEquals(18 * 60, res.event.startMin)
        assertEquals(19 * 60, res.event.endMin)

        // 같은 자리에 다시 놓으면 변화 없음
        val same = EventDrag.move(d, "e1", mon, 16 * 60 + 3, rangeStart, rangeEnd)!!
        assertFalse(same.moved)
        assertEquals(d, same.data)
    }

    @Test
    fun weeklyMultiDayEvent_toDayAlreadyInRepeat_keepsRepeat_toNewDay_replacesWithThatDay() {
        val d = data(event(weekdays = setOf(1, 2, 3), start = 16 * 60, end = 16 * 60 + 30))
        // 수요일이 이미 반복 요일에 포함 → 반복 요일은 그대로, 시각만 이동
        val within = EventDrag.move(d, "e1", wed, 17 * 60, rangeStart, rangeEnd)!!
        assertEquals(setOf(1, 2, 3), within.event.weekdays)
        assertEquals(17 * 60, within.event.startMin)
        // 목요일은 반복 요일에 없음 → 목요일 하루로 변경
        val other = EventDrag.move(d, "e1", mon.plusDays(3), 17 * 60, rangeStart, rangeEnd)!!
        assertEquals(setOf(4), other.event.weekdays)
        assertEquals(17 * 60, other.event.startMin)
        assertEquals(17 * 60 + 30, other.event.endMin)
    }

    @Test
    fun oneOffEvent_movesDateKeepsDuration() {
        val d = data(event(weekdays = emptySet(), oneOff = mon.toString(), start = 14 * 60, end = 15 * 60 + 30))
        val res = EventDrag.move(d, "e1", wed, 19 * 60 + 52, rangeStart, rangeEnd)!!
        assertTrue(res.moved)
        assertEquals("2026-12-30", res.event.oneOffDate)
        assertTrue(res.event.weekdays.isEmpty())
        assertEquals(19 * 60 + 45, res.event.startMin)
        assertEquals(21 * 60 + 15, res.event.endMin)
        assertEquals(90, res.event.endMin - res.event.startMin)
    }

    // ───────────── 셔틀 승차/하차 ─────────────

    @Test
    fun shuttleTimes_shiftBySameDelta_asEventMoves() {
        val d = data(event(start = 17 * 60 + 30, end = 19 * 60 + 15, pickup = 17 * 60 + 30, dropoff = 19 * 60))
        val res = EventDrag.move(d, "e1", tue, 16 * 60, rangeStart, rangeEnd)!!
        assertTrue(res.moved)
        assertFalse(res.pickupClamped)
        assertFalse(res.dropoffClamped)
        val delta = (16 * 60) - (17 * 60 + 30) // -90분
        assertEquals(17 * 60 + 30 + delta, res.event.pickupMin)
        assertEquals(19 * 60 + delta, res.event.dropoffMin)
        assertEquals(16 * 60, res.event.startMin)
        assertEquals(17 * 60 + 45, res.event.endMin)
    }

    @Test
    fun shuttleTimes_clampedToDayBounds_andFlagged() {
        // 하차 23:50 → +2시간 이동이면 25:50 → 23:59 로 클램프하고 안내 플래그를 세운다
        val late = data(event(start = 13 * 60, end = 14 * 60, pickup = 13 * 60, dropoff = 23 * 60 + 50))
        val res = EventDrag.move(late, "e1", mon, 15 * 60, rangeStart, rangeEnd)!!
        assertEquals(15 * 60, res.event.startMin)
        assertEquals(15 * 60, res.event.pickupMin)
        assertEquals(EventDrag.MAX_MINUTE, res.event.dropoffMin)
        assertTrue("하차 시각 클램프 플래그", res.dropoffClamped)
        assertFalse(res.pickupClamped)

        // 승차 00:10 → 앞으로 이동(-2시간)이면 음수 → 00:00 클램프
        val early = data(event(start = 15 * 60, end = 16 * 60, pickup = 10, dropoff = 16 * 60))
        val raw = KidsScheduleData(
            events = early.events,
            settings = early.settings.copy(dayStartMin = 0, dayEndMin = 24 * 60),
        )
        val back = EventDrag.move(raw, "e1", mon, 13 * 60, 0, 24 * 60)!!
        assertEquals(0, back.event.pickupMin)
        assertTrue(back.pickupClamped)
    }

    // ───────────── 영속 저장(JSON 인코딩·디코딩)은 CategoryColorTest 에서 Robolectric 으로 검증 ─────────────

    @Test
    fun moveTo_usesAlreadySnappedStart_clampsRangeOnly() {
        val d = data(event(start = 14 * 60 + 10, end = 15 * 60 + 30))
        // 15분 스냅이 끝난 16:10 을 그대로 적용(다시 스냅하지 않는다)
        val res = EventDrag.moveTo(d, "e1", tue, 16 * 60 + 10, rangeStart, rangeEnd)!!
        assertEquals(16 * 60 + 10, res.event.startMin)
        assertEquals(17 * 60 + 30, res.event.endMin)
        assertEquals(setOf(2), res.event.weekdays)
        // 범위 끝을 넘으면 클램프
        val clamped = EventDrag.moveTo(d, "e1", tue, 23 * 60, rangeStart, rangeEnd)!!
        assertEquals(rangeEnd - 80, clamped.event.startMin)
        assertEquals(rangeEnd, clamped.event.endMin)
    }

    @Test
    fun missingEvent_returnsNull() {
        val d = data(event())
        assertNull(EventDrag.move(d, "nope", tue, 15 * 60, rangeStart, rangeEnd))
    }
}
