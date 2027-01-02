package com.jootaanim.kidsschedule

import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.time.LocalDateTime
import java.util.Locale

/**
 * 10개 언어 리소스·브랜드 표기 0건·locales_config 검증.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrandingAndLocaleTest {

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

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }

    // ───────────── 브랜드 표기 0건 ─────────────

    @Test
    fun noTossBranding_inAnyLocaleStringResource() {
        val stringFields = R.string::class.java.declaredFields.map { it.getInt(null) as Int }
        assertTrue("문자열 리소스가 충분히 많다", stringFields.size > 100)
        val hits = ArrayList<String>()
        for (tag in locales) {
            val c = localized(tag)
            for (id in stringFields) {
                val value = runCatching { c.getString(id) }.getOrNull() ?: continue
                if (value.contains("토스") || value.contains("toss", ignoreCase = true)) {
                    hits.add("$tag: $value")
                }
            }
            for (name in c.resources.getStringArray(R.array.default_child_names)) {
                if (name.contains("토스") || name.contains("toss", ignoreCase = true)) hits.add("$tag array: $name")
            }
        }
        assertTrue("브랜드명 흔적: $hits", hits.isEmpty())
    }

    @Test
    fun noTossBranding_inResXmlDocsAndStoreTexts() {
        val hits = ArrayList<String>()
        val res = resDir()
        res.walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { f ->
            val text = f.readText(Charsets.UTF_8)
            if (text.contains("토스") || text.contains("toss", ignoreCase = true)) hits.add(f.path)
        }
        // docs · README · 스토어 문구(있으면 검사)
        val extras = listOf(
            File("../docs/index.html"), File("../docs/privacy-policy.html"), File("../README.md"),
            File("/workspace/downloads/kids-schedule-store-v1.0.0/playstore_listings_10lang.json"),
            File("/workspace/downloads/kids-schedule-store-v1.0.0/playstore_listings_10lang.md"),
        )
        for (f in extras) {
            if (f.isFile) {
                val text = f.readText(Charsets.UTF_8)
                if (text.contains("토스") || text.contains("toss", ignoreCase = true)) hits.add(f.path)
            }
        }
        assertTrue("브랜드명 흔적: $hits", hits.isEmpty())
    }

    // ───────────── 10개 언어 ─────────────

    @Test
    fun allTenLocales_translatedAppNameAndTabs() {
        val expectedNames = mapOf(
            "en" to "Simple Kids Schedule",
            "ko" to "초간단아이스케쥴",
            "ja" to "シンプル子どもスケジュール",
            "zh-TW" to "簡單孩子行事曆",
            "es" to "Agenda Infantil Simple",
            "pt-BR" to "Agenda Infantil Simples",
            "de" to "Einfacher Kinderplan",
            "fr" to "Emploi du temps enfants simple",
            "id" to "Jadwal Anak Sederhana",
            "vi" to "Lịch Học Bé Đơn Giản",
        )
        val ko = localized("ko")
        for ((tag, expected) in expectedNames) {
            val c = localized(tag)
            assertEquals("app_name $tag", expected, c.getString(R.string.app_name))
            assertTrue("app_name <= 30자 $tag", c.getString(R.string.app_name).length <= 30)
            for (id in listOf(
                R.string.tab_schedule, R.string.tab_settings, R.string.seg_today, R.string.seg_mon_tue,
                R.string.seg_wed_fri, R.string.seg_sat_sun, R.string.seg_all, R.string.cat_school, R.string.cat_study,
                R.string.cat_online, R.string.cat_sport, R.string.cat_other, R.string.local_only_notice,
                R.string.admob_notice, R.string.editor_title_add, R.string.field_title,
                R.string.share_action, R.string.schedule_hint, R.string.privacy_policy,
                R.string.schedule_hint_add_label, R.string.schedule_hint_add_value,
                R.string.schedule_hint_edit_label, R.string.schedule_hint_edit_value,
                R.string.schedule_hint_move_label, R.string.schedule_hint_move_value,
                R.string.section_weekend, R.string.show_weekend_label, R.string.show_weekend_hint,
                R.string.toast_weekend_hidden, R.string.toast_weekend_shown,
                R.string.section_categories, R.string.btn_add_category, R.string.toast_min_categories,
                R.string.btn_add_category_full, R.string.dialog_add_category_title, R.string.cat_name_hint,
                R.string.err_category_required, R.string.err_category_duplicate, R.string.toast_category_added,
                R.string.toast_category_deleted, R.string.dialog_delete_category_title,
            )) {
                assertTrue("non-blank $tag", c.getString(id).isNotBlank())
            }
            // 버전 라벨은 10개 언어 모두 같고, 번역되면 안 되는 값은 ko 와 달라야 한다
            assertEquals("v1.0.11", c.getString(R.string.app_version_label))
            if (tag != "en") {
                assertFalse("tab_schedule translated $tag", c.getString(R.string.tab_schedule) == "Schedule")
                assertFalse("tab_settings translated $tag", c.getString(R.string.tab_settings) == "Settings")
            }
            assertFalse("app_name differs from ko $tag", c.getString(R.string.app_name) == ko.getString(R.string.app_name) && tag != "ko")
            // 기본 아이 이름 4개
            assertEquals(4, c.resources.getStringArray(R.array.default_child_names).size)
            assertTrue(c.resources.getStringArray(R.array.default_child_names).all { it.isNotBlank() })
        }
        assertEquals("첫째", ko.resources.getStringArray(R.array.default_child_names)[0])
        assertEquals("Kid 1", localized("en").resources.getStringArray(R.array.default_child_names)[0])
    }

    @Test
    fun newCategoryStrings_allTenLocales_formattedAndNonBlank() {
        for (tag in locales) {
            val c = localized(tag)
            assertTrue("limit $tag", c.getString(R.string.err_category_limit, 20).contains("20"))
            val msg = c.getString(R.string.dialog_delete_category_msg, "Ballet", "Other")
            assertTrue("delete msg name $tag", msg.contains("Ballet"))
            assertTrue("delete msg target $tag", msg.contains("Other"))
            for (id in listOf(
                R.string.btn_add_category, R.string.btn_add_category_full, R.string.dialog_add_category_title,
                R.string.cat_name_hint, R.string.err_category_required, R.string.err_category_duplicate,
                R.string.toast_category_added, R.string.toast_category_deleted,
                R.string.dialog_delete_category_title, R.string.section_categories, R.string.toast_min_categories,
            )) {
                assertTrue("non-blank $tag", c.getString(id).isNotBlank())
            }
            if (tag != "ko") {
                assertFalse("btn_add_category translated $tag", c.getString(R.string.btn_add_category) == "+ 추가")
                assertFalse("dialog_add_category_title translated $tag", c.getString(R.string.dialog_add_category_title) == "새 카테고리")
            }
        }
    }

    @Test
    fun localeXmlFiles_coverSameKeysAsDefault() {
        val res = resDir()
        val untranslated = setOf("privacy_policy_url", "dev_page_url", "admob_banner_unit_id", "app_version_label")
        val defaultKeys = stringKeys(File(res, "values/strings.xml")) - untranslated
        val defaultArray = arrayKeys(File(res, "values/strings.xml"))
        assertTrue("default keys > 100", defaultKeys.size > 100)
        assertEquals(setOf("default_child_names"), defaultArray)
        val dirs = listOf("values-ko", "values-ja", "values-zh-rTW", "values-es", "values-pt-rBR", "values-de", "values-fr", "values-in", "values-vi")
        for (d in dirs) {
            val f = File(res, "$d/strings.xml")
            assertTrue("$d exists", f.isFile)
            val keys = stringKeys(f)
            assertEquals("$d has same keys", defaultKeys, keys)
            assertEquals("$d array", defaultArray, arrayKeys(f))
        }
    }

    private fun stringKeys(file: File): Set<String> = keysOf(file, "string")

    private fun arrayKeys(file: File): Set<String> = keysOf(file, "string-array")

    private fun keysOf(file: File, tag: String): Set<String> {
        val out = HashSet<String>()
        val p = android.util.Xml.newPullParser()
        file.inputStream().use { input ->
            p.setInput(input, "utf-8")
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && p.name == tag) {
                    p.getAttributeValue(null, "name")?.let { out.add(it) }
                }
                ev = p.next()
            }
        }
        return out
    }

    @Test
    fun localesConfig_listsAllTenSupportedLanguages() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val parser = ctx.resources.getXml(R.xml.locales_config)
        val tags = ArrayList<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "locale") {
                parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")?.let { tags.add(it) }
            }
            event = parser.next()
        }
        assertEquals(10, tags.size)
        assertTrue(tags.containsAll(locales))
    }

    // ───────────── 기기 언어별 화면 ─────────────

    private fun launchWith(tag: String, qualifiers: String): MainActivity {
        // 기기 로케일을 바꾸는 대신, 앱 언어 pref 로 같은 경로를 검증한다(attachBaseContext).
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        if (tag.isEmpty()) ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().remove(ScheduleStore.KEY_LANGUAGE).commit()
        else ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().putString(ScheduleStore.KEY_LANGUAGE, tag).commit()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko")
    fun inAppLanguage_japanese_showsJapaneseUiAndWeekdays() {
        val act = launchWith("ja", "ko")
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("シンプル子どもスケジュール"))
        assertTrue(texts.contains("時間割"))
        assertTrue(texts.contains("設定"))
        assertTrue(texts.contains("今日"))
        assertTrue(texts.contains("全体"))
        // 요일 이름은 일본어 로케일로 (월요일 헤더가 화면에 그려지므로 contentDescription 에 들어간다)
        val grid = act.grids[0]
        assertTrue(grid.contentDescription.toString().startsWith("月曜日 12/28"))
        assertEquals("12/28 ~ 1/3", (findTag(act.window.decorView, "week_range") as TextView).text.toString())
    }

    @Test
    @Config(sdk = [35], qualifiers = "ko")
    fun inAppLanguage_vietnameseAndTraditionalChinese() {
        val vi = launchWith("vi", "ko")
        val viTexts = ArrayList<String>()
        collectTexts(vi.window.decorView, viTexts)
        assertTrue(viTexts.contains("Lịch Học Bé Đơn Giản"))
        assertTrue(viTexts.contains("Thời khóa biểu"))
        assertTrue(vi.grids[0].contentDescription.toString().startsWith("Thứ Hai 12/28"))

        val zh = launchWith("zh-TW", "ko")
        val zhTexts = ArrayList<String>()
        collectTexts(zh.window.decorView, zhTexts)
        assertTrue(zhTexts.contains("簡單孩子行事曆"))
        assertTrue(zhTexts.contains("時間表"))
        assertTrue(zh.grids[0].contentDescription.toString().startsWith("星期一 12/28"))
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS")
    fun deviceEnglish_showsEnglishByDefault() {
        val act = launchWith("", "en-rUS")
        val texts = ArrayList<String>()
        collectTexts(act.window.decorView, texts)
        assertTrue(texts.contains("Simple Kids Schedule"))
        assertTrue(texts.contains("Schedule"))
        assertTrue(texts.contains("Settings"))
        assertTrue(texts.contains("Today"))
        assertTrue(act.grids[0].contentDescription.toString().startsWith("Monday 12/28"))
        // 샘플 일정 제목도 영어
        assertTrue(act.data.events.any { it.title == "School" })
        assertEquals("Kid 1", act.data.children.let { childDisplayName(act, act.data, it[0]) })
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
}
