package com.jootaanim.kidsschedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.8 — 일정 블록 글씨 자동 맞춤(BlockAutoFit) 순수 로직 검증.
 *  - 넓은 칸은 시원하게 큰 글씨, 좁은 칸은 자동으로 작게(하한 5.5sp)
 *  - 측정된 높이·너비가 블록 안쪽 크기를 절대 넘지 않는다
 *  - 아주 긴 제목은 말줄임으로라도 경계 안에 들어온다
 */
class BlockAutoFitTest {

    private val pxPerSp = 1f
    // 한글은 1em, 영문·숫자는 0.58em 폭으로 가정한 가짜 측정 함수
    private val measure: (String, Float, Boolean) -> Float = { text, sp, _ ->
        text.sumOf { ch -> (if (ch.code > 0x2E80) 1.0 else 0.58) * sp }.toFloat()
    }

    private fun layout(title: String, w: Float, h: Float, time: String = "3:00~4:00", sub: String? = null) =
        BlockAutoFit.layout(title, time, sub, w, h, pxPerSp, measure)

    @Test
    fun wideBlock_getsMuchBiggerTitleThanNarrowBlock() {
        // ‘오늘’ 탭 넓은 칸(약 140dp 폭, 1시간 블록 36dp 높이)
        val wide = layout("수학학원", 140f, 36f)
        // ‘수~금’ 좁은 칸(약 44dp 폭, 같은 높이)
        val narrow = layout("수학학원", 44f, 36f)

        assertTrue("넓은 칸 제목 15sp 이상: ${wide.titleSp}", wide.titleSp >= 15f)
        assertTrue("넓은 칸이 좁은 칸보다 크다: wide=${wide.titleSp} narrow=${narrow.titleSp}", wide.titleSp > narrow.titleSp)
        assertTrue("좁은 칸도 하한 5.5sp 이상: ${narrow.titleSp}", narrow.titleSp >= BlockAutoFit.MIN_TITLE_SP)
        // 넓은 칸은 제목 한 줄 + 시간까지 온전히
        assertTrue(wide.titleComplete)
        assertEquals(listOf("수학학원"), wide.titleLines)
        assertTrue("넓은 칸 시간 표시: ${wide.timeLines}", wide.timeLines.isNotEmpty() && wide.timeComplete)
    }

    @Test
    fun hugeBlock_capsAtMaxTitleSize_andTinyBlock_staysInside() {
        val huge = layout("수학", 600f, 400f)
        assertEquals(BlockAutoFit.MAX_TITLE_SP, huge.titleSp, 0.01f)
        assertTrue(huge.timeComplete)
        assertTrue(huge.heightPx(pxPerSp) <= 400f)

        // 30분(약 18dp) 아주 짧은 칸 — 최소 크기라도 높이 안에 들어온다
        val short = layout("수학학원", 140f, 18f)
        assertTrue(short.titleSp >= BlockAutoFit.MIN_TITLE_SP)
        assertTrue("짧은 칸 높이 안: ${short.heightPx(pxPerSp)} <= 18", short.heightPx(pxPerSp) <= 18f + 0.01f)
        assertTrue(short.titleComplete)
        // 아주 좁고 짧은 칸(‘전체’ 수준: 폭 22dp, 높이 18dp)
        val tiny = layout("학교방과후", 22f, 18f)
        assertTrue(tiny.titleSp >= BlockAutoFit.MIN_TITLE_SP)
        assertTrue("아주 좁은 칸 높이 안: ${tiny.heightPx(pxPerSp)}", tiny.heightPx(pxPerSp) <= 18f + 0.01f)
        assertTrue("아주 좁은 칸 폭 안", tiny.titleLines.all { measure(it, tiny.titleSp, true) <= 22f + 0.01f })
    }

    @Test
    fun everyLayout_fitsInsideWidthAndHeight_withoutOverflow() {
        val titles = listOf(
            "학교", "수학학원", "학교 방과후", "화상영어", "국어·논술", "태권도", "수영",
            "아주아주 긴 일정 제목입니다 정말 깁니다", "Math Academy Class", "피아노",
        )
        val sizes = listOf(
            140f to 36f, 140f to 18f, 88f to 36f, 70f to 18f, 44f to 36f, 44f to 18f,
            30f to 18f, 22f to 18f, 140f to 72f, 88f to 72f, 200f to 100f, 44f to 9f,
        )
        val subs = listOf(null, "승차 5:30 · 하차 7:15", "승차 5:30")
        var checked = 0
        for (title in titles) for ((w, h) in sizes) for (sub in subs) {
            val l = layout(title, w, h, sub = sub)
            assertTrue("제목 크기 범위: $title ${l.titleSp}", l.titleSp in BlockAutoFit.MIN_TITLE_SP - 0.001f..BlockAutoFit.MAX_TITLE_SP + 0.001f)
            // 높이: 블록 안쪽 높이를 넘지 않는다
            assertTrue(
                "높이 초과: '$title' $w×$h → ${l.heightPx(pxPerSp)} (${l.titleLines} ${l.timeLines} ${l.subLines})",
                l.heightPx(pxPerSp) <= h + 0.05f,
            )
            // 너비: 모든 줄이 안쪽 폭 안에 들어온다
            for (line in l.titleLines) {
                assertTrue("제목 줄 폭 초과: '$line' @${l.titleSp} in $w", measure(line, l.titleSp, true) <= w + 0.05f)
            }
            for (line in l.timeLines) {
                assertTrue("시간 줄 폭 초과: '$line' @${l.timeSp} in $w", measure(line, l.timeSp, false) <= w + 0.05f)
            }
            for (line in l.subLines) {
                assertTrue("승차/하차 줄 폭 초과: '$line' @${l.subSp} in $w", measure(line, l.subSp, false) <= w + 0.05f)
            }
            // 아주 높이가 낮은(9dp) 칸을 뺀 나머지는 제목이 비어 있지 않다
            if (h >= 12f) assertTrue("제목 있음: '$title' $w×$h", l.titleLines.isNotEmpty())
            checked++
        }
        assertTrue(checked > 300)
    }

