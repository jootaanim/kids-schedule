package com.jootaanim.kidsschedule

/** 일반(오늘·월·화·수~금·토·일 등) 일정 블록의 자동 맞춤 글자 배치 결과. */
data class FittedBlockLayout(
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
        titleLines.size * titleSp * pxPerSp * BlockAutoFit.TITLE_LINE_FACTOR +
            timeLines.size * timeSp * pxPerSp * BlockAutoFit.TIME_LINE_FACTOR +
            subLines.size * subSp * pxPerSp * BlockAutoFit.SUB_LINE_FACTOR
}

/**
 * 일정 블록 글씨 자동 맞춤 — 블록의 실제 안쪽 가로·세로 크기(패딩 제외)와 글자 길이를 넘지 않는 범위에서
 * 제목 글씨를 최대한 크게(최대 22sp) 잡고, 좁고 짧은 칸에서는 5.5sp 까지 정밀하게 줄인다.
 *
 * Android Paint 에 의존하지 않는 순수 계산(측정 함수 주입)으로 단위 테스트한다.
 * 글씨 크기는 0.5sp 단위로 내려가며 가장 큰 크기를 고른다.
 */
object BlockAutoFit {
    const val MIN_TITLE_SP = 5.5f
    const val MAX_TITLE_SP = 22f
    const val STEP_SP = 0.5f
    const val MAX_TITLE_LINES = 2
    const val MAX_TIME_LINES = 1
    const val MAX_SUB_LINES = 2
    const val TITLE_LINE_FACTOR = 1.18f
    const val TIME_LINE_FACTOR = 1.22f
    const val SUB_LINE_FACTOR = 1.18f
    const val MAX_TIME_SP = 13f
    const val MIN_TIME_SP = 5.0f
    const val MAX_SUB_SP = 11f
    const val MIN_SUB_SP = 5.0f

    /** 22, 21.5, … 5.5 (큰 글씨부터) */
    val TITLE_SP_CANDIDATES: List<Float> =
        generateSequence(MAX_TITLE_SP) { it - STEP_SP }
            .takeWhile { it >= MIN_TITLE_SP - 0.001f }
            .toList()

    private fun roundHalf(v: Float): Float = Math.round(v * 2f) / 2f

    /** 제목 크기에 비례하는 시간 글씨 크기(5.0~13sp). */
    fun timeSpFor(titleSp: Float): Float = roundHalf((titleSp * 0.78f).coerceIn(MIN_TIME_SP, MAX_TIME_SP))

    /** 제목 크기에 비례하는 승차/하차 글씨 크기(5.0~11sp). */
    fun subSpFor(titleSp: Float): Float = roundHalf((titleSp * 0.72f).coerceIn(MIN_SUB_SP, MAX_SUB_SP))

