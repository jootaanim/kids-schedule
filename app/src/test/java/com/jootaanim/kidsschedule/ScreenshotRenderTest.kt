package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime

/**
 * Robolectric API 35 · 1080×1920(360×640dp, xxhdpi) 환경에서 핵심 화면을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/kids-schedule-store-v1.0.7/ (SCREENSHOT_OUT_DIR 로 바꿀 수 있음)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotRenderTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45 — 빨간 현재 시간 줄이 보이는 시각

    private val outDir: File
        get() {
            val env = System.getenv("SCREENSHOT_OUT_DIR")
            val candidates = listOfNotNull(
                env?.takeIf { it.isNotBlank() }?.let { File(it) },
                File("/workspace/downloads/kids-schedule-store-v1.0.7")
                    .takeIf { File("/workspace/downloads").isDirectory },
                File("build/screenshots"),
            )
            for (dir in candidates) {
                if (dir.isDirectory || dir.mkdirs()) return dir
            }
            return File("build/screenshots").apply { mkdirs() }
        }

    @Before
    fun setUp() {
        AppClock.overrideNow = today
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        ScheduleStore(ctx).save(SampleData.build(ctx))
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

    private fun layoutFull(act: MainActivity) {
        val decor = act.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, 1080, 1920)
        idle()
    }

    private fun captureBitmap(act: MainActivity): Bitmap {
        layoutFull(act)
        val decor = act.window.decorView
        val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 244, 246))
        decor.draw(canvas)
        return bmp
    }

    private fun save(bmp: Bitmap, name: String): File {
        val file = File(outDir, name)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        assertTrue(file.length() > 10_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
        return file
    }

    private fun clickTag(act: MainActivity, tag: String) {
        val v = findTag(act.window.decorView, tag) ?: error("view not found: $tag")
        v.performClick()
        idle()
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    private fun boundsIn(root: View, child: View): android.graphics.Rect {
        var x = 0
        var y = 0
        var p: View? = child
        while (p != null && p !== root) {
            x += p.left
            y += p.top
            p = p.parent as? View
        }
        return android.graphics.Rect(x, y, x + child.width, y + child.height)
    }

    /** 설정 화면의 카드가 화면 안에 다 들어오도록 스크롤한다. */
    private fun scrollToWeekendCard(act: MainActivity) = scrollToTag(act, "settings_weekend_card")

    private fun scrollToTag(act: MainActivity, tag: String) {
        layoutFull(act)
        val decor = act.window.decorView
        val card = findTag(decor, tag) ?: return
        val scroll = act.pageScroll ?: return
        val cardBottom = boundsIn(decor, card).bottom + scroll.scrollY
        val viewport = act.pageHost.height
        val maxScroll = (scroll.getChildAt(0).height - scroll.height).coerceAtLeast(0)
        val wanted = (cardBottom - viewport + 28).coerceIn(0, maxScroll)
        scroll.scrollTo(0, wanted)
        idle()
    }

    /** 현재 화면 위에 다이얼로그를 어둠 처리해 합성한 1080×1920 비트맵. */
    private fun composeDialog(act: MainActivity, dialog: android.app.Dialog): Bitmap {
        val dDecor = dialog.window!!.decorView
        dDecor.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val dw = dDecor.measuredWidth
        val dh = dDecor.measuredHeight
        assertTrue("dialog measured width > 0", dw > 0)
        dDecor.layout(0, 0, dw, dh)
        idle()
        val base = captureBitmap(act)
        val composed = base.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(composed)
        c.drawColor(Color.argb(120, 0, 0, 0))
        val left = ((1080 - dw) / 2).coerceAtLeast(0)
        val top = ((1920 - dh) / 2).coerceAtLeast(0).coerceAtMost((1920 - dh).coerceAtLeast(0))
        c.save()
        c.translate(left.toFloat(), top.toFloat())
        dDecor.draw(c)
        c.restore()
        return composed
    }

    @Test
    fun renderCoreScreens() {
        val act = launch()
        idle()

        // 01 오늘 + 빨간 현재 시간 줄
        save(captureBitmap(act), "01_today_redline.png")

        // 02 월·화 나란히 보기
        clickTag(act, "seg_1")
        save(captureBitmap(act), "02_montue.png")

        // 02b 수~금 나란히 보기 (3요일 한 화면)
        clickTag(act, "seg_2")
        save(captureBitmap(act), "02b_wed_fri.png")

        // 02c 토·일 나란히 보기 (2요일 카드 · 월·화 와 같은 레이아웃)
        clickTag(act, "seg_3")
        save(captureBitmap(act), "02c_sat_sun.png")

        // 03 전체 주간 보기 (월~일 7요일 한 화면 · 컴팩트)
        clickTag(act, "seg_4")
        save(captureBitmap(act), "03_all_week.png")

        // 04 설정 화면
        clickTag(act, "tab_settings")
        save(captureBitmap(act), "04_add_edit_or_settings.png")

        // 04b 일정 추가 다이얼로그(오늘 17:00 빈 칸 탭)
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_0")
        act.showEventEditor(existing = null, prefillDate = today.toLocalDate(), prefillChildId = "c1", prefillSlotMin = 17 * 60)
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("editor dialog shown", dialog)
        save(composeDialog(act, dialog), "04b_add_edit_dialog.png")
    }

    /** v1.0.6 — ‘토·일 표시’ 스위치(기본 ON) · OFF 상태 전체(월~금 5요일, 4탭) 스크린샷. */
    @Test
    fun renderWeekendToggleScreens() {
        val act = launch()
        layoutFull(act)

        // 05 토·일 ON 기본 상태 — 오늘 탭 · 상단 5탭(오늘·월·화·수~금·토·일·전체)
        save(captureBitmap(act), "05_weekend_on_default_today_5tabs.png")

        // 06 토·일 ON — 전체 탭 월~일 7요일
        clickTag(act, "seg_4")
        save(captureBitmap(act), "06_weekend_on_all_week_7days.png")

        // 설정에 가기 전에 ‘오늘’ 탭으로 돌아가 둔다(OFF 로 바꿔도 ‘오늘’ 탭이 보이도록)
        clickTag(act, "seg_0")

        // 07 설정 화면 — 토·일 표시 스위치 ON(기본), 스위치 카드가 화면 안에 다 보이도록 스크롤
        clickTag(act, "tab_settings")
        scrollToWeekendCard(act)
        save(captureBitmap(act), "07_settings_weekend_switch_on.png")

        // 08 스위치 OFF 로 바꾼 설정 화면
        clickTag(act, "switch_show_weekend")
        scrollToWeekendCard(act)
        save(captureBitmap(act), "08_settings_weekend_switch_off.png")

        // 09 토·일 OFF — 시간표 탭 상단 4탭(오늘·월·화·수~금·전체)
        clickTag(act, "tab_schedule")
        save(captureBitmap(act), "09_weekend_off_today_4tabs.png")

        // 10 토·일 OFF — 전체 탭 월~금 5요일만 꽉 차게 (요청 산출물)
        clickTag(act, "seg_4")
        save(captureBitmap(act), "10_weekend_off_all_week_mon_fri_5days.png")
    }

    /** v1.0.7 — 사용자 커스텀 카테고리 추가 화면(설정·일정 편집기)과 결과 스크린샷. */
    @Test
    fun renderCustomCategoryScreens() {
        val act = launch()
        layoutFull(act)
        clickTag(act, "tab_settings")
        scrollToTag(act, "settings_categories_card")
        save(captureBitmap(act), "11_settings_categories_before_add.png")

        // + 카테고리 추가 다이얼로그 — 이름 입력 + 색상 팔레트 칩 선택 상태
        clickTag(act, "btn_add_category")
        val addDialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull("add category dialog shown", addDialog)
        (findTag(addDialog.window!!.decorView, "dialog_add_cat_name_input") as EditText).setText("피아노 학원")
        findTag(addDialog.window!!.decorView, "cat_color_online")!!.performClick()
        idle()
        save(composeDialog(act, addDialog), "12_add_category_dialog.png")

        // 저장 → 설정 카테고리 목록에 커스텀 카테고리가 추가된 모습
        addDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        layoutFull(act)
        scrollToTag(act, "settings_categories_card")
        save(captureBitmap(act), "13_settings_custom_category_added.png")

        // 일정 추가 편집기 — 카테고리 영역의 새 카테고리 칩(선택)과 ‘+ 추가’ 칩
        clickTag(act, "tab_schedule")
        layoutFull(act)
        act.showEventEditor(existing = null, prefillDate = today.toLocalDate(), prefillChildId = "c1", prefillSlotMin = 17 * 60)
        idle()
        val editor = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull("editor dialog shown", editor)
        (findTag(editor.window!!.decorView, "edit_title") as EditText).setText("피아노 학원")
        findTag(editor.window!!.decorView, "edit_cat_custom_1")!!.performClick()
        idle()
        save(composeDialog(act, editor), "14_event_editor_custom_category.png")

        // 저장 → 오늘 시간표에 커스텀 카테고리 색 블록 + 범례
        editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        layoutFull(act)
        save(captureBitmap(act), "15_schedule_custom_category_block.png")

        // 전체 보기(7요일 컴팩트)에서도 커스텀 카테고리 블록 색상이 정상 표시
        clickTag(act, "seg_4")
        save(captureBitmap(act), "16_all_week_custom_category.png")
    }
}
