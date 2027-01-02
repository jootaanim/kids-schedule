package com.jootaanim.kidsschedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 컴팩트(전체 7요일) 블록 글자 배치 순수 단위 테스트.
 * 가짜 글자 폭(CJK = 1em, 라틴/숫자 = 0.56em, 공백 = 0.3em)으로 측정해
 * 360dp 폰(360×640dp xxhdpi)에서 2명 아이 기준 블록 안쪽 폭(61.5px)과 높이로 검증한다.
 */
class CompactBlockTextTest {

    private val pxPerSp = 3f // xxhdpi 1sp = 3px

    private fun charEm(c: Char): Float = when {
        c == ' ' -> 0.30f
        c == '…' -> 1.0f
        c == ':' -> 0.32f
        c == '~' || c == '·' -> 0.45f
        c.code < 128 -> 0.56f
        else -> 1.0f // 한글·한자 등 전각
    }

    private val measure: (String, Float, Boolean) -> Float = { text, sp, _ ->
        text.sumOf { (charEm(it) * sp * pxPerSp).toDouble() }.toFloat()
    }

    /** 30분 칸(19dp) 블록의 안쪽 높이(px) */
    private val innerH30 = (19f - 1f) * 3f - 1.5f
    /** 50분 블록(1:00~1:50) 안쪽 높이(px) */
    private val innerH50 = (50f / 30f * 19f - 1f) * 3f - 1.5f
    /** 105분 블록(수영 5:30~7:15) 안쪽 높이(px) */
    private val innerH105 = (105f / 30f * 19f - 1f) * 3f - 1.5f
    /** 90분 블록(태권도 3:00~4:30) 안쪽 높이(px) */
    private val innerH90 = (90f / 30f * 19f - 1f) * 3f - 1.5f
    /** 360dp 화면·2명 아이 기준 컴팩트 블록 안쪽 폭(px) */
    private val innerW = 61.5f

    private fun layout(title: String, time: String, sub: String? = null, innerH: Float = innerH50) =
        CompactBlockText.layout(
            title = title,
            timeLabel = time,
            subLabel = sub,
            innerW = innerW,
            innerH = innerH,
            pxPerSp = pxPerSp,
            measure = measure,
        )

    @Test
    fun sampleTitles_areComplete_withoutEllipsisOrOrphanLines() {
        // (제목, 시간, 블록 안쪽 높이, 시간까지 함께 보여야 하는지)
        data class Case(val title: String, val time: String, val h: Float, val expectTime: Boolean)
        val cases = listOf(
            Case("학교", "1:00", innerH50, true),
            Case("수학학원", "2:10", innerH50, true),
            Case("학교 방과후", "2:00", innerH50, true),
            Case("화상영어", "4:00", innerH30, false),
            Case("국어·논술", "7:00", innerH105, true),
            Case("피아노", "2:00", innerH50, true),
            Case("수영", "5:30", innerH105, true),
            Case("태권도", "3:00", innerH90, true),
            Case("돌봄", "2:00", innerH90, true),
        )
        for (c in cases) {
            val title = c.title
            val l = layout(title, c.time, null, c.h)
            assertTrue("제목 완전 표시: $title → ${l.titleLines}", l.titleComplete)
            assertEquals("제목 원문 유지: $title", title.replace(" ", ""), l.titleLines.joinToString("").replace(" ", ""))
            assertFalse("고아 줄 없음: $title → ${l.titleLines}", CompactBlockText.isOrphanLine(l.titleLines))
            assertTrue("글씨 크기 범위: $title ${l.titleSp}", l.titleSp in 5.5f..8.5f)
            if (c.expectTime) {
                assertTrue("시간 완전 표시: $title → ${l.timeLines}", l.timeComplete)
                assertEquals("시간 텍스트: $title", c.time, l.timeLines.joinToString(""))
            } else if (l.timeLines.isNotEmpty()) {
                assertTrue("시간 말줄임 없음: $title", l.timeComplete)
            }
            assertTrue(
                "블록 높이 안에 들어간다: $title",
                l.heightPx(pxPerSp) <= c.h + 0.01f,
            )
        }
    }

    @Test
    fun titles_keepLargestPossibleSize_andPreferBalancedBreaks() {
        // "수학학원" 은 8.5sp 에서 2+2 로 온전히 들어간다
        val math = layout("수학학원", "2:10", null, innerH50)
        assertEquals(8.5f, math.titleSp, 0.01f)
        assertEquals(listOf("수학", "학원"), math.titleLines)

        // "화상영어"(30분 블록)는 2+2 두 줄로 — 3+1 고아 줄로 쪼개지 않는다
        val online = layout("화상영어", "4:00", null, innerH30)
        assertEquals(listOf("화상", "영어"), online.titleLines)
        assertTrue("30분 블록은 제목 2줄이면 시간 줄은 생략", online.timeLines.isEmpty())

        // "태권도" 는 2+1 고아 줄 대신 6.5sp 한 줄
        val taekwondo = layout("태권도", "3:00", null, innerH90)
        assertEquals(listOf("태권도"), taekwondo.titleLines)
        assertEquals(6.5f, taekwondo.titleSp, 0.01f)

        // "학교 방과후" 는 "학교" / "방과후" 두 줄로 온전히
        val aftercare = layout("학교 방과후", "2:00", null, innerH50)
        assertEquals(listOf("학교", "방과후"), aftercare.titleLines)
    }

