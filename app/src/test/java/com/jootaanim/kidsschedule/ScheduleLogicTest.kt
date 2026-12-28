package com.jootaanim.kidsschedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** 순수 계산 로직 테스트(안드로이드·Robolectric 불필요). */
class ScheduleLogicTest {

    private fun ev(
        id: String,
        child: String = "c1",
        start: Int,
        end: Int,
        weekdays: Set<Int> = setOf(1),
        date: String? = null,
        cat: String = "school",
        title: String = id,
    ) = ScheduleEvent(
        id = id, childId = child, categoryId = cat, title = title,
        weekdays = weekdays, oneOffDate = date, startMin = start, endMin = end,
    )

    @Test
    fun weekStart_isMonday_andWeekDates_areSevenDays() {
        val mon = LocalDate.of(2026, 12, 28)
        assertEquals(mon, ScheduleLogic.weekStart(mon))
        assertEquals(mon, ScheduleLogic.weekStart(LocalDate.of(2026, 12, 30)))
        assertEquals(mon, ScheduleLogic.weekStart(LocalDate.of(2027, 1, 3))) // 일요일 → 그 주 월요일
        assertEquals(LocalDate.of(2027, 1, 4), ScheduleLogic.weekStart(LocalDate.of(2027, 1, 4)))
        val week = ScheduleLogic.weekDates(mon)
        assertEquals(7, week.size)
        assertEquals(DayOfWeek.MONDAY, week.first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, week.last().dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 3), week.last())
    }

    @Test
    fun rowCount_coversDefaultRange_andFullDay() {
        assertEquals(17, ScheduleLogic.rowCount(13 * 60, 21 * 60 + 30)) // 13:00~21:30 = 8.5h = 17칸
        assertEquals(28, ScheduleLogic.rowCount(8 * 60, 22 * 60))      // 08:00~22:00 = 14h = 28칸
        assertEquals(1, ScheduleLogic.rowCount(13 * 60, 13 * 60 + 30))
    }

    @Test
    fun event_occursOn_weeklyOrOneOff() {
        val weekly = ev("w", start = 780, end = 840, weekdays = setOf(1, 3, 5))
        assertTrue(weekly.occursOn(LocalDate.of(2026, 12, 28)))  // 월
        assertFalse(weekly.occursOn(LocalDate.of(2026, 12, 29))) // 화
        assertTrue(weekly.occursOn(LocalDate.of(2027, 1, 1)))    // 금

        val once = ev("o", start = 780, end = 840, date = "2026-12-29")
        assertTrue(once.occursOn(LocalDate.of(2026, 12, 29)))
        assertFalse(once.occursOn(LocalDate.of(2026, 12, 28)))
        assertFalse(once.occursOn(LocalDate.of(2027, 1, 5))) // 2주 뒤 같은 화요일도 아님
    }

    @Test
    fun eventsOn_filtersHiddenCategoriesAndSortsByStart() {
        val data = KidsScheduleData(
            children = KidsScheduleData.defaultChildren(),
            events = listOf(
                ev("b", start = 900, end = 960, cat = "study"),
                ev("a", start = 780, end = 840, cat = "school"),
                ev("c", start = 780, end = 840, cat = "online"),
                ev("d", child = "c2", start = 800, end = 900, cat = "school"),
                ev("gone", child = "deleted", start = 790, end = 800),
            ),
        )
        val d = LocalDate.of(2026, 12, 28)
        val all = ScheduleLogic.eventsOn(data, d)
        assertEquals(listOf("a", "c", "d", "b"), all.map { it.id })
        val noSchool = ScheduleLogic.eventsOn(data, d, hiddenCategories = setOf("school"))
        assertEquals(listOf("c", "b"), noSchool.map { it.id })
        val c1 = ScheduleLogic.eventsForChildOn(data, "c1", d)
        assertEquals(listOf("a", "c", "b"), c1.map { it.id })
    }

    @Test
    fun placeEvents_splitsOverlappingLanes_andClipsToRange() {
        // 14:00~15:00 와 14:30~15:30 는 겹침 → 2레인, 16:00 은 따로 1레인
        val events = listOf(
            ev("x", start = 14 * 60, end = 15 * 60),
            ev("y", start = 14 * 60 + 30, end = 15 * 60 + 30),
            ev("z", start = 16 * 60, end = 16 * 60 + 30),
        )
        val placed = ScheduleLogic.placeEvents(events, 13 * 60, 21 * 60 + 30)
        assertEquals(3, placed.size)
        val x = placed.first { it.event.id == "x" }
        val y = placed.first { it.event.id == "y" }
        val z = placed.first { it.event.id == "z" }
        assertEquals(2, x.laneCount)
        assertEquals(2, y.laneCount)
        assertEquals(0, x.lane)
        assertEquals(1, y.lane)
        assertEquals(1, z.laneCount)
        assertEquals(0, z.lane)
        assertFalse(x.clipTop)
        assertFalse(x.clipBottom)

        // 범위 밖은 잘리고 clip 플래그가 선다
        val clipped = ScheduleLogic.placeEvents(
            listOf(ev("early", start = 12 * 60, end = 13 * 60 + 30), ev("late", start = 21 * 60, end = 22 * 60)),
            13 * 60, 21 * 60 + 30,
        )
        assertEquals(2, clipped.size)
        assertTrue(clipped.first { it.event.id == "early" }.clipTop)
        assertTrue(clipped.first { it.event.id == "early" }.clipBottom.not())
        assertTrue(clipped.first { it.event.id == "late" }.clipBottom)
        assertFalse(clipped.first { it.event.id == "late" }.clipTop)

        // 범위와 전혀 안 겹치는 일정은 빠진다
        val outside = ScheduleLogic.placeEvents(listOf(ev("n", start = 22 * 60, end = 23 * 60)), 13 * 60, 21 * 60 + 30)
        assertTrue(outside.isEmpty())
    }

    @Test
    fun nowLine_visibilityAndFraction_followRangeInclusive() {
        val start = 13 * 60
        val end = 21 * 60 + 30
        assertFalse(ScheduleLogic.isNowLineVisible(start - 1, start, end))
        assertTrue(ScheduleLogic.isNowLineVisible(start, start, end))
        assertTrue(ScheduleLogic.isNowLineVisible(15 * 60 + 45, start, end))
        assertTrue(ScheduleLogic.isNowLineVisible(end, start, end))
        assertFalse(ScheduleLogic.isNowLineVisible(end + 1, start, end))
        assertEquals(0f, ScheduleLogic.nowLineFraction(start, start, end), 0.0001f)
        assertEquals(1f, ScheduleLogic.nowLineFraction(end, start, end), 0.0001f)
        assertEquals(0.5f, ScheduleLogic.nowLineFraction(start + (end - start) / 2, start, end), 0.0001f)
        assertEquals(0f, ScheduleLogic.nowLineFraction(start - 100, start, end), 0.0001f)
        assertEquals(1f, ScheduleLogic.nowLineFraction(end + 100, start, end), 0.0001f)
    }

    @Test
    fun clockFormatting_12hAnd24h() {
        assertEquals("1:00", ScheduleLogic.clock(13 * 60))
        assertEquals("2:10", ScheduleLogic.clock(14 * 60 + 10))
        assertEquals("12:30", ScheduleLogic.clock(12 * 60 + 30))
        assertEquals("9:15", ScheduleLogic.clock(21 * 60 + 15))
        assertEquals("13:00", ScheduleLogic.clock24(13 * 60))
        assertEquals("21:30", ScheduleLogic.clock24(21 * 60 + 30))
        assertEquals("00:00", ScheduleLogic.clock24(0))
        assertEquals("24:00", ScheduleLogic.clock24(1440))
        assertEquals("12:00", ScheduleLogic.clock(1440))
    }

    @Test
    fun mutations_addChildUpToFour_deleteChildKeepsAtLeastOneAndRemovesEvents() {
        var data = KidsScheduleData.defaultChildren().let { c -> KidsScheduleData(children = c, events = listOf(ev("a", child = "c1", start = 780, end = 840))) }
        data = ScheduleMutations.addChild(data)!!
        assertEquals(3, data.children.size)
        assertEquals("c3", data.children.last().id)
        assertEquals(2, data.children.last().colorIndex) // 안 쓴 팔레트 색
        data = ScheduleMutations.addChild(data)!!
        assertEquals(4, data.children.size)
        assertNull(ScheduleMutations.addChild(data)) // 4명 초과 불가

        val renamed = ScheduleMutations.renameChild(data, "c1", "  민수  ")
        assertEquals("민수", renamed.children.first().customName)
        assertEquals(null, ScheduleMutations.renameChild(data, "c1", "   ").children.first().customName)

        val colored = ScheduleMutations.setChildColor(data, "c2", 9) // 8색 순환 → 1
        assertEquals(1, colored.children[1].colorIndex)

        val deleted = ScheduleMutations.deleteChild(data, "c1")!!
        assertEquals(3, deleted.children.size)
        assertTrue(deleted.events.isEmpty()) // 그 아이 일정도 함께 삭제
        val one = KidsScheduleData(children = listOf(KidsScheduleData.defaultChildren().first()))
        assertNull(ScheduleMutations.deleteChild(one, "c1")) // 최소 1명 유지
    }

    @Test
    fun mutations_renameCategory_andDayRangeSnapValidation() {
        val base = KidsScheduleData()
        val renamed = ScheduleMutations.renameCategory(base, "study", "학원")
        assertEquals("학원", renamed.settings.category("study").customName)
        assertNull(ScheduleMutations.renameCategory(renamed, "study", " ").settings.category("study").customName)

        val ok = ScheduleMutations.setDayRange(base, 8 * 60, 22 * 60)!!
        assertEquals(8 * 60, ok.settings.dayStartMin)
        assertEquals(22 * 60, ok.settings.dayEndMin)
        // 30분 단위로 반올림
        val snapped = ScheduleMutations.setDayRange(base, 13 * 60 + 17, 21 * 60 + 44)!!
        assertEquals(13 * 60 + 30, snapped.settings.dayStartMin)
        assertEquals(21 * 60 + 30, snapped.settings.dayEndMin)
        // 최소 2시간 미만·역전·자정 넘김은 거부
        assertNull(ScheduleMutations.setDayRange(base, 13 * 60, 14 * 60))
        assertNull(ScheduleMutations.setDayRange(base, 18 * 60, 16 * 60))
        assertNull(ScheduleMutations.setDayRange(base, 23 * 60, 25 * 60)) // 23:00~24:00 은 1시간이라 거부
    }

    @Test
    fun upsertAndDeleteEvent() {
        var data = KidsScheduleData()
        val e = ev("e1", start = 780, end = 840)
        data = ScheduleMutations.upsertEvent(data, e)
        assertEquals(1, data.events.size)
        data = ScheduleMutations.upsertEvent(data, e.copy(title = "바뀜"))
        assertEquals(1, data.events.size)
        assertEquals("바뀜", data.events[0].title)
        data = ScheduleMutations.deleteEvent(data, "e1")
        assertTrue(data.events.isEmpty())
        assertNotNull(data.children) // 다른 데이터는 그대로
    }
}
