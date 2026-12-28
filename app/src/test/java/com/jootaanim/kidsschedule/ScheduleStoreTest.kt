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
