package com.jootaanim.kidsschedule

import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.ads.RequestConfiguration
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
import java.io.File
import java.time.LocalDateTime
import java.util.Locale

/**
 * v1.0.10 — 가이드 13번 · 15번 · 16번 검증.
 *  · 13번: MobileAds.initialize 직전 전역 RequestConfiguration —
 *          MAX_AD_CONTENT_RATING_G + TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE + TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE
 *  · 15번: 헤더 오른쪽 위 i(정보)·문의 버튼 없음
 *  · 16번: 설정의 불필요한 회색 설명 문구(앱 공유 · 더 보기, 아이 관리, 설정 헤더 부제 등) 제거
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
class Rule13To16Test {

    private val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")

    @Before
    fun setUp() {
        AppClock.overrideNow = LocalDateTime.of(2026, 12, 28, 15, 45)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AppClock.reset()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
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
        requireTag(act, tag).performClick()
        idle()
    }

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    private fun projectRoot(): File {
        val cwd = File("").absoluteFile
        return if (File(cwd, "app/src/main").isDirectory) cwd else cwd.parentFile
    }

    private fun localized(tag: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    // ───────────── 가이드 13번: 18세 이상 성인 광고 제외 + 아동 대상 설정 ─────────────

    @Test
    fun adRequestConfiguration_isGOnly_andChildDirected_andUnderAgeOfConsent() {
        val act = launch()
        val config = act.adRequestConfiguration()
        assertEquals(RequestConfiguration.MAX_AD_CONTENT_RATING_G, config.maxAdContentRating)
        assertEquals("G", config.maxAdContentRating)
        assertEquals(
            "아동 대상(어린이) 취급",
            RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE,
            config.tagForChildDirectedTreatment,
        )
        assertEquals(
            "동의 연령 미만(어린이) 설정",
            RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE,
            config.tagForUnderAgeOfConsent,
        )

        // MainActivity 소스에서 setRequestConfiguration 이 MobileAds.initialize 보다 먼저 호출된다.
        val src = File(projectRoot(), "app/src/main/java/com/jootaanim/kidsschedule/MainActivity.kt")
            .readText(Charsets.UTF_8)
        val setIdx = src.indexOf("MobileAds.setRequestConfiguration(")
        val initIdx = src.indexOf("MobileAds.initialize(")
        assertTrue("RequestConfiguration 호출이 있다", setIdx >= 0)
        assertTrue("MobileAds.initialize 호출이 있다", initIdx >= 0)
        assertTrue("setRequestConfiguration 이 initialize 직전에 호출된다", setIdx < initIdx)
        val between = src.substring(setIdx, initIdx)
        assertTrue("setRequestConfiguration → initialize 순서", between.contains("adRequestConfiguration()"))
        // 세 가지 제한이 모두 adRequestConfiguration 안에 있다
        val fnStart = src.indexOf("internal fun adRequestConfiguration()")
        assertTrue(fnStart >= 0)
        val fnBody = src.substring(fnStart, src.indexOf("private fun setupBanner()", fnStart))
        assertTrue(fnBody.contains("MAX_AD_CONTENT_RATING_G"))
        assertTrue(fnBody.contains("TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE"))
        assertTrue(fnBody.contains("TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE"))
    }

    // ───────────── 가이드 15번: 헤더 i(정보)·문의 버튼 없음 ─────────────

    @Test
    fun headers_haveNoInfoOrContactButton() {
        val act = launch()
        // 시간표 탭 헤더 — 제목 + 공유(이미지 공유) 버튼만 있고 i·문의 버튼은 없다
        assertNull("시간표 헤더에 btn_info 없음", findTag(act.window.decorView, "btn_info"))
        val title = requireTag(act, "screen_title") as TextView
        val headerRow = title.parent as ViewGroup
        val headerTexts = ArrayList<String>()
        collectTexts(headerRow, headerTexts)
        assertFalse("헤더에 i 버튼 없음: $headerTexts", headerTexts.contains("i"))
        assertFalse("헤더에 문의 버튼 없음: $headerTexts", headerTexts.any { it.contains("문의") })
        // 공유 버튼은 시간표 이미지 공유 기능(규칙 15의 i·문의 버튼과 무관) — 그대로 유지
        assertNotNull(findTag(headerRow, "btn_share"))
        assertEquals(2, headerRow.childCount)

        // 설정 탭 헤더
        clickTag(act, "tab_settings")
        assertNull("설정 헤더에 btn_info 없음", findTag(act.window.decorView, "btn_info"))
        val settingsTitle = requireTag(act, "settings_title") as TextView
        val settingsCol = settingsTitle.parent as ViewGroup
        val settingsTexts = ArrayList<String>()
        collectTexts(settingsCol, settingsTexts)
        assertFalse("설정 화면에 i 버튼 없음", settingsTexts.contains("i"))
        assertFalse("설정 화면에 문의 버튼 없음", settingsTexts.any { it.contains("문의하기") || it == "문의" })
    }

    // ───────────── 가이드 16번: 설정의 불필요한 설명 문구 제거 ─────────────

    @Test
    fun settings_hasNoRedundantDescriptions_underShareAndKidsOrHeader() {
        val act = launch()
        clickTag(act, "tab_settings")

        // 앱 공유 · 더 보기 / 아이 관리 카드의 회색 설명이 사라졌다
        assertNull("앱 공유 · 더 보기 설명 없음", findTag(act.window.decorView, "share_more_hint"))
        assertNull("아이 관리 설명 없음", findTag(act.window.decorView, "kids_hint"))
        // 설정 헤더 부제·제거한 설명 문구가 화면 어디에도 없다
        val texts = ArrayList<String>()
        collectTexts(requireTag(act, "settings_screen"), texts)
        val removedTexts = listOf(
            "아이·시간 범위·카테고리·데이터 관리",
            "이 앱을 친구에게 추천하거나 개발자의 다른 앱을 볼 수 있어요.",
            "아이는 최대 4명까지 추가할 수 있고, 이름과 색상을 바꿀 수 있어요.",
            "기본 카테고리의 이름과 색상을 바꾸거나 새 카테고리를 추가할 수 있어요. 추가한 카테고리는 삭제할 수 있어요.",
            "시간표 상단에 보일 요일 묶음 탭을 추가·수정할 수 있어요. ‘오늘’과 ‘전체’ 탭 표시도 정할 수 있어요.",
        )
        for (removed in removedTexts) {
            assertFalse("제거한 설명 문구가 남아 있다: $removed", texts.any { it.contains(removed) })
        }
        // 카드 첫 제목 바로 아래에 공유 버튼이 온다(설명 문구가 끼어들지 않는다)
        val shareCard = requireTag(act, "settings_share_more_card") as ViewGroup
        val firstChild = shareCard.getChildAt(0) as TextView
        assertEquals("앱 공유 · 더 보기", firstChild.text.toString())
        assertEquals("btn_share_app", shareCard.getChildAt(1).tag)
        val kidsCard = requireTag(act, "settings_kids_card") as ViewGroup
        assertEquals("아이 관리", (kidsCard.getChildAt(0) as TextView).text.toString())
        assertEquals("child_row_0", kidsCard.getChildAt(1).tag)

        // 규칙 14 — 앱 공유 · 더 보기 카드는 여전히 설정 맨 위 첫 카드
        val col = requireTag(act, "settings_screen") as ViewGroup
        val cardTags = (0 until col.childCount).mapNotNull { col.getChildAt(it).tag as? String }
            .filter { it.endsWith("_card") }
        assertEquals("settings_share_more_card", cardTags.first())
        // 두 버튼도 그대로
        assertNotNull(findTag(shareCard, "btn_share_app"))
        assertNotNull(findTag(shareCard, "btn_dev_apps"))
    }

    @Test
    fun removedDescriptionStrings_noLongerExistInAnyLocale() {
        val removedKeys = listOf("settings_subtitle", "kids_hint", "categories_hint", "day_tabs_hint", "share_more_hint")
        for (tag in locales) {
            val c = localized(tag)
            for (key in removedKeys) {
                val id = c.resources.getIdentifier(key, "string", c.packageName)
                assertEquals("$tag: $key 문자열이 남아 있다", 0, id)
            }
            // 새 문자열 ‘카테고리는 최소 1개 이상’ 10개 언어 모두
            assertTrue("$tag toast_min_categories", c.getString(R.string.toast_min_categories).isNotBlank())
        }
        assertEquals("카테고리는 최소 1개 이상 있어야 해요", localized("ko").getString(R.string.toast_min_categories))
    }
}
