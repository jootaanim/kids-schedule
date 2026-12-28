package com.jootaanim.kidsschedule

import java.time.LocalDate

/** 카테고리 5종(고정 ID, 색상은 리소스로 고정, 이름만 사용자가 바꿀 수 있다). */
val CATEGORY_IDS: List<String> = listOf("school", "study", "online", "sport", "other")

/** 아이 아바타 색상 팔레트(0..7). */
val AVATAR_COLORS: IntArray = intArrayOf(
    0xFF4B57E8.toInt(), // indigo
    0xFFFF7A59.toInt(), // coral
    0xFF12B886.toInt(), // mint
    0xFFF59F00.toInt(), // amber
    0xFF339AF0.toInt(), // sky
    0xFFE64980.toInt(), // rose
    0xFF845EF7.toInt(), // violet
    0xFF20C997.toInt(), // teal
)

data class Child(
    val id: String,
    /** null 이면 언어별 기본 이름(첫째/둘째 … 또는 Kid 1/Kid 2 …). */
    val customName: String? = null,
    val colorIndex: Int = 0,
)

data class Category(
    val id: String,
    /** null 이면 언어별 기본 이름(학교·방과후 등). */
    val customName: String? = null,
)

data class ScheduleEvent(
    val id: String,
    val childId: String,
    val categoryId: String,
    val title: String,
    /** 매주 반복 요일 (1=월 … 7=일). oneOffDate 가 null 일 때만 쓴다. */
    val weekdays: Set<Int> = emptySet(),
    /** 특정 날짜만 (ISO yyyy-MM-dd). null 이면 매주 반복. */
    val oneOffDate: String? = null,
    val startMin: Int,
    val endMin: Int,
    /** 셔틀/픽업 승차 시각(분). null 이면 없음. */
    val pickupMin: Int? = null,
    /** 셔틀/픽업 하차 시각(분). null 이면 없음. */
    val dropoffMin: Int? = null,
    val memo: String = "",
) {
    val isWeekly: Boolean get() = oneOffDate == null

    fun occursOn(date: LocalDate): Boolean =
        if (oneOffDate != null) oneOffDate == date.toString() else date.dayOfWeek.value in weekdays
}

data class ScheduleSettings(
    val dayStartMin: Int = DEFAULT_DAY_START,
    val dayEndMin: Int = DEFAULT_DAY_END,
    val categories: List<Category> = CATEGORY_IDS.map { Category(it) },
) {
    fun category(id: String): Category = categories.firstOrNull { it.id == id } ?: Category(id)

    companion object {
        /** 기본 표시 범위 13:00 ~ 21:30 (30분 단위) */
        const val DEFAULT_DAY_START = 13 * 60
        const val DEFAULT_DAY_END = 21 * 60 + 30
        const val STEP_MIN = 30
        const val MIN_RANGE_MIN = 120
        const val MAX_CHILDREN = 4
        const val MIN_CHILDREN = 1
        const val MIN_EVENT_MIN = 5
    }
}

data class KidsScheduleData(
    val children: List<Child> = defaultChildren(),
    val events: List<ScheduleEvent> = emptyList(),
    val settings: ScheduleSettings = ScheduleSettings(),
) {
    companion object {
        fun defaultChildren(): List<Child> = listOf(
            Child(id = "c1", customName = null, colorIndex = 0),
            Child(id = "c2", customName = null, colorIndex = 1),
        )
    }
}
