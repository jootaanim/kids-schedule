package com.jootaanim.kidsschedule

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.LocalDateTime
import java.util.Locale

/**
 * 규칙 14 — 설정 맨 위(첫 카드)의 ‘앱 공유하기’·‘개발자의 다른 앱 보기’ 검증.
 * · 카드가 설정의 첫 카드인지
 * · ‘앱 공유하기’ → ACTION_SEND(text/plain, 앱 이름·소개·Play 스토어 링크) 시스템 공유 시트
 * · ‘개발자의 다른 앱 보기’ → ACTION_VIEW(https://jootaanim.github.io/)
 * · 공유/브라우저 앱이 없을 때(ActivityNotFoundException) 안내만 띄우고 죽지 않는지
 * · 10개 언어 문자열 · 금지어 0건 · BILLING/remove_ads 0건
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko")
class ShareAndMoreAppsTest {

    private val locales = listOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")
    private val storeUrl = "https://play.google.com/store/apps/details?id=com.jootaanim.kidsschedule"
    private val devPageUrl = "https://jootaanim.github.io/"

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

    private fun openSettings(): MainActivity {
        val act = launch()
        clickTag(act, "tab_settings")
        return act
    }

    private fun localized(tag: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    private fun resDir(): File {
        val candidates = listOf(File("src/main/res"), File("app/src/main/res"))
        return candidates.firstOrNull { it.isDirectory } ?: error("res dir not found")
    }

    // ───────────── 설정 맨 위 첫 카드 ─────────────

    @Test
    fun shareAndMoreCard_isVeryFirstCardOfSettingsTab() {
        val act = openSettings()
        val col = requireTag(act, "settings_screen") as ViewGroup
        val cardTags = (0 until col.childCount).mapNotNull { col.getChildAt(it).tag as? String }
            .filter { it.endsWith("_card") }
        assertEquals(
            "설정의 첫 카드는 공유·더 보기 카드여야 한다: $cardTags",
            "settings_share_more_card",
            cardTags.first(),
        )
        // 제목 바로 다음(인덱스 1)에 놓여 화면 맨 위에 보인다(규칙 16 — 설정 헤더 부제 없음).
        assertEquals("settings_title", col.getChildAt(0).tag)
        assertEquals("settings_share_more_card", col.getChildAt(1).tag)
        // 다른 어떤 카드(아이 관리·표시 범위·주말·카테고리·탭 설정·언어·데이터·정보)보다 위에 있다.
        val shareIndex = cardTags.indexOf("settings_share_more_card")
        val kidsIndex = cardTags.indexOf("settings_kids_card")
        val infoIndex = cardTags.indexOf("settings_info_card")
        assertTrue("아이 관리 카드보다 위", shareIndex in 0 until kidsIndex)
        assertTrue("정보 카드보다 위", shareIndex in 0 until infoIndex)
        assertEquals("맨 위 카드", 0, shareIndex)

        // 두 버튼이 카드 안에 있고, 한국어 라벨이 정확히 요청 문구다.
        val share = requireTag(act, "btn_share_app") as TextView
        val more = requireTag(act, "btn_dev_apps") as TextView
        assertEquals("앱 공유하기", share.text.toString())
        assertEquals("개발자의 다른 앱 보기", more.text.toString())
        assertTrue("공유 버튼 클릭 가능", share.isClickable)
        assertTrue("다른 앱 버튼 클릭 가능", more.isClickable)
    }

    // ───────────── ‘앱 공유하기’ ─────────────

    @Test
    fun shareAppButton_opensSystemShareSheetWithNameTaglineAndStoreUrl() {
        val act = openSettings()
        assertNull("아직 아무 것도 열지 않았다", shadowOf(act).nextStartedActivity)
        clickTag(act, "btn_share_app")

        val chooser = shadowOf(act).nextStartedActivity
        assertNotNull("공유 시트가 열려야 한다", chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals("앱 공유하기", chooser.getStringExtra(Intent.EXTRA_TITLE))

        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull("공유 시트 안에 ACTION_SEND 가 들어 있다", send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertEquals("text/plain", send.type)
        assertEquals("초간단아이스케쥴", send.getStringExtra(Intent.EXTRA_SUBJECT))
        val text = send.getStringExtra(Intent.EXTRA_TEXT)
        assertEquals(
            "초간단아이스케쥴\n아이들 시간표를 한눈에 보는 초간단 시간표 앱\n$storeUrl",
            text,
        )
    }

    // ───────────── ‘개발자의 다른 앱 보기’ ─────────────

    @Test
    fun devAppsButton_opensDeveloperPageWithActionView() {
        val act = openSettings()
        clickTag(act, "btn_dev_apps")

        val view = shadowOf(act).nextStartedActivity
        assertNotNull("개발자 페이지가 열려야 한다", view)
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals(devPageUrl, view.dataString)
    }

    // ───────────── 공유·브라우저 앱이 없을 때 (ActivityNotFoundException 안전 처리) ─────────────

    @Test
    fun shareAndMore_activityNotFound_isCaughtAndShownAsToast() {
        val act = openSettings()
        // 이 환경에 공유 시트/브라우저를 받을 앱이 하나도 없게 만든다 → startActivity 가 ActivityNotFoundException
        shadowOf(act.application).checkActivities(true)

        clickTag(act, "btn_share_app")
        assertEquals("공유할 앱을 찾을 수 없어요", ShadowToast.getTextOfLatestToast())

        clickTag(act, "btn_dev_apps")
        assertEquals("브라우저를 열 수 없어요", ShadowToast.getTextOfLatestToast())
        assertTrue("화면은 그대로 살아 있다", act.tab == MainActivity.TAB_SETTINGS)
    }

    // ───────────── 10개 언어 ─────────────

    @Test
    fun rule14Strings_allTenLocales_areTranslatedAndFormatted() {
        val ko = localized("ko")
        assertEquals("앱 공유하기", ko.getString(R.string.btn_share_app))
        assertEquals("개발자의 다른 앱 보기", ko.getString(R.string.btn_dev_apps))
        assertEquals("앱 공유 · 더 보기", ko.getString(R.string.section_share_more))
        for (tag in locales) {
            val c = localized(tag)
            for (id in listOf(
                R.string.section_share_more, R.string.btn_share_app,
                R.string.btn_dev_apps, R.string.share_app_tagline, R.string.share_app_chooser_title,
                R.string.toast_share_app_failed,
            )) {
                assertTrue("non-blank $tag", c.getString(id).isNotBlank())
            }
            // 링크는 번역하지 않는다 — 모든 언어에서 같은 값
            assertEquals("dev_page_url $tag", devPageUrl, c.getString(R.string.dev_page_url))
            // 앱 이름·소개·Play 스토어 링크 세 가지가 그대로 들어간 공유 문구
            val name = c.getString(R.string.app_name)
            val msg = c.getString(R.string.share_app_message, name, c.getString(R.string.share_app_tagline), storeUrl)
            assertEquals("$name\n${c.getString(R.string.share_app_tagline)}\n$storeUrl", msg)
            assertTrue("store url in message $tag", msg.contains(storeUrl))
            if (tag != "ko") {
                // 번역 파일이 한국어를 그대로 복사하지 않는다
                assertFalse("btn_share_app translated $tag", c.getString(R.string.btn_share_app) == "앱 공유하기")
                assertFalse("btn_dev_apps translated $tag", c.getString(R.string.btn_dev_apps) == "개발자의 다른 앱 보기")
            }
            if (tag != "en") {
                assertFalse("btn_share_app not English $tag", c.getString(R.string.btn_share_app) == "Share app")
            }
        }
        // 영어 기본 문구
        val en = localized("en")
        assertEquals("Share app", en.getString(R.string.btn_share_app))
        assertEquals("See developer's other apps", en.getString(R.string.btn_dev_apps))
    }

    // ───────────── 금지어 0건 · BILLING/remove_ads 0건 ─────────────

    @Test
    fun noForbiddenWordsOrBilling_inResourcesManifestAndBuild() {
        val forbidden = listOf("토스", "toss", "피클", "pickle")
        val res = resDir()
        val hits = ArrayList<String>()
        for (tag in locales) {
            val c = localized(tag)
            val ids = R.string::class.java.declaredFields.map { it.getInt(null) as Int }
            for (id in ids) {
                val value = runCatching { c.getString(id) }.getOrNull() ?: continue
                for (w in forbidden) if (value.contains(w, ignoreCase = true)) hits.add("$tag: $value")
            }
        }
        res.walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { f ->
            val text = f.readText(Charsets.UTF_8)
            for (w in forbidden) if (text.contains(w, ignoreCase = true)) hits.add("${f.path} ($w)")
        }
        assertTrue("금지어 흔적: $hits", hits.isEmpty())

        // BILLING 권한·인앱 결제 코드 0건
        val manifest = File(res, "../AndroidManifest.xml").readText(Charsets.UTF_8)
        assertFalse("BILLING 권한 없음", manifest.contains("BILLING", ignoreCase = true))
        val gradleCandidates = listOf(File("build.gradle.kts"), File("app/build.gradle.kts"), File("../build.gradle.kts"))
        val gradle = gradleCandidates.first { it.isFile }.readText(Charsets.UTF_8)
        assertFalse("billing 의존성 없음", gradle.contains("billing", ignoreCase = true))
        assertFalse("remove_ads 없음", gradle.contains("remove_ads"))
        // 이 규칙으로 추가한 리소스에도 없음
        val stringsXml = File(res, "values/strings.xml").readText(Charsets.UTF_8)
        assertFalse("remove_ads 문자열 없음", stringsXml.contains("remove_ads"))
    }
}
