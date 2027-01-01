package com.jootaanim.kidsschedule

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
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
import org.junit.Assert.assertFalse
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
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * v1.0.8 — ⑥ 홈 화면 위젯(AppWidgetProvider · RemoteViews) 검증.
 *  - RemoteViews inflate·데이터 바인딩(제목·날짜·아이 이름·개수·일정 줄·색상 바·빈 안내·더보기)
 *  - 지난 일정 흐리게, 빈 날 안내, 높이별 최대 줄 수
 *  - 카테고리 색 변경·앱 데이터 저장 시 위젯 즉시 갱신
 *  - 4×2 미리보기 PNG 캡처
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val mon = LocalDate.of(2026, 12, 28)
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

    private fun inflate(rv: android.widget.RemoteViews, wPx: Int = 1080, hPx: Int = 0): View {
        val root = rv.apply(ctx, FrameLayout(ctx))
        val ws = View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY)
        val hs = if (hPx > 0) View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY)
        else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        root.measure(ws, hs)
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        idle()
        return root
    }

    private fun build(
        data: KidsScheduleData = ScheduleStore(ctx).loadOrNull()!!,
        today: LocalDate = mon,
        nowMin: Int = 15 * 60 + 45,
        minHeightDp: Int = 0,
    ): android.widget.RemoteViews = ScheduleWidgetProvider.buildRemoteViews(
        localized = MainActivity.wrapLanguage(ctx),
        baseContext = ctx,
        data = data,
        today = today,
        nowMinutes = nowMin,
        minHeightDp = minHeightDp,
        widgetId = 7,
    )

    private fun rowTitles(root: View): List<String> {
        val rows = root.findViewById<LinearLayout>(R.id.widget_rows)
        val out = ArrayList<String>()
        for (i in 0 until rows.childCount) {
            out.add(rows.getChildAt(i).findViewById<TextView>(R.id.row_title).text.toString())
        }
        return out
    }

    private fun rowView(root: View, i: Int): View =
        root.findViewById<LinearLayout>(R.id.widget_rows).getChildAt(i)

    // ───────────── 데이터 바인딩 ─────────────

    @Test
    fun widget_showsTodayDate_childrenCount_rowsWithTimeAndColorBar() {
        val root = inflate(build())

        // 제목: 오늘의 시간표 + 날짜(월) — 2026-12-28 월요일
        val title = root.findViewById<TextView>(R.id.widget_title).text.toString()
        assertTrue("제목: $title", title.contains("오늘의 시간표"))
        assertTrue("날짜: $title", title.contains("12/28"))
        assertTrue("요일: $title", title.contains("월"))
        // 부제: 아이 이름(첫째·둘째) + 오늘 6개
        val sub = root.findViewById<TextView>(R.id.widget_subtitle).text.toString()
        assertTrue("아이 이름: $sub", sub.contains("첫째") && sub.contains("둘째"))
        assertTrue("개수: $sub", sub.contains("오늘 6개"))

        // 기본(높이 미지정) 최대 5줄 + 외 1개
        assertEquals(listOf("학교", "학교", "학교 방과후", "수학학원", "화상영어"), rowTitles(root))
        val more = root.findViewById<TextView>(R.id.widget_more)
        assertEquals(View.VISIBLE, more.visibility)
        assertEquals("외 1개", more.text.toString())
        assertEquals(View.GONE, root.findViewById<TextView>(R.id.widget_empty).visibility)

        // 첫 줄: 시간·아이 이름, 카테고리 색상 바(school line)
        val first = rowView(root, 0)
        val detail = first.findViewById<TextView>(R.id.row_detail).text.toString()
        assertTrue("시간: $detail", detail.contains("1:00~1:50"))
        assertTrue("아이: $detail", detail.contains("첫째"))
        val bar = first.findViewById<View>(R.id.row_bar)
        assertEquals(ctx.col(R.color.cat_school_line), (bar.background as ColorDrawable).color)

        // 지난 일정(13:00~13:50, now 15:45)은 흐린 색, 남은 일정(화상영어 16:00~16:30)은 진한 색
        assertEquals(ctx.col(R.color.text_muted), (first.findViewById<TextView>(R.id.row_title)).currentTextColor)
        val upcoming = rowView(root, 4)
        assertEquals("화상영어", upcoming.findViewById<TextView>(R.id.row_title).text.toString())
        assertEquals(ctx.col(R.color.text_primary), (upcoming.findViewById<TextView>(R.id.row_title)).currentTextColor)
    }

    @Test
    fun widget_respectsHeightRows_andMemoShown() {
        // 4x2 정도의 낮은 높이 → 2줄만
        val short = inflate(build(minHeightDp = 110))
        assertEquals(2, rowTitles(short).size)
        assertEquals(View.VISIBLE, short.findViewById<TextView>(R.id.widget_more).visibility)
        assertEquals("외 4개", short.findViewById<TextView>(R.id.widget_more).text.toString())

        // 넉넉한 높이 → 6줄 전부(외 N개 숨김)
        val tall = inflate(build(minHeightDp = 320))
        assertEquals(6, rowTitles(tall).size)
        assertEquals(View.GONE, tall.findViewById<TextView>(R.id.widget_more).visibility)

        // 메모가 있는 일정은 상세 줄에 메모까지
        var data = ScheduleStore(ctx).loadOrNull()!!
        data = data.copy(events = data.events.map { if (it.id == "e03") it.copy(memo = "물통 챙기기") else it })
        val withMemo = inflate(build(data = data))
        val row = withMemo.findViewById<LinearLayout>(R.id.widget_rows).getChildAt(4)
        val detail = row.findViewById<TextView>(R.id.row_detail).text.toString()
        assertTrue("메모 표시: $detail", detail.contains("물통 챙기기"))
        assertTrue(detail.contains("4:00~4:30"))
    }

    @Test
    fun widget_emptyDay_showsEmptyMessage() {
        // 2027-01-03 일요일 — 샘플에 일정 없음
        val root = inflate(build(today = LocalDate.of(2027, 1, 3), nowMin = 10 * 60))
        assertEquals(0, root.findViewById<LinearLayout>(R.id.widget_rows).childCount)
        val empty = root.findViewById<TextView>(R.id.widget_empty)
        assertEquals(View.VISIBLE, empty.visibility)
        assertEquals("오늘은 일정이 없어요", empty.text.toString())
        assertEquals(View.GONE, root.findViewById<TextView>(R.id.widget_more).visibility)
        assertTrue(root.findViewById<TextView>(R.id.widget_subtitle).text.toString().contains("오늘 0개"))
    }

    @Test
    fun widget_reflectsCategoryColorChange() {
        val data = ScheduleMutations.setCategoryColor(ScheduleStore(ctx).loadOrNull()!!, "study", "rose")
        val root = inflate(build(data = data))
        // 4번째 줄(e02 수학학원, study) 색상 바가 로즈 라인 색
        val mathRow = rowView(root, 3)
        assertEquals("수학학원", mathRow.findViewById<TextView>(R.id.row_title).text.toString())
        val bar = mathRow.findViewById<View>(R.id.row_bar)
        assertEquals(ctx.col(R.color.cat_rose_line), (bar.background as ColorDrawable).color)
    }

    @Test
    fun widget_localizedAcrossTenLocales() {
        val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
        for (tag in locales) {
            val config = android.content.res.Configuration(ctx.resources.configuration)
            config.setLocale(java.util.Locale.forLanguageTag(tag))
            val loc = ctx.createConfigurationContext(config)
            val rv = ScheduleWidgetProvider.buildRemoteViews(loc, ctx, SampleData.build(loc), mon, 15 * 60 + 45)
            val root = inflate(rv)
            val title = root.findViewById<TextView>(R.id.widget_title).text.toString()
            assertTrue("$tag title", title.contains(loc.getString(R.string.widget_title)))
            val sub = root.findViewById<TextView>(R.id.widget_subtitle).text.toString()
            assertTrue("$tag count", sub.contains(loc.getString(R.string.widget_count, 6)))
            assertEquals(loc.getString(R.string.widget_refresh), root.findViewById<View>(R.id.widget_refresh).contentDescription)
        }
    }

    // ───────────── 앱 데이터 변경 → 위젯 즉시 갱신 ─────────────

    @Test
    fun saveData_updatesWidgetImmediately() {
        val mgr = AppWidgetManager.getInstance(ctx)
        val shadowMgr = shadowOf(mgr)
        val widgetId = shadowMgr.createWidget(ScheduleWidgetProvider::class.java, R.layout.widget_schedule)
        ScheduleWidgetProvider.updateAll(ctx)
        var widgetView = shadowMgr.getViewFor(widgetId)
        assertNotNull("위젯 뷰 생성", widgetView)

        fun widgetTexts(): String {
            widgetView = shadowMgr.getViewFor(widgetId)
            val out = StringBuilder()
            fun walk(v: View) {
                if (v is TextView) out.append(v.text).append(" | ")
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
            walk(widgetView)
            return out.toString()
        }
        assertTrue(widgetTexts().contains("오늘의 시간표"))

        // 앱에서 카테고리 색상 변경 → 위젯의 색상 바 즉시 갱신
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        val act = controller.get()
        act.saveData(ScheduleMutations.setCategoryColor(act.data, "study", "violet"))
        idle()
        widgetView = shadowMgr.getViewFor(widgetId)
        val rows = widgetView.findViewById<LinearLayout>(R.id.widget_rows)
        // e02 수학학원 줄의 색상 바가 바이올렛 라인 색으로 바뀌었다
        var found = false
        for (i in 0 until rows.childCount) {
            val row = rows.getChildAt(i)
            if (row.findViewById<TextView>(R.id.row_title).text.toString() == "수학학원") {
                assertEquals(ctx.col(R.color.cat_violet_line), (row.findViewById<View>(R.id.row_bar).background as ColorDrawable).color)
                found = true
            }
        }
        assertTrue("수학학원 줄 있음", found)

        // 앱에서 일정 추가 → 위젯 개수·목록 즉시 갱신
        val added = ScheduleEvent(
            id = "e_new", childId = "c1", categoryId = "sport", title = "무용학원",
            weekdays = setOf(1), startMin = 19 * 60, endMin = 20 * 60,
        )
        act.saveData(ScheduleMutations.upsertEvent(act.data, added))
        idle()
        widgetView = shadowMgr.getViewFor(widgetId)
        assertTrue(widgetTexts().contains("무용학원") || widgetView.findViewById<TextView>(R.id.widget_more).visibility == View.VISIBLE)
        assertTrue(widgetView.findViewById<TextView>(R.id.widget_subtitle).text.toString().contains("오늘 7개"))
    }

    // ───────────── 미리보기 렌더(4×2 크기) ─────────────

    @Test
    fun renderWidgetPreviewPng() {
        val rv = build(minHeightDp = 300)
        val w = 1080 // 360dp × 3 (4×2 홈 화면 위젯 폭)
        val root = rv.apply(ctx, FrameLayout(ctx))
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val h = root.measuredHeight.coerceAtLeast(360)
        root.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(242, 244, 246))
        root.draw(c)

        val outDir: File = (System.getenv("SCREENSHOT_OUT_DIR")?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?: File("/workspace/downloads/kids-schedule-store-v1.0.8").takeIf { File("/workspace/downloads").isDirectory }
            ?: File("build/screenshots")).apply { mkdirs() }
        val file = File(outDir, "32_widget_preview.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue(file.length() > 5_000)
        println("WIDGET_PREVIEW ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
    }
}
