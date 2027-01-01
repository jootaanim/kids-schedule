package com.jootaanim.kidsschedule

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

/**
 * 홈 화면 위젯 — 오늘의 아이들 시간표를 간단히 보여 준다.
 *  - 오늘 날짜·요일 + 아이 이름 + 오늘 일정 개수
 *  - 오늘 일정 목록(카테고리 색상 바 · 시간 · 제목 · 아이 · 메모), 지난 일정은 흐리게
 *  - 일정이 없으면 빈 안내 문구, 새로고침(↻) 버튼 / 위젯을 누르면 앱 열기
 * 앱에서 일정·카테고리 이름·색·요일 탭·주말 표시를 바꾸면 [updateAll] 로 즉시 갱신된다.
 */
class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateAll(context)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        updateAll(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.jootaanim.kidsschedule.action.WIDGET_REFRESH"
        const val DEFAULT_MAX_ROWS = 5
        const val MAX_ROWS_LIMIT = 10

        /** 설치된 모든 위젯을 지금 데이터로 다시 그린다(위젯이 없으면 아무 일도 하지 않는다). */
        fun updateAll(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
                for (id in ids) updateWidget(context, mgr, id)
            }
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val localized = MainActivity.wrapLanguage(context)
            val minHeightDp = runCatching {
                mgr.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            }.getOrDefault(0)
            val data = ScheduleStore(context).loadOrNull() ?: KidsScheduleData()
            val rv = buildRemoteViews(
                localized = localized,
                baseContext = context,
                data = data,
                today = AppClock.today(),
                nowMinutes = AppClock.nowMinutes(),
                minHeightDp = minHeightDp,
                widgetId = widgetId,
            )
            mgr.updateAppWidget(widgetId, rv)
        }

        /** 위젯 높이(dp)에 맞춰 보여 줄 일정 줄 수(기본 5줄, 최대 10줄). */
        fun maxRowsFor(minHeightDp: Int): Int =
            if (minHeightDp <= 0) DEFAULT_MAX_ROWS
            else ((minHeightDp - 72) / 38).coerceIn(2, MAX_ROWS_LIMIT)

        /**
         * 위젯 RemoteViews 를 만든다(순수 렌더 로직 — Robolectric 테스트·미리보기 캡처에도 그대로 쓴다).
         * @param localized 앱 언어 설정을 적용한 컨텍스트(문자열·색상)
         * @param baseContext RemoteViews 패키지·PendingIntent 용 컨텍스트
         */
        fun buildRemoteViews(
            localized: Context,
            baseContext: Context,
            data: KidsScheduleData,
            today: LocalDate,
            nowMinutes: Int,
            minHeightDp: Int = 0,
            widgetId: Int = 0,
        ): RemoteViews {
            val rv = RemoteViews(baseContext.packageName, R.layout.widget_schedule)

            val dayLabel = weekdayShortIn(localized, today.dayOfWeek.value)
            rv.setTextViewText(
                R.id.widget_title,
                "${localized.getString(R.string.widget_title)} · ${Formats.md(today)} ($dayLabel)",
            )

            val childNames = data.children.map { childDisplayName(localized, data, it) }
            val events = ScheduleLogic.eventsOn(data, today)

            val subtitleParts = ArrayList<String>()
            if (childNames.isNotEmpty()) subtitleParts.add(childNames.joinToString(" · "))
            subtitleParts.add(localized.getString(R.string.widget_count, events.size))
            rv.setTextViewText(R.id.widget_subtitle, subtitleParts.joinToString("  ·  "))

            // 앱 열기 · 새로고침 PendingIntent (Android 12+ 에서는 immutable 플래그 필수)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val openIntent = Intent(baseContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val openPi = PendingIntent.getActivity(baseContext, 0, openIntent, flags)
            val refreshIntent = Intent(baseContext, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                setData(Uri.parse("kidschedule://widget/refresh/$widgetId"))
            }
            val refreshPi = PendingIntent.getBroadcast(baseContext, 1, refreshIntent, flags)
            rv.setOnClickPendingIntent(R.id.widget_root, openPi)
            rv.setOnClickPendingIntent(R.id.widget_refresh, refreshPi)
            // 위젯 설명 문구도 앱 언어 설정을 따른다(런처가 기본 리소스로 inflate 하므로 직접 지정).
            rv.setContentDescription(R.id.widget_refresh, localized.getString(R.string.widget_refresh))
            rv.setContentDescription(R.id.widget_root, localized.getString(R.string.widget_description))

            rv.removeAllViews(R.id.widget_rows)
            if (events.isEmpty()) {
                rv.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                rv.setViewVisibility(R.id.widget_more, View.GONE)
                return rv
            }
            rv.setViewVisibility(R.id.widget_empty, View.GONE)

            val maxRows = maxRowsFor(minHeightDp)
            val shown = events.take(maxRows)
            val primary = localized.col(R.color.text_primary)
            val muted = localized.col(R.color.text_muted)

            for (ev in shown) {
                val row = RemoteViews(baseContext.packageName, R.layout.widget_row)
                val past = ev.endMin <= nowMinutes
                row.setTextViewText(R.id.row_title, ev.title)
                val timeLabel = localized.getString(
                    R.string.time_slot_format,
                    ScheduleLogic.clock(ev.startMin),
                    ScheduleLogic.clock(ev.endMin),
                )
                val detailParts = ArrayList<String>()
                detailParts.add(timeLabel)
                data.children.firstOrNull { it.id == ev.childId }?.let {
                    detailParts.add(childDisplayName(localized, data, it))
                }
                if (ev.memo.isNotBlank()) detailParts.add(ev.memo.trim())
                row.setTextViewText(R.id.row_detail, detailParts.joinToString(" · "))
                row.setTextColor(R.id.row_title, if (past) muted else primary)
                row.setInt(R.id.row_bar, "setBackgroundColor", localized.col(categoryLineRes(data, ev.categoryId)))
                row.setOnClickPendingIntent(R.id.widget_row_root, openPi)
                rv.addView(R.id.widget_rows, row)
            }

            if (events.size > shown.size) {
                rv.setViewVisibility(R.id.widget_more, View.VISIBLE)
                rv.setTextViewText(R.id.widget_more, localized.getString(R.string.widget_more, events.size - shown.size))
            } else {
                rv.setViewVisibility(R.id.widget_more, View.GONE)
            }
            return rv
        }
    }
}