    @Test
    fun longTitle_wrapsOrEllipsizes_neverOverflows() {
        val long = "아주아주 긴 일정 제목입니다 정말 깁니다"
        // 넓은 칸: 2줄로 줄바꿈해 말줄임 없이 다 보여 준다
        val wide = layout(long, 140f, 70f)
        assertTrue("넓은 칸 두 줄 이하: ${wide.titleLines}", wide.titleLines.size in 1..BlockAutoFit.MAX_TITLE_LINES)
        assertTrue("넓은 칸 높이 안", wide.heightPx(pxPerSp) <= 70f + 0.05f)

        // 아주 좁고 짧은 칸: 최소 크기에서 말줄임으로라도 경계 안에
        val tiny = layout(long, 24f, 14f)
        assertTrue(tiny.titleLines.isNotEmpty())
        assertTrue("말줄임 처리: ${tiny.titleLines}", tiny.titleLines.last().endsWith("…"))
        assertFalse(tiny.titleComplete)
        assertTrue(measure(tiny.titleLines.first(), tiny.titleSp, true) <= 24f + 0.05f)
        assertTrue(tiny.heightPx(pxPerSp) <= 14f + 0.05f)
    }

    @Test
    fun pickupDropoff_shownWhenThereIsRoom_andDroppedWhenTight() {
        val roomy = layout("수영", 140f, 90f, sub = "승차 5:30 · 하차 7:15")
        assertTrue("넉넉한 칸은 승차/하차 표시", roomy.subLines.isNotEmpty())
        assertTrue(roomy.subComplete)
        // 승차/하차가 들어가느라 제목이 더 작아지지 않을 만큼 여유 있으면 제목도 큼
        assertTrue(roomy.titleSp >= 15f)

        val tight = layout("수영", 44f, 18f, sub = "승차 5:30 · 하차 7:15")
        assertTrue("좁고 짧은 칸은 승차/하차 생략 가능", tight.subLines.isEmpty() || tight.heightPx(pxPerSp) <= 18f + 0.05f)
        assertTrue(tight.titleComplete)
    }

    @Test
    fun pickupDropoff_keepsLabelAndTimeOnSameLine() {
        val sub = "승차 5:30 · 하차 7:15"
        // v1.0.10 — 월·화 칸(약 70dp)·좁은 칸에서도 ‘하차’와 ‘7:15’ 가 서로 다른 줄로 찢어지지 않는다
        for (w in listOf(140f, 110f, 88f, 70f, 60f, 48f)) {
            val l = layout("수영", w, 120f, sub = sub)
            assertTrue("w=$w 승차/하차 표시: ${l.subLines}", l.subLines.isNotEmpty())
            assertTrue("w=$w 완전 표시", l.subComplete)
            assertTrue(
                "w=$w 묶음 유지(‘승차 5:30’ / ‘하차 7:15’ 또는 한 줄): ${l.subLines}",
                l.subLines.all { it == sub || it == "승차 5:30" || it == "하차 7:15" },
            )
            assertTrue("w=$w 줄 수 2 이하", l.subLines.size <= BlockAutoFit.MAX_SUB_LINES)
            assertFalse("w=$w 고아 라벨·시각 없음", l.subLines.any { it == "승차" || it == "하차" || it == "5:30" || it == "7:15" })
            assertTrue("w=$w 높이 안", l.heightPx(pxPerSp) <= 120f + 0.05f)
        }
        // 사용자 화면 같은 70dp 칸: ‘승차 5:30’ / ‘하차 7:15’ 두 줄로 깔끔하게
        assertEquals(listOf("승차 5:30", "하차 7:15"), layout("수영", 70f, 120f, sub = sub).subLines)
        // 아주 넓은 칸은 한 줄에 전부
        assertEquals(listOf(sub), layout("수영", 140f, 120f, sub = sub).subLines)
    }
}