    @Test
    fun longTitle_fallsBackToMinimumSize_withEllipsisButStillShowsText() {
        val title = "수학 심화반 특별보충수업"
        val l = layout(title, "2:10", null, innerH50)
        assertEquals(CompactBlockText.MIN_TITLE_SP, l.titleSp, 0.01f)
        assertTrue("최소 크기에서도 첫 줄은 그대로 그린다: ${l.titleLines}", l.titleLines.isNotEmpty())
        assertTrue("두 줄 이하", l.titleLines.size <= CompactBlockText.MAX_TITLE_LINES)
        assertTrue("높이 초과 금지", l.heightPx(pxPerSp) <= innerH50 + 0.01f)
    }

    @Test
    fun pickupDropoff_subLines_areComplete_whenRoomAllows_andOmittedOtherwise() {
        val swim = layout("수영", "5:30", "승차 5:30 · 하차 7:15", innerH105)
        assertEquals(listOf("수영"), swim.titleLines)
        assertTrue("승차·하차 표시", swim.subLines.isNotEmpty())
        assertTrue("승차·하차 완전 표시: ${swim.subLines}", swim.subComplete)
        // v1.0.10 — ‘·’ 묶음째 줄을 나눈다: ‘승차 5:30’ / ‘하차 7:15’ (라벨과 시각을 찍지 않는다)
        assertEquals(listOf("승차 5:30", "하차 7:15"), swim.subLines)
        assertTrue("승차/하차 글씨 크기 하한 이상", swim.subSp >= CompactBlockText.MIN_SUB_SP - 0.001f)
        assertEquals("승차5:30하차7:15", swim.subLines.joinToString("").replace(" ", ""))

        // 아주 좁고 낮은 블록에서는 승차·하차를 덜어 내고 제목을 살린다
        val tiny = layout("수영", "5:30", "승차 5:30 · 하차 7:15", innerH30)
        assertTrue(tiny.titleComplete)
        assertTrue("높이 안에 들어간다", tiny.heightPx(pxPerSp) <= innerH30 + 0.01f)
        assertTrue("좁은 칸에서는 승차·하차 생략", tiny.subLines.isEmpty())
    }

    @Test
    fun pickupDropoff_neverSplitsLabelFromTime_acrossWidths() {
        val sub = "승차 5:30 · 하차 7:15"
        // 컴팩트 칸 폭을 60~120px 로 바꿔 가며: 하차와 7:15 가 다른 줄로 찢어지지 않는다
        for (w in listOf(120f, 90f, 75f, 61.5f)) {
            val l = CompactBlockText.layout(
                title = "수영", timeLabel = "5:30", subLabel = sub,
                innerW = w, innerH = innerH105, pxPerSp = pxPerSp, measure = measure,
            )
            assertTrue("w=$w 승차·하차 표시: ${l.subLines}", l.subLines.isNotEmpty())
            assertTrue("w=$w 완전 표시: ${l.subLines}", l.subComplete)
            assertTrue(
                "w=$w 묶음이 찢어졌다: ${l.subLines}",
                l.subLines.all { it == sub || it == "승차 5:30" || it == "하차 7:15" },
            )
            assertFalse("w=$w 고아 라벨 없음", l.subLines.any { it == "승차" || it == "하차" || it == "5:30" || it == "7:15" })
            assertTrue("w=$w 줄 수 최대 4", l.subLines.size <= CompactBlockText.MAX_SUB_LINES)
            assertTrue("w=$w 높이 안", l.heightPx(pxPerSp) <= innerH105 + 0.01f)
            assertTrue("w=$w 너비 안", l.subLines.all { measure(it, l.subSp, false) <= w + 0.01f })
        }
    }

    @Test
    fun narrowFourChildren_neverCrashes_andKeepsLinesWithinBlock() {
        // 4명 아이 → 블록 안쪽 폭 약 26px
        val narrowW = 26f
        val l = CompactBlockText.layout(
            title = "수학학원",
            timeLabel = "2:10",
            subLabel = "승차 5:30 · 하차 7:15",
            innerW = narrowW,
            innerH = innerH50,
            pxPerSp = pxPerSp,
            measure = measure,
        )
        assertTrue(l.titleLines.isNotEmpty())
        assertTrue("높이 초과 금지", l.heightPx(pxPerSp) <= innerH50 + 0.01f)
        assertEquals(CompactBlockText.MIN_TITLE_SP, l.titleSp, 0.01f)
    }

    @Test
    fun tinyBlock_returnsAtMostOneLine_andEmptyTitleIsSafe() {
        val l = layout("학교 방과후", "1:00", null, innerH = 10f)
        assertTrue(l.titleLines.size <= 1)

        val empty = layout("   ", "1:00", null, innerH50)
        assertTrue(empty.titleLines.isEmpty())
    }
}
