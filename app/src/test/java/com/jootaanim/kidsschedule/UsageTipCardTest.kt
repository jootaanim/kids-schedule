package com.jootaanim.kidsschedule

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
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
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * v1.0.11 — 시간표 화면 맨 아래 ‘사용 안내’가 흐린 작은 회색 글씨 대신
 * 소프트 블루 팁 카드(#EEF4FF 바탕 · #D6E4FF 선 · 12dp 둥근 모서리)로 눈에 띄게,
 * 한 줄에 한 동작씩 3줄(빈 칸 탭 → 일정 추가 / 블록 탭 → 수정 / 블록 길게 누르기 → 다른 시간·요일로 이동)로
 * 깔끔하게 정리됐는지 360dp·10개 언어로 검증한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsageTipCardTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val density get() = 3f
    private val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
    private val rowKeys = listOf("add", "edit", "move")

    @Before
    fun setUp() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45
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

    private fun requireTag(act: MainActivity, tag: String): View =
        findTag(act.window.decorView, tag) ?: error("뷰를 찾을 수 없음: $tag")

    private fun textOf(act: MainActivity, tag: String): String = (requireTag(act, tag) as TextView).text.toString()

    private fun boundsIn(root: View, child: View): android.graphics.Rect {
        var x = 0
        var y = 0
        var p: View? = child
        while (p != null && p !== root) {
            x += p.left
            y += p.top
            p = p.parent as? View
        }
        return android.graphics.Rect(x, y, x + child.width, y + child.height)
    }

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    // ───────────── 카드 모양·3줄 구성 ─────────────

    @Test
    fun tipCard_isSoftBlueCard_withThreeCleanActionRows() {
        val act = launch()
        layoutAt(act)
        val decor = act.window.decorView

        val card = requireTag(act, "schedule_hint")
        assertTrue("팁 카드는 세로 LinearLayout", card is LinearLayout && card.orientation == LinearLayout.VERTICAL)
        assertEquals("카드에 3줄(한 줄에 한 동작)", 3, (card as ViewGroup).childCount)

        // 소프트 블루 카드 배경 · 12dp 둥근 모서리
        val bg = card.background as? GradientDrawable
        assertNotNull("카드 GradientDrawable 배경", bg)
        assertEquals(Color.parseColor("#EEF4FF"), bg!!.color?.defaultColor)
        assertEquals("둥근 모서리 12dp", 12f * density, bg.cornerRadius, 1f)

        // 색상 리소스(라이트) — 선·라벨·본문
        assertEquals(Color.parseColor("#D6E4FF"), ctx.col(R.color.hint_card_stroke))
        assertEquals(Color.parseColor("#1E3A8A"), ctx.col(R.color.hint_label_text))
        assertEquals(Color.parseColor("#2A3B5F"), ctx.col(R.color.hint_value_text))
        assertEquals(Color.parseColor("#DCE8FF"), ctx.col(R.color.hint_label_bg))

        // 접근성용 요약(contentDescription)은 유지하고, 흐린 회색 한 줄 문장은 더 이상 화면에 그려지지 않는다
        assertEquals(
            "빈 칸을 눌러 일정 추가 · 블록을 눌러 수정 · 블록을 길게 눌러 다른 시간·요일로 이동",
            card.contentDescription,
        )
        val allTexts = ArrayList<String>()
        collectTexts(requireTag(act, "schedule_screen"), allTexts)
        assertFalse(
            "예전 흐린 한 줄 안내 문장이 화면 글자로 남아 있으면 안 된다",
            allTexts.any { it.startsWith("빈 칸을 눌러 일정 추가") },
        )

        // 3줄 정확한 문구 — 한 줄에 한 동작
        val expectedLabels = listOf("빈 칸 탭", "블록 탭", "블록 길게 누르기")
        val expectedValues = listOf("일정 추가", "수정", "다른 시간·요일로 이동")
        for ((i, key) in rowKeys.withIndex()) {
            val row = requireTag(act, "schedule_hint_row_$key") as LinearLayout
            assertEquals("행 방향 $key", LinearLayout.HORIZONTAL, row.orientation)
            val label = requireTag(act, "schedule_hint_label_$key") as TextView
            val value = requireTag(act, "schedule_hint_value_$key") as TextView
            assertEquals("라벨 $key", expectedLabels[i], label.text.toString())
            assertEquals("본문 $key", expectedValues[i], value.text.toString())
            assertEquals("라벨 색 $key", ctx.col(R.color.hint_label_text), label.currentTextColor)
            assertEquals("본문 색 $key", ctx.col(R.color.hint_value_text), value.currentTextColor)
            assertEquals("라벨 글씨 12sp $key", 12f, label.textSize / density, 0.3f)
            assertEquals("본문 글씨 12.5sp $key", 12.5f, value.textSize / density, 0.3f)
            val labelBg = label.background as? GradientDrawable
            assertNotNull("라벨 알약 배경 $key", labelBg)
            assertEquals("라벨 알약 색 $key", Color.parseColor("#DCE8FF"), labelBg!!.color?.defaultColor)

            // 라벨과 본문은 같은 줄에 나란히(세로 중심 일치), 줄 자체는 위에서 아래로 차례로 쌓인다
            val lb = boundsIn(decor, label)
            val vb = boundsIn(decor, value)
            assertTrue("$key 라벨이 본문 왼쪽: ${lb.left} < ${vb.left}", lb.left < vb.left)
            assertTrue("$key 같은 줄 세로 중심", abs((lb.top + lb.bottom) / 2 - (vb.top + vb.bottom) / 2) <= 3)
            assertTrue("$key 본문이 라벨 오른쪽 끝보다 뒤", vb.left >= lb.right)
            if (i > 0) {
                val prevRow = requireTag(act, "schedule_hint_row_${rowKeys[i - 1]}")
                val prev = boundsIn(decor, prevRow)
                val cur = boundsIn(decor, row)
                assertTrue("$key 줄이 이전 줄 아래: ${prev.bottom} < ${cur.top}", cur.top >= prev.bottom)
            }
            // 한 줄짜리 — 줄바꿈·말줄임 없음
            assertSingleLineFits(label, "ko/$key label")
            assertSingleLineFits(value, "ko/$key value")
        }
    }

    private fun assertSingleLineFits(tv: TextView, label: String) {
        val layout = tv.layout
        assertNotNull("text layout $label", layout)
        assertEquals("한 줄만 차지해야 한다 $label", 1, layout.lineCount)
        assertEquals("잘림(…) 없음 $label", 0, layout.getEllipsisCount(0))
        val contentW = tv.width - tv.paddingLeft - tv.paddingRight
        val lineW = layout.getLineWidth(0)
        assertTrue(
            "글자가 칸 안에 들어온다 $label: line=$lineW > content=$contentW (size=${tv.textSize})",
            lineW <= contentW + 1.5f,
        )
    }

    // ───────────── 10개 언어 · 360dp에서 고아 줄바꿈 0 ─────────────

    @Test
    fun tipCard_allTenLocales_threeSingleLinesFitAt360dp() {
        val expectedKo = mapOf(
            "add" to ("빈 칸 탭" to "일정 추가"),
            "edit" to ("블록 탭" to "수정"),
            "move" to ("블록 길게 누르기" to "다른 시간·요일로 이동"),
        )
        val expectedEn = mapOf(
            "add" to ("Tap empty slot" to "Add event"),
            "edit" to ("Tap block" to "Edit"),
            "move" to ("Hold block" to "Move to another time/day"),
        )
        var koTexts: List<String>? = null
        for (tag in locales) {
            ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(ScheduleStore.KEY_LANGUAGE, tag).commit()
            val act = launch()
            layoutAt(act)
            val decor = act.window.decorView
            val card = requireTag(act, "schedule_hint")
            val cb = boundsIn(decor, card)
            assertTrue("$tag 카드 왼쪽 화면 안: ${cb.left}", cb.left >= 0)
            assertTrue("$tag 카드 오른쪽 화면 안: ${cb.right}", cb.right <= 1080)
            val texts = ArrayList<String>()
            for (key in rowKeys) {
                val label = requireTag(act, "schedule_hint_label_$key") as TextView
                val value = requireTag(act, "schedule_hint_value_$key") as TextView
                assertTrue("$tag/$key 라벨 non-blank", label.text.isNotBlank())
                assertTrue("$tag/$key 본문 non-blank", value.text.isNotBlank())
                assertSingleLineFits(label, "$tag/$key label '${label.text}'")
                assertSingleLineFits(value, "$tag/$key value '${value.text}'")
                // 카드 안쪽 폭을 넘지 않는다(가로로 잘리지 않음)
                val vb = boundsIn(decor, value)
                assertTrue("$tag/$key 본문이 카드 안: ${vb.right} <= ${cb.right}", vb.right <= cb.right)
                texts.add(label.text.toString())
                texts.add(value.text.toString())
            }
            // 세 줄이 서로 다른 문구(중복 없음)이고, 줄바꿈 문자를 넣지 않는다
            assertTrue("$tag 줄바꿈 문자 없음: $texts", texts.none { it.contains("\n") })
            assertTrue("$tag 문구 중복 없음: $texts", texts.toSet().size == 6)
            if (tag == "ko") {
                for (key in rowKeys) {
                    val (l, v) = expectedKo.getValue(key)
                    assertEquals("ko/$key label", l, textOf(act, "schedule_hint_label_$key"))
                    assertEquals("ko/$key value", v, textOf(act, "schedule_hint_value_$key"))
                }
                koTexts = texts
            }
            if (tag == "en") {
                for (key in rowKeys) {
                    val (l, v) = expectedEn.getValue(key)
                    assertEquals("en/$key label", l, textOf(act, "schedule_hint_label_$key"))
                    assertEquals("en/$key value", v, textOf(act, "schedule_hint_value_$key"))
                }
            }
            if (tag != "ko") {
                assertFalse("$tag 번역됨(한국어와 다름)", texts == koTexts)
            }
        }
    }

    @Test
    fun tipStrings_translatedInAllTenLocales() {
        val ko = localized("ko")
        for (tag in locales) {
            val c = localized(tag)
            for (id in listOf(
                R.string.schedule_hint_add_label, R.string.schedule_hint_add_value,
                R.string.schedule_hint_edit_label, R.string.schedule_hint_edit_value,
                R.string.schedule_hint_move_label, R.string.schedule_hint_move_value,
            )) {
                val v = c.getString(id)
                assertTrue("non-blank $tag/$id", v.isNotBlank())
                assertFalse("줄바꿈 없음 $tag/$id", v.contains("\n"))
            }
            if (tag != "ko") {
                assertFalse(
                    "이동 안내가 번역됨 $tag",
                    c.getString(R.string.schedule_hint_move_label) == ko.getString(R.string.schedule_hint_move_label),
                )
            }
        }
    }

    private fun localized(tag: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration)
        config.setLocale(java.util.Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    // ───────────── 다크 모드 가독성 ─────────────

    private fun luminance(color: Int): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(Color.red(color)) + 0.7152 * channel(Color.green(color)) + 0.0722 * channel(Color.blue(color))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    @Test
    fun tipCard_darkMode_hasReadableContrast() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val nightConfig = Configuration(base.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        val night = base.createConfigurationContext(nightConfig)

        val nightBg = night.col(R.color.hint_card_bg)
        val nightLabel = night.col(R.color.hint_label_text)
        val nightValue = night.col(R.color.hint_value_text)
        assertEquals(Color.parseColor("#1A2942"), nightBg)
        assertEquals(Color.parseColor("#C7D8FF"), nightLabel)
        assertEquals(Color.parseColor("#D3DDF0"), nightValue)
        assertTrue("다크 라벨 대비 4.5 이상: ${contrast(nightLabel, nightBg)}", contrast(nightLabel, nightBg) >= 4.5)
        assertTrue("다크 본문 대비 4.5 이상: ${contrast(nightValue, nightBg)}", contrast(nightValue, nightBg) >= 4.5)

        // 라이트 모드도 같은 기준 이상
        val dayBg = base.col(R.color.hint_card_bg)
        val dayLabel = base.col(R.color.hint_label_text)
        val dayValue = base.col(R.color.hint_value_text)
        assertTrue("라이트 라벨 대비 4.5 이상: ${contrast(dayLabel, dayBg)}", contrast(dayLabel, dayBg) >= 4.5)
        assertTrue("라이트 본문 대비 4.5 이상: ${contrast(dayValue, dayBg)}", contrast(dayValue, dayBg) >= 4.5)
        assertTrue("밤/낮 배경이 다르다", nightBg != dayBg)
    }
}
