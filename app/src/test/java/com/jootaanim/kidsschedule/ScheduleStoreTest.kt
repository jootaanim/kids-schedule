package com.jootaanim.kidsschedule

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class ScheduleStoreTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun loadOrSeed_firstLaunchSeedsLocalizedSampleData() {
        val store = ScheduleStore(ctx)
        assertFalse(store.hasSaved())
        val data = store.loadOrSeed(ctx)
        assertTrue(store.hasSaved())
        assertEquals(2, data.children.size)
        assertEquals(listOf("c1", "c2"), data.children.map { it.id })
        assertEquals(listOf(0, 1), data.children.map { it.colorIndex })
        assertTrue("샘플 일정이 채워져 있다", data.events.size >= 15)
        assertEquals(13 * 60, data.settings.dayStartMin)
        assertEquals(21 * 60 + 30, data.settings.dayEndMin)
        assertEquals(CATEGORY_IDS, data.settings.categories.map { it.id })
        // 한국어 기기에서는 한국어 샘플 제목
        assertTrue(data.events.any { it.title == "학교" })
        assertTrue(data.events.any { it.title == "화상영어" })
        // 셔틀 승차/하차가 있는 샘플(수영)
        val swim = data.events.first { it.title == "수영" && it.pickupMin != null }
        assertEquals(swim.startMin, swim.pickupMin)
        assertEquals(swim.endMin, swim.dropoffMin)
    }

    @Test
    fun saveLoad_roundTripsAllFields() {
        val store = ScheduleStore(ctx)
        val data = KidsScheduleData(
            children = listOf(
                Child("c1", customName = "은성", colorIndex = 3),
                Child("c2", customName = null, colorIndex = 5),
                Child("c7", customName = "막내", colorIndex = 7),
            ),
            events = listOf(
                ScheduleEvent(
                    id = "e1", childId = "c1", categoryId = "study", title = "수학 & 과학 <심화>",
                    weekdays = setOf(1, 3, 5), oneOffDate = null,
                    startMin = 14 * 60 + 10, endMin = 15 * 60 + 30,
                    pickupMin = 14 * 60, dropoffMin = 16 * 60, memo = "숙제 챙기기 \"중요\"",
                ),
                ScheduleEvent(
                    id = "e2", childId = "c7", categoryId = "other", title = "현장학습",
                    weekdays = emptySet(), oneOffDate = "2026-12-31",
                    startMin = 9 * 60, endMin = 12 * 60, pickupMin = null, dropoffMin = null, memo = "",
                ),
            ),
            settings = ScheduleSettings(
                dayStartMin = 8 * 60,
                dayEndMin = 22 * 60,
                categories = listOf(
                    Category("school", null), Category("study", "학원"),
                    Category("online", null), Category("sport", "운동"), Category("other", "기타일정"),
                ),
            ),
        )
        store.save(data)
        val loaded = store.loadOrSeed(ctx)
        assertEquals(data.children, loaded.children)
        assertEquals(data.events, loaded.events)
        assertEquals(data.settings, loaded.settings)
    }

    @Test
    fun loadOrSeed_corruptedJsonFallsBackToFreshSample() {
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(ScheduleStore.KEY_DATA, "{not json").commit()
        val data = ScheduleStore(ctx).loadOrSeed(ctx)
        assertEquals(2, data.children.size)
        assertTrue(data.events.isNotEmpty())
    }

    @Test
    fun decode_missingCategoryIdsAreRestoredInFixedOrder() {
        val json = """{"v":1,"children":[{"id":"c1","name":null,"color":2}],"events":[],"settings":{"dayStart":780,"dayEnd":1290,"cats":[{"id":"study","name":"Math"}]}}"""
        val data = ScheduleStore.decode(json)
        assertEquals(CATEGORY_IDS, data.settings.categories.map { it.id })
        assertEquals("Math", data.settings.category("study").customName)
        assertNull(data.settings.category("school").customName)
        assertEquals(2, data.children.first().colorIndex)
        assertTrue(data.events.isEmpty())
    }

    @Test
    fun saveLoad_keepsDeletedDefaultCategoryDeleted_andItsEventsReassigned() {
        val store = ScheduleStore(ctx)
        // v1.0.10 — 기본 카테고리 ‘공부·학원’(study)을 삭제하고 저장한다
        var data = SampleData.build(ctx)
        data = ScheduleMutations.deleteCategory(data, "study")
        assertEquals(listOf("school", "online", "sport", "other"), data.settings.categories.map { it.id })
        store.save(data)

        val loaded = store.loadOrSeed(ctx)
        assertEquals(listOf("school", "online", "sport", "other"), loaded.settings.categories.map { it.id })
        assertEquals(setOf("study"), loaded.settings.removedDefaultIds)
        assertTrue("삭제한 카테고리 일정은 기타 일정으로", loaded.events.none { it.categoryId == "study" })
        assertTrue(loaded.events.any { it.categoryId == "other" })
        // 저장된 JSON 에 삭제한 기본 카테고리 기록이 들어 있다
        val raw = ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ScheduleStore.KEY_DATA, "")!!
        assertTrue(raw.contains("\"removedCats\":[\"study\"]"))

        // 다시 기본 카테고리로 되돌리려면 데이터 초기화(KidsScheduleData 기본값)
        store.save(KidsScheduleData())
        assertEquals(CATEGORY_IDS, store.loadOrSeed(ctx).settings.categories.map { it.id })
        assertTrue(store.loadOrSeed(ctx).settings.removedDefaultIds.isEmpty())
    }

    @Test
    fun saveLoad_roundTripsCustomCategoriesWithColor() {
        val store = ScheduleStore(ctx)
        // 기본 샘플 + 사용자가 추가한 커스텀 카테고리 2개(색 포함)와 커스텀 카테고리 일정
        var data = SampleData.build(ctx)
        data = ScheduleMutations.addCategory(data, "피아노 학원", "online", emptyList())!!
        data = ScheduleMutations.addCategory(data, "발레", "sport", listOf("피아노 학원"))!!
        data = ScheduleMutations.upsertEvent(
            data,
            ScheduleEvent(
                id = "e_custom", childId = "c1", categoryId = "custom_1", title = "피아노 교실",
                weekdays = setOf(1, 3), startMin = 17 * 60, endMin = 18 * 60, memo = "악보 챙기기",
            ),
        )
        store.save(data)

        val loaded = store.loadOrSeed(ctx)
        assertEquals(data.settings.categories, loaded.settings.categories)
        assertEquals(7, loaded.settings.categories.size)
        assertEquals(CATEGORY_IDS, loaded.settings.categories.take(5).map { it.id })
        val piano = loaded.settings.category("custom_1")
        assertEquals("피아노 학원", piano.customName)
        assertEquals("online", piano.colorKey)
        assertTrue(piano.isCustom)
        assertEquals("sport", loaded.settings.category("custom_2").colorKey)
        assertEquals("custom_1", loaded.events.first { it.id == "e_custom" }.categoryId)
        // 저장된 JSON 에 color 가 들어 있다
        val raw = ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ScheduleStore.KEY_DATA, "")!!
        assertTrue(raw.contains("\"color\":\"online\""))
    }

    @Test
    fun decode_legacyJsonWithoutColorField_keepsDefaults() {
        // v1.0.6 이전 저장본: cats 에 id·name 만 있고 color 필드가 없다
        val json = """{"v":1,"children":[{"id":"c1","name":null,"color":0}],"events":[],"settings":{"dayStart":780,"dayEnd":1290,"cats":[{"id":"school","name":null},{"id":"study","name":"학원"},{"id":"online","name":null},{"id":"sport","name":null},{"id":"other","name":null}]}}"""
        val data = ScheduleStore.decode(json)
        assertEquals(CATEGORY_IDS, data.settings.categories.map { it.id })
        assertEquals("학원", data.settings.category("study").customName)
        assertTrue(data.settings.categories.none { it.isCustom })
        data.settings.categories.forEach { assertNull(it.colorKey) }
        assertEquals("study", data.settings.category("study").paletteKey)
    }

    @Test
    fun decode_customCategories_appendedAfterDefaultsAndInvalidOnesSkipped() {
        val json = """{"v":1,"children":[],"events":[],"settings":{"dayStart":780,"dayEnd":1290,"cats":[""" +
            """{"id":"custom_1","name":" 피아노 ","color":"online"},""" +
            """{"id":"study","name":"영어학원","color":null},""" +
            """{"id":"custom_2","name":"   ","color":"sport"},""" +
            """{"id":"custom_1","name":"중복","color":"school"},""" +
            """{"id":"custom_3","name":"발레","color":"neon"},""" +
            """{"id":"","name":"빈 아이디","color":"school"}]}}"""
        val data = ScheduleStore.decode(json)
        // 기본 5종이 항상 앞에 고정 순서로 — 저장된 이름·색만 반영
        assertEquals(CATEGORY_IDS, data.settings.categories.take(5).map { it.id })
        assertEquals("영어학원", data.settings.category("study").customName)
        assertNull(data.settings.category("study").colorKey)
        // 커스텀은 유효한 것만 추가 순서대로, 잘못된 색은 other 로
        assertEquals(listOf("custom_1", "custom_3"), data.settings.categories.drop(5).map { it.id })
        assertEquals("피아노", data.settings.category("custom_1").customName)
        assertEquals("online", data.settings.category("custom_1").colorKey)
        assertEquals("발레", data.settings.category("custom_3").customName)
        assertEquals("other", data.settings.category("custom_3").colorKey)
    }

    @Test
    fun clear_removesSavedData_butNotLanguagePreference() {
        val store = ScheduleStore(ctx)
        store.loadOrSeed(ctx)
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(ScheduleStore.KEY_LANGUAGE, "ja").commit()
        store.clear()
        assertFalse(store.hasSaved())
        assertEquals("ja", ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).getString(ScheduleStore.KEY_LANGUAGE, ""))
    }
}
