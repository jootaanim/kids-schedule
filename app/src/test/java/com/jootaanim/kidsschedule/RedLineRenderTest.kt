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
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * 실제 픽셀로 확인하는 ‘현재 시간 빨간 가로줄’ 렌더 테스트 (Robolectric NATIVE 그래픽, 1080×1920 xxhdpi).
 *  - 오늘 요일 그룹 위에만 #FF3B30 2dp 가로줄 + 왼쪽 끝 빨간 점이 그려진다
 *  - 1분마다(시계가 흐르면) 줄이 내려가고, 표시 범위를 벗어나면 사라진다
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RedLineRenderTest {

    private val red = 0xFFFF3B30.toInt()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 15, 45)
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AppClock.reset()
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

    private fun layout(act: MainActivity) {
        val decor = act.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, 1080, 1920)
        idle()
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

    private fun renderGrid(g: TimetableGridView): Bitmap {
        assertTrue("grid laid out", g.width > 0 && g.height > 0)
        val bmp = Bitmap.createBitmap(g.width, g.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        g.draw(c)
        return bmp
    }

    private fun countRedInColumn(bmp: Bitmap, x: Int): Int {
        var n = 0
        for (y in 0 until bmp.height) {
            if (bmp.getPixel(x, y) == red) n++
        }
        return n
    }

    private fun countRed(bmp: Bitmap, x0: Int, x1: Int, y0: Int, y1: Int): Int {
        var n = 0
        for (y in y0.coerceAtLeast(0) until y1.coerceAtMost(bmp.height)) {
            for (x in x0.coerceAtLeast(0) until x1.coerceAtMost(bmp.width)) {
                if (bmp.getPixel(x, y) == red) n++
            }
        }
        return n
    }

    @Test
    fun todayView_drawsRed2dpLineWithLeftDotOnToday() {
        val act = launch()
        layout(act)
        val g = act.grids[0]
        val d = act.resources.displayMetrics.density
        val nl = g.nowLineGeometry()!!
        val bmp = renderGrid(g)
        val y = nl.y.roundToInt()

        // 가로줄: 오른쪽 끝 부근까지 #FF3B30 이 이어진다(중간은 블록 위를 지나도 가려지지 않는다)
        val midX = ((nl.left + nl.right) / 2f).roundToInt()
        assertEquals("가운데 픽셀이 빨강", red, bmp.getPixel(midX, y))
        assertEquals("오른쪽 끝 부근도 빨강", red, bmp.getPixel(nl.right.roundToInt() - (6 * d).toInt(), y))

        // 줄 두께는 약 2dp(6px)
        val thickness = countRedInColumn(bmp, midX)
        assertTrue("두께 2dp 근처(px=$thickness)", thickness in (2 * d).toInt() - 1..(2 * d).toInt() + 1)

        // 왼쪽 끝 작은 빨간 점(반지름 4dp): 줄 중심에서 위아래로 2dp 떨어진 곳도 빨강
        val dotX = (nl.left + 6f * d).roundToInt()
        assertEquals(red, bmp.getPixel(dotX, y))
        assertEquals("점이 줄보다 두껍다", red, bmp.getPixel(dotX, y + (2 * d).toInt()))

        // 줄 바로 위/아래(4dp 밖)는 빨강이 아니다
        assertFalse(bmp.getPixel(midX, y - (4 * d).toInt()) == red)
        assertFalse(bmp.getPixel(midX, y + (4 * d).toInt()) == red)

        // 그리드 전체에서 빨간 픽셀은 가로줄·점 영역(y±5dp)에만 있다
        assertEquals(0, countRed(bmp, 0, bmp.width, 0, y - 5 * d.toInt()))
        assertEquals(0, countRed(bmp, 0, bmp.width, y + 5 * d.toInt(), bmp.height))
    }

    @Test
    fun weekView_redLineOnlyOnTodayGroup_notOnOtherDays() {
        val act = launch()
        layout(act)
        clickTag(act, "seg_1") // 월·화
        layout(act)
        val g = act.grids[0]
        val d = act.resources.displayMetrics.density
        val nl = g.nowLineGeometry()!!
        val bmp = renderGrid(g)
        val y = nl.y.roundToInt()

        // 오늘(월) 그룹: 빨강 있음
        assertTrue(countRed(bmp, nl.left.roundToInt(), nl.right.roundToInt(), y - 4 * d.toInt(), y + 4 * d.toInt()) > 50)
        // 화요일 그룹: 그 높이에 빨강 없음
        val tueLeft = nl.right.roundToInt() + 2
        assertEquals(
            0,
            countRed(bmp, tueLeft, bmp.width, y - 4 * d.toInt(), y + 4 * d.toInt()),
        )
        // 화요일 그룹에는 빨간 점도 없다
        assertEquals(0, countRed(bmp, tueLeft, bmp.width, 0, bmp.height))

        // 수~금 보기: 오늘(월)이 없는 카드 하나(수·목·금) — 빨강이 전혀 없다
        clickTag(act, "seg_2")
        layout(act)
        assertEquals(1, act.grids.size)
        val gWedFri = act.grids[0]
        assertEquals(3, gWedFri.days.size)
        assertNull(gWedFri.nowLineGeometry())
        val bWedFri = renderGrid(gWedFri)
        assertEquals("수~금 그리드에 빨강 없음", 0, countRed(bWedFri, 0, bWedFri.width, 0, bWedFri.height))

        // 전체 보기: 월~일 7요일 카드 하나 — 오늘(월, 첫 칸) 위에만 빨강
        clickTag(act, "seg_3")
        layout(act)
        assertEquals(1, act.grids.size)
        val gAll = act.grids[0]
        assertEquals(7, gAll.days.size)
        val nlAll = gAll.nowLineGeometry()
        assertNotNull(nlAll)
        assertEquals(0, nlAll!!.dayIndex)
        val bAll = renderGrid(gAll)
        val yAll = nlAll.y.roundToInt()
        assertTrue(
            countRed(bAll, nlAll.left.roundToInt(), nlAll.right.roundToInt(), yAll - 4 * d.toInt(), yAll + 4 * d.toInt()) > 50,
        )
        // 오늘 칸(월요일) 바깥 — 화~일 칸과 시간 거터 — 에는 빨강이 없다
        assertEquals(0, countRed(bAll, 0, nlAll.left.roundToInt() - 1, 0, bAll.height))
        assertEquals(0, countRed(bAll, nlAll.right.roundToInt() + 2, bAll.width, 0, bAll.height))
    }

    @Test
    fun redLine_movesDownEveryMinute_andDisappearsOutsideRange() {
        val act = launch()
        layout(act)
        val g = act.grids[0]
        val d = act.resources.displayMetrics.density
        val rowH = g.rowHeightPx

        // 15:45 → y1
        val y1 = g.nowLineGeometry()!!.y
        var bmp = renderGrid(g)
        val col = ((g.nowLineGeometry()!!.left + g.nowLineGeometry()!!.right) / 2f).roundToInt()
        var ys = (0 until bmp.height).filter { bmp.getPixel(col, it) == red }
        assertTrue(ys.isNotEmpty())
        assertTrue("처음 줄 위치", kotlin.math.abs(ys.first() - y1) <= 1.5f * d)

        // 1분 타이머: 시계를 16:15 로 옮기고 60초 흐르게 하면 한 칸(19dp) 내려간다
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 16, 15)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        val y2 = g.nowLineGeometry()!!.y
        assertEquals(y1 + rowH, y2, 0.01f)
        bmp = renderGrid(g)
        ys = (0 until bmp.height).filter { bmp.getPixel(col, it) == red }
        assertTrue("옮긴 줄 위치", kotlin.math.abs(ys.first() - y2) <= 1.5f * d)

        // 표시 범위 밖 → 빨강 사라짐
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 22, 15)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertNull(g.nowLineGeometry())
        bmp = renderGrid(g)
        assertEquals("범위 밖에서는 빨강 없음", 0, countRed(bmp, 0, bmp.width, 0, bmp.height))

        // 다시 범위 안(21:29)으로 돌아오면 맨 아래 근처에 다시 나타난다
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 21, 29)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        val y3 = g.nowLineGeometry()!!.y
        assertEquals(g.gridTopPx + 17 * rowH, y3, rowH * 1.2f)
        bmp = renderGrid(g)
        assertEquals(red, bmp.getPixel(col, (y3 - 2f).roundToInt().coerceAtMost(bmp.height - 1)))
    }
}