    /**
     * @param measure (텍스트, sp, 굵게) → 픽셀 폭
     * @param pxPerSp 1sp 의 픽셀 크기(= density)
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
    ): FittedBlockLayout {
        val empty = FittedBlockLayout(MIN_TITLE_SP, emptyList(), MIN_TIME_SP, emptyList(), MIN_SUB_SP, emptyList())
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || innerW <= 0f || innerH <= 0f) return empty

        fun h(tLines: List<String>, tSp: Float, tm: List<String>, tmSp: Float, sb: List<String>, sbSp: Float): Float =
            tLines.size * tSp * pxPerSp * TITLE_LINE_FACTOR +
                (if (tm.isEmpty()) 0f else tm.size * tmSp * pxPerSp * TIME_LINE_FACTOR) +
                (if (sb.isEmpty()) 0f else sb.size * sbSp * pxPerSp * SUB_LINE_FACTOR)

        // 시간 라벨: 주어진 시작 크기(제목 비례) 이하에서 한 줄에 온전히 들어오는 가장 큰 크기.
        fun fitTime(startSp: Float): Pair<Float, List<String>>? {
            if (timeLabel.isBlank()) return null
            var sp = roundHalf(startSp)
            while (sp >= MIN_TIME_SP - 0.001f) {
                val lines = CompactBlockText.wrap(timeLabel, innerW, MAX_TIME_LINES, sp, false, measure)
                if (CompactBlockText.isComplete(lines, timeLabel)) return sp to lines
                sp -= STEP_SP
            }
            return null
        }

        // 승차/하차 라벨: ‘·’ 묶음(‘승차 5:30’ / ‘하차 7:15’)째로 최대 2줄에 들어가는 가장 큰 크기.
        // 라벨과 시각(‘하차’와 ‘7:15’)을 서로 다른 줄로 찢지 않고, 아주 좁은 칸에서만 글자 단위로 접는다.
        fun fitSub(startSp: Float): Pair<Float, List<String>>? {
            if (subLabel.isNullOrBlank()) return null
            var sp = roundHalf(startSp)
            while (sp >= MIN_SUB_SP - 0.001f) {
                val lines = CompactBlockText.wrapGroups(subLabel, innerW, MAX_SUB_LINES, sp, false, measure)
                if (lines != null) return sp to lines
                sp -= STEP_SP
            }
            sp = roundHalf(startSp)
            while (sp >= MIN_SUB_SP - 0.001f) {
                val lines = CompactBlockText.wrap(subLabel, innerW, MAX_SUB_LINES, sp, false, measure)
                if (CompactBlockText.isComplete(lines, subLabel)) return sp to lines
                sp -= STEP_SP
            }
            return null
        }

        // 1) 제목+시간+승차/하차 → 2) 제목+시간 → 3) 제목만 — 각 단계에서 가장 큰 제목 크기부터.
        data class Level(val withTime: Boolean, val withSub: Boolean)
        val levels = listOf(Level(true, true), Level(true, false), Level(false, false))
        for (level in levels) {
            for (allowOrphan in listOf(false, true)) {
                for (sp in TITLE_SP_CANDIDATES) {
                    val t = CompactBlockText.wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
                    if (!CompactBlockText.isComplete(t, cleanTitle)) continue
                    if (!allowOrphan && CompactBlockText.isOrphanLine(t)) continue
                    val tmSp = timeSpFor(sp)
                    val sbSp = subSpFor(sp)
                    val time = if (level.withTime) fitTime(tmSp) ?: continue else null
                    val sub = if (level.withSub) fitSub(sbSp) ?: continue else null
                    if (h(t, sp, time?.second ?: emptyList(), time?.first ?: tmSp, sub?.second ?: emptyList(), sub?.first ?: sbSp) <= innerH) {
                        return FittedBlockLayout(
                            titleSp = sp,
                            titleLines = t,
                            timeSp = time?.first ?: tmSp,
                            timeLines = time?.second ?: emptyList(),
                            subSp = sub?.first ?: sbSp,
                            subLines = sub?.second ?: emptyList(),
                        )
                    }
                }
            }
        }

        // 4) 아주 길거나 아주 짧은 블록: 최소 크기에서 제목 2줄(말줄임 허용), 높이에 맞게 승차/하차·시간부터 덜어 낸다.
        val sp = MIN_TITLE_SP
        val tmSp = timeSpFor(sp)
        val sbSp = subSpFor(sp)
        var tLines = CompactBlockText.wrap(cleanTitle, innerW, MAX_TITLE_LINES, sp, true, measure)
        var tm = fitTime(tmSp)?.second ?: emptyList()
        var sb = fitSub(sbSp)?.second ?: emptyList()
        while (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH && sb.isNotEmpty()) sb = emptyList()
        while (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH && tm.isNotEmpty() && tLines.size > 1) tm = emptyList()
        if (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH && tLines.size > 1) tLines = tLines.take(1)
        if (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH) tm = emptyList()
        if (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH && sb.isNotEmpty()) sb = emptyList()
        if (h(tLines, sp, tm, tmSp, sb, sbSp) > innerH) tLines = emptyList()
        return FittedBlockLayout(
            titleSp = sp,
            titleLines = tLines,
            timeSp = tmSp,
            timeLines = tm,
            subSp = sbSp,
            subLines = sb,
        )
    }
}
