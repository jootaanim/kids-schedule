package com.jootaanim.kidsschedule

import android.content.res.Resources
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * 앱 전역에서 현재 언어(로케일)의 리소스 문자열·날짜 표기를 읽는 도우미.
 * 고전적인 View 기반 화면에서도 언어별 문자열과 요일 이름이 같은 언어로 나오도록 한다.
 */
object AppLocale {
    @Volatile
    private var res: Resources? = null

    fun attach(resources: Resources) {
        res = resources
    }

    fun resources(): Resources? = res

    fun get(id: Int, vararg args: Any): String {
        val r = res ?: return ""
        return if (args.isEmpty()) r.getString(id) else r.getString(id, *args)
    }

    /** 날짜·요일 포맷에 쓸 로케일. resources 가 고른 언어와 같은 언어로 맞춘다. */
    fun locale(): Locale {
        val tag = res?.configuration?.locales?.get(0) ?: return Locale.US
        return supportedLocale(tag)
    }

    private fun supportedLocale(tag: Locale): Locale {
        val lang = tag.language
        return when (lang) {
            "ko" -> Locale.KOREAN
            "ja" -> Locale.JAPANESE
            "zh" -> {
                val traditional = tag.country.equals("TW", ignoreCase = true) ||
                    tag.country.equals("HK", ignoreCase = true) ||
                    tag.country.equals("MO", ignoreCase = true) ||
                    tag.script.equals("Hant", ignoreCase = true)
                // values-zh-rTW(번체)만 제공하므로 번체가 아니면 기본 영어로 폴백
                if (traditional) Locale.TRADITIONAL_CHINESE else Locale.US
            }
            "es" -> Locale.forLanguageTag("es-ES")
            "pt" -> Locale.forLanguageTag("pt-BR")
            "de" -> Locale.GERMAN
            "fr" -> Locale.FRENCH
            "in", "id" -> Locale.forLanguageTag("id-ID")
            "vi" -> Locale.forLanguageTag("vi-VN")
            else -> Locale.US
        }
    }
}

/** 날짜·요일 표기(현재 앱 언어 기준). */
object Formats {

    /** “12/28” */
    fun md(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}"

    /** “12/28 ~ 1/3” */
    fun weekRange(monday: LocalDate): String =
        AppLocale.get(R.string.week_range_format, md(monday), md(monday.plusDays(6)))

    /** 요일 전체 이름(“월요일”, “Monday”). */
    fun weekdayFull(dow: DayOfWeek): String =
        dow.getDisplayName(TextStyle.FULL, AppLocale.locale())

    /** 요일 짧은 이름(“월”, “Mon”). */
    fun weekdayShort(dow: DayOfWeek): String =
        dow.getDisplayName(TextStyle.SHORT, AppLocale.locale())

    /** 요일 한 글자(“월”, “M”). */
    fun weekdayNarrow(dow: DayOfWeek): String =
        dow.getDisplayName(TextStyle.NARROW, AppLocale.locale())

    /** “12/28 (월)” */
    fun fullDate(date: LocalDate): String =
        md(date) + " (" + weekdayNarrow(date.dayOfWeek) + ")"

    /** “2:10” */
    fun clock(min: Int): String = ScheduleLogic.clock(min)

    /** “13:00” */
    fun clock24(min: Int): String = ScheduleLogic.clock24(min)

    /** 일정 블록의 시간 표기 — 범위로 잘린 경우 “~3:30” / “2:10~” 로 줄인다. */
    fun eventTimeLabel(startMin: Int, endMin: Int, clipTop: Boolean, clipBottom: Boolean): String = when {
        clipTop && clipBottom -> ""
        clipTop -> AppLocale.get(R.string.time_end_only, clock(endMin))
        clipBottom -> AppLocale.get(R.string.time_start_only, clock(startMin))
        else -> AppLocale.get(R.string.time_slot_format, clock(startMin), clock(endMin))
    }

    /** 컴팩트(전체 7요일) 블록용 짧은 시간 표기 — 시작 시각만(“1:00”). 위가 잘리면 “~3:30”. */
    fun compactTimeLabel(startMin: Int, endMin: Int, clipTop: Boolean, clipBottom: Boolean): String = when {
        clipTop && clipBottom -> ""
        clipTop -> AppLocale.get(R.string.time_end_only, clock(endMin))
        else -> clock(startMin)
    }

    /** 승차/하차 안내 문구. 둘 다 없으면 null. */
    fun pickupDropoffLabel(pickupMin: Int?, dropoffMin: Int?): String? = when {
        pickupMin != null && dropoffMin != null ->
            AppLocale.get(R.string.event_pickup_dropoff, clock(pickupMin), clock(dropoffMin))
        pickupMin != null -> AppLocale.get(R.string.event_pickup_only, clock(pickupMin))
        dropoffMin != null -> AppLocale.get(R.string.event_dropoff_only, clock(dropoffMin))
        else -> null
    }
}
