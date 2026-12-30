package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.ViewGroup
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
 * `전체`(월~일 7요일) · `수~금`(3요일) 탭 레이아웃 검증 — 360×640dp xxhdpi(1080×1920px) 실제 폰 폭 기준.
 *  - 가로 스크롤 없이 카드 한 장에 7일/3일이 균등 폭으로 다 들어온다
 *  - 컴팩트(7일) 블록 글씨가 자동 축소돼 제목·시간이 … 없이 다 보인다
 *  - 각 일정 블록이 자기 요일 칸 안에 그려진다
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompactWeekLayoutTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val now = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45 (표시 범위 안)
    private val mon = LocalDate.of(2026, 12, 28)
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

    // ───────────── 전체 탭 (월~일 7요일) ─────────────

    @Test
    fun allSegment_sevenDaysInSingleCard_withinPhoneWidth_equalColumns() {
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)

        assertEquals("전체 보기는 카드 한 장", 1, act.grids.size)
        val g = act.grids[0]
        assertTrue("7일 컴팩트 모드", g.isCompactWeek)
        assertEquals((0..6).map { mon.plusDays(it.toLong()) }, g.days)

        // 그리드가 화면(1080px = 360dp) 안에 들어온다 — 가로 스크롤 없음
        val decor = act.window.decorView
        val gb = boundsIn(decor, g)
        assertTrue("그리드 왼쪽이 화면 안", gb.left >= 0)
        assertTrue("그리드 오른쪽이 화면 안: ${gb.right} <= 1080", gb.right <= 1080)
        assertEquals("그리드는 화면 - 좌우 14dp", 1080 - 2 * (14 * density).toInt(), g.width)

        // 7칸이 균등 폭으로 가로를 꽉 채운다
        val groups = g.dayGroups(g.width.toFloat())
        assertEquals(7, groups.size)
        val widths = groups.map { it.right - it.left }
        assertTrue("모든 요일 칸 균등 폭: $widths", widths.all { abs(it - widths[0]) < 0.01f })
        assertEquals("컴팩트 거터 24dp", 24f * density, g.gutterWidthPx, 0.01f)
        assertEquals(g.gutterWidthPx, groups.first().left, 0.01f)
        assertEquals("마지막 칸(일)이 그리드 오른쪽 끝까지", g.width.toFloat(), groups.last().right, 0.01f)
        for (i in 1 until groups.size) {
            assertEquals("칸 겹침·틈 없음", groups[i - 1].right, groups[i].left, 0.01f)
        }
        assertTrue("요일 칸 폭 40dp 이상: ${widths[0] / density}dp", widths[0] / density >= 40f)
        // 오늘(월) 칸만 isToday
        assertEquals(listOf(true, false, false, false, false, false, false), groups.map { it.isToday })

        // 세로 스크롤 뷰일 뿐 가로 스크롤 뷰는 없다
        var p: View? = g
        while (p != null) {
            assertFalse("가로 스크롤 뷰 없음", p is android.widget.HorizontalScrollView)
            p = p.parent as? View
        }
    }

    @Test
    fun allSegment_blocksStayInsideTheirDayColumn_andTapMapsToDate() {
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)
        val g = act.grids[0]
        val w = g.width.toFloat()
        val groups = g.dayGroups(w)
        val children = g.childRects(w)
        val blocks = g.blocks(w)

        assertTrue("샘플 일정 블록이 있다", blocks.isNotEmpty())
        for (b in blocks) {
            val grp = groups[b.dayIndex]
            assertTrue("블록 왼쪽 ≥ 요일 칸 왼쪽: ${b.event.title}", b.rect.left >= grp.left - 0.01f)
            assertTrue("블록 오른쪽 ≤ 요일 칸 오른쪽: ${b.event.title}", b.rect.right <= grp.right + 0.01f)
            assertTrue("블록이 그리드 안: ${b.event.title}", b.rect.right <= w + 0.01f)
            // 아이 컬럼 안에도 들어온다
            val childRect = children[b.dayIndex][b.childIndex]
            assertTrue(b.rect.left >= childRect.left - 0.01f && b.rect.right <= childRect.right + 0.01f)
        }
        // 일별 블록: 월~토요일 각각 있고 일요일은 비어 있다(샘플 기준)
        val countByDay = (0..6).map { d -> blocks.count { it.dayIndex == d } }
        for (d in 0..5) assertTrue("${g.days[d]} 에 일정 블록", countByDay[d] > 0)
        assertEquals("일요일은 빈 칸", 0, countByDay[6])

        // 빈 칸 탭 → 그 요일·아이·시각이 그대로 onSlotTap 으로 온다
        var tapped: Triple<LocalDate, String, Int>? = null
        g.onSlotTap = { date, child, slot -> tapped = Triple(date, child.id, slot) }
        val sun = groups[6]
        val sunChild = children[6][1]
        val cx = (sunChild.left + sunChild.right) / 2f
        val cy = g.gridTopPx + 8 * g.rowHeightPx + g.rowHeightPx / 2f
        assertTrue("일요일 빈 칸 탭 처리", g.handleTap(cx, cy))
        assertEquals(Triple(mon.plusDays(6), "c2", 17 * 60), tapped)

        tapped = null
        val sat = groups[5]
        val satChild = children[5][0]
        assertTrue(
            "토요일 빈 칸 탭 처리",
            g.handleTap((satChild.left + satChild.right) / 2f, g.gridTopPx + 8 * g.rowHeightPx + g.rowHeightPx / 2f),
        )
        assertEquals(Triple(mon.plusDays(5), "c1", 17 * 60), tapped)
    }

    @Test
    fun allSegment_compactTextAutoFits_titlesAndTimesCompleteWithoutEllipsis() {
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)
        val g = act.grids[0]
        val blocks = g.blocks(g.width.toFloat())
        var checkedTitle = 0
        var checkedTime = 0
        for (b in blocks) {
            val layout = g.compactLayoutFor(b)
            val title = b.event.title
            assertTrue("제목 없음: $title", layout.titleLines.isNotEmpty())
            assertTrue("제목 말줄임 없음: '$title' → ${layout.titleLines}", layout.titleComplete)
            assertEquals(
                "제목 글자 빠짐없음: '$title' → ${layout.titleLines}",
                title.replace(" ", ""),
                layout.titleLines.joinToString("").replace(" ", ""),
            )
            assertFalse("고아 줄 없음: '$title' → ${layout.titleLines}", CompactBlockText.isOrphanLine(layout.titleLines))
            assertTrue("글씨 크기 5.5~8.5sp: $title ${layout.titleSp}", layout.titleSp in 5.5f..8.5f)

            // 블록 높이(안쪽) 안에 그려진다 — 실제 Paint 측정 기준
            val innerH = b.rect.height() - (0.5f * density)
            assertTrue(
                "글자 높이가 블록을 넘지 않는다: $title ${layout.heightPx(density)} <= $innerH",
                layout.heightPx(density) <= innerH + 0.5f,
            )
            // 30분 이상 길면(50분 이상 블록) 시작 시각도 함께 보인다
            val minutes = b.event.endMin - b.event.startMin
            if (minutes >= 45) {
                checkedTime++
                assertTrue("시간 표시: $title → ${layout.timeLines}", layout.timeLines.isNotEmpty())
                assertTrue("시간 말줄임 없음: $title → ${layout.timeLines}", layout.timeComplete)
                assertEquals(
                    "시간 텍스트: $title",
                    Formats.compactTimeLabel(b.event.startMin, b.event.endMin, b.clipTop, b.clipBottom),
                    layout.timeLines.joinToString(""),
                )
            } else if (layout.timeLines.isNotEmpty()) {
                assertTrue("시간 말줄임 없음: $title → ${layout.timeLines}", layout.timeComplete)
            }
            // 승차/하차가 있으면(수영) 승차·하차 시각도 다 보인다
            if (b.event.pickupMin != null && b.event.dropoffMin != null && minutes >= 100) {
                assertTrue("승차·하차 표시: $title → ${layout.subLines}", layout.subLines.isNotEmpty())
                assertTrue("승차·하차 말줄임 없음: $title → ${layout.subLines}", layout.subComplete)
                val joined = layout.subLines.joinToString("").replace(" ", "")
                assertTrue("승차 시각 포함: $joined", joined.contains("승차"))
                assertTrue("하차 시각 포함: $joined", joined.contains("하차"))
            }
            checkedTitle++
        }
        assertTrue("제목 검사 블록 10건 이상 ($checkedTitle)", checkedTitle >= 10)
        assertTrue("시간 검사 블록 10건 이상 ($checkedTime)", checkedTime >= 10)

        // 대표 사례 — 글씨 크기 자동 축소 결과
        val aftercare = blocks.first { it.event.title == "학교 방과후" }
        val al = g.compactLayoutFor(aftercare)
        assertEquals(listOf("학교", "방과후"), al.titleLines)
        val online = blocks.first { it.event.title == "화상영어" }
        val ol = g.compactLayoutFor(online)
        assertTrue(
            "화상영어 줄바꿈 결과: ${ol.titleLines}",
            ol.titleLines == listOf("화상영어") || ol.titleLines == listOf("화상", "영어"),
        )
        assertFalse("화상영어 고아 줄 없음", CompactBlockText.isOrphanLine(ol.titleLines))
        val math = blocks.first { it.event.title == "수학학원" }
        val ml = g.compactLayoutFor(math)
        assertEquals(CompactBlockText.MAX_TITLE_SP, ml.titleSp, 0.01f)
        assertEquals(listOf("수학", "학원"), ml.titleLines)
    }

    @Test
    fun allSegment_renderedPixels_blocksAndRedLineOnlyOnTodayColumn() {
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)
        val g = act.grids[0]
        val w = g.width.toFloat()
        val bmp = renderGrid(g)
        val groups = g.dayGroups(w)
        val blocks = g.blocks(w)

        // 블록 배경색이 실제로 그 요일 칸 안에 칠해진다 (월~토)
        for (d in 0..5) {
            val dayBlocks = blocks.filter { it.dayIndex == d }
            assertTrue("$d 일차 블록", dayBlocks.isNotEmpty())
            for (b in dayBlocks) {
                val bg = act.col(categoryBgRes(b.event.categoryId))
                var hits = 0
                val x0 = b.rect.left.toInt().coerceAtLeast(0)
                val x1 = b.rect.right.toInt().coerceAtMost(bmp.width)
                val y0 = b.rect.top.toInt().coerceAtLeast(0)
                val y1 = b.rect.bottom.toInt().coerceAtMost(bmp.height)
                for (y in y0 until y1) for (x in x0 until x1) if (bmp.getPixel(x, y) == bg) hits++
                assertTrue("블록 배경 픽셀: ${b.event.title} hits=$hits", hits > 20)
                assertTrue("블록 x 범위가 요일 칸 안", b.rect.left >= groups[d].left && b.rect.right <= groups[d].right)
            }
        }

        // 빨간 현재 시간 줄은 오늘(월) 칸에만
        val red = 0xFFFF3B30.toInt()
        val nl = g.nowLineGeometry()!!
        assertEquals(0, nl.dayIndex)
        var redToday = 0
        var redElsewhere = 0
        for (y in 0 until bmp.height) {
            for (x in 0 until bmp.width) {
                if (bmp.getPixel(x, y) != red) continue
                if (x >= nl.left && x <= nl.right) redToday++ else redElsewhere++
            }
        }
        assertTrue("오늘 칸 빨간 줄 픽셀 있음", redToday > 100)
        assertEquals("다른 칸·거터에는 빨간 줄 없음", 0, redElsewhere)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w412dp-h915dp-xxhdpi")
    fun allSegment_widerPhone412dp_alsoFitsSevenEqualColumns() {
        val act = launch()
        clickTag(act, "seg_3")
        val w = (412 * density).toInt() // 1236px
        layoutAt(act, w, 2400)
        val g = act.grids[0]
        assertEquals(7, g.days.size)
        val groups = g.dayGroups(g.width.toFloat())
        val widths = groups.map { it.right - it.left }
        assertTrue(widths.all { abs(it - widths[0]) < 0.01f })
        assertEquals(g.width.toFloat(), groups.last().right, 0.01f)
        assertTrue("412dp 폰에서도 한 칸 48dp 이상: ${widths[0] / density}dp", widths[0] / density >= 48f)
        val gb = boundsIn(act.window.decorView, g)
        assertTrue(gb.right <= w)
        for (b in g.blocks(g.width.toFloat())) {
            val l = g.compactLayoutFor(b)
            assertTrue("412dp 제목 완전: ${b.event.title} → ${l.titleLines}", l.titleComplete)
        }
    }

    // ───────────── 수~금 탭 (3요일) ─────────────

    @Test
    fun wedFriSegment_threeDaysInSingleCard_equalColumns_regularFonts() {
        val act = launch()
        clickTag(act, "seg_2")
        layoutAt(act)

        assertEquals("수~금은 카드 한 장", 1, act.grids.size)
        val g = act.grids[0]
        assertFalse("3일 보기는 컴팩트(7일) 모드가 아니다 — 기존 여유 있는 글씨 크기 유지", g.isCompactWeek)
        assertEquals(listOf(mon.plusDays(2), mon.plusDays(3), mon.plusDays(4)), g.days)

        val decor = act.window.decorView
        val gb = boundsIn(decor, g)
        assertTrue(gb.left >= 0 && gb.right <= 1080)
        assertEquals(1080 - 2 * (14 * density).toInt(), g.width)

        val w = g.width.toFloat()
        val groups = g.dayGroups(w)
        assertEquals(3, groups.size)
        val widths = groups.map { it.right - it.left }
        assertTrue("수·목·금 균등 폭: $widths", widths.all { abs(it - widths[0]) < 0.01f })
        assertEquals("일반 거터 42dp 유지", 42f * density, g.gutterWidthPx, 0.01f)
        assertEquals(g.gutterWidthPx, groups.first().left, 0.01f)
        assertEquals("금요일 칸이 그리드 오른쪽 끝까지 꽉 차게", w, groups.last().right, 0.01f)
        assertTrue("요일 칸 90dp 이상: ${widths[0] / density}dp", widths[0] / density >= 90f)
        // 아이 컬럼은 45dp 이상 — 일반 블록 글씨(제목 9sp·시간 8sp)가 잘리지 않는 폭
        val childCols = g.childRects(w)
        for (dayCols in childCols) {
            for (c in dayCols) assertTrue("아이 컬럼 45dp 이상", (c.right - c.left) / density >= 45f)
        }
        // 오늘이 아니므로 빨간 줄 없음
        assertNull(g.nowLineGeometry())

        // 탭한 빈 칸이 그 요일로 매핑된다 (금요일 7:30pm, 첫째)
        var tapped: Triple<LocalDate, String, Int>? = null
        g.onSlotTap = { date, child, slot -> tapped = Triple(date, child.id, slot) }
        val fri = groups[2]
        val friChild = childCols[2][0]
        assertTrue(
            g.handleTap((friChild.left + friChild.right) / 2f, g.gridTopPx + 13 * g.rowHeightPx + g.rowHeightPx / 2f),
        )
        assertEquals(Triple(mon.plusDays(4), "c1", 19 * 60 + 30), tapped)

        // 블록이 자기 요일 칸 안에 들어온다
        val blocks = g.blocks(w)
        assertTrue(blocks.isNotEmpty())
        for (b in blocks) {
            assertTrue(b.rect.left >= groups[b.dayIndex].left - 0.01f)
            assertTrue(b.rect.right <= groups[b.dayIndex].right + 0.01f)
        }
        val counts = (0..2).map { d -> blocks.count { it.dayIndex == d } }
        assertTrue("수·목·금 모두 블록 있음: $counts", counts.all { it > 0 })
    }

    @Test
    fun wedFriSegment_renderedBlocksAppearInAllThreeColumns() {
        val act = launch()
        clickTag(act, "seg_2")
        layoutAt(act)
        val g = act.grids[0]
        val bmp = renderGrid(g)
        val blocks = g.blocks(g.width.toFloat())
        for (d in 0..2) {
            val dayBlocks = blocks.filter { it.dayIndex == d }
            for (b in dayBlocks) {
                val bg = act.col(categoryBgRes(b.event.categoryId))
                var hits = 0
                val x0 = b.rect.left.toInt().coerceAtLeast(0)
                val x1 = b.rect.right.toInt().coerceAtMost(bmp.width)
                val y0 = b.rect.top.toInt().coerceAtLeast(0)
                val y1 = b.rect.bottom.toInt().coerceAtMost(bmp.height)
                for (y in y0 until y1) for (x in x0 until x1) if (bmp.getPixel(x, y) == bg) hits++
                assertTrue("수~금 블록 배경 픽셀: ${b.event.title} hits=$hits", hits > 20)
            }
        }
        // 오늘(월)이 없으니 빨간 픽셀 없음
        val red = 0xFFFF3B30.toInt()
        var redCount = 0
        for (y in 0 until bmp.height step 2) for (x in 0 until bmp.width step 2) if (bmp.getPixel(x, y) == red) redCount++
        assertEquals(0, redCount)
        assertNotNull(g.contentDescription)
    }
}
