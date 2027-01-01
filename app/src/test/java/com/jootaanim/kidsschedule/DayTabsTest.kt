package com.jootaanim.kidsschedule

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * v1.0.8 — ④ 현재 요일 기준 기본 탭 + ⑤ 요일 묶음 탭 커스텀 설정(추가·수정·삭제·이름 변경·영속 저장) 검증.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class DayTabsTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val mon = LocalDate.of(2026, 12, 28) // 월요일
    private val now = LocalDateTime.of(2026, 12, 28, 15, 45)

    @Before
    fun setUp() {
        AppClock.overrideNow = now
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AppClock.reset()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    // ───────────── 도우미 ─────────────

    private fun idle(rounds: Int = 3) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun launch(): MainActivity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    private fun requireTag(act: MainActivity, tag: String): View =
        findTag(act.window.decorView, tag) ?: error("뷰를 찾을 수 없음: $tag")

    private fun clickTag(act: MainActivity, tag: String) {
        requireTag(act, tag).performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun dialogView(dialog: AlertDialog, tag: String): View =
        findTag(dialog.window!!.decorView, tag) ?: error("다이얼로그 뷰를 찾을 수 없음: $tag")

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    // ───────────── 순수 로직: 기본 탭 · 오늘 요일 매칭 ─────────────

    @Test
    fun defaultSettings_fiveTabsInOrderSameAsBefore() {
        val s = ScheduleSettings()
        val tabs = ScheduleTabs.visibleTabs(s, showWeekend = true)
        assertEquals(listOf(0, 1, 2, 3, 4), tabs.map { it.slot })
        assertEquals(
            listOf(ScheduleTabs.Kind.TODAY, ScheduleTabs.Kind.DAY_TAB, ScheduleTabs.Kind.DAY_TAB, ScheduleTabs.Kind.DAY_TAB, ScheduleTabs.Kind.ALL),
            tabs.map { it.kind },
        )
        assertEquals(listOf(1, 2), tabs[1].days)
        assertEquals(listOf(3, 4, 5), tabs[2].days)
        assertEquals(listOf(6, 7), tabs[3].days)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), tabs[4].days)
        // 토·일 숨김 → 토·일 탭 사라지고 전체는 월~금 5요일
        val off = ScheduleTabs.visibleTabs(s, showWeekend = false)
        assertEquals(listOf(0, 1, 2, 4), off.map { it.slot })
        assertEquals(listOf(1, 2, 3, 4, 5), off.last().days)
    }

    @Test
    fun defaultSlotForToday_matchesWeekdayGroup() {
        val s = ScheduleSettings()
        assertEquals(1, ScheduleTabs.defaultSlotForToday(s, true, 1)) // 월 → 월·화
        assertEquals(1, ScheduleTabs.defaultSlotForToday(s, true, 2)) // 화 → 월·화
        assertEquals(2, ScheduleTabs.defaultSlotForToday(s, true, 3)) // 수 → 수~금
        assertEquals(2, ScheduleTabs.defaultSlotForToday(s, true, 4)) // 목 → 수~금
        assertEquals(2, ScheduleTabs.defaultSlotForToday(s, true, 5)) // 금 → 수~금
        assertEquals(3, ScheduleTabs.defaultSlotForToday(s, true, 6)) // 토 → 토·일
        assertEquals(3, ScheduleTabs.defaultSlotForToday(s, true, 7)) // 일 → 토·일
        // 토·일 숨김이면 토·일 탭이 없으므로 오늘 → 폴백
        assertEquals(0, ScheduleTabs.defaultSlotForToday(s, false, 6))
        assertEquals(0, ScheduleTabs.defaultSlotForToday(s, false, 7))
        // 오늘 탭·전체 탭을 숨기면 각각 다음 순서로 폴백
        val noToday = s.copy(showTodayTab = false)
        assertEquals(4, ScheduleTabs.defaultSlotForToday(noToday, false, 6))
        val noTodayNoAll = s.copy(showTodayTab = false, showAllTab = false)
        assertEquals(1, ScheduleTabs.defaultSlotForToday(noTodayNoAll, false, 6))
    }

    @Test
    fun defaultSlotForToday_customTabGroup() {
        var d = KidsScheduleData()
        d = ScheduleMutations.addDayTab(d, "", setOf(1, 3, 5))!! // tab_custom_1, 슬롯 5
        // 기본 탭이 먼저 있으면 오늘 요일이 포함된 첫 번째 탭(월·화)이 선택된다
        assertEquals(1, ScheduleTabs.defaultSlotForToday(d.settings, true, 1))
        // 기본 월·화 탭을 지우면 커스텀 탭(월·수·금)이 월요일 기본 탭이 된다
        d = ScheduleMutations.deleteDayTab(d, "tab_mon_tue")
        assertEquals(5, ScheduleTabs.defaultSlotForToday(d.settings, true, 1))
        // 수요일은 아직 수~금 기본 탭(2) → 그게 먼저
        assertEquals(2, ScheduleTabs.defaultSlotForToday(d.settings, true, 3))
        // 수~금도 지우면 수·금은 커스텀 탭(5), 목요일은 어떤 탭에도 없음 → 오늘(0) → 전체 순 폴백
        d = ScheduleMutations.deleteDayTab(d, "tab_wed_fri")
        assertEquals(5, ScheduleTabs.defaultSlotForToday(d.settings, true, 3))
        assertEquals(5, ScheduleTabs.defaultSlotForToday(d.settings, true, 5))
        assertEquals(0, ScheduleTabs.defaultSlotForToday(d.settings, true, 4))
        d = ScheduleMutations.setShowTodayTab(d, false)
        assertEquals(4, ScheduleTabs.defaultSlotForToday(d.settings, true, 4))
    }

    @Test
    fun dayTabMutations_addUpdateRenameDelete_validationAndSlotOrder() {
        var d = KidsScheduleData()
        assertEquals(3, d.settings.dayTabs.size)
        // 요일 없음 → 추가 불가
        assertNull(ScheduleMutations.addDayTab(d, "빈 탭", emptySet()))
        // 이름을 비우면 자동 요약(customName null), 슬롯 5
        d = ScheduleMutations.addDayTab(d, "   ", setOf(1, 3, 5))!!
        val tab = d.settings.dayTabs.last()
        assertEquals("tab_custom_1", tab.id)
        assertNull(tab.customName)
        assertEquals(setOf(1, 3, 5), tab.days)
        assertEquals(5, ScheduleTabs.slotOf(d.settings, "tab_custom_1"))
        assertNull("아직 없는 두 번째 커스텀 탭", ScheduleTabs.slotOf(d.settings, "tab_custom_2"))
        // 탭 순서: 오늘 | 기본 3 | 사용자 추가(5) | 전체(4)
        assertEquals(listOf(0, 1, 2, 3, 5, 4), ScheduleTabs.visibleTabs(d.settings, true).map { it.slot })

        // 이름 정리(공백·길이 제한)
        assertEquals("아침 루틴", ScheduleMutations.normalizeDayTabName("  아침   루틴 "))
        assertTrue(ScheduleMutations.normalizeDayTabName("가나다라마바사아자차카타파하").length <= ScheduleSettings.DAY_TAB_NAME_MAX)

        // 수정: 이름 + 요일
        val updated = ScheduleMutations.updateDayTab(d, "tab_custom_1", "아침 루틴", setOf(2, 4))!!
        val t2 = updated.settings.dayTabs.first { it.id == "tab_custom_1" }
        assertEquals("아침 루틴", t2.customName)
        assertEquals(setOf(2, 4), t2.days)
        // 요일 비우기·없는 id 수정은 거부
        assertNull(ScheduleMutations.updateDayTab(d, "tab_custom_1", "x", emptySet()))
        assertNull(ScheduleMutations.updateDayTab(d, "nope", "x", setOf(1)))

        // 이름만 변경
        val renamed = ScheduleMutations.renameDayTab(updated, "tab_custom_1", "주말 아침")
        assertEquals("주말 아침", renamed.settings.dayTabs.first { it.id == "tab_custom_1" }.customName)
        assertEquals(setOf(2, 4), renamed.settings.dayTabs.first { it.id == "tab_custom_1" }.days)

        // 기본 탭도 수정·삭제 가능
        val edited = ScheduleMutations.updateDayTab(renamed, "tab_mon_tue", "", setOf(1, 3))!!
        assertEquals(setOf(1, 3), edited.settings.dayTabs.first { it.id == "tab_mon_tue" }.days)

        // 삭제
        val deleted = ScheduleMutations.deleteDayTab(edited, "tab_custom_1")
        assertTrue(deleted.settings.dayTabs.none { it.id == "tab_custom_1" })
        assertEquals(3, deleted.settings.dayTabs.size)

        // 최대 8개까지
        var many = KidsScheduleData()
        for (i in 1..(ScheduleSettings.MAX_DAY_TABS - 3)) {
            many = ScheduleMutations.addDayTab(many, "탭$i", setOf(1))!!
        }
        assertEquals(ScheduleSettings.MAX_DAY_TABS, many.settings.dayTabs.size)
        assertNull(ScheduleMutations.addDayTab(many, "초과", setOf(1)))
    }

    @Test
    fun dayTabs_persistRoundTrip_andOldDataWithoutTabsFallsBackToDefaults() {
        var d = KidsScheduleData()
        d = ScheduleMutations.addDayTab(d, "아침 루틴", setOf(1, 3, 5))!!
        d = ScheduleMutations.deleteDayTab(d, "tab_sat_sun")
        d = ScheduleMutations.updateDayTab(d, "tab_wed_fri", "수목금", setOf(3, 4, 5))!!
        d = ScheduleMutations.setShowTodayTab(d, false)
        d = ScheduleMutations.setShowAllTab(d, false)
        val loaded = ScheduleStore.decode(ScheduleStore.encode(d))
        assertEquals(d.settings.dayTabs, loaded.settings.dayTabs)
        assertFalse(loaded.settings.showTodayTab)
        assertFalse(loaded.settings.showAllTab)

        // 이전 버전(v1.0.7) JSON — settings 에 tabs·showTodayTab·showAllTab 이 없다 → 기본 5탭
        val oldJson = """{"v":1,"children":[{"id":"c1","name":null,"color":0}],"events":[],"settings":{"dayStart":780,"dayEnd":1290,"cats":[{"id":"school","name":null,"color":null}]}}"""
        val old = ScheduleStore.decode(oldJson)
        assertEquals(DEFAULT_DAY_TABS, old.settings.dayTabs)
        assertTrue(old.settings.showTodayTab)
        assertTrue(old.settings.showAllTab)

        // 빈 요일·잘못된 요일 탭은 버리고, 요일은 1..7 만 남긴다
        val messyJson = """{"v":1,"children":[],"events":[],"settings":{"dayStart":780,"dayEnd":1290,"cats":[],"tabs":[{"id":"t_empty","name":"빈","days":[]},{"id":"t_ok","name":"  좋은 탭  ","days":[1,9,3]},{"id":"t_ok","name":"중복","days":[2]}]}}"""
        val messy = ScheduleStore.decode(messyJson)
        assertEquals(1, messy.settings.dayTabs.size)
        assertEquals("t_ok", messy.settings.dayTabs[0].id)
        assertEquals(setOf(1, 3), messy.settings.dayTabs[0].days)
        assertEquals("좋은 탭", messy.settings.dayTabs[0].customName)
    }

    // ───────────── UI: 설정 카드 · 추가/수정/삭제 · 시간표 반영 ─────────────

    @Test
    fun settingsDayTabsCard_addCustomTab_editRename_delete_andTimetableFollows() {
        val act = launch()
        // 월요일 기본 탭은 월·화
        assertEquals(MainActivity.SEG_MON_TUE, act.segment)
        clickTag(act, "tab_settings")

        // 요일 탭 관리 카드 + 기본 탭 3개 + 토글 2개
        assertNotNull(findTag(act.window.decorView, "settings_day_tabs_card"))
        assertEquals("월·화", textOf(act, "day_tab_label_tab_mon_tue"))
        assertEquals("수~금", textOf(act, "day_tab_label_tab_wed_fri"))
        assertEquals("토·일", textOf(act, "day_tab_label_tab_sat_sun"))
        assertNotNull(findTag(act.window.decorView, "switch_show_today_tab"))
        assertNotNull(findTag(act.window.decorView, "switch_show_all_tab"))
        assertTrue(findTag(act.window.decorView, "switch_show_today_tab") is androidx.appcompat.widget.SwitchCompat)

        // + 탭 추가 → 월·수·금 선택, 이름 비움 → 자동 요약 이름
        clickTag(act, "btn_add_day_tab")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val dialogTexts = ArrayList<String>()
        collectTexts(dialog.window!!.decorView, dialogTexts)
        assertTrue("다이얼로그 제목: $dialogTexts", dialogTexts.contains("새 요일 탭"))
        for (dow in 1..7) assertNotNull(dialogView(dialog, "edit_day_tab_day_$dow"))
        dialogView(dialog, "edit_day_tab_day_1").performClick()
        dialogView(dialog, "edit_day_tab_day_3").performClick()
        dialogView(dialog, "edit_day_tab_day_5").performClick()
        idle()
        assertTrue(dialogView(dialog, "edit_day_tab_day_1").isSelected)
        assertFalse(dialogView(dialog, "edit_day_tab_day_2").isSelected)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(dialog.isShowing)
        assertEquals("탭을 추가했어요", ShadowToast.getTextOfLatestToast())
        val added = act.data.settings.dayTabs.last()
        assertEquals("tab_custom_1", added.id)
        assertEquals(setOf(1, 3, 5), added.days)
        assertNull(added.customName)
        assertEquals("월·수·금", textOf(act, "day_tab_label_tab_custom_1"))

        // 시간표 상단에 새 탭(seg_5)이 생기고, 누르면 월·수·금 3요일이 표시된다
        clickTag(act, "tab_schedule")
        assertEquals("월·수·금", textOf(act, "seg_5"))
        clickTag(act, "seg_5")
        assertEquals(5, act.segment)
        assertEquals(
            listOf(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-30"), LocalDate.parse("2027-01-01")),
            act.grids[0].days,
        )

        // 수정: 이름 “아침 루틴”, 요일을 월·금으로 변경
        clickTag(act, "tab_settings")
        clickTag(act, "btn_edit_day_tab_tab_custom_1")
        val edit = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialogView(edit, "edit_day_tab_day_1").isSelected)
        assertTrue(dialogView(edit, "edit_day_tab_day_3").isSelected)
        assertTrue(dialogView(edit, "edit_day_tab_day_5").isSelected)
        (dialogView(edit, "edit_day_tab_name") as EditText).setText("아침 루틴")
        dialogView(edit, "edit_day_tab_day_3").performClick()
        idle()
        edit.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(edit.isShowing)
        assertEquals("탭을 수정했어요", ShadowToast.getTextOfLatestToast())
        assertEquals("아침 루틴", act.data.settings.dayTabs.first { it.id == "tab_custom_1" }.customName)
        assertEquals(setOf(1, 5), act.data.settings.dayTabs.first { it.id == "tab_custom_1" }.days)
        assertEquals("아침 루틴", textOf(act, "day_tab_label_tab_custom_1"))

        // 수정한 탭이 시간표에도 이름·요일 모두 반영
        clickTag(act, "tab_schedule")
        assertEquals("아침 루틴", textOf(act, "seg_5"))
        assertEquals(5, act.segment) // 선택 유지
        assertEquals(
            listOf(LocalDate.parse("2026-12-28"), LocalDate.parse("2027-01-01")),
            act.grids[0].days,
        )

        // 삭제: 확인 다이얼로그 → 탭 사라지고 선택은 오늘 탭으로 폴백
        clickTag(act, "tab_settings")
        clickTag(act, "btn_delete_day_tab_tab_custom_1")
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        val texts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, texts)
        assertTrue(texts.contains("탭 삭제"))
        assertTrue("삭제 문구에 탭 이름", texts.any { it.contains("아침 루틴") })
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("탭을 삭제했어요", ShadowToast.getTextOfLatestToast())
        assertEquals(3, act.data.settings.dayTabs.size)
        assertNull(findTag(act.window.decorView, "day_tab_row_tab_custom_1"))

        clickTag(act, "tab_schedule")
        assertNull("삭제된 탭은 상단에서 사라진다", findTag(act.window.decorView, "seg_5"))
        assertEquals(MainActivity.SEG_TODAY, act.segment)
        assertEquals(listOf(mon), act.grids[0].days)
    }

    @Test
    fun addDayTab_emptyDaysRejected_keepsDialogOpen() {
        val act = launch()
        clickTag(act, "tab_settings")
        clickTag(act, "btn_add_day_tab")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("요일을 하나 이상 선택해 주세요", ShadowToast.getTextOfLatestToast())
        assertTrue(dialog.isShowing)
        assertEquals(3, act.data.settings.dayTabs.size)
        dialog.dismiss()
    }

    @Test
    fun togglesShowTodayAndAll_hideTabsWithFallback_andPersist() {
        val act = launch()
        // 오늘 탭으로 이동해 두고 설정에서 오늘 탭 숨김
        clickTag(act, "seg_0")
        assertEquals(MainActivity.SEG_TODAY, act.segment)
        clickTag(act, "tab_settings")
        assertTrue((findTag(act.window.decorView, "switch_show_today_tab") as androidx.appcompat.widget.SwitchCompat).isChecked)
        assertTrue((findTag(act.window.decorView, "switch_show_all_tab") as androidx.appcompat.widget.SwitchCompat).isChecked)

        clickTag(act, "switch_show_today_tab")
        assertFalse(act.data.settings.showTodayTab)
        assertEquals(listOf(1, 2, 3, 4), act.visibleSegments())
        // 선택했던 오늘 탭이 사라졌으니 전체 탭으로 폴백
        assertEquals(MainActivity.SEG_ALL, act.segment)
        clickTag(act, "tab_schedule")
        assertNull(findTag(act.window.decorView, "seg_0"))
        assertNotNull(findTag(act.window.decorView, "seg_4"))
        assertEquals(7, act.grids[0].days.size)

        // 전체 탭도 끄면 남은 첫 탭(월·화)으로 폴백
        clickTag(act, "tab_settings")
        clickTag(act, "switch_show_all_tab")
        assertFalse(act.data.settings.showAllTab)
        assertEquals(listOf(1, 2, 3), act.visibleSegments())
        assertEquals(MainActivity.SEG_MON_TUE, act.segment)
        clickTag(act, "tab_schedule")
        assertNull(findTag(act.window.decorView, "seg_4"))
        assertEquals(2, act.grids[0].days.size)

        // 재시작 후에도 유지
        val again = launch()
        assertFalse(again.data.settings.showTodayTab)
        assertFalse(again.data.settings.showAllTab)
        assertEquals(listOf(1, 2, 3), again.visibleSegments())
        assertEquals(MainActivity.SEG_MON_TUE, again.segment)

        // 다시 켜면 원래 5탭으로 복귀
        clickTag(again, "tab_settings")
        clickTag(again, "switch_show_today_tab")
        clickTag(again, "switch_show_all_tab")
        assertEquals(listOf(0, 1, 2, 3, 4), again.visibleSegments())
        clickTag(again, "tab_schedule")
        assertNotNull(findTag(again.window.decorView, "seg_0"))
        assertNotNull(findTag(again.window.decorView, "seg_4"))
    }

    @Test
    fun weekendToggle_filtersSatSunFromCustomTabs() {
        var data = SampleData.build(ctx)
        data = ScheduleMutations.addDayTab(data, "금토", setOf(5, 6))!!
        data = ScheduleMutations.addDayTab(data, "주말", setOf(6, 7))!!
        ScheduleStore(ctx).save(data)

        val act = launch()
        val ids = act.data.settings.dayTabs.map { it.id }
        assertEquals(listOf("tab_custom_1", "tab_custom_2"), ids.takeLast(2))
        // 주말 표시 ON: 금토 탭은 금·토, 주말 탭은 토·일
        assertEquals(listOf(0, 1, 2, 3, 5, 6, 4), act.visibleSegments())
        clickTag(act, "seg_5")
        assertEquals(listOf(LocalDate.parse("2027-01-01"), LocalDate.parse("2027-01-02")), act.grids[0].days)

        // 토·일 표시 OFF → 금토 탭은 금요일만, 주말 탭(토·일만)은 숨김
        clickTag(act, "tab_settings")
        clickTag(act, "switch_show_weekend")
        assertEquals(listOf(0, 1, 2, 5, 4), act.visibleSegments())
        clickTag(act, "tab_schedule")
        assertNull(findTag(act.window.decorView, "seg_6"))
        assertNotNull(findTag(act.window.decorView, "seg_5"))
        assertEquals(5, act.segment) // 선택 유지
        assertEquals(listOf(LocalDate.parse("2027-01-01")), act.grids[0].days)

        // 주말만 있던 탭을 선택 중이었다면 숨김과 함께 오늘로 폴백
        clickTag(act, "tab_settings")
        clickTag(act, "switch_show_weekend") // 다시 ON
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_6")
        assertEquals(6, act.segment)
        clickTag(act, "tab_settings")
        clickTag(act, "switch_show_weekend") // OFF
        assertEquals(MainActivity.SEG_TODAY, act.segment)
    }

    @Test
    fun launchWithCustomTabs_defaultsToTodayWeekdayGroup() {
        // 기본 월·화 탭을 지우고 커스텀 ‘월수금’ 탭만 월요일을 포함하게 한 뒤 앱 시작
        var data = SampleData.build(ctx)
        data = ScheduleMutations.addDayTab(data, "월수금", setOf(1, 3, 5))!!
        data = ScheduleMutations.deleteDayTab(data, "tab_mon_tue")
        ScheduleStore(ctx).save(data)

        val act = launch() // 월요일
        assertEquals(5, act.segment)
        assertEquals(
            listOf(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-30"), LocalDate.parse("2027-01-01")),
            act.grids[0].days,
        )
        assertEquals("월수금", textOf(act, "seg_5"))

        // 수요일 오전에 앱 시작 → 기본 수~금 탭
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 30, 10, 0)
        val wed = launch()
        assertEquals(MainActivity.SEG_WED_FRI, wed.segment)

        // 일요일 + 토·일 숨김 → 토·일 탭이 없으니 오늘 탭 폴백
        AppClock.overrideNow = LocalDateTime.of(2027, 1, 3, 10, 0)
        val sun = launch()
        assertEquals(MainActivity.SEG_SAT_SUN, sun.segment) // 기본은 토·일
        clickTag(sun, "tab_settings")
        clickTag(sun, "switch_show_weekend")
        assertEquals(MainActivity.SEG_TODAY, sun.segment)
    }

    @Test
    fun manyTabs_aboveFive_usesHorizontalScrollRow_andAllTabsReachable() {
        val act = launch()
        // 기본 5탭은 가로 스크롤 없이 한 줄 균등
        assertNull(findTag(act.window.decorView, "segment_scroll"))
        clickTag(act, "tab_settings")
        for ((i, days) in listOf(setOf(1, 4), setOf(2, 5), setOf(3, 6)).withIndex()) {
            clickTag(act, "btn_add_day_tab")
            val d = ShadowDialog.getLatestDialog() as AlertDialog
            for (dow in days) dialogView(d, "edit_day_tab_day_$dow").performClick()
            idle()
            (dialogView(d, "edit_day_tab_name") as EditText).setText("탭${i + 1}")
            d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
        }
        assertEquals(6, act.data.settings.dayTabs.size)
        clickTag(act, "tab_schedule")
        val scroll = findTag(act.window.decorView, "segment_scroll")
        assertNotNull("탭 6개 이상은 가로 스크롤", scroll)
        assertTrue(scroll is HorizontalScrollView)
        // 모든 탭(오늘·기본3·커스텀3·전체)이 순서대로 존재
        for (slot in listOf(0, 1, 2, 3, 5, 6, 7, 4)) assertNotNull("seg_$slot", findTag(act.window.decorView, "seg_$slot"))
        assertEquals("탭1", textOf(act, "seg_5"))
        assertEquals("탭3", textOf(act, "seg_7"))
        // 스크롤 안에서도 탭을 눌러 이동할 수 있다
        clickTag(act, "seg_6")
        assertEquals(6, act.segment)
        assertEquals(
            listOf(LocalDate.parse("2026-12-29"), LocalDate.parse("2027-01-01")),
            act.grids[0].days,
        )
    }

    @Test
    fun allNewStrings_presentInAllTenLocales() {
        val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
        val ids = listOf(
            R.string.schedule_hint, R.string.drag_move_label, R.string.toast_event_moved,
            R.string.toast_event_moved_pickup_clamped, R.string.section_day_tabs, R.string.day_tabs_hint,
            R.string.show_today_tab_label, R.string.show_all_tab_label, R.string.btn_add_day_tab,
            R.string.dialog_add_day_tab_title, R.string.dialog_edit_day_tab_title, R.string.day_tab_name_hint,
            R.string.day_tab_days_label, R.string.err_day_tab_days, R.string.toast_day_tab_added,
            R.string.toast_day_tab_updated, R.string.toast_day_tab_deleted, R.string.btn_edit_day_tab,
            R.string.dialog_delete_day_tab_title, R.string.widget_description, R.string.widget_title,
            R.string.widget_empty, R.string.widget_refresh, R.string.widget_open, R.string.categories_hint,
            R.string.category_color_title, R.string.btn_color, R.string.toast_category_color_changed,
        )
        for (tag in locales) {
            val config = android.content.res.Configuration(ctx.resources.configuration)
            config.setLocale(java.util.Locale.forLanguageTag(tag))
            val c = ctx.createConfigurationContext(config)
            for (id in ids) assertTrue("$tag ${c.resources.getResourceEntryName(id)}", c.getString(id).isNotBlank())
            assertTrue(c.getString(R.string.widget_count, 3).contains("3"))
            assertTrue(c.getString(R.string.widget_more, 2).contains("2"))
            assertTrue(c.getString(R.string.err_day_tab_limit, 8).contains("8"))
            val msg = c.getString(R.string.dialog_delete_day_tab_msg, "X")
            assertTrue(msg.contains("X"))
            assertTrue(c.getString(R.string.drag_move_label, "Mon", "3:00", "4:00").contains("Mon"))
            assertTrue(c.getString(R.string.category_color_dialog_hint, "X").contains("X"))
        }
    }
}
