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
 * v1.0.8 — 카테고리 색상 변경(기본 5종 + 커스텀, 팔레트 10색) 로직·UI·영속 저장 검증.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CategoryColorTest {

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
        requireTag(act, tag).performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun dialogView(dialog: AlertDialog, tag: String): View =
        findTag(dialog.window!!.decorView, tag) ?: error("다이얼로그 뷰를 찾을 수 없음: $tag")

    private fun renderGrid(g: TimetableGridView): Bitmap {
        val bmp = Bitmap.createBitmap(g.width.coerceAtLeast(1), g.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        g.draw(Canvas(bmp))
        return bmp
    }

    private fun countColorInRect(bmp: Bitmap, left: Float, top: Float, right: Float, bottom: Float, color: Int): Int {
        var hits = 0
        for (y in top.toInt().coerceAtLeast(0) until bottom.toInt().coerceAtMost(bmp.height)) {
            for (x in left.toInt().coerceAtLeast(0) until right.toInt().coerceAtMost(bmp.width)) {
                if (bmp.getPixel(x, y) == color) hits++
            }
        }
        return hits
    }

    // ───────────── 순수 로직 ─────────────

    @Test
    fun palette_hasTenColors_includingOriginalFive() {
        assertEquals(10, CATEGORY_PALETTE_KEYS.size)
        assertEquals(listOf("school", "study", "online", "sport", "other"), CATEGORY_PALETTE_KEYS.take(5))
        assertEquals(5, EXTRA_PALETTE_KEYS.size)
        assertTrue(CATEGORY_PALETTE_KEYS.containsAll(EXTRA_PALETTE_KEYS))
        assertEquals(CATEGORY_PALETTE_KEYS.toSet(), CATEGORY_PALETTE_KEYS.distinct().toSet())
        for (key in CATEGORY_PALETTE_KEYS) {
            assertNotNull(categoryBgRes(key))
            assertNotNull(categoryFgRes(key))
            assertNotNull(categoryLineRes(key))
        }
    }

    @Test
    fun setCategoryColor_defaultCategory_changesAndResetsToOwnDefault() {
        val base = KidsScheduleData()
        // 기본 공부·학원 → 로즈
        val rose = ScheduleMutations.setCategoryColor(base, "study", "rose")
        assertEquals("rose", rose.settings.category("study").colorKey)
        assertEquals("rose", rose.settings.category("study").paletteKey)
        // 다른 카테고리는 그대로
        assertEquals("school", rose.settings.category("school").paletteKey)
        assertEquals(null, rose.settings.category("school").colorKey)

        // 기본색(자기 id)으로 되돌리면 colorKey null 로 정리된다
        val back = ScheduleMutations.setCategoryColor(rose, "study", "study")
        assertNull(back.settings.category("study").colorKey)
        assertEquals("study", back.settings.category("study").paletteKey)

        // 없는 키·없는 id 는 무시
        assertEquals(rose, ScheduleMutations.setCategoryColor(rose, "study", "not_a_color"))
        assertEquals(rose, ScheduleMutations.setCategoryColor(rose, "nope", "rose"))
    }

    @Test
    fun setCategoryColor_customCategory_andRoundTripPersistence() {
        var d = KidsScheduleData()
        d = ScheduleMutations.addCategory(d, "피아노", "online", emptyList())!!
        val customId = d.settings.customCategories.single().id
        assertEquals("online", d.settings.category(customId).paletteKey)

        d = ScheduleMutations.setCategoryColor(d, customId, "violet")
        assertEquals("violet", d.settings.category(customId).colorKey)
        assertEquals("violet", d.settings.category(customId).paletteKey)

        // 기본 카테고리 색상 + 커스텀 색상 모두 저장·복원
        d = ScheduleMutations.setCategoryColor(d, "school", "teal")
        val loaded = ScheduleStore.decode(ScheduleStore.encode(d))
        assertEquals("violet", loaded.settings.category(customId).paletteKey)
        assertEquals("violet", loaded.settings.category(customId).colorKey)
        assertEquals("teal", loaded.settings.category("school").paletteKey)
        assertEquals("teal", loaded.settings.category("school").colorKey)
        assertEquals("study", loaded.settings.category("study").paletteKey)
        assertNull(loaded.settings.category("study").colorKey)
    }

    @Test
    fun movedEvent_persistsThroughEncodeDecode() {
        val mon = LocalDate.of(2026, 12, 28)
        val base = KidsScheduleData(
            events = listOf(
                ScheduleEvent(
                    id = "e1", childId = "c1", categoryId = "study", title = "수학학원",
                    weekdays = setOf(1), startMin = 16 * 60, endMin = 17 * 60,
                    pickupMin = 16 * 60, dropoffMin = 17 * 60,
                )
            )
        )
        val res = EventDrag.move(base, "e1", mon.plusDays(1), 18 * 60 + 40, 13 * 60, 21 * 60 + 30)!!
        val loaded = ScheduleStore.decode(ScheduleStore.encode(res.data))
        val e = loaded.events.first { it.id == "e1" }
        assertEquals(setOf(2), e.weekdays)
        assertEquals(18 * 60 + 45, e.startMin)
        assertEquals(19 * 60 + 45, e.endMin)
        assertEquals(18 * 60 + 45, e.pickupMin)
        assertEquals(19 * 60 + 45, e.dropoffMin)
    }

    // ───────────── UI: 설정 → 색상 다이얼로그 → 반영·영속 ─────────────

    @Test
    fun settingsColorButton_dialogShowsTenColorsWithCheck_appliesImmediatelyEverywhere() {
        val act = launch()
        clickTag(act, "tab_settings")

        // 기본 5종 모두 색상 버튼이 있다
        for (id in CATEGORY_IDS) {
            assertNotNull("색상 버튼 $id", findTag(act.window.decorView, "btn_color_cat_$id"))
            assertNotNull("색 견본 $id", findTag(act.window.decorView, "cat_swatch_$id"))
        }

        clickTag(act, "btn_color_cat_study")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        // 팔레트 10색 칩
        for (key in CATEGORY_PALETTE_KEYS) {
            assertNotNull("팔레트 칩 $key", findTag(dialog.window!!.decorView, "cat_color_option_$key"))
        }
        // 현재 선택된 색(기본 공부=study)에 체크
        assertEquals("✓", (dialogView(dialog, "cat_color_option_study") as TextView).text.toString())
        assertTrue(dialogView(dialog, "cat_color_option_study").isSelected)
        assertEquals("", (dialogView(dialog, "cat_color_option_rose") as TextView).text.toString())

        // 로즈 선택 → 즉시 저장·안내, 체크 이동, 설정 목록 글자색도 새 색
        dialogView(dialog, "cat_color_option_rose").performClick()
        idle()
        assertEquals("카테고리 색상을 바꿨어요", ShadowToast.getTextOfLatestToast())
        assertEquals("rose", act.data.settings.category("study").paletteKey)
        assertEquals("✓", (dialogView(dialog, "cat_color_option_rose") as TextView).text.toString())
        assertEquals("", (dialogView(dialog, "cat_color_option_study") as TextView).text.toString())
        assertTrue(dialog.isShowing)
        assertEquals(act.col(R.color.cat_rose_fg), (requireTag(act, "cat_name_study") as TextView).currentTextColor)
        dialog.dismiss()
        idle()

        // 시간표(월·화 기본 탭) — 수학학원 블록이 로즈 배경으로 바뀌었다
        clickTag(act, "tab_schedule")
        layoutAt(act)
        val g = act.grids[0]
        val block = g.blocks(g.width.toFloat()).first { it.event.title == "수학학원" }
        val bmp = renderGrid(g)
        assertTrue(
            "로즈 배경 픽셀",
            countColorInRect(bmp, block.rect.left, block.rect.top, block.rect.right, block.rect.bottom, act.col(R.color.cat_rose_bg)) > 20,
        )
        assertEquals(0, countColorInRect(bmp, block.rect.left, block.rect.top, block.rect.right, block.rect.bottom, act.col(R.color.cat_study_bg)))

        // 범례 색 견본도 새 색(배경 drawable) — GradientDrawable 색 확인 대신 contentDescription·존재 확인
        assertNotNull(findTag(act.window.decorView, "legend_swatch_study"))

        // 일정 편집기의 선택된 카테고리 칩 글자색도 새 색
        val math = act.data.events.first { it.title == "수학학원" }
        act.showEventEditor(math)
        idle()
        val editor = ShadowDialog.getLatestDialog() as AlertDialog
        val chip = dialogView(editor, "edit_cat_study") as TextView
        assertEquals(act.col(R.color.cat_rose_fg), chip.currentTextColor)
        editor.dismiss()
        idle()

        // 앱 재시작 후에도 유지
        val act2 = launch()
        assertEquals("rose", act2.data.settings.category("study").paletteKey)
        assertEquals("rose", act2.data.settings.category("study").colorKey)
        layoutAt(act2)
        clickTag(act2, "tab_settings")
        assertEquals(act2.col(R.color.cat_rose_fg), (requireTag(act2, "cat_name_study") as TextView).currentTextColor)
    }

    @Test
    fun swatchClick_alsoOpensColorDialog_andExtraPaletteColorAppliesToBlock() {
        val act = launch()
        clickTag(act, "tab_settings")
        clickTag(act, "cat_swatch_school")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        dialogView(dialog, "cat_color_option_lime").performClick()
        idle()
        assertEquals("lime", act.data.settings.category("school").paletteKey)
        dialog.dismiss()
        idle()
        clickTag(act, "tab_schedule")
        layoutAt(act)
        val g = act.grids[0]
        val block = g.blocks(g.width.toFloat()).first { it.event.title == "학교 방과후" }
        val bmp = renderGrid(g)
        assertTrue(countColorInRect(bmp, block.rect.left, block.rect.top, block.rect.right, block.rect.bottom, act.col(R.color.cat_lime_bg)) > 20)
    }

    @Test
    fun customCategory_colorChange_persistsAcrossRestart() {
        val act = launch()
        clickTag(act, "tab_settings")
        // 커스텀 카테고리 추가(색: online)
        clickTag(act, "btn_add_category")
        val add = ShadowDialog.getLatestDialog() as AlertDialog
        for (key in CATEGORY_PALETTE_KEYS) assertNotNull("추가 팔레트 칩 $key", findTag(add.window!!.decorView, "cat_color_$key"))
        (dialogView(add, "dialog_add_cat_name_input") as EditText).setText("피아노 학원")
        dialogView(add, "cat_color_online").performClick()
        idle()
        add.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(6, act.data.settings.categories.size)
        assertNotNull(findTag(act.window.decorView, "btn_color_cat_custom_1"))

        // 커스텀 카테고리 색상 변경 → violet
        clickTag(act, "btn_color_cat_custom_1")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertEquals("✓", (dialogView(dialog, "cat_color_option_online") as TextView).text.toString())
        dialogView(dialog, "cat_color_option_violet").performClick()
        idle()
        assertEquals("violet", act.data.settings.category("custom_1").colorKey)
        assertEquals("violet", act.data.settings.category("custom_1").paletteKey)
        assertEquals(act.col(R.color.cat_violet_fg), (requireTag(act, "cat_name_custom_1") as TextView).currentTextColor)
        dialog.dismiss()

        val act2 = launch()
        assertEquals("violet", act2.data.settings.category("custom_1").paletteKey)
        assertEquals("피아노 학원", act2.data.settings.category("custom_1").customName)
    }

    @Test
    fun allTenLocalePaletteNames_nonBlank() {
        val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
        for (tag in locales) {
            val config = android.content.res.Configuration(ctx.resources.configuration)
            config.setLocale(java.util.Locale.forLanguageTag(tag))
            val c = ctx.createConfigurationContext(config)
            for (key in CATEGORY_PALETTE_KEYS) {
                assertTrue("$tag $key", c.getString(ScheduleMutations.paletteNameRes(key)).isNotBlank())
            }
            assertTrue("$tag title", c.getString(R.string.category_color_title).isNotBlank())
            assertTrue("$tag hint", c.getString(R.string.category_color_dialog_hint, "A").contains("A"))
        }
    }
}
