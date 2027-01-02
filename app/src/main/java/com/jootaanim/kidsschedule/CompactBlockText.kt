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
    const val MIN_SUB_SP = 4.5f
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

    /** 승차/하차 글씨 크기 후보 — 6.0 → 4.5sp (큰 글씨부터) */
    val SUB_SP_CANDIDATES: List<Float> =
        generateSequence(SUB_SP) { it - 0.5f }
            .takeWhile { it >= MIN_SUB_SP - 0.001f }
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

        // 승차/하차: ‘·’로 이은 묶음(‘승차 5:30’ / ‘하차 7:15’)을 한 줄씩 — 라벨과 시각을 서로 다른 줄로 찢지 않는다.
        // 6.0 → 4.5sp 로 줄여 가며 묶음째 온전히 들어가는 가장 큰 크기를 고른다.
        val subFit = fitSubLabel(subLabel, innerW, measure)
        val subLines = subFit.first
        val subSp = subFit.second

        fun h(tLines: List<String>, sp: Float, tm: List<String>, tmSp: Float, sb: List<String>, sbSp: Float): Float =
            tLines.size * sp * pxPerSp * TITLE_LINE_FACTOR +
                (if (tm.isEmpty()) 0f else tm.size * tmSp * pxPerSp * TIME_LINE_FACTOR) +
                (if (sb.isEmpty()) 0f else sb.size * sbSp * pxPerSp * SUB_LINE_FACTOR)

        // 1) 제목(온전) + 시간 + 승차/하차 → 2) 제목 + 시간 → 3) 제목만
        //    같은 단계에서는 ‘한 글자만 다음 줄로 떨어지는 고아 줄’이 없는 배치를 먼저 고른다.
        data class Extra(val tm: List<String>, val tmSp: Float, val sb: List<String>, val sbSp: Float)
        val levels = listOf(
            Extra(timeLines, timeSp ?: TIME_SP, subLines, subSp),
            Extra(timeLines, timeSp ?: TIME_SP, emptyList(), subSp),
            Extra(emptyList(), TIME_SP, emptyList(), subSp),
        )
        for (level in levels) {
            for (allowOrphan in listOf(false, true)) {
                for (sp in TITLE_SP_CANDIDATES) {
                    val t = wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
                    if (!isComplete(t, cleanTitle)) continue
                    if (!allowOrphan && isOrphanLine(t)) continue
                    if (h(t, sp, level.tm, level.tmSp, level.sb, level.sbSp) <= innerH) {
                        return CompactBlockLayout(sp, t, level.tmSp, level.tm, level.sbSp, level.sb)
                    }
                }
            }
        }

        // 4) 아주 긴 제목: 최소 크기에서 2줄(말줄임 허용), 높이에 맞게 승차/하차·시간부터 덜어 낸다.
        val sp = MIN_TITLE_SP
        var tLines = wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
        var tm = timeLines
        var sb = subLines
        while (h(tLines, sp, tm, timeSp ?: TIME_SP, sb, subSp) > innerH && sb.isNotEmpty()) sb = emptyList()
        while (h(tLines, sp, tm, timeSp ?: TIME_SP, sb, subSp) > innerH && tm.isNotEmpty() && tLines.size > 1) tm = emptyList()
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb, subSp) > innerH && tLines.size > 1) tLines = tLines.take(1)
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb, subSp) > innerH) tm = emptyList()
        if (h(tLines, sp, tm, timeSp ?: TIME_SP, sb, subSp) > innerH && sb.isNotEmpty()) sb = emptyList()
        return CompactBlockLayout(sp, tLines, timeSp ?: TIME_SP, tm, subSp, sb)
    }

    /**
     * 승차/하차 문구 배치 — ‘·’ 묶음 단위로 줄을 나눠 ‘하차’와 ‘7:15’ 같은 라벨·시각이 서로 다른 줄로 찢어지지 않게 한다.
     * 묶음째 들어가는 가장 큰 글씨 크기(6.0 → 4.5sp)를 고르고, 아주 좁은 칸에서만 글자 단위 줄바꿈으로 폴백한다.
     */
    private fun fitSubLabel(
        subLabel: String?,
        innerW: Float,
        measure: (text: String, sp: Float, bold: Boolean) -> Float,
    ): Pair<List<String>, Float> {
        if (subLabel.isNullOrBlank()) return emptyList<String>() to SUB_SP
        for (sp in SUB_SP_CANDIDATES) {
            val grouped = wrapGroups(subLabel, innerW, MAX_SUB_LINES, sp, false, measure)
            if (grouped != null) return grouped to sp
        }
        for (sp in SUB_SP_CANDIDATES) {
            val wrapped = wrap(subLabel, innerW, MAX_SUB_LINES, sp, false, measure)
            if (isComplete(wrapped, subLabel)) return wrapped to sp
        }
        return emptyList<String>() to SUB_SP
    }

    /**
     * ‘·’로 이어 붙인 승차/하차 묶음(‘승차 5:30’ · ‘하차 7:15’)을 묶음째로 줄바꿈한다.
     * 묶음 안의 라벨과 시각(‘하차’와 ‘7:15’)은 서로 다른 줄로 찢어지지 않는다.
     * 모든 묶음이 한 줄 폭 안에 들어가고 [maxLines] 줄 안에 담기면 줄 목록을, 아니면 null.
     */
    fun wrapGroups(
        text: String,
        maxWidth: Float,
        maxLines: Int,
        sp: Float,
        bold: Boolean,
        measure: (text: String, sp: Float, bold: Boolean) -> Float,
    ): List<String>? {
        val clean = text.trim()
        if (clean.isEmpty() || maxWidth <= 0f || maxLines <= 0) return null
        if (measure(clean, sp, bold) <= maxWidth) return listOf(clean)
        val groups = clean.split('·').map { it.trim() }.filter { it.isNotEmpty() }
        if (groups.isEmpty()) return null
        val sep = if (clean.contains(" · ")) " · " else "·"
        val lines = ArrayList<String>()
        var current = groups.first()
        if (measure(current, sp, bold) > maxWidth) return null
        for (i in 1 until groups.size) {
            val g = groups[i]
            val candidate = current + sep + g
            if (measure(candidate, sp, bold) <= maxWidth) {
                current = candidate
            } else {
                if (lines.size + 1 >= maxLines) return null
                lines.add(current)
                if (measure(g, sp, bold) > maxWidth) return null
                current = g
            }
        }
        lines.add(current)
        return if (lines.size <= maxLines) lines else null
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
