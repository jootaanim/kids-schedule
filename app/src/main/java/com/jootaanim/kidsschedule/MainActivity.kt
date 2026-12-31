package com.jootaanim.kidsschedule

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.time.LocalDate
import java.util.Locale

class MainActivity : AppCompatActivity() {

    internal lateinit var store: ScheduleStore
    internal var data: KidsScheduleData = KidsScheduleData()
    internal var tab: Int = TAB_SCHEDULE
    internal var segment: Int = SEG_TODAY

    /** 토·일(주말) 표시 — 기본값은 true(보임). 설정 스위치로 끄면 토·일 탭과 전체의 토·일 열이 숨겨진다. */
    internal var showWeekend: Boolean = true

    /** 현재 보고 있는 주의 월요일. */
    internal var weekStart: LocalDate = ScheduleLogic.weekStart(AppClock.today())

    /** 범례에서 꺼 둔(숨긴) 카테고리. */
    internal val hiddenCategories = mutableSetOf<String>()
    internal var scrollToTopOnRender = false
    private var lastRenderedToday: LocalDate? = null

    internal lateinit var root: LinearLayout
    internal lateinit var pageHost: FrameLayout
    internal lateinit var bannerSlot: FrameLayout
    internal lateinit var bannerAdContainer: FrameLayout
    internal lateinit var tabBar: LinearLayout
    internal var pageScroll: ScrollView? = null
    internal var bannerAdView: AdView? = null
    internal val tabViews = ArrayList<TextView>()
    internal val grids = ArrayList<TimetableGridView>()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refreshClock()
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** 앱 언어 설정을 attachBaseContext 단계에서 바로 적용한다. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLocale.attach(resources)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        store = ScheduleStore(this)
        data = store.loadOrSeed(this)
        showWeekend = store.showWeekend

        val today = AppClock.today()
        weekStart = ScheduleLogic.weekStart(today)
        savedInstanceState?.let { st ->
            tab = st.getInt("tab", TAB_SCHEDULE)
            segment = st.getInt("segment", SEG_TODAY).coerceIn(0, SEG_ALL)
            st.getString("weekStart")?.let { s ->
                runCatching { LocalDate.parse(s) }.getOrNull()?.let { w -> weekStart = w }
            }
            st.getStringArrayList("hidden")?.let { hiddenCategories.addAll(it) }
        }
        // 토·일이 숨겨진 상태에서는 ‘토·일’ 탭이 없으므로 선택돼 있으면 ‘오늘’로 안전하게 옮긴다.
        if (!showWeekend && segment == SEG_SAT_SUN) segment = SEG_TODAY

