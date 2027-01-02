package com.jootaanim.kidsschedule

import android.app.TimePickerDialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ListView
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
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class SettingsTest {

    @Before
    fun setUp() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 15, 45)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AppClock.reset()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun idle(rounds: Int = 2) {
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
        val v = requireTag(act, tag)
        v.performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun dialogTag(tag: String): View {
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("dialog shown", dialog)
        return findTag(dialog.window!!.decorView, tag) ?: error("dialog view not found: $tag")
    }

    private fun dialogButton(id: Int): TextView {
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        return dialog.getButton(id)
    }

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun openSettings(): MainActivity {
        val act = launch()
        clickTag(act, "tab_settings")
        return act
    }

    // ───────────── 아이 관리 ─────────────

    @Test
    fun kids_addUpToFour_rename_colorCycle_delete() {
        val act = openSettings()
        assertEquals("첫째", textOf(act, "child_name_0"))
        assertEquals("둘째", textOf(act, "child_name_1"))

        // 추가 → 셋째, 넷째, 그 다음은 최대 4명 안내
        clickTag(act, "btn_add_child")
        assertEquals(3, act.data.children.size)
        assertEquals("셋째", textOf(act, "child_name_2"))
        clickTag(act, "btn_add_child")
        assertEquals(4, act.data.children.size)
        assertEquals("넷째", textOf(act, "child_name_3"))
        clickTag(act, "btn_add_child")
        assertEquals(4, act.data.children.size)
        assertEquals("아이는 최대 4명까지 추가할 수 있어요", ShadowToast.getTextOfLatestToast())

        // 이름 변경
        clickTag(act, "btn_rename_child_0")
        val input = dialogTag("dialog_child_name_input") as EditText
        input.setText("민수")
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("민수", textOf(act, "child_name_0"))
        assertEquals("민수", act.data.children[0].customName)

        // 색상 순환(0 → 1)
        assertEquals(0, act.data.children[0].colorIndex)
        clickTag(act, "btn_color_child_0")
        assertEquals(1, act.data.children[0].colorIndex)
        clickTag(act, "btn_color_child_0")
        assertEquals(2, act.data.children[0].colorIndex)

        // 삭제(확인 다이얼로그) — 그 아이 일정도 함께 삭제
        val eventsBefore = act.data.events.size
        assertTrue(act.data.events.any { it.childId == "c1" })
        clickTag(act, "btn_delete_child_0")
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        val texts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, texts)
        assertTrue(texts.contains("아이 삭제"))
        assertTrue(texts.any { it.contains("민수") })
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(3, act.data.children.size)
        assertTrue(act.data.events.none { it.childId == "c1" })
        assertTrue(act.data.events.size < eventsBefore)
        assertEquals("아이를 삭제했어요", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun kids_lastChildCannotBeDeleted() {
        val act = openSettings()
        // 둘째 삭제 → 1명 남음
        clickTag(act, "btn_delete_child_1")
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(1, act.data.children.size)
        // 마지막 1명은 삭제할 수 없고 안내만
        clickTag(act, "btn_delete_child_0")
        assertEquals(1, act.data.children.size)
        assertEquals("아이는 최소 1명 이상 있어야 해요", ShadowToast.getTextOfLatestToast())
    }

    // ───────────── 시간표 표시 범위 ─────────────

    @Test
    fun displayHours_pickerOpens_changeUpdatesRangeAndGridRows() {
        val act = openSettings()
        assertEquals("13:00", textOf(act, "display_start_value"))
        assertEquals("21:30", textOf(act, "display_end_value"))

        // 시작 시각 버튼 → TimePickerDialog
        clickTag(act, "btn_display_start")
        assertTrue(ShadowDialog.getLatestDialog() is TimePickerDialog)
        ShadowDialog.getLatestDialog().dismiss()
        clickTag(act, "btn_display_end")
        assertTrue(ShadowDialog.getLatestDialog() is TimePickerDialog)
        ShadowDialog.getLatestDialog().dismiss()

        // 08:00 ~ 22:00 로 변경 → 그리드 칸 수 17 → 28
        act.changeDayRange(8 * 60, 22 * 60)
        idle()
        assertEquals(8 * 60, act.data.settings.dayStartMin)
        assertEquals(22 * 60, act.data.settings.dayEndMin)
        assertEquals("08:00", textOf(act, "display_start_value"))
        assertEquals("22:00", textOf(act, "display_end_value"))
        clickTag(act, "tab_schedule")
        assertEquals(1, act.grids.size)
        assertEquals(28, ScheduleLogic.rowCount(act.data.settings.dayStartMin, act.data.settings.dayEndMin))

        // 잘못된 범위(2시간 미만)는 거부되고 안내
        clickTag(act, "tab_settings")
        act.changeDayRange(13 * 60, 14 * 60)
        idle()
        assertEquals(8 * 60, act.data.settings.dayStartMin)
        assertEquals(22 * 60, act.data.settings.dayEndMin)
        assertEquals("종료 시각은 시작 시각보다 2시간 이상 늦어야 해요", ShadowToast.getTextOfLatestToast())
    }

    // ───────────── 카테고리 이름 ─────────────

    @Test
    fun categoryRename_showsInSettingsLegendAndBlocks() {
        val act = openSettings()
        assertEquals("공부·학원", textOf(act, "cat_name_study"))
        clickTag(act, "btn_rename_cat_study")
        val input = dialogTag("dialog_cat_name_input") as EditText
        input.setText("영어학원")
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("영어학원", textOf(act, "cat_name_study"))
        assertEquals("영어학원", act.data.settings.category("study").customName)

        // 시간표 범례에도 새 이름
        clickTag(act, "tab_schedule")
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("영어학원"))
        assertFalse(texts.contains("공부·학원"))

        // 기본값으로 되돌리기
        clickTag(act, "tab_settings")
        assertNotNull(findTag(act.window.decorView, "btn_default_cat_study"))
        clickTag(act, "btn_default_cat_study")
        assertEquals("공부·학원", textOf(act, "cat_name_study"))
        assertNull(act.data.settings.category("study").customName)
    }

    // ───────────── 데이터 초기화·샘플 ─────────────

    @Test
    fun data_resetAllAndReseedSample() {
        val act = openSettings()
        // 전체 초기화(확인 다이얼로그)
        clickTag(act, "btn_reset_all")
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        val texts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, texts)
        assertTrue(texts.contains("데이터 초기화"))
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(0, act.data.events.size)
        assertEquals(2, act.data.children.size)
        assertEquals(13 * 60, act.data.settings.dayStartMin)
        assertEquals("데이터를 초기화했어요", ShadowToast.getTextOfLatestToast())
        // 초기화 뒤에도 저장 상태는 남아 있어 앱을 다시 열어도 빈 상태 유지
        assertTrue(ScheduleStore(act).hasSaved())

        // 샘플 데이터 다시 채우기
        clickTag(act, "btn_reseed_sample")
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(20, act.data.events.size)
        assertEquals(2, act.data.children.size)
        assertEquals("샘플 데이터를 채웠어요", ShadowToast.getTextOfLatestToast())
        // 시간표 화면에 샘플 일정이 보인다 — ‘오늘’ 탭에서 오늘 하루
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_0")
        assertEquals(listOf(LocalDateTime.of(2026, 12, 28, 15, 45).toLocalDate()), act.grids[0].days)
    }

    // ───────────── 언어 ─────────────

    @Test
    fun languageDialog_listsSystemAndTenLanguages_andSelectionIsStoredAndApplied() {
        val act = openSettings()
        assertEquals("시스템 기본", textOf(act, "language_value"))
        clickTag(act, "btn_language")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val list = dialog.listView
        assertNotNull(list)
        assertEquals(11, list.adapter.count)
        assertEquals("시스템 기본", list.adapter.getItem(0).toString())
        val labels = (0 until list.adapter.count).map { list.adapter.getItem(it).toString() }
        assertTrue(labels.containsAll(listOf("한국어", "English", "日本語", "繁體中文", "Español", "Português (Brasil)", "Deutsch", "Français", "Bahasa Indonesia", "Tiếng Việt")))

        // 일본어 선택 (인덱스 3 = "ja")
        list.performItemClick(list.getChildAt(0), 3, list.adapter.getItemId(3))
        idle()
        assertEquals("ja", act.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).getString(ScheduleStore.KEY_LANGUAGE, ""))
        assertFalse(dialog.isShowing)

        // 언어 설정을 켠 채 새 Activity 를 열면 일본어 문자열이 나온다
        val jaAct = launch()
        val texts = ArrayList<String>()
        collectTexts(jaAct.window.decorView, texts)
        assertTrue("일본어 앱 이름", texts.contains("シンプル子どもスケジュール"))
        assertTrue("일본어 탭", texts.contains("時間割"))
        assertTrue("일본어 오늘", texts.contains("今日"))
        clickTag(jaAct, "tab_settings")
        assertEquals("日本語", textOf(jaAct, "language_value"))

        // 시스템 기본으로 되돌리면 기기 언어(한국어)로
        val settingsAct = jaAct
        clickTag(settingsAct, "tab_settings")
        clickTag(settingsAct, "btn_language")
        val dialog2 = ShadowDialog.getLatestDialog() as AlertDialog
        val list2 = dialog2.listView
        list2.performItemClick(list2.getChildAt(0), 0, list2.adapter.getItemId(0))
        idle()
        assertEquals("", settingsAct.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).getString(ScheduleStore.KEY_LANGUAGE, ""))
        val koAct = launch()
        val koTexts = ArrayList<String>()
        collectTexts(koAct.window.decorView, koTexts)
        assertTrue(koTexts.contains("초간단아이스케쥴"))
    }

    // ───────────── 정보 ─────────────

    @Test
    fun infoCard_versionNoticesAndPrivacyPolicy() {
        val act = openSettings()
        assertEquals("v1.0.12", textOf(act, "app_version"))
        val local = (requireTag(act, "local_only_notice") as TextView).text.toString()
        assertTrue(local.contains("이 기기에만 저장"))
        val admob = (requireTag(act, "admob_notice") as TextView).text.toString()
        assertTrue(admob.contains("AdMob"))

        clickTag(act, "btn_privacy_policy")
        val started = shadowOf(act).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("https://jootaanim.github.io/kids-schedule/privacy-policy.html", started.dataString)
    }
}
