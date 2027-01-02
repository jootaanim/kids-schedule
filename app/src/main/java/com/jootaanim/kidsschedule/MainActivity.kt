package com.jootaanim.kidsschedule

import android.content.ActivityNotFoundException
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
import com.google.android.gms.ads.RequestConfiguration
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
        // 첫 화면 기본 탭 — 고정 ‘오늘’이 아니라 오늘 요일이 포함된 요일 묶음 탭(월·화 / 수~금 / 토·일 등).
        // 매칭되는 탭이 없으면 오늘 → 전체 순으로 폴백한다.
        segment = defaultSegmentForToday()
        savedInstanceState?.let { st ->
            tab = st.getInt("tab", TAB_SCHEDULE)
            segment = st.getInt("segment", segment)
            st.getString("weekStart")?.let { s ->
                runCatching { LocalDate.parse(s) }.getOrNull()?.let { w -> weekStart = w }
            }
            st.getStringArrayList("hidden")?.let { hiddenCategories.addAll(it) }
        }
        // 설정 변경 등으로 선택된 탭이 사라졌으면 쓸 수 있는 탭으로 안전하게 옮긴다.
        ensureValidSegment()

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
        ensureValidSegment()
        ScheduleWidgetProvider.updateAll(this)
    }

    internal fun selectTab(index: Int) {
        if (tab == index) return
        tab = index
        scrollToTopOnRender = true
        render()
    }

    /** 지금 보이는 상단 세그먼트 탭의 슬롯 번호 목록(왼쪽부터). */
    internal fun visibleSegments(): List<Int> =
        ScheduleTabs.visibleTabs(data.settings, showWeekend).map { it.slot }

    /** 오늘 요일이 포함된 첫 번째 요일 묶음 탭(없으면 오늘 → 전체 순 폴백) — 앱 첫 화면 기본 선택. */
    internal fun defaultSegmentForToday(): Int =
        ScheduleTabs.defaultSlotForToday(data.settings, showWeekend, AppClock.today().dayOfWeek.value)

    internal fun isSegmentVisible(slot: Int): Boolean =
        ScheduleTabs.visibleTabs(data.settings, showWeekend).any { it.slot == slot }

    /** 선택된 탭이 없어졌으면(탭 삭제·숨김 등) 오늘 → 전체 → 첫 탭 순으로 안전하게 옮긴다. */
    internal fun ensureValidSegment() {
        if (!isSegmentVisible(segment)) {
            segment = ScheduleTabs.fallbackSlot(data.settings, showWeekend)
        }
    }

    /** 토·일 표시를 켚다 끈다 — 끄면 상단 토·일 탭과 전체 탭의 토·일 열이 숨겨진다. */
    internal fun applyShowWeekend(show: Boolean) {
        if (showWeekend == show) return
        showWeekend = show
        store.showWeekend = show
        if (!isSegmentVisible(segment)) segment = ScheduleTabs.fallbackSlot(data.settings, showWeekend)
        toast(getString(if (show) R.string.toast_weekend_shown else R.string.toast_weekend_hidden))
        ScheduleWidgetProvider.updateAll(this)
        render()
    }

    internal fun selectSegment(index: Int) {
        if (!isSegmentVisible(index)) return
        val targetWeek = if (index == SEG_TODAY) ScheduleLogic.weekStart(AppClock.today()) else weekStart
        val weekChanged = targetWeek != weekStart
        weekStart = targetWeek
        if (segment == index && !weekChanged) return
        segment = index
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
        val tabs = ScheduleTabs.visibleTabs(data.settings, showWeekend)
        val todayDateInWeek = mon.plusDays((AppClock.today().dayOfWeek.value - 1).toLong())
        val entry = tabs.firstOrNull { it.slot == segment }
            ?: tabs.firstOrNull { it.slot == ScheduleTabs.fallbackSlot(data.settings, showWeekend) }
            ?: return listOf(todayDateInWeek)
        return when (entry.kind) {
            // ‘오늘’ 보기 — 지금 보고 있는 주(weekStart)에서 오늘과 같은 요일.
            // 이번 주면 오늘 그대로이고, ‘>’/‘<’로 주차를 옮기면 그 주의 같은 요일을 보여 준다.
            ScheduleTabs.Kind.TODAY -> listOf(todayDateInWeek)
            // 요일 묶음 탭(기본 월·화 / 수~금 / 토·일, 사용자 추가 탭) — 그 탭의 요일들을 월요일부터 차례로.
            ScheduleTabs.Kind.DAY_TAB -> ScheduleTabs.datesForTabDays(entry.days, mon)
            // ‘전체’ 보기 — 월~일 7요일(토·일 숨김 시 월~금 5요일)을 한 카드에 나란히.
            ScheduleTabs.Kind.ALL -> ScheduleTabs.datesForTabDays(entry.days, mon)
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
        // 새로 그린 시간표·설정 화면의 배치가 끝난 뒤 칸 높이를 맞춘다.
        scheduleTimetableRefit()
    }

    private fun updateTabBar() {
        for ((i, v) in tabViews.withIndex()) {
            val selected = i == tab
            v.setTextColor(col(if (selected) R.color.indigo else R.color.text_secondary))
            v.background = rounded(col(if (selected) R.color.indigo_soft else R.color.card), 15f)
        }
    }

    // ───────────────────────── 시간표 세로 높이 맞춤 (v1.0.12) ─────────────────────────

    /** 배치·탭 전환·배너 표시 상태가 바뀔 때 칸 높이 맞춤을 다음 메시지에서 한 번만 실행한다. */
    private val refitRunnable = Runnable { refitTimetableRows() }

    internal fun scheduleTimetableRefit() {
        if (!::pageHost.isInitialized) return
        pageHost.removeCallbacks(refitRunnable)
        pageHost.post(refitRunnable)
    }

    /**
     * 화면(배너·탭바 위 본문 뷰포트)에 남는 세로 공간을 시간표가 채우도록 30분 칸 높이를 맞춘다.
     * - 그리드·범례·사용 안내 팁 카드가 배너 위 한 화면에 함께 들어오면 남는 만큼 칸을 키워(최대 34dp) 빈 공간을 없앤다.
     * - 화면이 짧아서 기본 높이로도 넘치면 19dp를 그대로 두고 스크롤하게 둔다(글씨를 눌러 찌그러뜨리지 않는다).
     */
    internal fun refitTimetableRows() {
        if (tab != TAB_SCHEDULE) return
        val hostH = pageHost.height
        if (hostH <= 0) return
        val col = pageHost.findViewWithTag<View>("schedule_screen") as? LinearLayout ?: return
        val colGrids = grids.filter { it.parent === col }
        if (colGrids.isEmpty()) return
        val density = resources.displayMetrics.density
        if (density <= 0f) return

        // 본문 뷰포트 높이 — ScrollView 하단 여백은 빼고, 배너가 뜨면 그만큼 줄어든 값이 들어온다.
        val viewportPx = hostH - (pageScroll?.paddingBottom ?: 0)

        // 그리드를 뺀 고정 부분(제목·세그먼트 탭·범례·팁 카드·여백)의 실제 높이 합.
        var fixedPx = col.paddingTop + col.paddingBottom
        var gridBlockPx = 0
        for (i in 0 until col.childCount) {
            val v = col.getChildAt(i)
            val lp = v.layoutParams as? LinearLayout.LayoutParams
            val box = v.measuredHeight + (lp?.topMargin ?: 0) + (lp?.bottomMargin ?: 0)
            if (colGrids.any { it === v }) gridBlockPx += box else fixedPx += box
        }
        val gridMarginsPx = gridBlockPx - colGrids.sumOf { it.measuredHeight }
        val rows = colGrids.first().rowCount
        if (rows <= 0) return
        val headerPx = (TimetableGridView.DAY_HEADER_H + TimetableGridView.CHILD_HEADER_H) * density
        val availableRowsPx = viewportPx - fixedPx - gridMarginsPx - headerPx * colGrids.size
        val targetDp = availableRowsPx / (rows * colGrids.size * density)
        // 0.1dp 단위로 내림 — 반올림 때문에 뷰포트를 넘어 불필요한 스크롤이 생기지 않게 한다.
        val fittedDp = (kotlin.math.floor(targetDp * 10f) / 10f)
            .coerceIn(TimetableGridView.ROW_H_MIN, TimetableGridView.ROW_H_MAX)
        for (g in colGrids) g.rowHeightDp = fittedDp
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
        // 홈 화면 위젯이 날짜·남은 일정을 최신으로 보여 주도록 함께 갱신한다.
        ScheduleWidgetProvider.updateAll(this)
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

    internal fun segmentLabel(): String =
        ScheduleTabs.labelForSlot(this, data.settings, showWeekend, segment) ?: getString(R.string.seg_today)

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

    /**
     * 카테고리 삭제 — 기본 5종을 포함해 어느 카테고리든 삭제할 수 있다.
     * 그 카테고리의 일정은 다른 카테고리로 옮기고(확인 문구에 대상 표시), 마지막 1개만 남는 카테고리는 삭제하지 않는다.
     */
    internal fun requestDeleteCategory(category: Category) {
        if (data.settings.categories.size <= 1) {
            toast(getString(R.string.toast_min_categories))
            return
        }
        val targetId = ScheduleMutations.reassignTargetFor(data, category.id) ?: return
        val name = categoryDisplayName(this, data, category.id)
        val targetName = categoryDisplayName(this, data, targetId)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_category_title)
            .setMessage(getString(R.string.dialog_delete_category_msg, name, targetName))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                saveData(ScheduleMutations.deleteCategory(data, category.id))
                hiddenCategories.remove(category.id)
                toast(getString(R.string.toast_category_deleted))
                render()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    // ───────────────────────── 드래그로 일정 옮기기 ─────────────────────────

    /** 그리드에서 블록을 끌어 놓았을 때 — 15분 스냅·표시 범위 클램프·길이 유지로 저장하고 다시 그린다. */
    internal fun moveEventByDrag(event: ScheduleEvent, targetDate: LocalDate, startMin: Int) {
        val res = EventDrag.moveTo(
            data = data,
            eventId = event.id,
            targetDate = targetDate,
            startMin = startMin,
            rangeStartMin = data.settings.dayStartMin,
            rangeEndMin = data.settings.dayEndMin,
        ) ?: return
        if (!res.moved) return
        saveData(res.data)
        render()
        val msg = if (res.pickupClamped || res.dropoffClamped) {
            getString(R.string.toast_event_moved_pickup_clamped)
        } else {
            getString(R.string.toast_event_moved)
        }
        toast(msg)
    }

    // ───────────────────────── 요일 묶음 탭 설정 ─────────────────────────

    internal fun requestAddDayTab() {
        if (data.settings.dayTabs.size >= ScheduleSettings.MAX_DAY_TABS) {
            toast(getString(R.string.err_day_tab_limit, ScheduleSettings.MAX_DAY_TABS))
            return
        }
        showDayTabDialog(tab = null)
    }

    internal fun requestEditDayTab(tab: DayTab) {
        showDayTabDialog(tab)
    }

    internal fun requestDeleteDayTab(tab: DayTab) {
        val label = dayTabLabel(this, tab)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_day_tab_title)
            .setMessage(getString(R.string.dialog_delete_day_tab_msg, label))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                saveData(ScheduleMutations.deleteDayTab(data, tab.id))
                toast(getString(R.string.toast_day_tab_deleted))
                render()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    /** 요일 묶음 탭 추가·수정 다이얼로그 — 탭 이름(비우면 자동) + 월~일 요일 선택(1개 이상). */
    internal fun showDayTabDialog(tab: DayTab?) {
        val isEdit = tab != null
        val selectedDays = HashSet<Int>(tab?.days ?: emptySet())
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22f), dp(8f), dp(22f), dp(4f))
        }
        box.addView(
            styledText(getString(R.string.day_tab_name_hint), 12.5f, col(R.color.text_secondary), bold = true).apply {
                setPadding(dp(2f), 0, 0, dp(6f))
            }
        )
        val nameEdit = android.widget.EditText(this).apply {
            setText(tab?.customName ?: "")
            hint = daySummaryLabel(this@MainActivity, selectedDays.takeIf { it.isNotEmpty() } ?: setOf(1))
            setSingleLine(true)
            tag = "edit_day_tab_name"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(col(R.color.text_primary))
            setHintTextColor(col(R.color.text_muted))
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = rounded(col(R.color.fill), 12f)
        }
        box.addView(nameEdit, matchWrap())

        box.addView(
            styledText(getString(R.string.day_tab_days_label), 12.5f, col(R.color.text_secondary), bold = true).apply {
                setPadding(dp(2f), dp(14f), 0, dp(8f))
            }
        )
        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            tag = "edit_day_tab_days_row"
        }
        val dayChips = HashMap<Int, TextView>()
        fun refreshChips() {
            for ((dow, chip) in dayChips) {
                val sel = dow in selectedDays
                chip.setTextColor(col(if (sel) R.color.white else R.color.text_secondary))
                chip.typeface = if (sel) boldTypeface() else mediumTypeface()
                chip.background = if (sel) rounded(col(R.color.indigo), 11f) else rounded(col(R.color.fill), 11f)
                chip.isSelected = sel
            }
            if (nameEdit.text.isNullOrEmpty()) {
                nameEdit.hint = daySummaryLabel(this@MainActivity, selectedDays.takeIf { it.isNotEmpty() } ?: setOf(1))
            }
        }
        for (dow in 1..7) {
            val chip = TextView(this).apply {
                text = Formats.weekdayNarrow(java.time.DayOfWeek.of(dow))
                gravity = android.view.Gravity.CENTER
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                tag = "edit_day_tab_day_$dow"
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setOnClickListener {
                    if (!selectedDays.add(dow)) selectedDays.remove(dow)
                    refreshChips()
                }
            }
            dayChips[dow] = chip
            dayRow.addView(
                chip,
                LinearLayout.LayoutParams(0, dp(36f), 1f).apply { leftMargin = if (dow == 1) 0 else dp(4f) },
            )
        }
        refreshChips()
        box.addView(dayRow, matchWrap())

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (isEdit) R.string.dialog_edit_day_tab_title else R.string.dialog_add_day_tab_title)
            .setView(box)
            .setPositiveButton(R.string.btn_save, null)
            .setNegativeButton(R.string.btn_cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (selectedDays.isEmpty()) {
                    toast(getString(R.string.err_day_tab_days))
                    return@setOnClickListener
                }
                val rawName = nameEdit.text.toString()
                val next: KidsScheduleData?
                val msgRes: Int
                if (tab == null) {
                    next = ScheduleMutations.addDayTab(data, rawName, selectedDays)
                    msgRes = R.string.toast_day_tab_added
                    if (next == null) {
                        toast(getString(R.string.err_day_tab_limit, ScheduleSettings.MAX_DAY_TABS))
                        return@setOnClickListener
                    }
                } else {
                    next = ScheduleMutations.updateDayTab(data, tab.id, rawName, selectedDays)
                    msgRes = R.string.toast_day_tab_updated
                    if (next == null) {
                        toast(getString(R.string.err_day_tab_days))
                        return@setOnClickListener
                    }
                }
                saveData(next)
                toast(getString(msgRes))
                dialog.dismiss()
                render()
            }
        }
        dialog.show()
    }

    internal fun setShowTodayTab(show: Boolean) {
        if (data.settings.showTodayTab == show) return
        saveData(ScheduleMutations.setShowTodayTab(data, show))
        render()
    }

    internal fun setShowAllTab(show: Boolean) {
        if (data.settings.showAllTab == show) return
        saveData(ScheduleMutations.setShowAllTab(data, show))
        render()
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

    // ───────────────────────── 앱 공유 · 개발자의 다른 앱 보기 (규칙 14) ─────────────────────────

    /** 이 앱의 Google Play 스토어 주소(설치된 패키지명 기준). */
    internal val playStoreUrl: String
        get() = "https://play.google.com/store/apps/details?id=$packageName"

    /** ‘앱 공유하기’ — 앱 이름·간단 소개·Play 스토어 링크를 담은 텍스트 공유 인텐트. */
    internal fun buildShareAppIntent(): Intent {
        val text = getString(
            R.string.share_app_message,
            getString(R.string.app_name),
            getString(R.string.share_app_tagline),
            playStoreUrl,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
            putExtra(Intent.EXTRA_TEXT, text)
        }
    }

    /** ‘앱 공유하기’ — 시스템 공유 시트를 연다. 공유 앱이 없으면 안내만 띄운다. */
    internal fun shareApp() {
        val send = buildShareAppIntent()
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_app_chooser_title)))
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.toast_share_app_failed))
        }
    }

    /** ‘개발자의 다른 앱 보기’ — 개발자 페이지를 브라우저로 여는 인텐트. */
    internal fun buildMoreAppsIntent(): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.dev_page_url)))

    /** ‘개발자의 다른 앱 보기’ — 브라우저가 없으면 안내만 띄운다. */
    internal fun openMoreApps() {
        try {
            startActivity(buildMoreAppsIntent())
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.toast_cant_open_browser))
        }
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

    /**
     * 전역 광고 요청 설정 (가이드 13번) — 어린이·가족 앱이므로
     * ① 전체이용가(G 등급) 광고만 요청하고 ② 아동 대상(어린이) 취급 ③ 만 13세 미만 동의 연령 미만으로 표시한다.
     * 성인(18세 이상)·도박·주류·선정적 광고가 노출되지 않도록 한다.
     */
    internal fun adRequestConfiguration(): RequestConfiguration =
        RequestConfiguration.Builder()
            .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
            .setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
            .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE)
            .build()

    private fun setupBanner() {
        if (isTestEnvironment()) return
        try {
            // MobileAds.initialize 직전에 전역 RequestConfiguration(G 등급 상한 · 아동 대상 · 동의 연령 미만)을 적용한다(가이드 13번).
            MobileAds.setRequestConfiguration(adRequestConfiguration())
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
        // 본문 뷰포트 높이가 바뀌면(배너 표시·숨김, 화면 회전 등) 시간표 칸 높이를 다시 맞춘다.
        pageHost.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scheduleTimetableRefit() }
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

        const val SEG_TODAY = ScheduleTabs.SLOT_TODAY
        const val SEG_MON_TUE = ScheduleTabs.SLOT_MON_TUE
        const val SEG_WED_FRI = ScheduleTabs.SLOT_WED_FRI
        const val SEG_SAT_SUN = ScheduleTabs.SLOT_SAT_SUN
        const val SEG_ALL = ScheduleTabs.SLOT_ALL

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
