package com.jootaanim.kidsschedule

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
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
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class MainActivityTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 28) // 월요일
    private val now: LocalDateTime = LocalDateTime.of(2026, 12, 28, 15, 45)

    @Before
    fun setUp() {
        AppClock.overrideNow = now
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AppClock.reset()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    // ───────────── 도우미 ─────────────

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
        assertTrue("clickable: $tag", v.isClickable)
        v.performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun allTexts(act: MainActivity): List<String> {
        val out = ArrayList<String>()
        collectTexts(act.window.decorView, out)
        return out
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

    /** 실제 기기 화면 크기로 decor 를 측정·배치한다. (대기 중인 레이아웃 요청을 먼저 비운 뒤 다시 배치) */
    private fun layoutAt(act: MainActivity, w: Int = 1080, h: Int = 1920) {
        idle()
        val decor = act.window.decorView
        val ws = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
        val hs = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        decor.measure(ws, hs)
        decor.layout(0, 0, w, h)
        idle()
        // Robolectric 의 기본 화면 크기(320×470)로 다시 배치됐다면 원하는 크기로 되돌린다
        if (decor.width != w || decor.height != h) {
            decor.measure(ws, hs)
            decor.layout(0, 0, w, h)
        }
    }

    private fun dialogTag(tag: String): View {
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("dialog shown", dialog)
        return findTag(dialog.window!!.decorView, tag) ?: error("dialog view not found: $tag")
    }

    private fun dialogButton(id: Int): TextView {
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val btn = dialog.getButton(id)
        assertNotNull("dialog button $id", btn)
        return btn
    }

    // ───────────── 메인 화면 ─────────────

    @Test
    fun launch_showsTitleWeekRangeSegmentsLegendAndTodayGrid() {
        val act = launch()
        val texts = allTexts(act)
        assertTrue(texts.contains("초간단아이스케쥴"))
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        assertEquals(listOf("오늘", "월·화", "수~금", "토·일", "전체"), (0..4).map { textOf(act, "seg_$it") })
        assertTrue(texts.contains("시간표"))
        assertTrue(texts.contains("설정"))

        // v1.0.8 기본 탭 — 오늘(월요일)이 포함된 ‘월·화’ 탭이 먼저 선택된다
        assertEquals(MainActivity.SEG_MON_TUE, act.segment)
        assertEquals(1, act.grids.size)
        assertEquals(listOf(today, today.plusDays(1)), act.grids[0].days)
        assertEquals(today, act.grids[0].todayDate)

        // ‘오늘’ 탭을 누르면 오늘(월요일) 하루만 든 그리드 1개
        clickTag(act, "seg_0")
        assertEquals(1, act.grids.size)
        assertEquals(listOf(today), act.grids[0].days)
        assertEquals(today, act.grids[0].todayDate)

        // 범례 5종 + 색상 안내
        for (id in CATEGORY_IDS) assertNotNull("legend_$id", findTag(act.window.decorView, "legend_$id"))
        for (name in listOf("학교·방과후", "공부·학원", "화상·과외", "예체능·스포츠", "기타 일정")) {
            assertTrue("legend name $name", texts.contains(name))
        }
        // 사용 안내 — v1.0.11 소프트 블루 팁 카드 3줄(한 줄에 한 동작)
        assertNotNull("schedule_hint 카드", findTag(act.window.decorView, "schedule_hint"))
        for (tip in listOf("빈 칸 탭", "일정 추가", "블록 탭", "수정", "블록 길게 누르기", "다른 시간·요일로 이동")) {
            assertTrue("tip text $tip", texts.contains(tip))
        }
    }

    @Test
    fun segmentTabs_changeVisibleDays() {
        val act = launch()
        clickTag(act, "seg_1")
        assertEquals(1, act.grids.size)
        assertEquals(listOf(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-29")), act.grids[0].days)

        // 수~금 보기 — 수·목·금 3요일이 카드 한 장에 나란히
        clickTag(act, "seg_2")
        assertEquals(1, act.grids.size)
        assertEquals(
            listOf(
                LocalDate.parse("2026-12-30"),
                LocalDate.parse("2026-12-31"),
                LocalDate.parse("2027-01-01"),
            ),
            act.grids[0].days,
        )

        // 토·일 보기 — 그 주의 토요일(1/2)·일요일(1/3)이 카드 한 장에 나란히
        clickTag(act, "seg_3")
        assertEquals(1, act.grids.size)
        assertEquals(
            listOf(LocalDate.parse("2027-01-02"), LocalDate.parse("2027-01-03")),
            act.grids[0].days,
        )

        clickTag(act, "seg_4")
        // 전체 보기 — 일정 유무와 관계없이 월~일 7요일이 카드 한 장에 나란히
        assertEquals(1, act.grids.size)
        assertEquals(
            (0..6).map { LocalDate.parse("2026-12-28").plusDays(it.toLong()) },
            act.grids[0].days,
        )
        assertEquals(LocalDate.parse("2026-12-28"), act.grids[0].days.first())
        assertEquals(LocalDate.parse("2027-01-03"), act.grids[0].days.last())

        clickTag(act, "seg_0")
        assertEquals(1, act.grids.size)
        assertEquals(listOf(today), act.grids[0].days)
    }

    @Test
    fun weekNavigation_movesRange_andTodaySegmentComesBack() {
        val act = launch()
        clickTag(act, "btn_next_week")
        assertEquals("1/4 ~ 1/10", textOf(act, "week_range"))
        clickTag(act, "btn_prev_week")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        clickTag(act, "btn_prev_week")
        clickTag(act, "btn_prev_week")
        assertEquals("12/14 ~ 12/20", textOf(act, "week_range"))
        clickTag(act, "btn_this_week")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        // 다른 주를 보다가 ‘오늘’을 누르면 이번 주(오늘 주)로 돌아온다
        clickTag(act, "btn_next_week")
        clickTag(act, "seg_0")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
    }

    /**
     * 안드메이트 테스터 제보(2026-12-30 수요일): ‘오늘’ 탭에서 다음 주로 넘기면
     * 날짜 범위만 바뀌고 표는 오늘 그대로 남던 버그.
     * → ‘오늘’ 탭에서도 지금 보고 있는 주(weekStart)의 오늘과 같은 요일을 보여 줘야 한다.
     */
    @Test
    fun todaySegment_nextAndPrevWeek_showsSameWeekdayOfThatWeek() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 30, 15, 0) // 수요일, 표시 범위(13:00~21:30) 안
        val act = launch()
        // 수요일이므로 기본 탭은 ‘수~금’ — ‘오늘’ 탭으로 옮겨서 검증한다
        assertEquals(MainActivity.SEG_WED_FRI, act.segment)
        clickTag(act, "seg_0")
        val today = LocalDate.parse("2026-12-30")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        assertEquals(1, act.grids.size)
        assertEquals(listOf(today), act.grids[0].days)

        // 다음 주 → 같은 요일(수요일) 2027-01-06
        clickTag(act, "btn_next_week")
        assertEquals("1/4 ~ 1/10", textOf(act, "week_range"))
        assertEquals(1, act.grids.size)
        assertEquals(listOf(LocalDate.parse("2027-01-06")), act.grids[0].days)
        assertEquals(today.dayOfWeek, act.grids[0].days.single().dayOfWeek)
        // 빨간 현재 시간 줄·오늘 표시는 실제 오늘에만 — 다른 주의 같은 요일에는 없다
        layoutAt(act)
        assertFalse("다른 주 칸은 오늘이 아니다", act.grids[0].dayGroups(act.grids[0].width.toFloat()).single().isToday)
        assertNull("다른 주 칸에는 빨간 줄을 그리지 않는다", act.grids[0].nowLineGeometry())

        // ‘이번 주’로 돌아오면 다시 오늘(12/30)
        clickTag(act, "btn_this_week")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        assertEquals(listOf(today), act.grids[0].days)
        layoutAt(act)
        assertTrue("이번 주 오늘 칸은 오늘이다", act.grids[0].dayGroups(act.grids[0].width.toFloat()).single().isToday)
        assertNotNull("이번 주 오늘 칸에는 빨간 줄", act.grids[0].nowLineGeometry())

        // 이전 주 → 지난주 수요일 12/23
        clickTag(act, "btn_prev_week")
        assertEquals("12/21 ~ 12/27", textOf(act, "week_range"))
        assertEquals(listOf(LocalDate.parse("2026-12-23")), act.grids[0].days)
        layoutAt(act)
        assertNull(act.grids[0].nowLineGeometry())

        // 이전 주로 두 번 더 가도 같은 요일(수요일) 유지 → 12/16, 12/9
        clickTag(act, "btn_prev_week")
        assertEquals(listOf(LocalDate.parse("2026-12-16")), act.grids[0].days)
        assertEquals("12/14 ~ 12/20", textOf(act, "week_range"))
        clickTag(act, "btn_prev_week")
        assertEquals(listOf(LocalDate.parse("2026-12-09")), act.grids[0].days)
        assertEquals("12/7 ~ 12/13", textOf(act, "week_range"))
    }

    @Test
    fun todaySegment_weekShift_sharedWithOtherSegments_andTodayTabResetsToThisWeek() {
        // 2026-12-28 월요일 — 기본 탭은 ‘월·화’
        val act = launch()
        assertEquals(MainActivity.SEG_MON_TUE, act.segment)
        clickTag(act, "seg_0")
        assertEquals(listOf(today), act.grids[0].days)

        // ‘오늘’ 탭에서 다음 주로 → 그 주의 월요일(2027-01-04)
        clickTag(act, "btn_next_week")
        assertEquals("1/4 ~ 1/10", textOf(act, "week_range"))
        assertEquals(listOf(LocalDate.parse("2027-01-04")), act.grids[0].days)

        // 같은 주 그대로 ‘수~금’ 탭 → 1/6·1/7·1/8 이 카드 한 장에 나란히
        clickTag(act, "seg_2")
        assertEquals(1, act.grids.size)
        assertEquals(
            listOf(
                LocalDate.parse("2027-01-06"),
                LocalDate.parse("2027-01-07"),
                LocalDate.parse("2027-01-08"),
            ),
            act.grids[0].days,
        )
        // 같은 주 그대로 ‘토·일’ 탭 → 1/9·1/10 이 카드 한 장에 나란히
        clickTag(act, "seg_3")
        assertEquals(1, act.grids.size)
        assertEquals(
            listOf(LocalDate.parse("2027-01-09"), LocalDate.parse("2027-01-10")),
            act.grids[0].days,
        )
        // 같은 주 그대로 ‘전체’ 탭 → 1/4~1/10 7요일이 카드 한 장에
        clickTag(act, "seg_4")
        assertEquals(1, act.grids.size)
        assertEquals(7, act.grids[0].days.size)
        assertEquals(LocalDate.parse("2027-01-04"), act.grids[0].days.first())
        assertEquals(LocalDate.parse("2027-01-08"), act.grids[0].days[4])
        assertEquals(LocalDate.parse("2027-01-10"), act.grids[0].days.last())

        // ‘오늘’ 탭을 누르면 이번 주(오늘 주)로 돌아온다
        clickTag(act, "seg_0")
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
        assertEquals(listOf(today), act.grids[0].days)
        assertEquals(today, act.grids[0].todayDate)

        // 이번 주에서 이전 주로 → 지난주 월요일(12/21)
        clickTag(act, "btn_prev_week")
        assertEquals("12/21 ~ 12/27", textOf(act, "week_range"))
        assertEquals(listOf(LocalDate.parse("2026-12-21")), act.grids[0].days)
    }

    @Test
    fun satSunSegment_showsSaturdayAndSunday_weekNav_andRedLineOnSaturday() {
        // 2027-01-02 토요일 15:45 (표시 범위 안)
        AppClock.overrideNow = LocalDateTime.of(2027, 1, 2, 15, 45)
        val act = launch()
        clickTag(act, "seg_3")
        assertEquals("토·일", textOf(act, "seg_3"))
        assertEquals(1, act.grids.size)
        assertEquals(
            listOf(LocalDate.parse("2027-01-02"), LocalDate.parse("2027-01-03")),
            act.grids[0].days,
        )
        layoutAt(act)
        val g = act.grids[0]
        val d = act.resources.displayMetrics.density
        val groups = g.dayGroups(g.width.toFloat())
        assertEquals(2, groups.size)
        // 오늘이 토요일이면 토요일 칸 위에만 빨간 현재 시간 줄 (일요일 칸에는 없다)
        val nl = g.nowLineGeometry()
        assertNotNull(nl)
        assertEquals(0, nl!!.dayIndex)
        assertEquals(42f * d, nl.left, 0.01f)
        assertEquals(groups[0].left, nl.left, 0.01f)
        assertEquals(groups[0].right, nl.right, 0.01f)
        assertTrue(groups[0].isToday)
        assertFalse(groups[1].isToday)

        // 다음 주 → 다음 주 토·일 (1/9·1/10), 오늘(1/2)이 없는 카드라 빨간 줄 없음
        clickTag(act, "btn_next_week")
        assertEquals("1/4 ~ 1/10", textOf(act, "week_range"))
        assertEquals(
            listOf(LocalDate.parse("2027-01-09"), LocalDate.parse("2027-01-10")),
            act.grids[0].days,
        )
        layoutAt(act)
        assertNull(act.grids[0].nowLineGeometry())

        // 이전 주로 두 번 → 지난주 토·일 (12/26·12/27)
        clickTag(act, "btn_prev_week")
        clickTag(act, "btn_prev_week")
        assertEquals("12/21 ~ 12/27", textOf(act, "week_range"))
        assertEquals(
            listOf(LocalDate.parse("2026-12-26"), LocalDate.parse("2026-12-27")),
            act.grids[0].days,
        )

        // 이번 주 → 다시 이번 주 토·일 (1/2·1/3) 과 토요일 빨간 줄
        clickTag(act, "btn_this_week")
        assertEquals(
            listOf(LocalDate.parse("2027-01-02"), LocalDate.parse("2027-01-03")),
            act.grids[0].days,
        )
        layoutAt(act)
        assertEquals(0, act.grids[0].nowLineGeometry()!!.dayIndex)
    }

    @Test
    fun satSunSegment_sundayToday_redLineOnlyOnSundayColumn() {
        // 2027-01-03 일요일 15:45
        AppClock.overrideNow = LocalDateTime.of(2027, 1, 3, 15, 45)
        val act = launch()
        clickTag(act, "seg_3")
        layoutAt(act)
        val g = act.grids[0]
        assertEquals(
            listOf(LocalDate.parse("2027-01-02"), LocalDate.parse("2027-01-03")),
            g.days,
        )
        val groups = g.dayGroups(g.width.toFloat())
        val nl = g.nowLineGeometry()
        assertNotNull(nl)
        assertEquals(1, nl!!.dayIndex)
        assertEquals(groups[1].left, nl.left, 0.01f)
        assertEquals(groups[1].right, nl.right, 0.01f)
        assertEquals(g.width.toFloat(), nl.right, 0.01f)
        assertFalse(groups[0].isToday)
        assertTrue(groups[1].isToday)
        assertEquals(LocalDate.parse("2027-01-03"), g.todayDate)
    }

    @Test
    fun legendTap_togglesCategoryVisibility() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val before = g.blocks(g.width.toFloat())
        assertTrue(before.any { it.event.categoryId == "study" })
        assertTrue(before.any { it.event.categoryId == "school" })

        clickTag(act, "legend_study")
        layoutAt(act)
        assertTrue("study" in act.hiddenCategories)
        val after = act.grids[0].blocks(act.grids[0].width.toFloat())
        assertTrue(after.none { it.event.categoryId == "study" })
        assertTrue(after.any { it.event.categoryId == "school" })
        assertTrue("숨긴 범례는 흐리게", requireTag(act, "legend_study").alpha < 0.5f)

        clickTag(act, "legend_study")
        layoutAt(act)
        assertFalse("study" in act.hiddenCategories)
        assertTrue(act.grids[0].blocks(act.grids[0].width.toFloat()).any { it.event.categoryId == "study" })
    }

    @Test
    fun redLine_isDrawnOnlyOnToday_atRightPosition_andMovesEveryMinute() {
        val act = launch()
        clickTag(act, "seg_0")
        layoutAt(act)
        val g = act.grids[0]
        val w = g.width.toFloat()
        val rowH = g.rowHeightPx
        val gridTop = g.gridTopPx

        // 15:45 → 13:00부터 165분 = 5.5칸
        val n1 = g.nowLineGeometry()
        assertNotNull(n1)
        assertEquals(0, n1!!.dayIndex)
        assertEquals(42f * act.resources.displayMetrics.density, n1.left, 0.01f)
        assertEquals(w, n1.right, 0.01f)
        assertEquals(gridTop + (165f / 30f) * rowH, n1.y, 0.01f)

        // 월·화 보기: 오늘(월) 그룹 위에만, 화요일 그룹에는 없다
        clickTag(act, "seg_1")
        layoutAt(act)
        val g2 = act.grids[0]
        val w2 = g2.width.toFloat()
        val nl2 = g2.nowLineGeometry()!!
        assertEquals(0, nl2.dayIndex)
        val gutter = 42f * act.resources.displayMetrics.density
        assertEquals(gutter, nl2.left, 0.01f)
        assertEquals(gutter + (w2 - gutter) / 2f, nl2.right, 0.01f)

        // 수~금 보기: 오늘(월)이 없는 카드 하나(수·목·금) — 빨간 줄 없음
        clickTag(act, "seg_2")
        layoutAt(act)
        assertEquals(1, act.grids.size)
        assertEquals(3, act.grids[0].days.size)
        assertNull(act.grids[0].nowLineGeometry())

        // 토·일 보기: 오늘(월)이 없는 카드 하나(토·일) — 빨간 줄 없음
        clickTag(act, "seg_3")
        layoutAt(act)
        assertEquals(1, act.grids.size)
        assertEquals(2, act.grids[0].days.size)
        assertNull(act.grids[0].nowLineGeometry())

        // 전체 보기: 월~일 7요일 카드 하나 — 오늘(월, 첫 칸) 위에만 빨간 줄
        clickTag(act, "seg_4")
        layoutAt(act)
        assertEquals(1, act.grids.size)
        val gAll = act.grids[0]
        assertEquals(7, gAll.days.size)
        val nlAll = gAll.nowLineGeometry()
        assertNotNull(nlAll)
        assertEquals(0, nlAll!!.dayIndex)
        val allGroups = gAll.dayGroups(gAll.width.toFloat())
        assertEquals(allGroups[0].left, nlAll.left, 0.01f)
        assertEquals(allGroups[0].right, nlAll.right, 0.01f)
        assertTrue("전체 보기 오늘 칸은 그리드 오른쪽 끝까지가 아니다", nlAll.right < gAll.width.toFloat())

        // 오늘 보기로 돌아와 1분 흐르면(16:15) 빨간 줄이 한 칸(30분) 내려간다
        clickTag(act, "seg_0")
        layoutAt(act)
        val g3 = act.grids[0]
        val beforeY = g3.nowLineGeometry()!!.y
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 16, 15)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        val afterY = g3.nowLineGeometry()!!.y
        assertEquals(beforeY + rowH, afterY, 0.01f)

        // 표시 범위(13:00~21:30)를 벗어나면 숨김
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 22, 30)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertNull(g3.nowLineGeometry())
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 12, 30)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertNull(g3.nowLineGeometry())

        // 경계: 13:00 → 맨 위, 21:30 → 맨 아래
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 13, 0)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertEquals(gridTop, g3.nowLineGeometry()!!.y, 0.01f)
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 21, 30)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertEquals(gridTop + 17 * rowH, g3.nowLineGeometry()!!.y, 0.01f)
    }

    @Test
    fun afterMidnight_todayViewAndRedLineFollowNewDay() {
        val act = launch()
        clickTag(act, "seg_0")
        layoutAt(act)
        assertEquals(listOf(LocalDate.parse("2026-12-28")), act.grids[0].days)
        // 자정을 지나 화요일 00:10
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 29, 0, 10)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertEquals(listOf(LocalDate.parse("2026-12-29")), act.grids[0].days)
        assertEquals(LocalDate.parse("2026-12-29"), act.grids[0].todayDate)
        assertNull("표시 범위 밖(00:10)이라 빨간 줄은 숨김", act.grids[0].nowLineGeometry())
        assertEquals("12/28 ~ 1/3", textOf(act, "week_range"))
    }

    // ───────────── 일정 추가·편집·삭제 ─────────────

    @Test
    fun tapEmptyCell_opensPrefilledEditor_andSavesNewEvent() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val w = g.width.toFloat()
        // 둘째(c2) 컬럼의 17:00 칸(9번째 줄, 인덱스 8) 가운데를 누른다
        val groups = g.dayGroups(w)
        val rects = g.childRects(w)[0]
        val cx = (rects[1].left + rects[1].right) / 2f
        val cy = g.gridTopPx + 8 * g.rowHeightPx + g.rowHeightPx / 2f
        assertTrue(g.handleTap(cx, cy))
        idle()

        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull(dialog)
        val titleView = dialogTag("edit_title") as EditText
        assertEquals("예: 수학학원", titleView.hint.toString())
        assertEquals("17:00", (dialogTag("edit_start") as TextView).text.toString())
        assertEquals("18:00", (dialogTag("edit_end") as TextView).text.toString())
        // 첫째 칩이 선택(흰 글자), 둘째 칩은 미선택
        assertEquals(android.graphics.Color.WHITE, (dialogTag("edit_child_1") as TextView).currentTextColor)

        // 제목 입력 + 카테고리 ‘예체능·스포츠’ 선택 후 저장
        titleView.setText("축구 교실")
        dialogTag("edit_cat_sport").performClick()
        idle()
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()

        val saved = act.data.events.first { it.title == "축구 교실" }
        assertEquals("c2", saved.childId)
        assertEquals("sport", saved.categoryId)
        assertEquals(17 * 60, saved.startMin)
        assertEquals(18 * 60, saved.endMin)
        assertEquals(setOf(1), saved.weekdays) // 월요일 매주
        assertNull(saved.oneOffDate)
        assertEquals(21, act.data.events.size)
        assertEquals("일정을 추가했어요", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun editorValidation_titleRequired_keepsDialogOpen() {
        val act = launch()
        layoutAt(act)
        act.showEventEditor(null, today, "c1", 17 * 60)
        idle()
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals("일정명을 입력해 주세요", ShadowToast.getTextOfLatestToast())
        assertTrue("다이얼로그는 닫히지 않는다", (ShadowDialog.getLatestDialog() as AlertDialog).isShowing)
        assertEquals(20, act.data.events.size)
    }

    @Test
    fun tapBlock_opensEditorWithValues_updateThenDelete() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val block = g.blocks(g.width.toFloat()).first { it.event.title == "수학학원" }
        assertTrue(g.handleTap(block.rect.centerX(), block.rect.centerY()))
        idle()

        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertNotNull(dialog)
        val titleView = dialogTag("edit_title") as EditText
        assertEquals("수학학원", titleView.text.toString())
        assertEquals("14:10", (dialogTag("edit_start") as TextView).text.toString())
        assertEquals("15:30", (dialogTag("edit_end") as TextView).text.toString())

        // 수정 저장
        titleView.setText("수학 심화반")
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(20, act.data.events.size)
        assertTrue(act.data.events.any { it.title == "수학 심화반" && it.startMin == 14 * 60 + 10 })
        assertEquals("일정을 수정했어요", ShadowToast.getTextOfLatestToast())

        // 다시 눌러 삭제
        layoutAt(act)
        val g2 = act.grids[0]
        val block2 = g2.blocks(g2.width.toFloat()).first { it.event.title == "수학 심화반" }
        assertTrue(g2.handleTap(block2.rect.centerX(), block2.rect.centerY()))
        idle()
        dialogButton(AlertDialog.BUTTON_NEUTRAL).performClick()
        idle()
        val confirm = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(confirm.isShowing)
        val confirmTexts = ArrayList<String>()
        collectTexts(confirm.window!!.decorView, confirmTexts)
        assertTrue("삭제 확인 제목", confirmTexts.contains("일정 삭제"))
        assertTrue("삭제 확인 문구", confirmTexts.any { it.contains("수학 심화반") })
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(19, act.data.events.size)
        assertTrue(act.data.events.none { it.title == "수학 심화반" })
        assertEquals("일정을 삭제했어요", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun shuttleTimes_savedAndShownInBlockText() {
        val act = launch()
        layoutAt(act)
        // 샘플 수영 일정은 승차·하차가 시작·종료와 같다
        val swim = act.data.events.first { it.title == "수영" }
        assertEquals(swim.startMin, swim.pickupMin)
        assertEquals(swim.endMin, swim.dropoffMin)
        // 편집기를 열면 승차·하차 값이 보인다
        act.showEventEditor(swim)
        idle()
        assertEquals("17:30", (dialogTag("edit_pickup_btn") as TextView).text.toString())
        assertEquals("19:15", (dialogTag("edit_dropoff_btn") as TextView).text.toString())
        // 지우기 버튼으로 승차 시간을 비우고 저장
        dialogTag("edit_pickup_clear").performClick()
        idle()
        assertEquals("없음", (dialogTag("edit_pickup_btn") as TextView).text.toString())
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        val updated = act.data.events.first { it.id == swim.id }
        assertNull(updated.pickupMin)
        assertEquals(swim.dropoffMin, updated.dropoffMin)
    }

    // ───────────── 공유 / 이미지 ─────────────

    @Test
    fun shareDialog_previewsBitmap_andShareIntentUsesFileProvider() {
        val act = launch()
        clickTag(act, "btn_share")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        val preview = dialogTag("share_preview") as ImageView
        assertTrue(preview.drawable is BitmapDrawable)
        val bmp = (preview.drawable as BitmapDrawable).bitmap
        assertEquals(1080, bmp.width)
        assertTrue("공유 이미지 높이", bmp.height > 800)

        assertEquals("공유하기", dialogButton(AlertDialog.BUTTON_POSITIVE).text.toString())
        assertEquals("이미지로 저장", dialogButton(AlertDialog.BUTTON_NEUTRAL).text.toString())
        dialogButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()

        val started = shadowOf(act).nextStartedActivity
        assertNotNull("공유 시트가 열린다", started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
        @Suppress("DEPRECATION")
        val send = started.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertTrue((send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        @Suppress("DEPRECATION")
        val uri: Uri = send.getParcelableExtra(Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertEquals("com.jootaanim.kidsschedule.fileprovider", uri.authority)
        // 캐시의 share/ 폴더에 실제 PNG 가 생겼는지 확인
        val shareDir = File(act.cacheDir, "share")
        val png = shareDir.listFiles()?.firstOrNull { it.name.endsWith(".png") }
        assertNotNull("PNG 파일 생성", png)
        assertTrue(png!!.length() > 10_000)
        val head = png.readBytes().take(8).map { it.toInt() and 0xFF }
        assertEquals(listOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A), head)
    }

    @Test
    fun shareCardRenderer_rendersAllSegments() {
        val act = launch()
        for (seg in 0..4) {
            act.selectSegment(seg)
            val bmp = act.renderShareBitmap()
            assertEquals(1080, bmp.width)
            assertTrue(bmp.height > 500)
            // 배경(연회색)이 아닌 다른 색 픽셀이 충분히 있다
            var colored = 0
            for (y in 0 until bmp.height step 7) {
                for (x in 0 until bmp.width step 7) {
                    val p = bmp.getPixel(x, y)
                    if (p != 0xFFF2F4F6.toInt()) colored++
                }
            }
            assertTrue("segment $seg rendered content", colored > 100)
        }
    }

    // ───────────── 광고 배너 3단 비겹침 ─────────────

    @Test
    fun layout_threeTier_bannerNeverCoversContentOrTabBar() {
        val act = launch()
        layoutAt(act)
        val root = requireTag(act, "root_column") as LinearLayout
        val pageHost = requireTag(act, "page_host")
        val bannerSlot = requireTag(act, "banner_slot")
        val tabBar = requireTag(act, "tab_bar")
        val density = act.resources.displayMetrics.density

        // 1) 배너 없음(기본 GONE) → 높이 0, 본문이 탭바 위까지 꽉 찬다
        assertEquals(View.GONE, bannerSlot.visibility)
        val page0 = boundsIn(root, pageHost)
        val tab0 = boundsIn(root, tabBar)
        val slot0 = boundsIn(root, bannerSlot)
        assertEquals(0, slot0.height())
        assertTrue("본문이 탭바 위에서 끝난다", page0.bottom <= tab0.top)
        // 배너가 없을 때(GONE) 본문은 탭바 여백 바로 위까지 내려온다
        assertTrue("본문이 탭바 직전까지 찬다", page0.bottom >= tab0.top - 12)
        assertTrue("본문이 남는 높이 전부 차지", page0.height() > 1920 - tab0.height() - 40)
        // 탭바는 화면 하단 고정
        assertTrue(tab0.bottom >= 1920 - 40 * density.toInt())
        assertEquals(tab0.bottom.toDouble(), (1920 - (10 * density).toInt()).toDouble(), 2.0)

        // 2) 배너가 떴을 때(모의 60dp 배너) → 슬롯이 전용 줄을 차지하고 본문만 그만큼 줄어든다
        val bannerH = (60 * density).toInt()
        act.bannerAdContainer.addView(View(act), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, bannerH))
        bannerSlot.visibility = View.VISIBLE
        layoutAt(act)

        val page1 = boundsIn(root, pageHost)
        val tab1 = boundsIn(root, tabBar)
        val slot1 = boundsIn(root, bannerSlot)
        assertTrue("배너 슬롯이 실제로 높이를 가진다", slot1.height() >= bannerH)
        assertTrue("본문이 배너 위에서 끝난다", page1.bottom <= slot1.top)
        assertTrue("배너가 탭바를 가리지 않는다", slot1.bottom <= tab1.top)
        assertEquals("탭바는 배너 유무와 무관하게 하단 고정", tab0.top.toDouble(), tab1.top.toDouble(), 1.0)
        assertEquals("본문이 슬롯 높이만큼 정확히 줄어든다", (page0.height() - slot1.height()).toDouble(), page1.height().toDouble(), 2.0)
        // 화면 안의 시간표 그리드·범례는 본문 안에 있다
        val legend = requireTag(act, "legend")
        val legendBounds = boundsIn(root, legend)
        assertTrue("범례가 배너 위에 있다", legendBounds.bottom <= slot1.top)

        // 3) 배너가 다시 닫히면(GONE) 원래대로
        bannerSlot.visibility = View.GONE
        layoutAt(act)
        val page2 = boundsIn(root, pageHost)
        assertEquals(page0.height(), page2.height())
    }
}
