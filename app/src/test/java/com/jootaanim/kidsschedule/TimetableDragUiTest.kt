package com.jootaanim.kidsschedule

import android.app.Activity
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * v1.0.8 — 시간표 블록 롱프레스 드래그 이동 UI 검증(Robolectric API 35, 360×640dp xxhdpi).
 *  - 길게 눌러 드래그 시작 → 부모 ScrollView 터치 가로채기 차단(requestDisallowInterceptTouchEvent)
 *  - 드래그 중 목표 칸·시각 미리보기, 놓으면 15분 스냅·길이 유지·요일/날짜 변경·영속 저장
 *  - 짧은 탭(편집 다이얼로그)과 충돌하지 않고, 롱프레스 전 스크롤은 드래그로 오인하지 않는다
 *  - 오늘 · 월·화 · 수~금 · 전체(컴팩트) 탭에서 동작
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class TimetableDragUiTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val mon = LocalDate.of(2026, 12, 28) // 월요일
    private val tue = LocalDate.of(2026, 12, 29)
    private val now = LocalDateTime.of(2026, 12, 28, 15, 45)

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

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    private fun clickTag(act: MainActivity, tag: String) {
        findTag(act.window.decorView, tag)!!.performClick()
        idle()
    }

    private fun downTimeRef() = SystemClock.uptimeMillis()

    private fun send(g: View, action: Int, x: Float, y: Float, downTime: Long, eventTime: Long = downTime) {
        val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        g.dispatchTouchEvent(ev)
        ev.recycle()
    }

    /** 그리드 x 좌표(아이 컬럼 가운데)·y 좌표(시각 분)를 픽셀로. */
    private fun xOfChild(g: TimetableGridView, dayIndex: Int, childIndex: Int): Float {
        val r = g.childRects(g.width.toFloat())[dayIndex][childIndex]
        return (r.left + r.right) / 2f
    }

    private fun yOfMinute(g: TimetableGridView, minute: Int): Float {
        val start = g.data!!.settings.dayStartMin
        val end = g.data!!.settings.dayEndMin
        val total = g.height - g.gridTopPx
        return g.gridTopPx + (minute - start).toFloat() / (end - start) * total
    }

    /** 손가락을 누른 y 지점에서 deltaMin 분만큼 아래(+)/위(-)로 움직인 화면 y 좌표. */
    private fun yAfterDelta(g: TimetableGridView, fromY: Float, deltaMin: Float): Float {
        val total = g.height - g.gridTopPx
        val span = (g.data!!.settings.dayEndMin - g.data!!.settings.dayStartMin).toFloat()
        return fromY + deltaMin / span * total
    }

    private fun blockOf(g: TimetableGridView, eventId: String): BlockGeo =
        g.blocks(g.width.toFloat()).first { it.event.id == eventId }

    /** 블록 가운데를 길게 눌러 드래그 시작. */
    private fun startDrag(g: TimetableGridView, b: BlockGeo): Pair<Long, Pair<Float, Float>> {
        val cx = (b.rect.left + b.rect.right) / 2f
        val cy = (b.rect.top + b.rect.bottom) / 2f
        val t = downTimeRef()
        send(g, MotionEvent.ACTION_DOWN, cx, cy, t)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(520))
        assertTrue("롱프레스 후 드래그 시작", g.isDragging)
        return t to (cx to cy)
    }

    private fun moveToAndDrop(g: TimetableGridView, downTime: Long, x: Float, y: Float) {
        val t1 = downTime + 650
        send(g, MotionEvent.ACTION_MOVE, x, y, downTime, t1)
        shadowOf(Looper.getMainLooper()).idle()
        send(g, MotionEvent.ACTION_UP, x, y, downTime, t1 + 40)
        idle()
    }

    // ───────────── 드래그 이동 기본 ─────────────

    @Test
    fun dragTodayBlockToAnotherWeekday_snapsTo15Min_keepsDuration_persistsAndRedraws() {
        val act = launch()
        assertEquals(MainActivity.SEG_MON_TUE, act.segment) // 월요일 기본 탭 월·화
        layoutAt(act)
        val g = act.grids[0]
        // e02 수학학원 — 월요일 14:10~15:30 (80분)
        val before = blockOf(g, "e02")
        assertEquals(0, before.dayIndex)
        val (downTime, startPt) = startDrag(g, before)

        // 드래그 시작 직후 미리보기 — 제자리에서 출발(원래 시작 14:10, 튀지 않음)
        val p0 = g.dragPreview!!
        assertEquals(0, p0.targetDayIndex)
        assertEquals(mon, p0.targetDate)
        assertEquals(14 * 60 + 10, p0.startMin)
        assertEquals(15 * 60 + 30, p0.endMin)

        // 화요일 칸으로, 손가락을 +125분 아래로 이동 → 15분 단위 8칸(+120분) → 16:10
        val tx = xOfChild(g, 1, 0)
        val ty = yAfterDelta(g, startPt.second, 125f)
        send(g, MotionEvent.ACTION_MOVE, tx, ty, downTime, downTime + 650)
        idle()
        val p1 = g.dragPreview!!
        assertEquals(1, p1.targetDayIndex)
        assertEquals(tue, p1.targetDate)
        assertEquals(16 * 60 + 10, p1.startMin)
        assertEquals(17 * 60 + 30, p1.endMin)
        assertEquals(80, p1.endMin - p1.startMin) // 길이 유지

        // 놓기
        send(g, MotionEvent.ACTION_UP, tx, ty, downTime, downTime + 700)
        idle()
        assertFalse(g.isDragging)
        assertEquals("일정을 옮겼어요", ShadowToast.getTextOfLatestToast())

        val moved = act.data.events.first { it.id == "e02" }
        assertEquals(setOf(2), moved.weekdays)
        assertEquals(16 * 60 + 10, moved.startMin)
        assertEquals(17 * 60 + 30, moved.endMin)
        assertNull(moved.oneOffDate)

        // 영속 저장 — 저장소에서 다시 읽어도 같은 값
        val stored = ScheduleStore(act).loadOrNull()!!.events.first { it.id == "e02" }
        assertEquals(moved, stored)

        // 다시 그린 그리드에서 화요일 칸으로 옮겨졌다
        layoutAt(act)
        val g2 = act.grids[0]
        val after = blockOf(g2, "e02")
        assertEquals(1, after.dayIndex)
        assertTrue("화요일 칸 안", after.rect.left >= g2.dayGroups(g2.width.toFloat())[1].left)
        // 원래 있던 월요일 칸에는 e02 블록이 없다
        assertTrue(g2.blocks(g2.width.toFloat()).none { it.event.id == "e02" && it.dayIndex == 0 })
    }

    @Test
    fun dragWithinTodayTab_onlyTimeChanges_andClampsAtRangeEnd() {
        val act = launch()
        clickTag(act, "seg_0") // 오늘(월요일) 하루
        layoutAt(act)
        val g = act.grids[0]
        assertEquals(listOf(mon), g.days)
        val b = blockOf(g, "e02") // 14:10~15:30
        val (downTime, _) = startDrag(g, b)

        // 그리드 한참 아래로 끌면 표시 범위 끝(21:30)에서 길이만큼 뺀 시각으로 클램프
        send(g, MotionEvent.ACTION_MOVE, xOfChild(g, 0, 0), g.height + 400f, downTime, downTime + 650)
        idle()
        val p = g.dragPreview!!
        assertEquals(0, p.targetDayIndex)
        assertEquals(mon, p.targetDate)
        assertEquals((21 * 60 + 30) - 80, p.startMin)
        assertEquals(21 * 60 + 30, p.endMin)
        send(g, MotionEvent.ACTION_UP, xOfChild(g, 0, 0), g.height + 400f, downTime, downTime + 700)
        idle()

        val moved = act.data.events.first { it.id == "e02" }
        assertEquals(setOf(1), moved.weekdays) // 반복 요일 그대로 — 시간만 이동
        assertEquals((21 * 60 + 30) - 80, moved.startMin)
        assertEquals(80, moved.endMin - moved.startMin)
        assertEquals("일정을 옮겼어요", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun dragShuttleEvent_shiftsPickupAndDropoffTogether() {
        // e12 수영(둘째) 월요일 17:30~19:15, 승차 17:30 하차 19:15
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val b = blockOf(g, "e12")
        val (downTime, startPt) = startDrag(g, b)
        // 같은 날 위로 90분(-6칸) 이동 → 16:00
        val tx = xOfChild(g, 0, 1)
        val ty = yAfterDelta(g, startPt.second, -90f)
        moveToAndDrop(g, downTime, tx, ty)

        val moved = act.data.events.first { it.id == "e12" }
        assertEquals(16 * 60, moved.startMin)
        assertEquals(17 * 60 + 45, moved.endMin)
        assertEquals(16 * 60, moved.pickupMin)
        assertEquals(17 * 60 + 45, moved.dropoffMin)
        assertEquals("일정을 옮겼어요", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun dragInCompactAllTab_movesToAnotherWeekdayInSevenDayView() {
        val act = launch()
        clickTag(act, "seg_4") // 전체 7요일 컴팩트
        layoutAt(act)
        val g = act.grids[0]
        assertTrue(g.isCompactWeek)
        // e20 태권도(첫째) 토요일(dayIndex 5) 15:00~16:30 (90분)
        val b = blockOf(g, "e20")
        assertEquals(5, b.dayIndex)
        val (downTime, startPt) = startDrag(g, b)
        // 일요일(dayIndex 6) 칸으로 +120분(15분 8칸) 내려서 17:00 (90분 유지)
        val tx = xOfChild(g, 6, 0)
        val ty = yAfterDelta(g, startPt.second, 120f)
        send(g, MotionEvent.ACTION_MOVE, tx, ty, downTime, downTime + 650)
        idle()
        val p = g.dragPreview!!
        assertEquals(6, p.targetDayIndex)
        assertEquals(LocalDate.parse("2027-01-03"), p.targetDate)
        assertEquals(17 * 60, p.startMin)
        assertEquals(18 * 60 + 30, p.endMin)
        send(g, MotionEvent.ACTION_UP, tx, ty, downTime, downTime + 700)
        idle()

        val moved = act.data.events.first { it.id == "e20" }
        assertEquals(setOf(7), moved.weekdays)
        assertEquals(17 * 60, moved.startMin)
        assertEquals(18 * 60 + 30, moved.endMin)
        assertEquals("일정을 옮겼어요", ShadowToast.getTextOfLatestToast())
        layoutAt(act)
        assertEquals(6, blockOf(act.grids[0], "e20").dayIndex)
    }

    @Test
    fun dragInWedFriTab_movesBetweenWedAndFri() {
        val act = launch()
        clickTag(act, "seg_2") // 수~금
        layoutAt(act)
        val g = act.grids[0]
        // e06 수학학원(첫째) 수요일(dayIndex 0) 17:00~18:30 (90분)
        val b = blockOf(g, "e06")
        assertEquals(0, b.dayIndex)
        val (downTime, startPt) = startDrag(g, b)
        // 금요일(dayIndex 2) 칸으로 -45분(3칸) 올려서 16:15
        val tx = xOfChild(g, 2, 0)
        val ty = yAfterDelta(g, startPt.second, -45f)
        moveToAndDrop(g, downTime, tx, ty)

        val moved = act.data.events.first { it.id == "e06" }
        assertEquals(setOf(5), moved.weekdays)
        assertEquals(16 * 60 + 15, moved.startMin)
        assertEquals(17 * 60 + 45, moved.endMin)
        assertEquals("일정을 옮겼어요", ShadowToast.getTextOfLatestToast())
    }

    // ───────────── 짧은 탭 · 스크롤과의 충돌 방지 ─────────────

    @Test
    fun shortTap_stillOpensEditor_notDrag() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val b = blockOf(g, "e02")
        val cx = (b.rect.left + b.rect.right) / 2f
        val cy = (b.rect.top + b.rect.bottom) / 2f
        val t = downTimeRef()
        send(g, MotionEvent.ACTION_DOWN, cx, cy, t)
        // 롱프레스 시간 전에 바로 뗌
        send(g, MotionEvent.ACTION_UP, cx + 4f, cy + 3f, t, t + 60)
        idle()
        assertFalse(g.isDragging)
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("짧은 탭은 편집 다이얼로그", dialog)
        assertTrue(dialog is AlertDialog && dialog.isShowing)
        // 일정 데이터는 그대로
        assertEquals(14 * 60 + 10, act.data.events.first { it.id == "e02" }.startMin)
        (dialog as AlertDialog).dismiss()
    }

    @Test
    fun movingBeforeLongPress_isTreatedAsScroll_andDoesNotMoveOrTap() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val b = blockOf(g, "e02")
        val cx = (b.rect.left + b.rect.right) / 2f
        val cy = (b.rect.top + b.rect.bottom) / 2f
        val t = downTimeRef()
        send(g, MotionEvent.ACTION_DOWN, cx, cy, t)
        // 롱프레스 전에 크게 움직임(부모 스크롤로 넘어가는 상황)
        send(g, MotionEvent.ACTION_MOVE, cx, cy - 80f, t, t + 50)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertFalse("스크롤 이동은 드래그가 아니다", g.isDragging)
        send(g, MotionEvent.ACTION_UP, cx, cy - 80f, t, t + 700)
        idle()
        assertNull("드래그도 탭도 아니다", ShadowDialog.getLatestDialog())
        assertEquals(14 * 60 + 10, act.data.events.first { it.id == "e02" }.startMin)
        assertEquals(setOf(1), act.data.events.first { it.id == "e02" }.weekdays)
    }

    @Test
    fun dragStart_blocksParentScrollIntercept_andReleasesAfterDrop() {
        // 부모(ScrollView 등)가 터치를 가로채지 못하도록 requestDisallowInterceptTouchEvent 를 호출하는지 확인
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val host = controller.get()
        val parent = RecordingParent(host)
        host.setContentView(parent)
        val data = SampleData.build(host)
        val g = TimetableGridView(host).apply {
            this.data = data
            days = listOf(mon)
            todayDate = mon
            nowMinutes = 15 * 45
        }
        parent.addView(g, FrameLayout.LayoutParams(1008, ViewGroup.LayoutParams.WRAP_CONTENT))
        val ws = View.MeasureSpec.makeMeasureSpec(1008, View.MeasureSpec.EXACTLY)
        val hs = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        parent.measure(ws, hs)
        parent.layout(0, 0, 1008, parent.measuredHeight)
        idle()

        var moved: Triple<String, LocalDate, Int>? = null
        g.onEventMove = { ev, date, start -> moved = Triple(ev.id, date, start) }
        val b = blockOf(g, "e02")
        val (downTime, startPt) = startDrag(g, b)
        assertEquals("드래그 시작 시 부모 가로채기 차단", true, parent.disallow.lastOrNull())

        val tx = xOfChild(g, 0, 0)
        val ty = yAfterDelta(g, startPt.second, 240f) // 14:10 → 18:10 (+240분)
        send(g, MotionEvent.ACTION_MOVE, tx, ty, downTime, downTime + 650)
        idle()
        send(g, MotionEvent.ACTION_UP, tx, ty, downTime, downTime + 700)
        idle()
        assertEquals("드롭 후 가로채기 차단 해제", false, parent.disallow.last())
        assertNotNull("onEventMove 콜백", moved)
        assertEquals("e02", moved!!.first)
        assertEquals(mon, moved!!.second)
        assertEquals(18 * 60 + 10, moved!!.third)
        assertFalse(g.isDragging)
    }

    @Test
    fun cancelTouch_stopsDragWithoutMoving() {
        val act = launch()
        layoutAt(act)
        val g = act.grids[0]
        val b = blockOf(g, "e02")
        val (downTime, _) = startDrag(g, b)
        send(g, MotionEvent.ACTION_MOVE, xOfChild(g, 1, 0), yOfMinute(g, 18 * 60), downTime, downTime + 650)
        idle()
        send(g, MotionEvent.ACTION_CANCEL, xOfChild(g, 1, 0), yOfMinute(g, 18 * 60), downTime, downTime + 700)
        idle()
        assertFalse(g.isDragging)
        assertNull(g.dragPreview)
        assertEquals(14 * 60 + 10, act.data.events.first { it.id == "e02" }.startMin)
        assertEquals(setOf(1), act.data.events.first { it.id == "e02" }.weekdays)
    }

    class RecordingParent(context: Context) : FrameLayout(context) {
        val disallow = ArrayList<Boolean>()
        override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            disallow.add(disallowIntercept)
            super.requestDisallowInterceptTouchEvent(disallowIntercept)
        }
    }
}
