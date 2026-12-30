package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.TextView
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
 * 저장 위치: downloads/kids-schedule-store-v1.0.5/screenshots/ (SCREENSHOT_OUT_DIR 로 바꿀 수 있음)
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
                File("/workspace/downloads/kids-schedule-store-v1.0.5/screenshots")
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
        save(composed, "04b_add_edit_dialog.png")
    }
}
