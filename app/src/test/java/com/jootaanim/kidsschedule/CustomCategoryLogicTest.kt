package com.jootaanim.kidsschedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.7 — 사용자 커스텀 카테고리(추가·검증·삭제) 순수 로직 검증.
 */
class CustomCategoryLogicTest {

    private val defaultNames = listOf("학교·방과후", "공부·학원", "화상·과외", "예체능·스포츠", "기타 일정")

    private fun ev(id: String, cat: String, title: String = "일정") = ScheduleEvent(
        id = id, childId = "c1", categoryId = cat, title = title,
        weekdays = setOf(1), startMin = 15 * 60, endMin = 16 * 60,
    )

    @Test
    fun addCategory_addsAfterDefaults_withTrimmedNameAndPaletteColor() {
        val d1 = ScheduleMutations.addCategory(KidsScheduleData(), "  피아노  학원  ", "online", defaultNames)
        assertNotNull(d1)
        val cats1 = d1!!.settings.categories
        assertEquals(6, cats1.size)
        // 기본 5종은 그대로 앞에 고정 순서로 남는다
        assertEquals(CATEGORY_IDS, cats1.take(5).map { it.id })
        assertTrue(cats1.take(5).none { it.isCustom })
        val custom = cats1.last()
        assertEquals("custom_1", custom.id)
        assertEquals("피아노 학원", custom.customName)
        assertEquals("online", custom.colorKey)
        assertEquals("online", custom.paletteKey)
        assertTrue(custom.isCustom)

        // 두 번째 커스텀은 다음 id + 고른 색
        val d2 = ScheduleMutations.addCategory(d1, "수영", "sport", defaultNames + cats1.mapNotNull { it.customName })
        assertNotNull(d2)
        val second = d2!!.settings.categories.last()
        assertEquals("custom_2", second.id)
        assertEquals("수영", second.customName)
        assertEquals("sport", second.paletteKey)
        assertEquals(7, d2.settings.categories.size)

        // 잘못된 색 키는 'other' 팔레트로 대체, 이름은 최대 길이로 자른다
        val d3 = ScheduleMutations.addCategory(d2, "가".repeat(30), "neon", emptyList())
        assertNotNull(d3)
        val third = d3!!.settings.categories.last()
        assertEquals(ScheduleSettings.CATEGORY_NAME_MAX, third.customName!!.length)
        assertEquals("other", third.colorKey)
    }

    @Test
    fun addCategory_rejectsEmptyName_duplicateName_andOverLimit() {
        val base = KidsScheduleData()
        // 빈 이름 / 공백만
        assertNull(ScheduleMutations.addCategory(base, "", "school", defaultNames))
        assertNull(ScheduleMutations.addCategory(base, "   ", "school", defaultNames))
        assertEquals(
            ScheduleMutations.CategoryNameError.EMPTY_NAME,
            ScheduleMutations.checkNewCategory(base, "  ", defaultNames),
        )

        val d1 = ScheduleMutations.addCategory(base, "피아노", "online", defaultNames)!!
        // 같은 이름(공백 정리 포함) 중복 금지
        assertNull(ScheduleMutations.addCategory(d1, "피아노", "sport", emptyList()))
        assertNull(ScheduleMutations.addCategory(d1, "  피아노 ", "sport", defaultNames))
        assertEquals(
            ScheduleMutations.CategoryNameError.DUPLICATE_NAME,
            ScheduleMutations.checkNewCategory(d1, "피아노", defaultNames),
        )
        // 대소문자 무시 중복
        val piano = ScheduleMutations.addCategory(d1, "Piano", "study", emptyList())!!
        assertNull(ScheduleMutations.addCategory(piano, "piano", "study", emptyList()))
        assertNull(ScheduleMutations.addCategory(piano, "PIANO", "study", emptyList()))
        // 기본 카테고리의 표시 이름과 같아도 중복
        assertNull(ScheduleMutations.addCategory(d1, "기타 일정", "other", defaultNames))
        assertNull(ScheduleMutations.addCategory(d1, "공부·학원", "other", defaultNames))
        // 기본 카테고리의 id 문자열을 이름으로 써도 기존 이름 규칙과 별개 — 이름은 자유
        assertNotNull(ScheduleMutations.addCategory(d1, "school", "school", defaultNames))

        // 최대 개수(기본 5 + 커스텀 15 = 20)까지는 되고 그 다음은 null + LIMIT_REACHED
        var data = base
        for (i in 1..(ScheduleSettings.MAX_CATEGORIES - CATEGORY_IDS.size)) {
            data = ScheduleMutations.addCategory(data, "카테고리 $i", CATEGORY_PALETTE_KEYS[i % CATEGORY_PALETTE_KEYS.size], defaultNames)!!
        }
        assertEquals(ScheduleSettings.MAX_CATEGORIES, data.settings.categories.size)
        assertNull(ScheduleMutations.addCategory(data, "하나 더", "school", defaultNames))
        assertEquals(
            ScheduleMutations.CategoryNameError.LIMIT_REACHED,
            ScheduleMutations.checkNewCategory(data, "하나 더", defaultNames),
        )
    }

