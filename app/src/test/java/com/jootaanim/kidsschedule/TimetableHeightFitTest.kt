package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Rect
import android.graphics.RectF
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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
import java.time.LocalDateTime

/**
 * v1.0.12 — 시간표 위아래 폭 확대.
 * 화면(배너·탭바 위 본문 뷰포트)에 남는 세로 공간이 있으면 30분 칸 높이를 키워 빈 공간을 없애고,
 * 화면이 짧으면 기본 19dp를 지키며 스크롤하게 둔다(글씨를 눌러 찌그러뜨리지 않는다).
 *
 * 각 테스트의 화면 크기는 Robolectric qualifiers(창 크기)로 정한다 — 실기기와 같이
 * requestLayout 뒤 트래버설(idle)이 새 칸 높이로 다시 측정·배치한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimetableHeightFitTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45 — 빨간 현재 시간 줄이 보이는 시각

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

    /** 대기 중인 메시지(post 된 칸 높이 맞춤)와 다음 프레임 트래버설까지 처리한다. */
    private fun settle() {
        idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80))
        idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80))
        idle()
    }

    private fun launch(): MainActivity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        return controller.get()
    }

    /**
     * 창 크기(=qualifiers 화면 px)로 두 번 measure/layout 한다.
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
            settle()
        }
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findTag(root.getChildAt(i), tag)?.let { return it }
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

    private fun clickTag(act: MainActivity, tag: String) {
        val v = findTag(act.window.decorView, tag) ?: error("view not found: $tag")
        v.performClick()
        idle()
    }

    /** 모의 AdMob 배너 슬롯(60dp)을 띄운다 — 실기기에서 배너가 로드된 상태와 같은 3단 배치. */
    private fun showMockBanner(act: MainActivity, heightDp: Float = 60f) {
        val density = act.resources.displayMetrics.density
        val h = (heightDp * density).toInt()
        act.bannerAdContainer.addView(View(act), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h))
        val slot = findTag(act.window.decorView, "banner_slot")!!
        slot.visibility = View.VISIBLE
    }

    /**
     * 팁 카드 아래에 남는 진짜 빈 공간(dp).
     * 뷰포트 = 배너·탭바 위 본문 높이 − ScrollView 하단 여백, 여기서 본문 하단 여백(col paddingBottom 16dp)은 제외한다.
     */
    private fun bottomGapDp(act: MainActivity): Float {
        val pageHost = findTag(act.window.decorView, "page_host")!!
        val scroll = act.pageScroll!!
        val col = findTag(act.window.decorView, "schedule_screen") ?: error("schedule screen missing")
        val tip = findTag(act.window.decorView, "schedule_hint") ?: error("tip card missing")
        val tipBottom = boundsIn(pageHost, tip).bottom
        val viewport = pageHost.height - scroll.paddingBottom
        return (viewport - tipBottom - col.paddingBottom) / act.resources.displayMetrics.density
    }

    private fun assertNoScrollNeeded(act: MainActivity, label: String) {
        val scroll = act.pageScroll!!
        val col = scroll.getChildAt(0)
        val viewport = scroll.height - scroll.paddingTop - scroll.paddingBottom
        assertTrue("$label: 본문이 뷰포트 안에 다 들어와 스크롤이 필요 없다(col=${col.height} viewport=$viewport)", col.height <= viewport + 1)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun tallPhone_360x800dp_expandsRows_andFillsDeadSpaceAboveTabBar() {
        val act = launch()
        layoutWindow(act) // 360×800dp (1080×2400px)

        val g = act.grids[0]
        val density = act.resources.displayMetrics.density
        assertEquals("오늘 탭(월요일) 그리드", 1, act.grids.size)
        assertTrue(
            "세로가 긴 화면에서는 30분 칸이 기본 19dp보다 커진다: ${g.rowHeightDp}dp",
            g.rowHeightDp > TimetableGridView.ROW_H + 0.5f,
        )
        assertTrue("최대 높이(34dp) 이하", g.rowHeightDp <= TimetableGridView.ROW_H_MAX + 0.001f)
        // 그리드 실제 높이도 커진 칸 높이와 일치한다
        val expectedGridH = (TimetableGridView.DAY_HEADER_H + TimetableGridView.CHILD_HEADER_H + g.rowHeightDp * g.rowCount) * density
        assertEquals("그리드 측정 높이", expectedGridH, g.height.toFloat(), 2f)

        // 팁 카드 아래 빈 공간이 사라진다(남는 공간 < 2dp)
        val gap = bottomGapDp(act)
        assertTrue("팁 카드 아래 빈 공간이 없어졌다: gap=${gap}dp", gap >= -1.0f && gap <= 2.0f)
        assertNoScrollNeeded(act, "긴 화면")

        // 범례·팁 카드가 그리드 아래에 그대로 있고 배너·탭바 위에 있다
        val legend = findTag(act.window.decorView, "legend")!!
        val tip = findTag(act.window.decorView, "schedule_hint")!!
        val pageHost = findTag(act.window.decorView, "page_host")!!
        val tabBar = findTag(act.window.decorView, "tab_bar")!!
        val gridBounds = boundsIn(pageHost, g)
        val legendBounds = boundsIn(pageHost, legend)
        val tipBounds = boundsIn(pageHost, tip)
        assertTrue("범례가 그리드 아래", legendBounds.top >= gridBounds.bottom)
        assertTrue("팁 카드가 범례 아래", tipBounds.top >= legendBounds.bottom)
        assertTrue("팁 카드가 탭바 위", tipBounds.bottom <= pageHost.height && tipBounds.bottom <= boundsIn(act.window.decorView, tabBar).top)
    }

    @Test
    fun compactPhone_360x640dp_keepsMinRowHeight_andScrollsWithoutSquishing() {
        val act = launch()
        layoutWindow(act) // 360×640dp (1080×1920px)

        val g = act.grids[0]
        assertEquals("짧은 화면에서는 기본 19dp 유지", TimetableGridView.ROW_H, g.rowHeightDp, 0.001f)
        val density = act.resources.displayMetrics.density
        assertEquals(
            "그리드 높이 = 헤더 45dp + 17칸 × 19dp",
            (TimetableGridView.DAY_HEADER_H + TimetableGridView.CHILD_HEADER_H + TimetableGridView.ROW_H * g.rowCount) * density,
            g.height.toFloat(),
            2f,
        )
        // 화면이 짧으면 내용이 뷰포트보다 길어 스크롤로 이어 볼 수 있다(찌그러뜨리지 않음)
        val scroll = act.pageScroll!!
        val col = scroll.getChildAt(0)
        val viewport = scroll.height - scroll.paddingTop - scroll.paddingBottom
        assertTrue("짧은 화면은 스크롤 가능: col=${col.height} viewport=$viewport", col.height > viewport)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h1067dp-xxhdpi")
    fun veryTallPhone_capsRowHeightAtComfortableMax() {
        val act = launch()
        layoutWindow(act) // 360×1067dp

        val g = act.grids[0]
        assertEquals("아주 긴 화면에서도 최대 34dp로 제한", TimetableGridView.ROW_H_MAX, g.rowHeightDp, 0.001f)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w412dp-h915dp-420dpi")
    fun userPhoneSize_412x915dp_withBanner_growsRows_andKeepsEverythingAboveBanner() {
        val act = launch()
        showMockBanner(act, 60f)
        layoutWindow(act) // 412×915dp @420dpi — 사용자 실기기(1080×2400 스크린샷)와 같은 비율

        val g = act.grids[0]
        assertTrue("배너가 있어도 남는 공간만큼 칸이 넓어진다: ${g.rowHeightDp}dp", g.rowHeightDp > TimetableGridView.ROW_H + 1f)
        val gap = bottomGapDp(act)
        assertTrue("팁 카드 아래 빈 공간이 배너 바로 위까지 채워진다: gap=${gap}dp", gap >= -1.0f && gap <= 2.5f)

        // 3단 비겹침: 본문 < 배너 슬롯 < 탭바
        val root = act.root
        val pageHost = findTag(act.window.decorView, "page_host")!!
        val slot = findTag(act.window.decorView, "banner_slot")!!
        val tabBar = findTag(act.window.decorView, "tab_bar")!!
        val pageB = boundsIn(root, pageHost)
        val slotB = boundsIn(root, slot)
        val tabB = boundsIn(root, tabBar)
        assertTrue("본문이 배너 위에서 끝난다", pageB.bottom <= slotB.top)
        assertTrue("배너가 탭바를 가리지 않는다", slotB.bottom <= tabB.top)
        assertEquals(View.VISIBLE, slot.visibility)

        // 그리드·범례·팁 카드가 배너 위에 함께 보인다
        val tipBottom = boundsIn(root, findTag(act.window.decorView, "schedule_hint")!!).bottom
        assertTrue("팁 카드가 배너 위에 있다: $tipBottom <= ${slotB.top}", tipBottom <= slotB.top)

        // 배너가 닫히면(GONE) 그만큼 칸을 더 키워 빈 공간을 다시 없앤다
        val withBanner = g.rowHeightDp
        slot.visibility = View.GONE
        layoutWindow(act)
        val withoutBanner = g.rowHeightDp
        assertTrue("배너가 사라지면 칸이 더 커진다: $withoutBanner > $withBanner", withoutBanner > withBanner)
        val gap2 = bottomGapDp(act)
        assertTrue("배너 없을 때도 빈 공간 없음: gap=${gap2}dp", gap2 >= -1.0f && gap2 <= 2.5f)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun tallerBlocks_keepTextInsideAndCentered_readable() {
        val act = launch()
        layoutWindow(act) // 360×800dp

        val g = act.grids[0]
        val density = act.resources.displayMetrics.density
        assertTrue("행 높이 확대", g.rowHeightDp > TimetableGridView.ROW_H + 0.5f)

        // 15:30 종료 수학 학원 블록(e02: 14:10~15:30, 80분 = 2.67칸)
        val tallBlock = g.blocks(g.width.toFloat()).first { it.event.id == "e02" }
        val tallLayout = g.fittedLayoutFor(tallBlock)
        val tallInnerH = tallBlock.rect.height() - 2f * density
        assertTrue("커진 블록 안에 글씨가 들어온다", tallLayout.heightPx(density) <= tallInnerH + 0.01f)
        assertTrue("제목 완전 표시", tallLayout.titleComplete)

        // 같은 블록을 기본 19dp 시절 높이로 줄였을 때와 비교 — 칸이 커진 만큼 글씨가 작아지지 않는다
        val oldHeight = tallBlock.rect.height() * (TimetableGridView.ROW_H / g.rowHeightDp)
        val shortBlock = tallBlock.copy(rect = RectF(tallBlock.rect.left, tallBlock.rect.top, tallBlock.rect.right, tallBlock.rect.top + oldHeight))
        val shortLayout = g.fittedLayoutFor(shortBlock)
        assertTrue("블록이 세로로 커진다: ${tallBlock.rect.height()} > $oldHeight", tallBlock.rect.height() > oldHeight + density)
        assertTrue("제목 글씨가 작아지지 않는다(${tallLayout.titleSp} >= ${shortLayout.titleSp})", tallLayout.titleSp >= shortLayout.titleSp)
        assertTrue("기본 높이에서도 글씨가 블록 안에 들어온다", shortLayout.heightPx(density) <= oldHeight - 2f * density + 0.01f)

        // 승차/하차가 있는 수영 블록(e12)도 커진 블록 안에 깔끔히 들어온다
        val swim = g.blocks(g.width.toFloat()).first { it.event.id == "e12" }
        val swimLayout = g.fittedLayoutFor(swim)
        assertTrue("승차·하차 포함 글씨가 블록 안에 들어온다", swimLayout.heightPx(density) <= swim.rect.height() - 2f * density + 0.01f)
        assertTrue("승차·하차 라벨 표시", swimLayout.subLines.isNotEmpty())
        assertTrue("승차·하차 완전 표시", swimLayout.subComplete)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun everyTab_onTallPhone_fillsViewportWithoutDeadGap() {
        val act = launch()
        layoutWindow(act)
        for (seg in listOf(0, 1, 2, 3, 4)) {
            clickTag(act, "seg_$seg")
            layoutWindow(act)
            val g = act.grids[0]
            val gap = bottomGapDp(act)
            assertTrue("탭 $seg 칸 높이 확대: ${g.rowHeightDp}dp", g.rowHeightDp > TimetableGridView.ROW_H + 0.5f)
            assertTrue("탭 $seg 빈 공간 없음: gap=${gap}dp", gap >= -1.0f && gap <= 2.5f)
            assertNoScrollNeeded(act, "탭 $seg")
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun switchingToSettingsAndBack_refitsRows() {
        val act = launch()
        layoutWindow(act)
        val before = act.grids[0].rowHeightDp
        clickTag(act, "tab_settings")
        layoutWindow(act)
        clickTag(act, "tab_schedule")
        layoutWindow(act)
        val after = act.grids[0].rowHeightDp
        assertEquals("설정 → 시간표 복귀 후에도 같은 칸 높이", before, after, 0.01f)
        val gap = bottomGapDp(act)
        assertTrue("복귀 후에도 빈 공간 없음: gap=${gap}dp", gap >= -1.0f && gap <= 2.5f)
        assertNotNull(act.pageScroll)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko-w360dp-h800dp-xxhdpi")
    fun customDayRange_manyRows_fallsBackToMinimumAndScrolls() {
        // 08:00~22:00 (28칸) — 긴 화면에서도 내용이 넘치면 19dp를 유지하고 스크롤한다
        val act = launch()
        act.changeDayRange(8 * 60, 22 * 60)
        idle()
        layoutWindow(act)
        val g = act.grids[0]
        assertEquals("많은 칸은 최소 높이 유지", TimetableGridView.ROW_H, g.rowHeightDp, 0.001f)
        assertEquals(28, g.rowCount)
        val scroll = act.pageScroll!!
        val col = scroll.getChildAt(0)
        val viewport = scroll.height - scroll.paddingTop - scroll.paddingBottom
        assertTrue("많은 칸은 스크롤로 이어 본다: col=${col.height} viewport=$viewport", col.height > viewport)
    }
}
