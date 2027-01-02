package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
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
 * v1.0.12 부터는 세로가 긴 화면(1080×2400 / 360×800dp)과 사용자 실기기 비율(412×915dp @420dpi)도 함께 렌더한다.
 * 저장 위치: downloads/kids-schedule-store-v1.0.12/ (SCREENSHOT_OUT_DIR 로 바꿀 수 있음)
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
                File("/workspace/downloads/kids-schedule-store-v1.0.12")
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

    /**
     * Robolectric 창 크기(=이 테스트 qualifiers 의 화면 px)로 두 번 measure/layout 한다.
     * 첫 배치에서 칸 높이 맞춤(refit→requestLayout)이 값을 바꾸면 idle() 의 트래버설이
     * 새 높이로 다시 측정·배치한다(실기기와 같은 흐름).
     */
    private fun layoutWindow(act: MainActivity) {
        val dm = act.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val decor = act.window.decorView
        repeat(3) {
            decor.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
            )
            decor.layout(0, 0, w, h)
            idle()
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80))
            idle()
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80))
            idle()
        }
    }

    private fun captureWindow(act: MainActivity): Bitmap {
        layoutWindow(act)
        val dm = act.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val decor = act.window.decorView
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 244, 246))
        decor.draw(canvas)
        return bmp
    }

    private fun saveAny(bmp: Bitmap, name: String): File {
        val file = File(outDir, name)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue(file.length() > 10_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
        return file
    }

    /** 모의 AdMob 배너 슬롯(60dp)을 띄운다 — 실기기에서 배너가 로드된 상태와 같은 3단 배치. */
    private fun showMockBanner(act: MainActivity, heightDp: Float = 60f) {
        val density = act.resources.displayMetrics.density
        val h = (heightDp * density).toInt()
        act.bannerAdContainer.addView(View(act), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h))
        (findTag(act.window.decorView, "banner_slot") ?: error("banner_slot missing")).visibility = View.VISIBLE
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

        // v1.0.8 기본 탭은 오늘 요일이 포함된 ‘월·화’ — ‘오늘’ 탭을 눌러 오늘 화면을 찍는다
        save(captureBitmap(act), "00_default_tab_by_today.png")
        clickTag(act, "seg_0")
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

    /** v1.0.8 — 드래그·카테고리 색상·글씨 자동 맞춤·요일 탭 설정·커스텀 탭·위젯 미리보기 스크린샷. */
    @Test
    fun renderV108Screens() {
        val act = launch()
        idle()
        layoutFull(act)

        // 20 첫 화면 — 월요일(오늘) 기준 기본 탭 ‘월·화’ 선택
        save(captureBitmap(act), "20_default_tab_by_today.png")

        // 21 드래그 중 — 반투명 플로팅 미리보기 + 목표 칸 하이라이트 + 이동 시각 칩
        val g = act.grids[0]
        val b = g.blocks(g.width.toFloat()).first { it.event.id == "e02" } // 월요일 14:10~15:30 수학학원
        val cx = (b.rect.left + b.rect.right) / 2f
        val cy = (b.rect.top + b.rect.bottom) / 2f
        val t = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, y: Float, et: Long) {
            val ev = android.view.MotionEvent.obtain(t, et, action, x, y, 0)
            g.dispatchTouchEvent(ev)
            ev.recycle()
        }
        touch(android.view.MotionEvent.ACTION_DOWN, cx, cy, t)
        idleFor(520)
        val groups = g.dayGroups(g.width.toFloat())
        val child = g.childRects(g.width.toFloat())[1][0]
        val tx = (child.left + child.right) / 2f
        val startMin = act.data.settings.dayStartMin
        val endMin = act.data.settings.dayEndMin
        val ty = g.gridTopPx + (17 * 60 - startMin).toFloat() / (endMin - startMin) * (g.height - g.gridTopPx)
        touch(android.view.MotionEvent.ACTION_MOVE, tx, ty, t + 600)
        idleFor(30)
        assertTrue(g.isDragging)
        save(captureBitmap(act), "21_drag_move_preview.png")
        // 놓기 → 화요일 17:00 으로 이동된 화면
        touch(android.view.MotionEvent.ACTION_UP, tx, ty, t + 700)
        idle()
        layoutFull(act)
        save(captureBitmap(act), "22_after_drag_drop.png")

        // 23 카테고리 색상 변경 다이얼로그 (공부·학원 선택 상태: ✓)
        clickTag(act, "tab_settings")
        scrollToTag(act, "settings_categories_card")
        clickTag(act, "btn_color_cat_study")
        val colorDialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull(colorDialog)
        save(composeDialog(act, colorDialog), "23_category_color_dialog.png")
        // 24 바이올렛 선택 → 설정 목록에 바로 반영
        findTag(colorDialog.window!!.decorView, "cat_color_option_violet")!!.performClick()
        idle()
        save(composeDialog(act, colorDialog), "23b_category_color_dialog_violet_selected.png")
        colorDialog.dismiss()
        idle()
        layoutFull(act)
        scrollToTag(act, "settings_categories_card")
        save(captureBitmap(act), "24_settings_category_color_changed.png")

        // 25 시간표에 바뀐 색 반영(오늘 탭 + 월·화 탭)
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_0")
        save(captureBitmap(act), "25_schedule_category_color_changed.png")

        // 26 오늘 탭 — 넓은 칸에서 글씨가 칸을 넘지 않고 크게(auto-fit)
        save(captureBitmap(act), "26_today_autofit_big_text.png")
        // 27 수~금 탭
        clickTag(act, "seg_2")
        save(captureBitmap(act), "27_wed_fri_autofit.png")
        // 28 전체 탭 — 7요일 좁은 칸에서도 넘침 없음
        clickTag(act, "seg_4")
        save(captureBitmap(act), "28_all_autofit.png")

        // 29 요일 탭 설정 화면
        clickTag(act, "tab_settings")
        scrollToTag(act, "settings_day_tabs_card")
        save(captureBitmap(act), "29_settings_day_tabs.png")
        // 30 새 요일 탭 다이얼로그 — 월·수·금 선택
        scrollToTag(act, "settings_day_tabs_card")
        clickTag(act, "btn_add_day_tab")
        val tabDialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull(tabDialog)
        for (dow in listOf(1, 3, 5)) {
            findTag(tabDialog.window!!.decorView, "edit_day_tab_day_$dow")!!.performClick()
        }
        idle()
        save(composeDialog(act, tabDialog), "30_day_tab_dialog.png")
        tabDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        layoutFull(act)
        scrollToTag(act, "settings_day_tabs_card")
        save(captureBitmap(act), "30b_settings_custom_tab_added.png")
        // 31 커스텀 탭(월·수·금)이 적용된 시간표
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_5")
        save(captureBitmap(act), "31_custom_tab_timetable.png")
    }

    /** v1.0.10 — ① 승차/하차 같은 줄 묶음 ② 설정 설명 문구 제거 ③ 기본 카테고리 삭제 버튼·확인 다이얼로그. */
    @Test
    fun renderV110Screens() {
        val act = launch()
        idle()
        layoutFull(act)

        // 40 월·화 탭 — 수영 블록의 ‘승차 5:30’ / ‘하차 7:15’ 가 묶음째 두 줄로(하차와 시각이 같은 줄)
        clickTag(act, "seg_1")
        save(captureBitmap(act), "40_v110_montue_pickup_same_line.png")
        // 40b 수영 블록만 확대해 저장(같은 줄 확인용)
        val g = act.grids[0]
        val gridBmp = Bitmap.createBitmap(g.width.coerceAtLeast(1), g.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        g.draw(Canvas(gridBmp))
        val swim = g.blocks(g.width.toFloat()).first { it.event.id == "e12" }
        val pad = 8
        val x0 = (swim.rect.left.toInt() - pad).coerceAtLeast(0)
        val y0 = (swim.rect.top.toInt() - pad).coerceAtLeast(0)
        val cw = (swim.rect.width().toInt() + pad * 2).coerceAtMost(gridBmp.width - x0)
        val ch = (swim.rect.height().toInt() + pad * 2).coerceAtMost(gridBmp.height - y0)
        val crop = Bitmap.createBitmap(gridBmp, x0, y0, cw, ch)
        val big = Bitmap.createScaledBitmap(crop, cw * 2, ch * 2, true)
        val cropFile = File(outDir, "40b_v110_swim_block_crop.png")
        FileOutputStream(cropFile).use { out -> big.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue(cropFile.length() > 5_000)
        println("SCREENSHOT ${cropFile.absolutePath} ${big.width}x${big.height} ${cropFile.length()} bytes")

        // 41 설정 탭 맨 위 — 앱 공유 · 더 보기 / 아이 관리 설명 문구 없음(설정 부제도 없음)
        clickTag(act, "tab_settings")
        save(captureBitmap(act), "41_settings_no_descriptions.png")

        // 42 카테고리 관리 — 기본 카테고리에도 삭제 버튼이 있다
        scrollToTag(act, "settings_categories_card")
        save(captureBitmap(act), "42_settings_categories_delete_all.png")

        // 43 기본 카테고리(‘화상·과외’) 삭제 확인 다이얼로그 — 일정은 기타 일정으로 이동 안내
        clickTag(act, "btn_delete_cat_online")
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull("delete category dialog shown", confirm)
        save(composeDialog(act, confirm), "43_delete_default_category_dialog.png")
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        layoutFull(act)
        scrollToTag(act, "settings_categories_card")
        save(captureBitmap(act), "44_after_delete_default_category.png")

        // 45 시간표 범례에서도 삭제한 기본 카테고리가 사라지고 일정은 기타 일정으로 모인다
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_1")
        save(captureBitmap(act), "45_schedule_after_default_category_delete.png")
    }

    /** v1.0.11 — 시간표 맨 아래 사용 안내: 소프트 블루 팁 카드 3줄(빈 칸 탭 → 일정 추가 / 블록 탭 → 수정 / 블록 길게 누르기 → 다른 시간·요일로 이동). */
    @Test
    fun renderV111Screens() {
        val act = launch()
        idle()
        layoutFull(act)

        // 50 첫 화면(월요일 기준 기본 탭 ‘월·화’) — 맨 아래 소프트 블루 3줄 팁 카드가 다 보이도록 스크롤
        scrollToTag(act, "schedule_hint")
        save(captureBitmap(act), "50_v111_montue_tip_card.png")

        // 51 ‘오늘’ 탭 — 가장 넓은 보기에서도 같은 3줄 팁 카드
        clickTag(act, "seg_0")
        scrollToTag(act, "schedule_hint")
        save(captureBitmap(act), "51_v111_today_tip_card.png")

        // 52 팁 카드만 2배로 확대해 저장(3줄·색·정렬 확인용)
        val card = findTag(act.window.decorView, "schedule_hint")
        assertNotNull("tip card", card)
        val bmp = captureBitmap(act)
        val raw = boundsIn(act.window.decorView, card!!)
        val offsetY = act.pageScroll?.scrollY ?: 0
        val b = android.graphics.Rect(raw.left, raw.top - offsetY, raw.right, raw.bottom - offsetY)
        assertTrue("tip card fully in viewport: $b (scrollY=$offsetY)", b.top >= 0 && b.bottom <= 1920)
        val pad = 6
        val x0 = (b.left - pad).coerceAtLeast(0)
        val y0 = (b.top - pad).coerceAtLeast(0)
        val cw = (b.width() + pad * 2).coerceAtMost(bmp.width - x0)
        val ch = (b.height() + pad * 2).coerceAtMost(bmp.height - y0)
        val crop = Bitmap.createBitmap(bmp, x0, y0, cw, ch)
        val big = Bitmap.createScaledBitmap(crop, cw * 2, ch * 2, true)
        val cropFile = File(outDir, "52_v111_tip_card_crop.png")
        FileOutputStream(cropFile).use { out -> big.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue(cropFile.length() > 5_000)
        println("SCREENSHOT ${cropFile.absolutePath} ${big.width}x${big.height} ${cropFile.length()} bytes")

        // 53 ‘전체’ 7요일 보기에서도 팁 카드가 카드 밖으로 넘치지 않는다
        clickTag(act, "seg_4")
        scrollToTag(act, "schedule_hint")
        save(captureBitmap(act), "53_v111_allweek_tip_card.png")
    }

    /** v1.0.12 — 시간표 세로 폭 확대: 긴 화면 360×800dp(1080×2400px)에서 남는 세로 공간을 채운다. */
    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun renderV112TallScreens() {
        val act = launch()
        idle()

        // 60 ‘오늘’ 탭 · 긴 화면 360×800dp(1080×2400) — 남는 세로 공간을 시간표가 채운다
        clickTag(act, "seg_0")
        saveAny(captureWindow(act), "60_v112_today_tall_360x800dp.png")

        // 61 ‘오늘’ 탭 · 긴 화면 + 모의 60dp 배너 — 그리드·범례·팁 카드가 배너 위에 함께, 빈 공간 없이
        showMockBanner(act, 60f)
        saveAny(captureWindow(act), "61_v112_today_tall_360x800dp_banner60.png")

        // 62 ‘월·화’ 탭 · 긴 화면 — 일정 블록 글씨가 커진 칸 안에서 가운데 정렬로 또렷하게
        (findTag(act.window.decorView, "banner_slot") ?: error("banner_slot missing")).visibility = View.GONE
        clickTag(act, "seg_1")
        saveAny(captureWindow(act), "62_v112_montue_tall_360x800dp.png")
    }

    /** v1.0.12 — 짧은 화면 360×640dp(1080×1920px): 기본 19dp 유지(스크롤). */
    @Test
    fun renderV112CompactScreen() {
        val act = launch()
        idle()
        clickTag(act, "seg_0")
        saveAny(captureWindow(act), "63_v112_today_compact_360x640dp.png")
    }

    /** v1.0.12 — 사용자 실기기 비율(412×915dp @420dpi = 1082×2402px, 스크린샷 1080×2400) + 60dp 배너. */
    @Test
    @Config(sdk = [35], qualifiers = "ko-w412dp-h915dp-420dpi")
    fun renderV112UserPhoneScreens() {
        val act = launch()
        idle()
        clickTag(act, "seg_0")
        showMockBanner(act, 60f)
        saveAny(captureWindow(act), "64_v112_today_userphone_412x915_banner60.png")
    }

    private fun idleFor(ms: Long) {
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))
    }
}
