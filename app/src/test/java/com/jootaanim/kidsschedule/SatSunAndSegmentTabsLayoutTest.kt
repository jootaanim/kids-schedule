package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.ViewGroup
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
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * 360×640dp xxhdpi(1080×1920px) 실제 폰 폭 기준 —
 *  - 상단 세그먼트 탭 5개(오늘·월·화·수~금·토·일·전체)가 한 줄에 깔끔하게(줄바꿈·잘림 없이) 들어온다
 *  - `토·일` 탭은 `월·화` 탭과 같은 2요일 단일 카드 레이아웃으로 그 주의 토요일·일요일을 보여 준다
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SatSunAndSegmentTabsLayoutTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val now = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45
    private val mon = LocalDate.of(2026, 12, 28)
    private val sat = LocalDate.of(2027, 1, 2)
    private val sun = LocalDate.of(2027, 1, 3)
    private val density get() = 3f

    @Before
    fun setUp() {
        AppClock.overrideNow = now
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

    private fun clickTag(act: MainActivity, tag: String) {
        val v = findTag(act.window.decorView, tag) ?: error("view not found: $tag")
        v.performClick()
        idle()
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

    private fun boundsIn(root: View, child: View): Rect {
        var x = 0
        var y = 0
        var p: View? = child
        while (p != null && p !== root) {
            x += p.left
            y += p.top
            p = p.parent as? View
        }
        return Rect(x, y, x + child.width, y + child.height)
    }

    private fun renderGrid(g: TimetableGridView): Bitmap {
        assertTrue("grid laid out", g.width > 0 && g.height > 0)
        val bmp = Bitmap.createBitmap(g.width, g.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        g.draw(c)
        return bmp
    }

    /** 탭 하나가 한 줄에, 잘림·줄바꿈 없이, 자기 칸 안에 글자가 다 들어오는지 확인한다. */
    private fun assertPillTextFits(tv: TextView, label: String, locale: String) {
        val layout = tv.layout
        assertNotNull("text layout $locale/$label", layout)
        assertEquals("한 줄만 차지해야 한다 $locale/$label", 1, layout.lineCount)
        assertEquals("잘림(…) 없음 $locale/$label", 0, layout.getEllipsisCount(0))
        val contentW = tv.width - tv.paddingLeft - tv.paddingRight
        val lineW = layout.getLineWidth(0)
        assertTrue(
            "글자가 탭 칸 안에 들어온다 $locale/$label: line=$lineW > content=$contentW (size=${tv.textSize})",
            lineW <= contentW + 1.5f,
        )
        val sizeSp = tv.textSize / density
        assertTrue("글씨 크기 8~12.5sp $locale/$label: $sizeSp", sizeSp in 7.9f..12.6f)
        assertTrue("탭 높이 34dp $locale/$label: ${tv.height}", abs(tv.height - (34 * density).toInt()) <= 1)
    }

    // ───────────── 세그먼트 탭 5개 한 줄 배치 ─────────────

    @Test
    fun fiveSegmentTabs_oneRowAt360dp_allFitWithoutWrapOrClip() {
        val act = launch()
        layoutAt(act)
        val decor = act.window.decorView
        val tabs = (0..4).map { requireNotNull(findTag(decor, "seg_$it")) as TextView }
        assertEquals(listOf("오늘", "월·화", "수~금", "토·일", "전체"), tabs.map { it.text.toString() })

        val bounds = tabs.map { boundsIn(decor, it) }
        // 5개 모두 같은 줄 — 위/아래 좌표가 같다
        assertTrue("탭 5개가 한 줄: ${bounds.map { it.top }}", bounds.all { it.top == bounds[0].top })
        assertTrue("탭 5개가 한 줄: ${bounds.map { it.bottom }}", bounds.all { it.bottom == bounds[0].bottom })

        // 화면(360dp = 1080px) 안에 좌우 14dp 여백만 두고 꽉 찬다
        assertEquals("첫 탭은 왼쪽 14dp에서 시작", (14 * density).toInt(), bounds.first().left)
        assertEquals("마지막 탭은 오른쪽 14dp 여백", 1080 - (14 * density).toInt(), bounds.last().right)
        for (i in 0..4) {
            assertTrue("탭 $i 왼쪽 화면 안", bounds[i].left >= 0)
            assertTrue("탭 $i 오른쪽 화면 안: ${bounds[i].right}", bounds[i].right <= 1080)
            assertEquals("탭 $i 높이 34dp", (34 * density).toInt(), bounds[i].height())
        }
        // 균등 폭 + 3dp 간격, 서로 겹치지 않는다
        val widths = bounds.map { it.width() }
        assertTrue("5개 탭 균등 폭: $widths", widths.all { abs(it - widths[0]) <= 1 })
        for (i in 0 until 4) {
            val gap = bounds[i + 1].left - bounds[i].right
            assertTrue("탭 사이 간격 3dp 근처: $gap", gap in (3 * density).toInt() - 1..(3 * density).toInt() + 1)
        }
        // 각 탭 글자: 한 줄 · 잘림 없음 · 칸 안에 다 들어옴
        for (i in 0..4) assertPillTextFits(tabs[i], tabs[i].text.toString(), "ko")
        // 한국어 짧은 라벨은 기존 크기(12.5sp) 그대로
        val koSizeSp = tabs[0].textSize / density
        assertEquals("한국어 탭 글씨 12.5sp 유지", 12.5f, koSizeSp, 0.3f)
    }

    @Test
    fun fiveSegmentTabs_allTenLocales_singleLineAndFitAt360dp() {
        val expectedSatSun = mapOf(
            "ko" to "토·일",
            "en" to "Sat·Sun",
            "ja" to "土・日",
            "zh-TW" to "週六·日",
            "es" to "Sáb·Dom",
            "pt-BR" to "Sáb·Dom",
            "de" to "Sa·So",
            "fr" to "Sam·Dim",
            "id" to "Sab·Min",
            "vi" to "T7·CN",
        )
        for ((tag, satSunLabel) in expectedSatSun) {
            ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(ScheduleStore.KEY_LANGUAGE, tag).commit()
            val act = launch()
            layoutAt(act)
            val decor = act.window.decorView
            val tabs = (0..4).map { requireNotNull(findTag(decor, "seg_$it")) as TextView }
            assertEquals("seg_sat_sun $tag", satSunLabel, tabs[3].text.toString())
            val bounds = tabs.map { boundsIn(decor, it) }
            assertTrue("한 줄 $tag: ${bounds.map { it.top }}", bounds.all { it.top == bounds[0].top })
            assertTrue("한 줄 $tag: ${bounds.map { it.bottom }}", bounds.all { it.bottom == bounds[0].bottom })
            assertTrue("화면 안 $tag", bounds.first().left >= 0 && bounds.last().right <= 1080)
            for (i in 0..4) assertPillTextFits(tabs[i], tabs[i].text.toString(), tag)
        }
    }

    // ───────────── 토·일 탭 (2요일 단일 카드) ─────────────

    @Test
    fun satSunSegment_sameTwoDayCardLayoutAsMonTue_showsSaturdayAndSunday() {
        val act = launch()

        // 먼저 월·화 탭의 2요일 카드 계측을 기준으로 잡는다
        clickTag(act, "seg_1")
        layoutAt(act)
        val gMonTue = act.grids[0]
        assertEquals(2, gMonTue.days.size)
        val monTueGroups = gMonTue.dayGroups(gMonTue.width.toFloat())
        val monTueColW = monTueGroups[0].right - monTueGroups[0].left
        val monTueGutter = gMonTue.gutterWidthPx
        val monTueGridTop = gMonTue.gridTopPx
        val monTueRowH = gMonTue.rowHeightPx
        val monTueH = gMonTue.height
        assertFalse("월·화는 일반 모드", gMonTue.isCompactWeek)

        // 토·일 탭
        clickTag(act, "seg_3")
        layoutAt(act)
        assertEquals("토·일은 카드 한 장", 1, act.grids.size)
        val g = act.grids[0]
        assertFalse("토·일은 2요일 일반 모드(컴팩트 아님)", g.isCompactWeek)
        assertEquals(listOf(sat, sun), g.days)
        assertEquals("월·화와 같은 거터", monTueGutter, g.gutterWidthPx, 0.01f)
        assertEquals("월·화와 같은 그리드 상단", monTueGridTop, g.gridTopPx, 0.01f)
        assertEquals("월·화와 같은 줄 높이", monTueRowH, g.rowHeightPx, 0.01f)
        assertEquals("월·화와 같은 카드 높이", monTueH, g.height)

        // 화면(1080px) 안에 가로 스크롤 없이 한 카드로 꽉 찬다
        val decor = act.window.decorView
        val gb = boundsIn(decor, g)
        assertTrue("그리드 왼쪽이 화면 안: ${gb.left}", gb.left >= 0)
        assertTrue("그리드 오른쪽이 화면 안: ${gb.right}", gb.right <= 1080)
        assertEquals("화면 - 좌우 14dp", 1080 - 2 * (14 * density).toInt(), g.width)
        var p: View? = g
        while (p != null) {
            assertFalse("가로 스크롤 뷰 없음", p is android.widget.HorizontalScrollView)
            p = p.parent as? View
        }

        val w = g.width.toFloat()
        val groups = g.dayGroups(w)
        assertEquals(2, groups.size)
        val widths = groups.map { it.right - it.left }
        assertEquals("월·화와 같은 요일 칸 폭", monTueColW, widths[0], 0.01f)
        assertTrue("토·일 균등 폭: $widths", abs(widths[0] - widths[1]) < 0.01f)
        assertEquals("토요일 칸은 거터 오른쪽에서 시작", g.gutterWidthPx, groups[0].left, 0.01f)
        assertEquals("일요일 칸이 그리드 오른쪽 끝까지", w, groups[1].right, 0.01f)
        assertEquals("토요일 = 토", java.time.DayOfWeek.SATURDAY, groups[0].date.dayOfWeek)
        assertEquals("일요일 = 일", java.time.DayOfWeek.SUNDAY, groups[1].date.dayOfWeek)
        assertTrue("요일 칸 120dp 이상: ${widths[0] / density}dp", widths[0] / density >= 120f)
        // 오늘은 월요일 → 토·일 카드에는 isToday 없음, 빨간 줄 없음
        assertEquals(listOf(false, false), groups.map { it.isToday })
        assertNull("오늘이 토/일이 아니면 빨간 줄 없음", g.nowLineGeometry())

        // 블록: 샘플의 토요일 태권도가 토요일 칸 안에만 있고 일요일 칸은 비어 있다
        val blocks = g.blocks(w)
        assertTrue("토요일 블록 있음", blocks.any { it.dayIndex == 0 && it.event.title == "태권도" })
        assertTrue("일요일 블록 없음(샘플)", blocks.none { it.dayIndex == 1 })
        val childCols = g.childRects(w)
        for (b in blocks) {
            assertTrue("블록이 요일 칸 안: ${b.event.title}", b.rect.left >= groups[b.dayIndex].left - 0.01f)
            assertTrue("블록이 요일 칸 안: ${b.event.title}", b.rect.right <= groups[b.dayIndex].right + 0.01f)
            val cr = childCols[b.dayIndex][b.childIndex]
            assertTrue(b.rect.left >= cr.left - 0.01f && b.rect.right <= cr.right + 0.01f)
        }
        for (dayCols in childCols) for (c in dayCols) {
            assertTrue("아이 컬럼 45dp 이상", (c.right - c.left) / density >= 45f)
        }

        // 빈 칸 탭 → 토·일 탭에서도 그 요일·아이·시각이 그대로 매핑된다 (일요일 17:00, 둘째)
        var tapped: Triple<LocalDate, String, Int>? = null
        g.onSlotTap = { date, child, slot -> tapped = Triple(date, child.id, slot) }
        val sunChild = childCols[1][1]
        val cy = g.gridTopPx + 8 * g.rowHeightPx + g.rowHeightPx / 2f
        assertTrue("일요일 빈 칸 탭 처리", g.handleTap((sunChild.left + sunChild.right) / 2f, cy))
        assertEquals(Triple(sun, "c2", 17 * 60), tapped)
        tapped = null
        val satChild = childCols[0][0]
        assertTrue("토요일 빈 칸 탭 처리", g.handleTap((satChild.left + satChild.right) / 2f, cy))
        assertEquals(Triple(sat, "c1", 17 * 60), tapped)
    }

    @Test
    fun satSunSegment_renderedPixels_onlySaturdayBlocks_noRedLineOnMonday() {
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)
        val g = act.grids[0]
        val w = g.width.toFloat()
        val bmp = renderGrid(g)
        val groups = g.dayGroups(w)
        val blocks = g.blocks(w)
        assertEquals(1, blocks.size)
        val b = blocks[0]
        val bg = act.col(categoryBgRes(b.event.categoryId))
        var hits = 0
        val x0 = b.rect.left.toInt().coerceAtLeast(0)
        val x1 = b.rect.right.toInt().coerceAtMost(bmp.width)
        val y0 = b.rect.top.toInt().coerceAtLeast(0)
        val y1 = b.rect.bottom.toInt().coerceAtMost(bmp.height)
        for (y in y0 until y1) for (x in x0 until x1) if (bmp.getPixel(x, y) == bg) hits++
        assertTrue("토요일 블록 배경 픽셀: hits=$hits", hits > 20)

        // 일요일 칸에는 블록 배경색이 없다
        var sunHits = 0
        for (y in g.gridTopPx.toInt() until bmp.height) {
            for (x in groups[1].left.toInt().coerceAtLeast(0) until groups[1].right.toInt().coerceAtMost(bmp.width)) {
                if (bmp.getPixel(x, y) == bg) sunHits++
            }
        }
        assertEquals("일요일 칸 블록 없음", 0, sunHits)

        // 오늘(월)이 없는 카드 — 빨간 현재 시간 픽셀 없음
        val red = 0xFFFF3B30.toInt()
        var redCount = 0
        for (y in 0 until bmp.height step 2) for (x in 0 until bmp.width step 2) if (bmp.getPixel(x, y) == red) redCount++
        assertEquals(0, redCount)
        assertNotNull(g.contentDescription)
    }
}