        setContentView(buildRoot())
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isNight()
            isAppearanceLightNavigationBars = !isNight()
        }

        render()
        setupBanner()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
        outState.putInt("segment", segment)
        outState.putString("weekStart", weekStart.toString())
        outState.putStringArrayList("hidden", ArrayList(hiddenCategories))
    }

    // ───────────────────────── 상태 저장·화면 갱신 ─────────────────────────

    internal fun saveData(newData: KidsScheduleData) {
        data = newData
        store.save(data)
    }

    internal fun selectTab(index: Int) {
        if (tab == index) return
        tab = index
        scrollToTopOnRender = true
        render()
    }

    /** 지금 보이는 상단 세그먼트 탭(순서대로의 논리 인덱스). 토·일 숨김이면 4개. */
    internal fun visibleSegments(): List<Int> =
        if (showWeekend) listOf(SEG_TODAY, SEG_MON_TUE, SEG_WED_FRI, SEG_SAT_SUN, SEG_ALL)
        else listOf(SEG_TODAY, SEG_MON_TUE, SEG_WED_FRI, SEG_ALL)

    /** 토·일 표시를 켚다 끈다 — 끄면 상단 토·일 탭과 전체 탭의 토·일 열이 숨겨진다. */
    internal fun applyShowWeekend(show: Boolean) {
        if (showWeekend == show) return
        showWeekend = show
        store.showWeekend = show
        if (!show && segment == SEG_SAT_SUN) segment = SEG_TODAY
        toast(getString(if (show) R.string.toast_weekend_shown else R.string.toast_weekend_hidden))
        render()
    }

    internal fun selectSegment(index: Int) {
        if (!showWeekend && index == SEG_SAT_SUN) return
        val next = index.coerceIn(0, SEG_ALL)
        val targetWeek = if (next == SEG_TODAY) ScheduleLogic.weekStart(AppClock.today()) else weekStart
        val weekChanged = targetWeek != weekStart
        weekStart = targetWeek
        if (segment == next && !weekChanged) return
        segment = next
        scrollToTopOnRender = true
        render()
    }

    internal fun shiftWeek(delta: Int) {
        weekStart = weekStart.plusWeeks(delta.toLong())
        scrollToTopOnRender = true
        render()
    }

    internal fun goThisWeek() {
        weekStart = ScheduleLogic.weekStart(AppClock.today())
        scrollToTopOnRender = true
        render()
    }

    internal fun toggleCategory(categoryId: String) {
        if (!hiddenCategories.add(categoryId)) hiddenCategories.remove(categoryId)
        render()
    }

    /** 지금 세그먼트가 보여 줄 날짜들. */
    internal fun segmentDays(): List<LocalDate> {
        val mon = weekStart
        return when (segment) {
            // ‘오늘’ 보기 — 지금 보고 있는 주(weekStart)에서 오늘과 같은 요일.
            // 이번 주면 오늘 그대로이고, ‘>’/‘<’로 주차를 옮기면 그 주의 같은 요일을 보여 준다.
            SEG_TODAY -> listOf(mon.plusDays((AppClock.today().dayOfWeek.value - 1).toLong()))
            SEG_MON_TUE -> listOf(mon, mon.plusDays(1))
            SEG_WED_FRI -> listOf(mon.plusDays(2), mon.plusDays(3), mon.plusDays(4))
            // ‘토·일’ 보기 — 그 주의 토요일·일요일 2일을 ‘월·화’와 같은 2요일 카드 한 장에 나란히.
            // (토·일 숨김 상태에서는 이 탭이 없으므로 도달하지 않지만, 방어적으로 월~금을 보여 준다.)
            SEG_SAT_SUN -> if (showWeekend) listOf(mon.plusDays(5), mon.plusDays(6)) else ScheduleLogic.weekdayDates(mon)
            // ‘전체’ 보기 — 월~일 7요일(토·일 숨김 시 월~금 5요일)을 일정 유무와 관계없이 모두 보여 준다(한 카드에 나란히).
            else -> if (showWeekend) ScheduleLogic.weekDates(mon) else ScheduleLogic.weekdayDates(mon)
        }
    }

    /** 카드(그리드) 하나에 들어갈 날짜 묶음 — 모든 보기(오늘·월·화·수~금·토·일·전체)를 카드 한 장으로 그린다. */
    internal fun gridDayGroups(): List<List<LocalDate>> = listOf(segmentDays())

    internal fun render() {
        if (!::pageHost.isInitialized) return
        pageHost.removeAllViews()
        grids.clear()
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            tag = "page_scroll"
            setPadding(0, 0, 0, dp(8f))
        }
        val content: View = when (tab) {
            TAB_SCHEDULE -> buildScheduleScreen()
            else -> buildSettingsScreen()
        }
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        pageHost.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        pageScroll = scroll
        updateTabBar()
        lastRenderedToday = AppClock.today()
        if (scrollToTopOnRender) {
            scrollToTopOnRender = false
            scroll.scrollTo(0, 0)
        }
    }

    private fun updateTabBar() {
        for ((i, v) in tabViews.withIndex()) {
            val selected = i == tab
            v.setTextColor(col(if (selected) R.color.indigo else R.color.text_secondary))
            v.background = rounded(col(if (selected) R.color.indigo_soft else R.color.card), 15f)
        }
    }

    // ───────────────────────── 현재 시각 빨간 줄 ─────────────────────────

    /** 1분마다 불리는 시계 갱신 — 모든 그리드의 현재 시각·오늘 날짜를 새로 칠한다. */
    internal fun refreshClock() {
        val today = AppClock.today()
        val nowMin = AppClock.nowMinutes()
        if (lastRenderedToday != null && today != lastRenderedToday) {
            if (segment == SEG_TODAY) weekStart = ScheduleLogic.weekStart(today)
            render()
            return
        }
        for (g in grids) {
            g.todayDate = today
            g.nowMinutes = nowMin
        }
    }

    private fun startTicker() {
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, TICK_MS)
    }

    private fun stopTicker() {
        handler.removeCallbacks(ticker)
    }

    override fun onResume() {
        super.onResume()
        refreshClock()
        startTicker()
        bannerAdView?.resume()
    }

    override fun onPause() {
        stopTicker()
        bannerAdView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        stopTicker()
        bannerAdView?.destroy()
        bannerAdView = null
        super.onDestroy()
    }

    // ───────────────────────── 공유 / 이미지 저장 ─────────────────────────

    internal fun segmentLabel(): String = when (segment) {
        SEG_TODAY -> getString(R.string.seg_today)
        SEG_MON_TUE -> getString(R.string.seg_mon_tue)
        SEG_WED_FRI -> getString(R.string.seg_wed_fri)
        SEG_SAT_SUN -> getString(R.string.seg_sat_sun)
        else -> getString(R.string.seg_all)
    }

    /** 지금 보고 있는 시간표를 PNG 비트맵으로 만든다. */
    internal fun renderShareBitmap(): android.graphics.Bitmap = ShareCardRenderer.render(
        ctx = this,
        data = data,
        dayGroups = gridDayGroups(),
        todayDate = AppClock.today(),
        nowMinutes = AppClock.nowMinutes(),
        hiddenCategories = hiddenCategories,
        title = getString(R.string.app_name),
        subtitle = Formats.weekRange(weekStart) + "  ·  " + segmentLabel(),
    )

    internal fun buildShareFile(bmp: android.graphics.Bitmap): File {
        val dir = File(cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "kids-schedule-" + System.currentTimeMillis() + ".png")
        ShareCardRenderer.writePng(bmp, file)
        return file
    }

    internal fun showShareDialog() {
        val bmp = try {
            renderShareBitmap()
        } catch (_: Throwable) {
            toast(getString(R.string.toast_share_failed))
            return
        }
        val iv = ImageView(this).apply {
            setImageBitmap(bmp)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.share_preview_desc)
            tag = "share_preview"
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(16f), dp(4f), dp(16f), 0)
            addView(iv, FrameLayout.LayoutParams(MATCH, dp(380f)).apply { gravity = Gravity.CENTER })
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.share_dialog_title)
            .setView(box)
            .setPositiveButton(R.string.share_action, null)
            .setNeutralButton(R.string.share_save, null)
            .setNegativeButton(R.string.btn_close, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                dialog.dismiss()
                shareBitmap(bmp)
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.dismiss()
                saveBitmapToGallery(bmp)
            }
        }
        dialog.show()
    }

    internal fun shareBitmap(bmp: android.graphics.Bitmap) {
        try {
            val file = buildShareFile(bmp)
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_file_subject))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, getString(R.string.share_chooser_title)))
        } catch (_: Throwable) {
            toast(getString(R.string.toast_share_failed))
        }
    }

    /** 갤러리(Pictures/KidsSchedule)에 PNG 로 저장한다. */
    internal fun saveBitmapToGallery(bmp: android.graphics.Bitmap): Boolean {
        return try {
            val name = "kids-schedule-" + System.currentTimeMillis() + ".png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KidsSchedule")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("no uri")
                contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                } ?: throw IllegalStateException("no stream")
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                contentResolver.update(uri, done, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "KidsSchedule")
                ShareCardRenderer.writePng(bmp, File(dir, name))
            }
            toast(getString(R.string.toast_image_saved))
            true
        } catch (_: Throwable) {
            toast(getString(R.string.toast_image_save_failed))
            false
        }
    }

    // ───────────────────────── 언어 ─────────────────────────

    internal fun currentLanguageTag(): String =
        getSharedPreferences(ScheduleStore.PREFS_NAME, MODE_PRIVATE)
            .getString(ScheduleStore.KEY_LANGUAGE, "") ?: ""

    internal fun showLanguageDialog() {
        val tags = LANGUAGE_TAGS
        val labels = arrayOf(
            getString(R.string.language_system),
            "한국어", "English", "日本語", "繁體中文", "Español",
            "Português (Brasil)", "Deutsch", "Français", "Bahasa Indonesia", "Tiếng Việt",
        )
        val current = currentLanguageTag()
        val checked = tags.indexOf(current).let { if (it < 0) 0 else it }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_language_title)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                dialog.dismiss()
                if (tags[which] != current) applyLanguage(tags[which])
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    /** 앱 언어를 저장하고 화면을 다시 만든다. 빈 문자열이면 시스템 기본. */
    internal fun applyLanguage(tag: String) {
        val p = getSharedPreferences(ScheduleStore.PREFS_NAME, MODE_PRIVATE)
        if (tag.isEmpty()) p.edit().remove(ScheduleStore.KEY_LANGUAGE).commit()
        else p.edit().putString(ScheduleStore.KEY_LANGUAGE, tag).commit()
        try {
            recreate()
        } catch (_: Throwable) {
            // 테스트 환경 등에서 recreate 가 지원되지 않아도 저장은 끝났다.
        }
    }

    // ───────────────────────── 설정 동작 ─────────────────────────

    internal fun addChild() {
        val next = ScheduleMutations.addChild(data)
        if (next == null) {
            toast(getString(R.string.toast_max_children))
            return
        }
        saveData(next)
        toast(getString(R.string.toast_child_added))
        render()
    }

    internal fun requestRenameChild(child: Child) {
        val current = childDisplayName(this, data, child)
        showTextInputDialog(
            title = getString(R.string.dialog_rename_child_title),
            initial = if (child.customName != null) child.customName else "",
            hint = current,
            tag = "dialog_child_name_input",
            onSave = { name ->
                saveData(ScheduleMutations.renameChild(data, child.id, name))
                toast(getString(R.string.toast_child_renamed))
                render()
            },
        )
    }

    internal fun cycleChildColor(child: Child) {
        saveData(ScheduleMutations.setChildColor(data, child.id, child.colorIndex + 1))
        render()
    }

    internal fun requestDeleteChild(child: Child) {
        if (data.children.size <= ScheduleSettings.MIN_CHILDREN) {
            toast(getString(R.string.toast_min_children))
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_child_title)
            .setMessage(getString(R.string.dialog_delete_child_msg, childDisplayName(this, data, child)))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                val next = ScheduleMutations.deleteChild(data, child.id)
                if (next == null) {
                    toast(getString(R.string.toast_min_children))
                } else {
                    saveData(next)
                    toast(getString(R.string.toast_child_deleted))
                    render()
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    internal fun pickDayStart() {
        val cur = data.settings.dayStartMin
        android.app.TimePickerDialog(this, { _, h, m ->
            changeDayRange(h * 60 + m, data.settings.dayEndMin)
        }, cur / 60, cur % 60, true).show()
    }

    internal fun pickDayEnd() {
        val cur = data.settings.dayEndMin
        android.app.TimePickerDialog(this, { _, h, m ->
            changeDayRange(data.settings.dayStartMin, h * 60 + m)
        }, (cur / 60) % 24, cur % 60, true).show()
    }

    /** 표시 범위 변경(30분 단위로 맞추고 최소 2시간 간격을 지킨다). */
    internal fun changeDayRange(startMin: Int, endMin: Int) {
        val next = ScheduleMutations.setDayRange(data, startMin, endMin)
        if (next == null) {
            toast(getString(R.string.err_time_range))
            return
        }
        if (next.settings.dayStartMin == data.settings.dayStartMin && next.settings.dayEndMin == data.settings.dayEndMin) return
        saveData(next)
        toast(getString(R.string.toast_display_changed))
        render()
    }

    internal fun requestRenameCategory(categoryId: String) {
        val cat = data.settings.category(categoryId)
        val custom = cat.customName
        val hasCustom = custom != null
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_rename_cat_title)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save, null)
        // 기본 카테고리만 ‘기본값’으로 되돌릴 수 있다(커스텀 카테고리는 이름이 필수).
        if (hasCustom && !cat.isCustom) builder.setNeutralButton(R.string.btn_default, null)
        val input = android.widget.EditText(this).apply {
            setText(custom ?: "")
            hint = if (cat.isCustom) categoryDisplayName(this@MainActivity, data, categoryId)
            else getString(categoryDefaultNameRes(categoryId))
            setSingleLine(true)
            tag = "dialog_cat_name_input"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(col(R.color.text_primary))
            setHintTextColor(col(R.color.text_muted))
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = rounded(col(R.color.fill), 12f)
        }
        val wrap = FrameLayout(this).apply {
            setPadding(dp(22f), dp(8f), dp(22f), dp(0f))
            addView(input, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        builder.setView(wrap)
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val trimmed = ScheduleMutations.normalizeCategoryName(input.text.toString())
                if (trimmed.isEmpty()) {
                    if (cat.isCustom) {
                        toast(getString(R.string.err_category_required))
                        return@setOnClickListener
                    }
                    saveData(ScheduleMutations.renameCategory(data, categoryId, ""))
                    toast(getString(R.string.toast_category_renamed))
                    dialog.dismiss()
                    render()
                    return@setOnClickListener
                }
                if (isDuplicateCategoryName(trimmed, exceptId = categoryId)) {
                    toast(getString(R.string.err_category_duplicate))
                    return@setOnClickListener
                }
                saveData(ScheduleMutations.renameCategory(data, categoryId, trimmed))
                toast(getString(R.string.toast_category_renamed))
                dialog.dismiss()
                render()
            }
            if (hasCustom && !cat.isCustom) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    saveData(ScheduleMutations.renameCategory(data, categoryId, ""))
                    toast(getString(R.string.toast_category_renamed))
                    dialog.dismiss()
                    render()
                }
            }
        }
        dialog.show()
    }

    /** 같은 이름의 다른 카테고리가 있는지(대소문자·공백 정리 후 비교). */
    internal fun isDuplicateCategoryName(name: String, exceptId: String? = null): Boolean {
        val target = ScheduleMutations.normalizeCategoryName(name).lowercase(Locale.ROOT)
        if (target.isEmpty()) return false
        return data.settings.categories.any { cat ->
            cat.id != exceptId &&
                ScheduleMutations.normalizeCategoryName(categoryDisplayName(this, data, cat.id)).lowercase(Locale.ROOT) == target
        }
    }

    /** 커스텀 카테고리 삭제 — 그 카테고리의 일정은 기본 ‘기타 일정’으로 옮긴다. 기본 5종은 삭제하지 않는다. */
    internal fun requestDeleteCategory(category: Category) {
        if (!category.isCustom) return
        val name = categoryDisplayName(this, data, category.id)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_category_title)
            .setMessage(getString(R.string.dialog_delete_category_msg, name, getString(R.string.cat_other)))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                saveData(ScheduleMutations.deleteCategory(data, category.id))
                hiddenCategories.remove(category.id)
                toast(getString(R.string.toast_category_deleted))
                render()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    internal fun confirmReseedSample() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_reseed_title)
            .setMessage(R.string.dialog_reseed_msg)
            .setPositiveButton(R.string.btn_ok) { _, _ ->
                saveData(SampleData.build(this))
                toast(getString(R.string.toast_reseed_done))
                render()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    internal fun confirmResetAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_reset_title)
            .setMessage(R.string.dialog_reset_msg)
            .setPositiveButton(R.string.btn_reset) { _, _ ->
                data = KidsScheduleData()
                hiddenCategories.clear()
                saveData(data)
                toast(getString(R.string.toast_reset_done))
                render()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    internal fun openPrivacyPolicy() {
        val uri = Uri.parse(getString(R.string.privacy_policy_url))
        try {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: Throwable) {
                toast(getString(R.string.toast_cant_open_browser))
            }
        }
    }

    /** 이름 입력 다이얼로그(아이 이름 등). */
    internal fun showTextInputDialog(
        title: String,
        initial: String,
        hint: String,
        tag: String,
        onSave: (String) -> Unit,
    ) {
        val input = android.widget.EditText(this).apply {
            setText(initial)
            this.hint = hint
            setSingleLine(true)
            this.tag = tag
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(col(R.color.text_primary))
            setHintTextColor(col(R.color.text_muted))
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = rounded(col(R.color.fill), 12f)
        }
        val wrap = FrameLayout(this).apply {
            setPadding(dp(22f), dp(8f), dp(22f), dp(0f))
            addView(input, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(wrap)
            .setPositiveButton(R.string.btn_save, null)
            .setNegativeButton(R.string.btn_cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                onSave(input.text.toString())
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    internal fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // ───────────────────────── 하단 광고 (Google AdMob) ─────────────────────────

    private fun setupBanner() {
        if (isTestEnvironment()) return
        try {
            MobileAds.initialize(this) {}
            val widthDp = resources.configuration.screenWidthDp
            val adView = AdView(this).apply {
                adUnitId = getString(R.string.admob_banner_unit_id)
                setAdSize(
                    if (widthDp > 0) AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this@MainActivity, widthDp)
                    else AdSize.BANNER
                )
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        // 배너 슬롯은 본문 아래 전용 줄을 차지한다 — 본문을 가리지 않고 그만큼 본문이 줄어든다.
                        bannerSlot.visibility = View.VISIBLE
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        // 로드 실패·광고 없음 상태에서는 슬롯을 접어(높이 0) 빈 공간을 남기지 않는다.
                        bannerSlot.visibility = View.GONE
                    }
                }
            }
            bannerAdContainer.addView(
                adView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { gravity = Gravity.CENTER }
            )
            bannerAdView = adView
            adView.loadAd(AdRequest.Builder().build())
        } catch (_: Throwable) {
            bannerSlot.visibility = View.GONE
        }
    }

    /** Robolectric 같은 테스트 환경인지 — 테스트에서는 광고 SDK를 초기화하지 않는다. */
    private fun isTestEnvironment(): Boolean =
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.MODEL.contains("robolectric", ignoreCase = true)

    // ───────────────────────── 기본 레이아웃 ─────────────────────────

    private fun buildRoot(): View {
        // 세로 3단 구조 — [본문(weight 1)] / [배너 슬롯] / [하단 탭바]
        // 각자 전용 줄을 차지하므로 배너가 떠 있거나 닫혀도(GONE) 본문·범례·버튼을 가리지 않는다.
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(col(R.color.ground))
            tag = "root_column"
        }

        // 1) 본문 — 남는 높이 전부. 배너가 뜨면 그 높이만큼 줄어든다.
        pageHost = FrameLayout(this).apply { tag = "page_host" }
        root.addView(pageHost, LinearLayout.LayoutParams(MATCH, 0).apply { weight = 1f })

        // 2) AdMob 적응형 배너 슬롯 — 로드 전·실패 시 GONE(높이 0). 위쪽에 얇은 1dp 구분선.
        bannerSlot = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(col(R.color.card))
            tag = "banner_slot"
        }
        root.addView(bannerSlot, LinearLayout.LayoutParams(MATCH, WRAP))

        val topLine = View(this).apply {
            setBackgroundColor(col(R.color.divider))
            tag = "banner_top_line"
        }
        bannerSlot.addView(topLine, FrameLayout.LayoutParams(MATCH, dp(1f)).apply { gravity = Gravity.TOP })

        bannerAdContainer = FrameLayout(this).apply {
            setPadding(0, dp(4f), 0, dp(2f))
            tag = "banner_ad_container"
        }
        bannerSlot.addView(
            bannerAdContainer,
            FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(1f) }
        )

        // 3) 하단 탭 내비게이션 — 본문·배너 아래 전용 줄.
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(col(R.color.card), 21f)
            elevation = dp(10f).toFloat()
            clipToOutline = true
            setPadding(dp(6f), 0, dp(6f), 0)
            tag = "tab_bar"
        }
        root.addView(
            tabBar,
            LinearLayout.LayoutParams(MATCH, dp(56f)).apply {
                setMargins(dp(16f), dp(6f), dp(16f), dp(10f))
            }
        )

        val entries = listOf(
            R.string.tab_schedule to "tab_schedule",
            R.string.tab_settings to "tab_settings",
        )
        for ((i, entry) in entries.withIndex()) {
            val tv = TextView(this).apply {
                text = getString(entry.first)
                gravity = Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = boldTypeface()
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                tag = entry.second
                layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1f).apply {
                    topMargin = dp(6f)
                    bottomMargin = dp(6f)
                }
                setOnClickListener { selectTab(i) }
            }
            tabViews.add(tv)
            tabBar.addView(tv)
        }
        return root
    }

    companion object {
        const val TAB_SCHEDULE = 0
        const val TAB_SETTINGS = 1

        const val SEG_TODAY = 0
        const val SEG_MON_TUE = 1
        const val SEG_WED_FRI = 2
        const val SEG_SAT_SUN = 3
        const val SEG_ALL = 4

        /** 1분마다 현재 시간 줄 갱신 */
        const val TICK_MS = 60_000L

        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

        /** 언어 선택지 — "" 은 시스템 기본. */
        val LANGUAGE_TAGS = listOf("", "ko", "en", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi")

        /** 저장된 앱 언어 설정이 있으면 그 로케일로 리소스를 감싼다. */
        fun wrapLanguage(base: Context): Context {
            val tag = base.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(ScheduleStore.KEY_LANGUAGE, "") ?: ""
            if (tag.isEmpty()) return base
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return base.createConfigurationContext(config)
        }
    }
}