    @Test
    fun deleteCategory_reassignsEventsToOther_allowsDeletingDefaults_andKeepsAtLeastOne() {
        var data = ScheduleMutations.addCategory(KidsScheduleData(), "피아노", "online", defaultNames)!!
        data = ScheduleMutations.addCategory(data, "발레", "sport", defaultNames)!!
        data = data.copy(
            events = listOf(
                ev("e1", "custom_1", "피아노 교실"),
                ev("e2", "custom_2", "발레 교실"),
                ev("e3", "study", "수학"),
                ev("e4", "other", "기타"),
            )
        )

        // 없는 id 는 아무것도 바꾸지 않는다
        assertEquals(data, ScheduleMutations.deleteCategory(data, "없는id"))

        // v1.0.10 — 기본 카테고리도 삭제할 수 있다: ‘공부·학원’(study) 삭제 → 일정은 기타 일정(other)으로 이동
        val afterDefault = ScheduleMutations.deleteCategory(data, "study")
        assertEquals(listOf("school", "online", "sport", "other", "custom_1", "custom_2"), afterDefault.settings.categories.map { it.id })
        assertEquals("other", afterDefault.events.first { it.id == "e3" }.categoryId)
        assertEquals("other", afterDefault.events.first { it.id == "e4" }.categoryId)
        assertTrue("삭제한 기본 카테고리를 기억한다", "study" in afterDefault.settings.removedDefaultIds)
        assertEquals(4, afterDefault.events.size)

        // 커스텀 삭제 → 그 카테고리 일정은 기본 ‘기타 일정’(other)으로 이동
        val after = ScheduleMutations.deleteCategory(data, "custom_1")
        assertEquals(listOf("school", "study", "online", "sport", "other", "custom_2"), after.settings.categories.map { it.id })
        assertEquals("other", after.events.first { it.id == "e1" }.categoryId)
        assertEquals("custom_2", after.events.first { it.id == "e2" }.categoryId)
        assertEquals("study", after.events.first { it.id == "e3" }.categoryId)
        // 일정 자체는 사라지지 않는다
        assertEquals(4, after.events.size)
        assertTrue("커스텀 삭제는 removedDefaultIds 를 바꾸지 않는다", after.settings.removedDefaultIds.isEmpty())

        // 다른 카테고리를 살릴 대상으로 지정하면 그쪽으로 이동
        val moved = ScheduleMutations.deleteCategory(data, "custom_1", reassignTo = "custom_2")
        assertEquals("custom_2", moved.events.first { it.id == "e1" }.categoryId)

        // 기본 ‘기타 일정’(other)을 삭제하면 일정은 ‘학교·방과후’(school)로 이동
        val noOther = ScheduleMutations.deleteCategory(data, "other")
        assertEquals(listOf("school", "study", "online", "sport", "custom_1", "custom_2"), noOther.settings.categories.map { it.id })
        assertEquals("school", noOther.events.first { it.id == "e4" }.categoryId)
        assertEquals("custom_1", noOther.events.first { it.id == "e1" }.categoryId)

        // 남는 카테고리가 없어지면(마지막 1개) 삭제하지 않는다
        var one = KidsScheduleData(
            settings = ScheduleSettings(categories = listOf(Category("study"))),
            events = listOf(ev("e9", "study", "수학")),
        )
        assertEquals(one, ScheduleMutations.deleteCategory(one, "study"))
        assertNull(ScheduleMutations.reassignTargetFor(one, "study"))

        // 카테고리가 2개이면 하나를 지울 수 있고, 남은 하나로 일정이 모인다
        one = KidsScheduleData(
            settings = ScheduleSettings(categories = listOf(Category("study"), Category("custom_1", "피아노"))),
            events = listOf(ev("e9", "study", "수학")),
        )
        val lastTwo = ScheduleMutations.deleteCategory(one, "study")
        assertEquals(listOf("custom_1"), lastTwo.settings.categories.map { it.id })
        assertEquals("custom_1", lastTwo.events.first { it.id == "e9" }.categoryId)
        assertEquals(lastTwo, ScheduleMutations.deleteCategory(lastTwo, "custom_1"))
    }

    @Test
    fun categoryPalette_resolvesDefaultAndCustomColors() {
        var data = ScheduleMutations.addCategory(KidsScheduleData(), "피아노", "online", defaultNames)!!
        data = data.copy(
            events = data.events + ev("e1", "custom_1", "피아노 교실")
        )
        // 기본 카테고리는 id 그대로 색 매핑
        assertEquals("study", data.settings.category("study").paletteKey)
        assertEquals("other", data.settings.category("없는id").paletteKey)
        // 커스텀 카테고리는 고른 색 키로 매핑
        assertEquals("online", data.settings.category("custom_1").paletteKey)
        assertEquals(categoryBgRes("online"), categoryBgRes(data, "custom_1"))
        assertEquals(categoryFgRes("online"), categoryFgRes(data, "custom_1"))
        assertEquals(categoryLineRes("online"), categoryLineRes(data, "custom_1"))
        assertFalse(categoryBgRes("online") == categoryBgRes(data, "study"))
        // 일정은 저장된 커스텀 카테고리 id 로 필터·숨김 가능
        val hidden = setOf("custom_1")
        assertTrue(ScheduleLogic.eventsOn(data, java.time.LocalDate.of(2026, 12, 28), hidden).none { it.categoryId == "custom_1" })
        assertTrue(ScheduleLogic.eventsOn(data, java.time.LocalDate.of(2026, 12, 28)).any { it.id == "e1" })
    }
}
