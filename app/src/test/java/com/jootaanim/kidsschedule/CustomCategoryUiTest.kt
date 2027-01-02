package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * v1.0.7 — 사용자 커스텀 카테고리 UI 흐름 검증.
 *  - 설정 화면: + 카테고리 추가(이름·색) / 빈 이름·중복 거부 / 재시작 후 유지 / 범례·필터 / 삭제(일정은 기타 일정으로) / 이름 변경 검증
 *  - 일정 추가·편집 화면: 카테고리 영역 + 추가 → 새 카테고리 선택 → 블록 렌더 색상
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CustomCategoryUiTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 28) // 월요일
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

    private fun idle(rounds: Int = 3) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun launch(): MainActivity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun layoutAt(act: MainActivity, w: Int = 1080, h: Int = 1920) {
        idle()
        val decor = act.window.decorView
        val ws = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
        val hs = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        decor.measure(ws, hs)
        decor.layout(0, 0, w, h)
        idle()
        if (decor.width != w || decor.height != h) {
            decor.measure(ws, hs)
            decor.layout(0, 0, w, h)
            idle()
        }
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

    private fun dialogView(dialog: AlertDialog, tag: String): View =
        findTag(dialog.window!!.decorView, tag) ?: error("다이얼로그 뷰를 찾을 수 없음: $tag")

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun allTexts(act: MainActivity): List<String> {
        val out = ArrayList<String>()
        collectTexts(act.window.decorView, out)
        return out
    }

    private fun openSettings(): MainActivity {
        val act = launch()
        clickTag(act, "tab_settings")
        return act
    }

    private fun addCategoryViaDialog(act: MainActivity, name: String, colorKey: String? = null) {
        clickTag(act, "btn_add_category")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        (dialogView(dialog, "dialog_add_cat_name_input") as EditText).setText(name)
        if (colorKey != null) {
            dialogView(dialog, "cat_color_$colorKey").performClick()
            idle()
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
    }

    private fun renderGrid(g: TimetableGridView): Bitmap {
        val w = g.width.coerceAtLeast(1)
        val h = g.height.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        g.draw(Canvas(bmp))
        return bmp
    }

    // ───────────── 설정 화면: 추가·영속화·범례·필터 ─────────────

    @Test
    fun settings_addCustomCategory_persistsAcrossRestart_andShowsInLegendAndFilter() {
        val act = openSettings()
        assertEquals(5, act.data.settings.categories.size)
        // 추가 버튼이 설정 카테고리 카드에 있다
        assertNotNull(findTag(act.window.decorView, "btn_add_category"))

        addCategoryViaDialog(act, "피아노 학원", colorKey = "online")
        assertEquals("카테고리를 추가했어요", ShadowToast.getTextOfLatestToast())
        assertEquals(6, act.data.settings.categories.size)
        val custom = act.data.settings.category("custom_1")
        assertEquals("피아노 학원", custom.customName)
        assertEquals("online", custom.colorKey)
        assertEquals("online", custom.paletteKey)
        assertTrue(custom.isCustom)
        // 기본 5종은 그대로 앞에 남아 있다
        assertEquals(CATEGORY_IDS, act.data.settings.categories.take(5).map { it.id })

        // 설정 화면 목록에 새 카테고리 이름과 삭제 버튼이 보인다
        assertEquals("피아노 학원", textOf(act, "cat_name_custom_1"))
        assertEquals(act.col(R.color.cat_online_fg), (requireTag(act, "cat_name_custom_1") as TextView).currentTextColor)
        assertNotNull(findTag(act.window.decorView, "btn_delete_cat_custom_1"))
        // v1.0.10 — 기본 카테고리에도 삭제 버튼이 있다(기본 카테고리도 삭제 가능)
        assertNotNull(findTag(act.window.decorView, "btn_delete_cat_study"))
        for (id in CATEGORY_IDS) assertNotNull("기본 카테고리 삭제 버튼 $id", findTag(act.window.decorView, "btn_delete_cat_$id"))

        // 시간표 화면 범례에 새 카테고리(색·이름)가 표시되고 필터로 숨김/표시된다
        clickTag(act, "tab_schedule")
        val texts = allTexts(act)
        assertTrue("범례에 새 카테고리 이름", texts.contains("피아노 학원"))
        val legend = requireTag(act, "legend_custom_1")
        assertTrue(legend.contentDescription.toString().contains("피아노 학원"))
        assertNotNull(findTag(act.window.decorView, "legend_swatch_custom_1"))
        clickTag(act, "legend_custom_1")
        assertTrue("custom_1" in act.hiddenCategories)
        assertTrue("숨긴 범례는 흐리게", requireTag(act, "legend_custom_1").alpha < 0.5f)
        clickTag(act, "legend_custom_1")
        assertFalse("custom_1" in act.hiddenCategories)

        // 앱 재시작(새 Activity) 후에도 커스텀 카테고리가 그대로 남아 있다
        val act2 = launch()
        val loaded = act2.data.settings.category("custom_1")
        assertEquals("피아노 학원", loaded.customName)
        assertEquals("online", loaded.colorKey)
        assertEquals(6, act2.data.settings.categories.size)
        clickTag(act2, "tab_settings")
        assertEquals("피아노 학원", textOf(act2, "cat_name_custom_1"))
        // 재시작 뒤에도 시간표 범례에 남아 있다
        clickTag(act2, "tab_schedule")
        assertNotNull(findTag(act2.window.decorView, "legend_custom_1"))
    }

    @Test
    fun addCategoryDialog_rejectsBlankAndDuplicateNames_keepsDialogOpen() {
        val act = openSettings()

        // 빈 이름
        clickTag(act, "btn_add_category")
        var d = ShadowDialog.getLatestDialog() as AlertDialog
        (dialogView(d, "dialog_add_cat_name_input") as EditText).setText("   ")
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("카테고리 이름을 입력해 주세요", ShadowToast.getTextOfLatestToast())
        assertTrue("빈 이름이면 다이얼로그 유지", d.isShowing)
        assertEquals(5, act.data.settings.categories.size)

        // 기본 카테고리 이름과 중복
        (dialogView(d, "dialog_add_cat_name_input") as EditText).setText("공부·학원")
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("이미 있는 카테고리 이름이에요", ShadowToast.getTextOfLatestToast())
        assertTrue(d.isShowing)
        assertEquals(5, act.data.settings.categories.size)

        // 올바른 이름 → 저장·닫힘
        (dialogView(d, "dialog_add_cat_name_input") as EditText).setText("수영")
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(d.isShowing)
        assertEquals("카테고리를 추가했어요", ShadowToast.getTextOfLatestToast())
        assertEquals("수영", act.data.settings.category("custom_1").customName)

        // 이미 추가한 이름을 다시 추가하면 중복 안내
        clickTag(act, "btn_add_category")
        val d2 = ShadowDialog.getLatestDialog() as AlertDialog
        (dialogView(d2, "dialog_add_cat_name_input") as EditText).setText("수영")
        d2.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("이미 있는 카테고리 이름이에요", ShadowToast.getTextOfLatestToast())
        assertTrue(d2.isShowing)
        assertEquals(6, act.data.settings.categories.size)
        d2.dismiss()
    }

    @Test
    fun settings_renameCustomCategory_validatesEmptyAndDuplicate() {
        val act = openSettings()
        addCategoryViaDialog(act, "발레", colorKey = "sport")
        assertEquals("발레", textOf(act, "cat_name_custom_1"))

        // 커스텀 이름 변경 — 빈 이름 거부
        clickTag(act, "btn_rename_cat_custom_1")
        val renameDialog = ShadowDialog.getLatestDialog() as AlertDialog
        val input = findTag(renameDialog.window!!.decorView, "dialog_cat_name_input") as EditText
        assertEquals("발레", input.text.toString())
        // 커스텀 카테고리에는 ‘기본값’ 되돌리기 버튼이 없다
        renameDialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.let { assertTrue(it.visibility != View.VISIBLE) }
        input.setText("   ")
        renameDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("카테고리 이름을 입력해 주세요", ShadowToast.getTextOfLatestToast())
        assertTrue(renameDialog.isShowing)
        assertEquals("발레", act.data.settings.category("custom_1").customName)

        // 다른 카테고리(기본) 이름과 중복 거부
        input.setText("공부·학원")
        renameDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("이미 있는 카테고리 이름이에요", ShadowToast.getTextOfLatestToast())
        assertTrue(renameDialog.isShowing)

        // 올바른 이름으로 변경
        input.setText("발레 교실")
        renameDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(renameDialog.isShowing)
        assertEquals("카테고리 이름을 바꿨어요", ShadowToast.getTextOfLatestToast())
        assertEquals("발레 교실", act.data.settings.category("custom_1").customName)
        assertEquals("발레 교실", textOf(act, "cat_name_custom_1"))

        // 기본 카테고리 이름 변경도 커스텀 이름과 중복되면 거부
        clickTag(act, "btn_rename_cat_study")
        val renameDefault = ShadowDialog.getLatestDialog() as AlertDialog
        val input2 = findTag(renameDefault.window!!.decorView, "dialog_cat_name_input") as EditText
        input2.setText("발레 교실")
        renameDefault.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("이미 있는 카테고리 이름이에요", ShadowToast.getTextOfLatestToast())
        assertTrue(renameDefault.isShowing)
        input2.setText("영어 학원")
        renameDefault.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(renameDefault.isShowing)
        assertEquals("영어 학원", act.data.settings.category("study").customName)
        // 기본 카테고리는 ‘기본값’ 버튼으로 되돌릴 수 있다
        assertNotNull(findTag(act.window.decorView, "btn_default_cat_study"))
    }

    @Test
    fun settings_deleteCustomCategory_movesItsEventsToOther_andPersists() {
        // 커스텀 카테고리와 그 카테고리의 일정을 미리 저장해 둔다
        var data = SampleData.build(ctx)
        data = ScheduleMutations.addCategory(data, "발레", "sport", emptyList())!!
        data = ScheduleMutations.upsertEvent(
            data,
            ScheduleEvent(
                id = "e_ballet", childId = "c1", categoryId = "custom_1", title = "발레 교실",
                weekdays = setOf(1), startMin = 17 * 60, endMin = 18 * 60,
            ),
        )
        ScheduleStore(ctx).save(data)

        val act = launch()
        clickTag(act, "tab_settings")
        assertEquals("발레", textOf(act, "cat_name_custom_1"))
        clickTag(act, "btn_delete_cat_custom_1")

        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        val texts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, texts)
        assertTrue(texts.contains("카테고리 삭제"))
        assertTrue("삭제 확인 문구에 이름·이동 대상", texts.any { it.contains("발레") && it.contains("기타 일정") })
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()

        assertEquals("카테고리를 삭제했어요", ShadowToast.getTextOfLatestToast())
        assertTrue(act.data.settings.categories.none { it.id == "custom_1" })
        assertEquals(5, act.data.settings.categories.size)
        assertEquals("other", act.data.events.first { it.id == "e_ballet" }.categoryId)
        assertNull("설정 목록에서도 사라진다", findTag(act.window.decorView, "cat_name_custom_1"))

        // 재시작 후에도 삭제 상태와 일정 이동이 유지된다
        val act2 = launch()
        assertTrue(act2.data.settings.categories.none { it.id == "custom_1" })
        assertEquals("other", act2.data.events.first { it.id == "e_ballet" }.categoryId)
        clickTag(act2, "tab_settings")
        assertNotNull("기본 카테고리 삭제 버튼은 그대로", findTag(act2.window.decorView, "btn_delete_cat_study"))
    }

    @Test
    fun settings_deleteDefaultCategory_movesEventsToOther_persistsAndBlocksLastCategory() {
        // 기본 카테고리(‘공부·학원’)에 일정이 있는 샘플 데이터
        val data = SampleData.build(ctx)
        assertTrue(data.events.any { it.categoryId == "study" })
        ScheduleStore(ctx).save(data)

        val act = launch()
        clickTag(act, "tab_settings")
        // 기본 카테고리 ‘공부·학원’ 의 삭제 버튼을 누르면 확인 다이얼로그
        clickTag(act, "btn_delete_cat_study")
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        val texts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, texts)
        assertTrue(texts.contains("카테고리 삭제"))
        assertTrue("삭제 확인 문구에 이름·이동 대상", texts.any { it.contains("공부·학원") && it.contains("기타 일정") })
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()

        assertEquals("카테고리를 삭제했어요", ShadowToast.getTextOfLatestToast())
        assertEquals(listOf("school", "online", "sport", "other"), act.data.settings.categories.map { it.id })
        assertEquals("study", act.data.settings.removedDefaultIds.single())
        assertTrue("일정은 기타 일정으로 이동", act.data.events.none { it.categoryId == "study" })
        assertTrue(act.data.events.any { it.categoryId == "other" && it.title == "수학학원" })
        assertNull("설정 목록에서도 사라진다", findTag(act.window.decorView, "cat_name_study"))

        // 시간표 범례에도 사라진다
        clickTag(act, "tab_schedule")
        assertNull(findTag(act.window.decorView, "legend_study"))
        assertNotNull(findTag(act.window.decorView, "legend_other"))

        // 재시작 후에도 삭제 상태가 유지된다(기본 카테고리를 되살리지 않는다)
        val act2 = launch()
        assertEquals(listOf("school", "online", "sport", "other"), act2.data.settings.categories.map { it.id })
        clickTag(act2, "tab_settings")
        assertNull(findTag(act2.window.decorView, "cat_name_study"))
        // 삭제한 카테고리로 새 일정을 추가하면 남은 첫 카테고리가 기본 선택된다
        act2.showEventEditor(null, today, "c1", 17 * 60)
        idle()
        val editor = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull("편집기에 기본 칩이 있다", findTag(editor.window!!.decorView, "edit_cat_school"))
        assertNull(findTag(editor.window!!.decorView, "edit_cat_study"))
        editor.dismiss()

        // 마지막 1개만 남을 때까지 삭제하면 마지막 카테고리는 지울 수 없다
        clickTag(act2, "btn_delete_cat_online")
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        clickTag(act2, "btn_delete_cat_sport")
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        clickTag(act2, "btn_delete_cat_other")
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(listOf("school"), act2.data.settings.categories.map { it.id })
        assertEquals("school", act2.data.events.first { it.title == "수학학원" }.categoryId)
        clickTag(act2, "btn_delete_cat_school")
        assertEquals("카테고리는 최소 1개 이상 있어야 해요", ShadowToast.getTextOfLatestToast())
        assertEquals(listOf("school"), act2.data.settings.categories.map { it.id })

        // 데이터 초기화 → 기본 5종이 다시 산다
        act2.confirmResetAll()
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(CATEGORY_IDS, act2.data.settings.categories.map { it.id })
        assertTrue(act2.data.settings.removedDefaultIds.isEmpty())
    }

    // ───────────── 일정 추가·편집 화면: 카테고리 영역 ‘+ 추가’ ─────────────

    @Test
    fun eventEditor_addCategoryInline_selectsItAndBlockRendersWithChosenColor() {
        val act = launch()
        layoutAt(act)
        act.showEventEditor(null, today, "c1", 17 * 60)
        idle()
        val editor = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(editor.isShowing)

        // 편집기의 카테고리 영역에 기본 5종 + ‘+ 추가’ 칩이 있다
        for (id in CATEGORY_IDS) assertNotNull("기본 칩 $id", findTag(editor.window!!.decorView, "edit_cat_$id"))
        val addChip = findTag(editor.window!!.decorView, "edit_cat_add") as TextView
        assertEquals("+ 추가", addChip.text.toString())

        // ‘+ 추가’ → 새 카테고리 다이얼로그(이름 + 색상 팔레트 5칩)
        addChip.performClick()
        idle()
        val addDialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(addDialog !== editor)
        assertTrue(addDialog.isShowing)
        for (key in CATEGORY_PALETTE_KEYS) assertNotNull("색상 칩 $key", findTag(addDialog.window!!.decorView, "cat_color_$key"))
        (dialogView(addDialog, "dialog_add_cat_name_input") as EditText).setText("발레")
        dialogView(addDialog, "cat_color_sport").performClick()
        idle()
        addDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()

        assertFalse(addDialog.isShowing)
        assertTrue("편집 다이얼로그는 그대로 열려 있다", editor.isShowing)
        assertEquals("카테고리를 추가했어요", ShadowToast.getTextOfLatestToast())
        val custom = act.data.settings.category("custom_1")
        assertEquals("발레", custom.customName)
        assertEquals("sport", custom.colorKey)

        // 편집기의 카테고리 칩이 새로 그려지고, 방금 만든 카테고리가 선택돼 있다
        val customChip = findTag(editor.window!!.decorView, "edit_cat_custom_1") as TextView
        assertEquals("발레", customChip.text.toString())
        assertEquals("선택 칩 글자색 = 고른 팔레트 색", act.col(R.color.cat_sport_fg), customChip.currentTextColor)

        // 일정명 입력 후 저장 → 새 카테고리 id 로 일정이 저장된다
        (findTag(editor.window!!.decorView, "edit_title") as EditText).setText("발레 교실")
        editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertFalse(editor.isShowing)
        val saved = act.data.events.first { it.title == "발레 교실" }
        assertEquals("custom_1", saved.categoryId)
        assertEquals(setOf(1), saved.weekdays) // 기본 ‘매주 반복’ — 월요일
        assertNull(saved.oneOffDate)
        assertEquals(17 * 60, saved.startMin)

        // 시간표 그리드에 새 카테고리 색(팔레트 sport)으로 블록이 그려진다
        layoutAt(act)
        val g = act.grids[0]
        val block = g.blocks(g.width.toFloat()).first { it.event.id == saved.id }
        val bg = act.col(categoryBgRes(act.data, "custom_1"))
        assertEquals(act.col(R.color.cat_sport_bg), bg)
        val bmp = renderGrid(g)
        var hits = 0
        val x0 = block.rect.left.toInt().coerceAtLeast(0)
        val x1 = block.rect.right.toInt().coerceAtMost(bmp.width)
        val y0 = block.rect.top.toInt().coerceAtLeast(0)
        val y1 = block.rect.bottom.toInt().coerceAtMost(bmp.height)
        for (y in y0 until y1) for (x in x0 until x1) if (bmp.getPixel(x, y) == bg) hits++
        assertTrue("커스텀 카테고리 블록 배경 픽셀: hits=$hits", hits > 20)

        // 공유용 PNG 이미지도 새 카테고리를 포함해 정상 렌더된다
        val share = act.renderShareBitmap()
        assertEquals(1080, share.width)
        assertTrue(share.height > 500)

        // 기존 일정을 편집할 때도 새 카테고리 칩이 보인다
        act.showEventEditor(saved)
        idle()
        val editDialog = ShadowDialog.getLatestDialog() as AlertDialog
        val editChip = findTag(editDialog.window!!.decorView, "edit_cat_custom_1") as TextView
        assertEquals("발레", editChip.text.toString())
        assertEquals(act.col(R.color.cat_sport_fg), editChip.currentTextColor)
    }
}
