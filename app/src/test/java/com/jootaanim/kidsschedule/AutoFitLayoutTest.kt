package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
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
 * v1.0.8 — 글씨 자동 맞춤(3) 화면 검증 + 배너 표시/숨김 상태 비겹침 검증.
 *  - 오늘 탭(넓은 칸) 글씨가 수~금 탭(좁은 칸)보다 시원하게 크다
 *  - 모든 탭(오늘·수~금·전체)에서 블록 안쪽 폭·높이를 넘는 글자가 없다
 *  - 배너 슬롯이 GONE 이든 VISIBLE 이든 본문·배너·탭바가 겹치지 않고 그리드가 칸 안에 그대로 들어간다
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AutoFitLayoutTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val density = 3f

    @Before
    fun setUp() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일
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

    private fun paint(sp: Float, bold: Boolean): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp * density
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** 그리드의 모든 블록이 글씨 자동 맞춤 결과대로 안쪽 경계 안에 들어가는지 단언하고 최대 제목 크기를 돌려준다. */
    private fun assertBlocksFit(act: MainActivity, g: TimetableGridView, label: String): Float {
        val blocks = g.blocks(g.width.toFloat())
        assertTrue("$label 블록 있음", blocks.isNotEmpty())
        var maxTitleSp = 0f
        for (b in blocks) {
            if (g.isCompactWeek) {
                val l = g.compactLayoutFor(b)
                val innerW = b.rect.width() - 0.5f * density
                val innerH = b.rect.height() - 0.5f * density
                assertTrue("$label '${b.event.title}' compact 높이 ${l.heightPx(density)} <= $innerH", l.heightPx(density) <= innerH + 0.5f)
                for (line in l.titleLines) {
                    assertTrue("$label '${b.event.title}' compact 폭", paint(l.titleSp, true).measureText(line) <= innerW + 1.5f)
                }
                if (l.titleSp > maxTitleSp) maxTitleSp = l.titleSp
            } else {
                val l = g.fittedLayoutFor(b)
                val innerW = b.rect.width() - 4f * density
                val innerH = b.rect.height() - 2f * density
                assertTrue("$label '${b.event.title}' 제목 있음", l.titleLines.isNotEmpty())
                assertTrue("$label '${b.event.title}' 높이 ${l.heightPx(density)} <= $innerH", l.heightPx(density) <= innerH + 0.5f)
                assertTrue("$label '${b.event.title}' 크기 범위 ${l.titleSp}", l.titleSp in BlockAutoFit.MIN_TITLE_SP - 0.01f..BlockAutoFit.MAX_TITLE_SP + 0.01f)
                for (line in l.titleLines) {
                    assertTrue("$label '${b.event.title}' 제목 폭: '$line' @${l.titleSp}", paint(l.titleSp, true).measureText(line) <= innerW + 1.5f)
                }
                for (line in l.timeLines) {
                    assertTrue("$label '${b.event.title}' 시간 폭", paint(l.timeSp, false).measureText(line) <= innerW + 1.5f)
                }
                for (line in l.subLines) {
                    assertTrue("$label '${b.event.title}' 승차/하차 폭", paint(l.subSp, false).measureText(line) <= innerW + 1.5f)
                }
                if (l.titleSp > maxTitleSp) maxTitleSp = l.titleSp
            }
            // 블록 자체는 그리드·요일 칸 안에 있다
            assertTrue("$label 블록 왼쪽", b.rect.left >= 0f && b.rect.right <= g.width + 0.01f)
            assertTrue("$label 블록 아래", b.rect.bottom <= g.height + 0.01f)
        }
        return maxTitleSp
    }

    @Test
    fun todayWideBlocks_getBiggerTextThanWedFriNarrowBlocks_allFitInside() {
        // 수요일로 고정하고, 긴 제목의 일정을 하나 추가해 같은 일정을 넓은 ‘오늘’ 칸과 좁은 ‘수~금’ 칸에서 비교한다.
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 30, 15, 45) // 수요일
        val base = ScheduleStore(ctx).loadOrNull()!!
        val longEvent = ScheduleEvent(
            id = "e_long", childId = "c2", categoryId = "study",
            title = "수요일 종합 예체능 교실 정규반",
            weekdays = setOf(3), startMin = 19 * 60 + 30, endMin = 21 * 60,
        )
        ScheduleStore(ctx).save(ScheduleMutations.upsertEvent(base, longEvent))

        val act = launch()
        // 수요일이므로 기본 탭은 수~금
        assertEquals(MainActivity.SEG_WED_FRI, act.segment)

        clickTag(act, "seg_0") // 오늘 — 하루 2아이(넓은 칸)
        layoutAt(act)
        assertBlocksFit(act, act.grids[0], "오늘")
        val todayGrid = act.grids[0]
        val wideBlock = todayGrid.blocks(todayGrid.width.toFloat()).first { it.event.id == "e_long" }
        val wideSp = todayGrid.fittedLayoutFor(wideBlock).titleSp
        assertTrue("오늘 넓은 칸 긴 제목 15sp 이상: $wideSp", wideSp >= 15f)

        clickTag(act, "seg_2") // 수~금 — 3요일(좁은 칸)
        layoutAt(act)
        assertBlocksFit(act, act.grids[0], "수~금")
        val wedGrid = act.grids[0]
        val narrowBlock = wedGrid.blocks(wedGrid.width.toFloat()).first { it.event.id == "e_long" }
        val narrowSp = wedGrid.fittedLayoutFor(narrowBlock).titleSp
        assertTrue(
            "긴 제목은 넓은 오늘 칸 글씨가 좁은 수~금 칸보다 크다: today=$wideSp narrow=$narrowSp",
            wideSp > narrowSp,
        )
        assertTrue("좁은 칸도 하한 5.5sp 이상: $narrowSp", narrowSp >= BlockAutoFit.MIN_TITLE_SP)

        clickTag(act, "seg_4") // 전체 — 7요일 컴팩트
        layoutAt(act)
        assertBlocksFit(act, act.grids[0], "전체")
    }

    @Test
    fun bannerVisibleOrHidden_neverOverlapsContent_andGridTextStillFits() {
        val act = launch()
        clickTag(act, "seg_0")
        layoutAt(act)
        val decor = act.window.decorView
        val pageHost = findTag(decor, "page_host")!!
        val bannerSlot = findTag(decor, "banner_slot")!!
        val tabBar = findTag(decor, "tab_bar")!!

        // 배너 숨김(GONE) 상태
        assertEquals(View.GONE, bannerSlot.visibility)
        val hiddenHostH = pageHost.height
        val gHidden = act.grids[0]
        assertBlocksFit(act, gHidden, "배너 숨김")
        val groupsHidden = gHidden.dayGroups(gHidden.width.toFloat())

        // 배너 표시 상태(로드 성공 시 슬롯 VISIBLE + 광고 뷰 높이)
        bannerSlot.visibility = View.VISIBLE
        val adContainer = findTag(decor, "banner_ad_container") as FrameLayout
        adContainer.addView(View(act), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (56 * density).toInt()))
        layoutAt(act)

        assertTrue("배너가 뜨면 본문 높이가 줄어든다: $hiddenHostH → ${pageHost.height}", pageHost.height < hiddenHostH)
        val hostB = boundsIn(decor, pageHost)
        val bannerB = boundsIn(decor, bannerSlot)
        val tabB = boundsIn(decor, tabBar)
        assertTrue("본문 아래 ≤ 배너 위: $hostB / $bannerB", hostB.bottom <= bannerB.top + 1)
        assertTrue("배너 아래 ≤ 탭바 위: $bannerB / $tabB", bannerB.bottom <= tabB.top + 1)
        assertTrue("탭바가 화면 안", tabB.bottom <= decor.height + 1)

        // 그리드 폭·칸 구조는 그대로, 글씨도 여전히 칸 안에 들어간다
        val gShown = act.grids[0]
        assertEquals(gHidden.width, gShown.width)
        assertEquals(groupsHidden.map { it.left to it.right }, gShown.dayGroups(gShown.width.toFloat()).map { it.left to it.right })
        assertBlocksFit(act, gShown, "배너 표시")
        // 스크롤 본문(그리드+범례+힌트)은 배너·탭바에 가리지 않고 스크롤로 모두 닿는다
        val scroll = act.pageScroll
        assertNotNull(scroll)
        assertTrue("스크롤 본문 높이 > 뷰포트(스크롤 가능)", scroll!!.getChildAt(0).height >= scroll.height)
        assertTrue("본문 뷰포트 높이 > 0", pageHost.height > 0)
    }
}
