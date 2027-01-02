package com.jootaanim.kidsschedule

import java.time.LocalDate

/** 기본 카테고리 5종(고정 ID, 색상은 팔레트 키와 같다 — 이름만 사용자가 바꿀 수 있다). */
val CATEGORY_IDS: List<String> = listOf("school", "study", "online", "sport", "other")

/**
 * 카테고리 색상 팔레트 키 — 기존 기본 5색(school·study·online·sport·other) + 추가 5색(rose·violet·teal·sky·lime), 총 10색.
 * 기본 카테고리·커스텀 카테고리 모두 이 팔레트에서 색을 고를 수 있다.
 */
val CATEGORY_PALETTE_KEYS: List<String> = CATEGORY_IDS + listOf("rose", "violet", "teal", "sky", "lime")

/** 기본 5색 외에 새로 추가한 팔레트 키. */
val EXTRA_PALETTE_KEYS: List<String> = listOf("rose", "violet", "teal", "sky", "lime")

/** 기본 요일 묶음 탭 3종의 고정 id — 사용자가 요일을 바꾸거나 삭제할 수 있다. */
val DEFAULT_DAY_TAB_IDS: List<String> = listOf("tab_mon_tue", "tab_wed_fri", "tab_sat_sun")

/** 기본 요일 묶음 탭(월·화 / 수~금 / 토·일) — 각 탭의 요일은 1=월 … 7=일. */
val DEFAULT_DAY_TABS: List<DayTab> = listOf(
    DayTab(id = "tab_mon_tue", customName = null, days = setOf(1, 2)),
    DayTab(id = "tab_wed_fri", customName = null, days = setOf(3, 4, 5)),
    DayTab(id = "tab_sat_sun", customName = null, days = setOf(6, 7)),
)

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
    /** 팔레트 색 키. null 이면 기본값(기본 카테고리는 id 와 같은 기본색, 커스텀 카테고리는 기타 색). */
    val colorKey: String? = null,
) {
    /** 기본 5종이 아닌 사용자가 추가한 카테고리. */
    val isCustom: Boolean get() = id !in CATEGORY_IDS

    /** 실제 색상 매핑에 쓰는 팔레트 키. */
    val paletteKey: String
        get() = colorKey?.takeIf { it in CATEGORY_PALETTE_KEYS }
            ?: if (id in CATEGORY_PALETTE_KEYS) id else CATEGORY_OTHER_KEY
}

private const val CATEGORY_OTHER_KEY = "other"

/**
 * 사용자가 설정하는 상단 요일 묶음 탭 하나.
 * @param id 고정 id(기본 탭은 tab_mon_tue 등, 사용자 추가 탭은 tab_custom_N)
 * @param customName 사용자가 정한 탭 이름. null/빈 값이면 요일 요약(예: 월·수·금)을 자동으로 쓴다.
 * @param days 이 탭에 표시할 요일(1=월 … 7=일), 1개 이상.
 */
data class DayTab(
    val id: String,
    val customName: String? = null,
    val days: Set<Int> = emptySet(),
) {
    val isDefault: Boolean get() = id in DEFAULT_DAY_TAB_IDS

    /** 토·일 숨김 상태를 반영한 실제 표시 요일(월~일 순). */
    fun visibleDays(showWeekend: Boolean): List<Int> =
        days.filter { showWeekend || it <= 5 }.sorted()
}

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
    /** 기본 5종(남은 것만 고정 순서로 먼저) + 사용자가 추가한 커스텀 카테고리(뒤에 추가 순서대로). */
    val categories: List<Category> = CATEGORY_IDS.map { Category(it) },
    /** 사용자가 삭제한 기본 카테고리 id — 저장·복원 때도 되살리지 않는다(데이터 초기화 시에만 복구). */
    val removedDefaultIds: Set<String> = emptySet(),
    /** 상단 요일 묶음 탭(월·화 / 수~금 / 토·일 기본 + 사용자가 추가·수정한 탭). */
    val dayTabs: List<DayTab> = DEFAULT_DAY_TABS,
    /** 상단 맨 앞 ‘오늘’ 탭 표시 여부. */
    val showTodayTab: Boolean = true,
    /** 상단 맨 뒤 ‘전체’ 탭 표시 여부. */
    val showAllTab: Boolean = true,
) {
    fun category(id: String): Category = categories.firstOrNull { it.id == id } ?: Category(id)

    /** 카테고리 전체 id 목록(기본 + 커스텀, 순서 유지). */
    val categoryIds: List<String> get() = categories.map { it.id }

    /** 사용자가 추가한 커스텀 카테고리만(추가 순서 유지). */
    val customCategories: List<Category> get() = categories.filter { it.isCustom }

    companion object {
        /** 기본 표시 범위 13:00 ~ 21:30 (30분 단위) */
        const val DEFAULT_DAY_START = 13 * 60
        const val DEFAULT_DAY_END = 21 * 60 + 30
        const val STEP_MIN = 30
        const val MIN_RANGE_MIN = 120
        const val MAX_CHILDREN = 4
        const val MIN_CHILDREN = 1
        const val MIN_EVENT_MIN = 5
        /** 기본 5종을 포함한 전체 카테고리 최대 개수 */
        const val MAX_CATEGORIES = 20
        /** 카테고리 이름 최대 길이(문자) */
        const val CATEGORY_NAME_MAX = 20
        /** 요일 묶음 탭 최대 개수(오늘·전체 탭 제외) */
        const val MAX_DAY_TABS = 8
        /** 사용자가 정하는 요일 탭 이름 최대 길이(문자) */
        const val DAY_TAB_NAME_MAX = 12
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
