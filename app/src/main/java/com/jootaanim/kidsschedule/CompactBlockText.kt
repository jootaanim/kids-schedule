package com.jootaanim.kidsschedule

/** 컴팩트(전체 7요일) 일정 블록의 글자 배치 결과. */
data class CompactBlockLayout(
    val titleSp: Float,
    val titleLines: List<String>,
    val timeSp: Float,
    val timeLines: List<String>,
    val subSp: Float,
    val subLines: List<String>,
) {
    val titleComplete: Boolean
        get() = titleLines.isNotEmpty() && titleLines.none { it.endsWith("…") }

    val timeComplete: Boolean
        get() = timeLines.isNotEmpty() && timeLines.none { it.endsWith("…") }

    val subComplete: Boolean
        get() = subLines.isNotEmpty() && subLines.none { it.endsWith("…") }

    fun heightPx(pxPerSp: Float): Float =
        titleLines.size * titleSp * pxPerSp * CompactBlockText.TITLE_LINE_FACTOR +
            timeLines.size * timeSp * pxPerSp * CompactBlockText.TIME_LINE_FACTOR +
            subLines.size * subSp * pxPerSp * CompactBlockText.SUB_LINE_FACTOR
}

/**
 * 컴팩트 블록 글자 배치 — 폭이 좁아도 제목이 잘리지 않도록 글씨 크기를 8.5sp→5.5sp 로 자동 축소하고,
 * 시간(시작 시각)·승차/하차는 가능한 만큼 줄바꿈해 모두 보여 준다.
 * Android Paint 에 의존하지 않는 순수 계산(측정 함수 주입)으로 단위 테스트한다.
 */
object CompactBlockText {
    const val MAX_TITLE_SP = 8.5f
    const val MIN_TITLE_SP = 5.5f
    const val TITLE_STEP_SP = 0.5f
    const val TIME_SP = 6.5f
    const val MIN_TIME_SP = 5.0f
    const val SUB_SP = 6.0f
    const val MAX_TITLE_LINES = 2
    const val MAX_TIME_LINES = 1
    const val MAX_SUB_LINES = 4
    const val TITLE_LINE_FACTOR = 1.15f
    const val TIME_LINE_FACTOR = 1.18f
    const val SUB_LINE_FACTOR = 1.15f

    /** 8.5, 8.0, … 5.5 (큰 글씨부터) */
    val TITLE_SP_CANDIDATES: List<Float> =
        generateSequence(MAX_TITLE_SP) { it - TITLE_STEP_SP }
            .takeWhile { it >= MIN_TITLE_SP - 0.001f }
            .toList()

    /**
     * @param measure (텍스트, sp, 굵게) → 픽셀 폭
     * @param pxPerSp 1sp 의 픽셀 크기(= density × fontScale)
     * @param innerW 블록 안쪽 글자 폭(px)
     * @param innerH 블록 안쪽 높이(px)
     */
    fun layout(
        title: String,
        timeLabel: String,
        subLabel: String?,
        innerW: Float,
        innerH: Float,
        pxPerSp: Float,
        measure: (text: String, sp: Float, bold: Boolean) -> Float,
    ): CompactBlockLayout {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || innerW <= 0f) {
            return CompactBlockLayout(MIN_TITLE_SP, emptyList(), TIME_SP, emptyList(), SUB_SP, emptyList())
        }

        // 시간: 온전히 한 줄에 들어오는 가장 큰 크기(6.5 → 5.0sp). 그래도 안 들어가면 생략.
        val timeSp = generateSequence(TIME_SP) { it - 0.5f }
            .takeWhile { it >= MIN_TIME_SP - 0.001f }
            .firstOrNull { timeLabel.isNotBlank() && measure(timeLabel, it, false) <= innerW }
        val timeLines = if (timeSp != null) {
            wrap(timeLabel, innerW, MAX_TIME_LINES, timeSp, false, measure)
        } else {
            emptyList()
        }

        // 승차/하차: 4줄까지 접어서 온전히 들어가면 포함(아니면 생략).
        val subLines = if (!subLabel.isNullOrBlank()) {
            val wrapped = wrap(subLabel, innerW, MAX_SUB_LINES, SUB_SP, false, measure)
            if (isComplete(wrapped, subLabel)) wrapped else emptyList()
        } else {
            emptyList()
        }

        fun h(tLines: List<String>, sp: Float, tm: List<String>, tmSp: Float, sb: List<String>): Float =
            tLines.size * sp * pxPerSp * TITLE_LINE_FACTOR +
                (if (tm.isEmpty()) 0f else tm.size * tmSp * pxPerSp * TIME_LINE_FACTOR) +
                sb.size * SUB_SP * pxPerSp * SUB_LINE_FACTOR

