package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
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
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * v1.0.6 — 설정 ‘토·일 표시’ 스위치(기본 ON)와 토·일 숨김 동작 검증.
 *  - 기본값: ON → 상단 5탭(오늘·월·화·수~금·토·일·전체), 전체 7요일
 *  - OFF: 상단 4탭(오늘·월·화·수~금·전체), 전체는 월~금 5요일만 컴팩트 카드에 꽉 차게
 *  - 토·일 탭을 보던 중 OFF 로 바꾸면 ‘오늘’ 탭으로 안전 이동
 *  - 실제 오늘이 토요일/일요일이어도 크래시 없이 정상 동작
 *  - 설정값은 SharedPreferences 에 영구 저장(재실행 후에도 유지), 다시 켜면 원복
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeekendVisibilityTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val now = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45
    private val mon = LocalDate.of(2026, 12, 28)
    private val density get() = 3f

    private val weekends
        get() = listOf(
            LocalDate.parse("2027-01-02"), // 토
            LocalDate.parse("2027-01-03"), // 일
        )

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

    // ───────────── 도우미 ─────────────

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

    private fun requireTag(act: MainActivity, tag: String): View =
        findTag(act.window.decorView, tag) ?: error("뷰를 찾을 수 없음: $tag")

    private fun clickTag(act: MainActivity, tag: String) {
        val v = requireTag(act, tag)
        v.performClick()
        idle()
    }

    private fun textOf(act: MainActivity, tag: String): String =
        (requireTag(act, tag) as TextView).text.toString()

    private fun switchOf(act: MainActivity): CompoundButton =
        requireTag(act, "switch_show_weekend") as CompoundButton

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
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

    // ───────────── 기본값 ON ─────────────

    @Test
    fun default_isWeekendShown_fiveTabs_allSevenDays_switchOn() {
        val act = launch()
        assertTrue("기본값 토·일 표시 ON", act.showWeekend)
        assertEquals(
            listOf(MainActivity.SEG_TODAY, MainActivity.SEG_MON_TUE, MainActivity.SEG_WED_FRI, MainActivity.SEG_SAT_SUN, MainActivity.SEG_ALL),
            act.visibleSegments(),
        )
        assertEquals(listOf("오늘", "월·화", "수~금", "토·일", "전체"), (0..4).map { textOf(act, "seg_$it") })

        // 전체 탭은 월~일 7요일
        clickTag(act, "seg_4")
        assertEquals((0..6).map { mon.plusDays(it.toLong()) }, act.grids[0].days)

        // 설정 화면: 토·일 표시 스위치가 기본 ON
        clickTag(act, "tab_settings")
        layoutAt(act)
        val sw = switchOf(act)
        assertTrue("스위치 기본 ON", sw.isChecked)
        assertEquals("토·일 표시", textOf(act, "show_weekend_label"))
        assertNotNull(requireTag(act, "settings_weekend_card"))
        val hint = textOf(act, "show_weekend_hint")
        assertTrue("보조 문구에 토·일 안내: $hint", hint.contains("토·일"))
        assertTrue("보조 문구에 전체 탭 안내: $hint", hint.contains("전체"))
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue("섹션 제목", texts.contains("주말 표시"))
        // 스위치가 화면(360×640dp) 안에 보인다 — 설정 맨 위에 ‘앱 공유하기·더 보기’ 카드가 생겨
        // 스위치가 첫 화면 아래에 있을 수 있으므로, 스크롤해서 뷰포트 안에 들어오는지 확인한다.
        val b = boundsIn(act.window.decorView, sw)
        assertTrue("스위치 폭/높이 > 0: $b", b.width() > 0 && b.height() > 0)
        assertTrue("스위치가 가로로 화면 안: $b", b.left >= 0 && b.right <= 1080)
        val scroll = act.pageScroll
        assertNotNull("스크롤 본문", scroll)
        val inContent = boundsIn(scroll!!, sw)
        if (inContent.top - scroll.scrollY < 0 || inContent.bottom - scroll.scrollY > scroll.height) {
            scroll.scrollTo(0, maxOf(0, inContent.top - 200))
            idle()
        }
        val topInView = inContent.top - scroll.scrollY
        val bottomInView = inContent.bottom - scroll.scrollY
        assertTrue(
            "스위치가 뷰포트 안: y=$topInView..$bottomInView (viewport=${scroll.height})",
            topInView >= 0 && bottomInView <= scroll.height,
        )
        // 스위치가 켜져 있는 상태에서는 저장소에 명시값이 없어도 기본 ON
        assertTrue("저장소 기본값 ON", ScheduleStore(ctx).showWeekend)
    }

    // ───────────── OFF 동작 ─────────────

    @Test
    fun switchOff_hidesSatSunTab_allShowsMonToFriFiveDays_andPersists() {
        val act = launch()
        clickTag(act, "tab_settings")
        layoutAt(act)
        switchOf(act).performClick()
        idle()

        assertFalse("스위치 OFF → showWeekend=false", act.showWeekend)
        assertFalse("저장소에 OFF 영구 저장", ScheduleStore(ctx).showWeekend)
        assertEquals("토·일을 숨겼어요", ShadowToast.getTextOfLatestToast())
        // 다시 그려진 설정 화면의 스위치도 OFF
        layoutAt(act)
        assertFalse("스위치 OFF 상태 유지", switchOf(act).isChecked)

        // 시간표 탭: 상단 4탭(오늘 | 월·화 | 수~금 | 전체)
        clickTag(act, "tab_schedule")
        assertNull("토·일 탭 없음", findTag(act.window.decorView, "seg_3"))
        assertEquals(
            listOf(MainActivity.SEG_TODAY, MainActivity.SEG_MON_TUE, MainActivity.SEG_WED_FRI, MainActivity.SEG_ALL),
            act.visibleSegments(),
        )
        assertEquals(listOf("오늘", "월·화", "수~금", "전체"), listOf(0, 1, 2, 4).map { textOf(act, "seg_$it") })

        // 4탭이 360dp 폰 폭에 한 줄·균등 배치로 꽉 찬다
        layoutAt(act)
        val decor = act.window.decorView
        val tabs = listOf(0, 1, 2, 4).map { requireNotNull(findTag(decor, "seg_$it")) as TextView }
        val bounds = tabs.map { boundsIn(decor, it) }
        assertTrue("4탭 한 줄: ${bounds.map { it.top }}", bounds.all { it.top == bounds[0].top })
        assertTrue("4탭 한 줄: ${bounds.map { it.bottom }}", bounds.all { it.bottom == bounds[0].bottom })
        assertEquals("첫 탭 왼쪽 14dp", (14 * density).toInt(), bounds.first().left)
        assertEquals("마지막 탭 오른쪽 14dp", 1080 - (14 * density).toInt(), bounds.last().right)
        val widths = bounds.map { it.width() }
        assertTrue("4탭 균등 폭: $widths", widths.all { abs(it - widths[0]) <= 1 })
        for (i in 0 until 3) {
            val gap = bounds[i + 1].left - bounds[i].right
            assertTrue("탭 사이 간격 3dp 근처: $gap", gap in (3 * density).toInt() - 1..(3 * density).toInt() + 1)
        }
        for (i in tabs.indices) assertPillTextFits(tabs[i], tabs[i].text.toString(), "ko")

        // 전체 탭: 월~금 5요일만 꽉 차게 (토·일 컬럼 없음) + 기존 컴팩트 자동 축소 모드 유지
        clickTag(act, "seg_4")
        assertEquals(1, act.grids.size)
        val g = act.grids[0]
        val weekdays = (0..4).map { mon.plusDays(it.toLong()) }
        assertEquals("월~금 5요일만", weekdays, g.days)
        assertTrue("토·일 없음", g.days.none { it in weekends })
        assertTrue("5요일 컴팩트 모드(자동 글씨 축소 유지)", g.isCompactWeek)
        assertEquals("gridDayGroups 도 5요일", listOf(weekdays), act.gridDayGroups())
        layoutAt(act)
        val w = g.width.toFloat()
        val groups = g.dayGroups(w)
        assertEquals(5, groups.size)
        assertEquals("거터 24dp", 24 * density, g.gutterWidthPx, 0.01f)
        assertEquals("그리드가 화면 - 좌우 14dp", 1080 - 2 * (14 * density).toInt(), g.width)
        val colWidths = groups.map { it.right - it.left }
        assertTrue("5요일 균등 폭: $colWidths", colWidths.all { abs(it - colWidths[0]) < 0.01f })
        assertEquals("첫 칸은 거터 오른쪽에서 시작", g.gutterWidthPx, groups[0].left, 0.01f)
        assertEquals("마지막 금요일 칸이 그리드 오른쪽 끝까지", w, groups[4].right, 0.01f)
        assertEquals("월~금 순서", listOf(1, 2, 3, 4, 5), groups.map { it.date.dayOfWeek.value })
        // 5열이면 7열(컴팩트, 44dp)보다 칸이 넓다 — 360dp에서 한 칸 60dp 이상(약 61.6dp)
        assertTrue("칸 폭 충분: ${colWidths[0] / density}dp", colWidths[0] / density >= 60f)

        // 블록: 토요일 태권도(주말 일정)는 5요일 카드에 그려지지 않는다
        val blocks = g.blocks(w)
        assertTrue("블록 있음", blocks.isNotEmpty())
        assertTrue("모든 블록이 월~금 칸: ${blocks.map { it.dayIndex }.distinct()}", blocks.all { it.dayIndex in 0..4 })
        assertFalse("토요일 태권도 블록 없음", blocks.any { it.event.id == "e20" })
        // 렌더해도 크래시 없이 카드 전체가 그려진다
        val bmp = renderGrid(g)
        assertEquals(g.width, bmp.width)
        assertNotNull(g.contentDescription)
        assertTrue("접근성 설명에 토·일 없음", !g.contentDescription.toString().contains("토요일"))

        // 앱을 다시 열어도 OFF 유지 (영구 저장)
        val again = launch()
        assertFalse("재실행 후에도 OFF", again.showWeekend)
        assertNull(findTag(again.window.decorView, "seg_3"))
        assertEquals(listOf("오늘", "월·화", "수~금", "전체"), listOf(0, 1, 2, 4).map { textOf(again, "seg_$it") })
        clickTag(again, "seg_4")
        assertEquals(listOf(weekdays), again.gridDayGroups())
    }

    @Test
    fun switchOffWhileSatSunTabSelected_movesToTodaySafely() {
        val act = launch()
        clickTag(act, "seg_3")
        assertEquals(MainActivity.SEG_SAT_SUN, act.segment)
        assertEquals(weekends, act.grids[0].days)

        clickTag(act, "tab_settings")
        layoutAt(act)
        switchOf(act).performClick()
        idle()

        assertEquals("토·일 탭 선택 중 OFF → 오늘 탭으로 이동", MainActivity.SEG_TODAY, act.segment)
        // 숨겨진 토·일 탭을 직접 선택하려 해도 무시된다
        act.selectSegment(MainActivity.SEG_SAT_SUN)
        idle()
        assertEquals("숨긴 토·일 탭 선택 무시", MainActivity.SEG_TODAY, act.segment)

        clickTag(act, "tab_schedule")
        assertEquals(1, act.grids.size)
        assertEquals("오늘(월) 날짜 그대로 표시", listOf(mon), act.grids[0].days)
        assertNull(findTag(act.window.decorView, "seg_3"))
        layoutAt(act)
        assertNotNull("오늘 빨간 줄", act.grids[0].nowLineGeometry())
    }

    @Test
    fun todayIsSaturday_weekendOff_todayTabStillShowsSaturday_andAllShowsWeekdaysOnly() {
        // 2027-01-02 토요일 15:45 — 실제 오늘이 토요일인데 토·일 표시를 꺼 둔 상태
        AppClock.overrideNow = LocalDateTime.of(2027, 1, 2, 15, 45)
        ScheduleStore(ctx).showWeekend = false

        val act = launch()
        assertFalse(act.showWeekend)
        assertNull("토·일 탭 없음", findTag(act.window.decorView, "seg_3"))
        // 오늘 탭: 토요일이어도 크래시 없이 오늘(토)을 그대로 보여 준다
        assertEquals(MainActivity.SEG_TODAY, act.segment)
        assertEquals(listOf(LocalDate.parse("2027-01-02")), act.grids[0].days)
        layoutAt(act)
        val todayGrid = act.grids[0]
        assertTrue("오늘 칸은 토요일", todayGrid.dayGroups(todayGrid.width.toFloat()).single().isToday)
        assertNotNull("오늘 탭 빨간 현재 시간 줄", todayGrid.nowLineGeometry())
        assertNotNull(renderGrid(todayGrid))

        // 전체 탭: 월~금 5요일만, 오늘(토)이 없으므로 빨간 줄 없음
        clickTag(act, "seg_4")
        val g = act.grids[0]
        assertEquals((0..4).map { LocalDate.parse("2026-12-28").plusDays(it.toLong()) }, g.days)
        assertTrue("토·일 컬럼 없음", g.days.none { it.dayOfWeek.value >= 6 })
        layoutAt(act)
        assertTrue("5요일 모두 오늘이 아님", g.dayGroups(g.width.toFloat()).none { it.isToday })
        assertNull("전체 탭에 빨간 줄 없음", g.nowLineGeometry())
        assertNotNull(renderGrid(g))

        // 월·화 / 수~금 탭도 정상
        clickTag(act, "seg_1")
        assertEquals(listOf(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-29")), act.grids[0].days)
        clickTag(act, "seg_2")
        assertEquals(3, act.grids[0].days.size)
        assertNull(act.grids[0].nowLineGeometry())

        // 주 이동도 정상 — 다음 주 전체는 1/4~1/8(월~금)
        clickTag(act, "seg_4")
        clickTag(act, "btn_next_week")
        assertEquals(
            listOf(
                LocalDate.parse("2027-01-04"), LocalDate.parse("2027-01-05"), LocalDate.parse("2027-01-06"),
                LocalDate.parse("2027-01-07"), LocalDate.parse("2027-01-08"),
            ),
            act.grids[0].days,
        )
        // ‘오늘’ 탭을 누르면 이번 주 토요일(1/2)로 돌아온다
        clickTag(act, "seg_0")
        assertEquals(listOf(LocalDate.parse("2027-01-02")), act.grids[0].days)
    }

    // ───────────── 다시 ON ─────────────

    @Test
    fun switchOnAgain_restoresFiveTabsAndSevenDayView() {
        ScheduleStore(ctx).showWeekend = false
        val act = launch()
        assertNull(findTag(act.window.decorView, "seg_3"))

        clickTag(act, "tab_settings")
        layoutAt(act)
        val sw = switchOf(act)
        assertFalse(sw.isChecked)
        sw.performClick()
        idle()
        assertTrue(act.showWeekend)
        assertTrue("저장소에 ON 저장", ScheduleStore(ctx).showWeekend)
        assertEquals("토·일을 표시해요", ShadowToast.getTextOfLatestToast())

        clickTag(act, "tab_schedule")
        assertEquals(listOf("오늘", "월·화", "수~금", "토·일", "전체"), (0..4).map { textOf(act, "seg_$it") })
        clickTag(act, "seg_3")
        assertEquals(weekends, act.grids[0].days)
        clickTag(act, "seg_4")
        assertEquals((0..6).map { mon.plusDays(it.toLong()) }, act.grids[0].days)
        assertTrue(act.grids[0].isCompactWeek)
    }

    // ───────────── 10개 언어 · 360dp 4탭 배치 ─────────────

    @Test
    fun weekendOff_fourTabs_allTenLocales_singleLineAndFitAt360dp() {
        val expected = mapOf(
            "ko" to listOf("오늘", "월·화", "수~금", "전체"),
            "en" to listOf("Today", "Mon·Tue", "Wed–Fri", "All"),
            "ja" to listOf("今日", "月・火", "水〜金", "全体"),
            "zh-TW" to listOf("今天", "週一·週二", "週三~週五", "全部"),
            "es" to listOf("Hoy", "Lun·Mar", "Mié–Vie", "Todo"),
            "pt-BR" to listOf("Hoje", "Seg·Ter", "Qua–Sex", "Tudo"),
            "de" to listOf("Heute", "Mo·Di", "Mi–Fr", "Alle"),
            "fr" to listOf("Aujourd’hui", "Lun·Mar", "Mer–Ven", "Tout"),
            "id" to listOf("Hari ini", "Sen·Sel", "Rab–Jum", "Semua"),
            "vi" to listOf("Hôm nay", "T2·T3", "T4–T6", "Tất cả"),
        )
        for ((tag, labels) in expected) {
            ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(ScheduleStore.KEY_LANGUAGE, tag)
                .putBoolean(ScheduleStore.KEY_SHOW_WEEKEND, false)
                .commit()
            val act = launch()
            layoutAt(act)
            val decor = act.window.decorView
            assertNull("$tag 토·일 탭 없음", findTag(decor, "seg_3"))
            val tabs = listOf(0, 1, 2, 4).map { requireNotNull(findTag(decor, "seg_$it")) as TextView }
            assertEquals("$tag 탭 라벨", labels, tabs.map { it.text.toString() })
            val bounds = tabs.map { boundsIn(decor, it) }
            assertTrue("$tag 한 줄: ${bounds.map { it.top }}", bounds.all { it.top == bounds[0].top })
            assertTrue("$tag 한 줄: ${bounds.map { it.bottom }}", bounds.all { it.bottom == bounds[0].bottom })
            assertTrue("$tag 화면 안", bounds.first().left >= 0 && bounds.last().right <= 1080)
            for (i in tabs.indices) assertPillTextFits(tabs[i], tabs[i].text.toString(), tag)

            // 설정 스위치 라벨·보조 문구도 모든 언어에서 번역돼 있다
            clickTag(act, "tab_settings")
            assertTrue("$tag show_weekend_label", textOf(act, "show_weekend_label").isNotBlank())
            assertTrue("$tag show_weekend_hint", textOf(act, "show_weekend_hint").isNotBlank())
            assertFalse("$tag 스위치 OFF", switchOf(act).isChecked)
        }
    }

    @Test
    fun weekendStrings_translatedInAllTenLocales() {
        val ko = localized("ko")
        for (tag in listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")) {
            val c = localized(tag)
            for (id in listOf(
                R.string.section_weekend,
                R.string.show_weekend_label,
                R.string.show_weekend_hint,
                R.string.toast_weekend_hidden,
                R.string.toast_weekend_shown,
            )) {
                val v = c.getString(id)
                assertTrue("non-blank $tag/$id", v.isNotBlank())
                if (tag != "ko") {
                    assertFalse("translated $tag/$id: $v", v == ko.getString(id))
                }
            }
        }
        assertEquals("토·일 표시", ko.getString(R.string.show_weekend_label))
        assertEquals("끄면 상단 토·일 탭과 전체 탭에서 토·일이 숨겨집니다.", ko.getString(R.string.show_weekend_hint))
        assertEquals("Show Sat·Sun", localized("en").getString(R.string.show_weekend_label))
    }

    private fun localized(tag: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(java.util.Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    @Test
    fun weekdayDates_helper_returnsMondayToFriday() {
        assertEquals(
            listOf(
                LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-29"), LocalDate.parse("2026-12-30"),
                LocalDate.parse("2026-12-31"), LocalDate.parse("2027-01-01"),
            ),
            ScheduleLogic.weekdayDates(mon),
        )
        assertEquals(7, ScheduleLogic.weekDates(mon).size)
    }
}
