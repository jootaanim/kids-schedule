package com.jootaanim.kidsschedule

import android.content.Context

/**
 * 앱을 처음 열었을 때(또는 “샘플 데이터 다시 채우기”) 채워 넣는 예시 시간표.
 * 제목은 현재 앱 언어의 문자열 리소스로 만든다.
 */
object SampleData {

    fun build(ctx: Context): KidsScheduleData {
        val school = ctx.getString(R.string.sample_school)
        val aftercare = ctx.getString(R.string.sample_aftercare)
        val math = ctx.getString(R.string.sample_math)
        val online = ctx.getString(R.string.sample_online)
        val language = ctx.getString(R.string.sample_language)
        val piano = ctx.getString(R.string.sample_piano)
        val swim = ctx.getString(R.string.sample_swim)
        val taekwondo = ctx.getString(R.string.sample_taekwondo)
        val care = ctx.getString(R.string.sample_care)

        val events = listOf(
            // ── 첫째 (c1) ──
            ev("e01", "c1", "school", school, weekdays = setOf(1), start = 13 * 60, end = 13 * 60 + 50),
            ev("e02", "c1", "study", math, weekdays = setOf(1), start = 14 * 60 + 10, end = 15 * 60 + 30),
            ev("e03", "c1", "online", online, weekdays = setOf(1, 2, 3), start = 16 * 60, end = 16 * 60 + 30),
            ev("e04", "c1", "school", school, weekdays = setOf(2, 3), start = 13 * 60, end = 15 * 60 + 30),
            ev("e05", "c1", "study", language, weekdays = setOf(2), start = 19 * 60, end = 21 * 60),
            ev("e06", "c1", "study", math, weekdays = setOf(3), start = 17 * 60, end = 18 * 60 + 30),
            ev("e07", "c1", "school", school, weekdays = setOf(4, 5), start = 13 * 60, end = 13 * 60 + 50),
            ev("e08", "c1", "sport", taekwondo, weekdays = setOf(4), start = 16 * 60, end = 17 * 60 + 30),
            ev("e09", "c1", "study", math, weekdays = setOf(5), start = 15 * 60, end = 16 * 60 + 30),
            // ── 둘째 (c2) ──
            ev("e10", "c2", "school", school, weekdays = setOf(1, 2, 5), start = 13 * 60, end = 13 * 60 + 50),
            ev("e11", "c2", "school", aftercare, weekdays = setOf(1), start = 14 * 60, end = 15 * 60 + 30),
            ev("e12", "c2", "sport", swim, weekdays = setOf(1), start = 17 * 60 + 30, end = 19 * 60 + 15,
                pickup = 17 * 60 + 30, dropoff = 19 * 60 + 15),
            ev("e13", "c2", "sport", piano, weekdays = setOf(2), start = 14 * 60, end = 14 * 60 + 50),
            ev("e14", "c2", "study", math, weekdays = setOf(2), start = 15 * 60, end = 16 * 60 + 30),
            ev("e15", "c2", "sport", swim, weekdays = setOf(2), start = 18 * 60 + 30, end = 20 * 60 + 20,
                pickup = 18 * 60 + 30, dropoff = 20 * 60 + 20),
            ev("e16", "c2", "school", care, weekdays = setOf(3), start = 14 * 60, end = 15 * 60 + 30),
            ev("e17", "c2", "study", math, weekdays = setOf(3), start = 17 * 60, end = 18 * 60 + 30),
            ev("e18", "c2", "sport", piano, weekdays = setOf(4), start = 15 * 60, end = 15 * 60 + 50),
            ev("e19", "c2", "sport", taekwondo, weekdays = setOf(5), start = 17 * 60, end = 18 * 60 + 30),
            // 주말 예시 일정 하나(전체 보기에서 토요일 칸이 채워져 보이도록 — 기본 표시 범위 13:00~21:30 안)
            ev("e20", "c1", "sport", taekwondo, weekdays = setOf(6), start = 15 * 60, end = 16 * 60 + 30),
        )
        return KidsScheduleData(
            children = KidsScheduleData.defaultChildren(),
            events = events,
            settings = ScheduleSettings(),
        )
    }

    private fun ev(
        id: String,
        childId: String,
        categoryId: String,
        title: String,
        weekdays: Set<Int>,
        start: Int,
        end: Int,
        pickup: Int? = null,
        dropoff: Int? = null,
        memo: String = "",
    ) = ScheduleEvent(
        id = id,
        childId = childId,
        categoryId = categoryId,
        title = title,
        weekdays = weekdays,
        oneOffDate = null,
        startMin = start,
        endMin = end,
        pickupMin = pickup,
        dropoffMin = dropoff,
        memo = memo,
    )
}