        // 1) 제목(온전) + 시간 + 승차/하차 → 2) 제목 + 시간 → 3) 제목만
        //    같은 단계에서는 ‘한 글자만 다음 줄로 떨어지는 고아 줄’이 없는 배치를 먼저 고른다.
        data class Extra(val tm: List<String>, val tmSp: Float, val sb: List<String>)
        val levels = listOf(
            Extra(timeLines, timeSp ?: TIME_SP, subLines),
            Extra(timeLines, timeSp ?: TIME_SP, emptyList()),
            Extra(emptyList(), TIME_SP, emptyList()),
        )
        for (level in levels) {
            for (allowOrphan in listOf(false, true)) {
                for (sp in TITLE_SP_CANDIDATES) {
                    val t = wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
                    if (!isComplete(t, cleanTitle)) continue
                    if (!allowOrphan && isOrphanLine(t)) continue
                    if (h(t, sp, level.tm, level.tmSp, level.sb) <= innerH) {
                        return CompactBlockLayout(sp, t, level.tmSp, level.tm, SUB_SP, level.sb)
                    }
                }
            }
        }

        // 4) 아주 긴 제목: 최소 크기에서 2줄(말줄임 허용), 높이에 맞게 승차/하차·시간부터 덜어 낸다.
        val sp = MIN_TITLE_SP
        var tLines = wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
        var tm = timeLines
        var sb = subLines
        while (h(tLines, sp, tm, timeSp ?: TIME_SP, sb) > innerH && sb.isNotEmpty()) sb = emptyList()
        while (h(tLines, sp, tm, timeSp ?: TIME_SP, sb) > innerH && tm.isNotEmpty() && tLines.size > 1) tm = emptyList()
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb) > innerH && tLines.size > 1) tLines = tLines.take(1)
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb) > innerH) tm = emptyList()
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb) > innerH && sb.isNotEmpty()) sb = emptyList()
        return CompactBlockLayout(sp, tLines, timeSp ?: TIME_SP, tm, SUB_SP, sb)
    }

    /** 글자 폭에 맞춰 줄을 나누고, 마지막 줄이 넘치면 …로 자른다. */
    fun wrap(
        text: String,
        maxWidth: Float,
        maxLines: Int,
        sp: Float,
        bold: Boolean,
        measure: (text: String, sp: Float, bold: Boolean) -> Float,
    ): List<String> {
        val out = ArrayList<String>()
        var remaining = text.trim()
        if (remaining.isEmpty() || maxWidth <= 0f) return out
        for (lineIdx in 0 until maxLines) {
            if (remaining.isEmpty()) break
            if (measure(remaining, sp, bold) <= maxWidth) {
                out.add(remaining)
                remaining = ""
                break
            }
            if (lineIdx == maxLines - 1) {
                out.add(ellipsize(remaining, maxWidth, sp, bold, measure))
                remaining = ""
                break
            }
            var lo = 1
            var hi = remaining.length
            while (lo < hi) {
                val mid = (lo + hi + 1) / 2
                if (measure(remaining.substring(0, mid), sp, bold) <= maxWidth) lo = mid else hi = mid - 1
            }
            var take = lo.coerceAtLeast(1)
            val lastSpace = remaining.substring(0, take).lastIndexOf(' ')
            if (lastSpace > 0 && take - lastSpace <= 14) take = lastSpace
            out.add(remaining.substring(0, take).trim())
            remaining = remaining.substring(take).trim()
        }
        return out
    }

    private fun ellipsize(
        text: String,
        maxWidth: Float,
        sp: Float,
        bold: Boolean,
        measure: (text: String, sp: Float, bold: Boolean) -> Float,
    ): String {
        if (measure(text, sp, bold) <= maxWidth) return text
        val ell = "…"
        var end = text.length
        while (end > 1 && measure(text.substring(0, end) + ell, sp, bold) > maxWidth) end--
        return text.substring(0, end).trimEnd() + ell
    }

    /** 줄이 2개 이상인데 마지막 줄이 한 글자만 남는 어색한 줄바꿈. */
    fun isOrphanLine(lines: List<String>): Boolean =
        lines.size > 1 && lines.last().trim().length <= 1 && lines.first().trim().length >= 2

    /** 줄 목록이 원문을 빠짐없이 담고 있는지(말줄임 없음). 공백 차이는 무시한다. */
    fun isComplete(lines: List<String>, text: String): Boolean {
        if (lines.isEmpty()) return false
        if (lines.any { it.endsWith("…") }) return false
        return lines.joinToString("").replace(" ", "") == text.replace(" ", "")
    }
}
