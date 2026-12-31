package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlin.math.ceil

/**
 * 시간표를 깔끔한 PNG 이미지(1080px 폭)로 만든다. 가족 카톡 공유·이미지 저장에 쓴다.
 * 화면과 같은 [TimetableGridView] 를 그대로 그려 화면과 이미지가 똑같이 보이게 한다.
 */
object ShareCardRenderer {

    const val IMAGE_WIDTH_PX = 1080
    const val TARGET_DENSITY = 3f          // 360dp × 3 = 1080px
    private const val CARD_W_DP = 360f
    private const val PAD_DP = 14f
    private const val HEADER_DP = 56f
    private const val GAP_DP = 8f
    private const val FOOTER_DP = 12f

    /**
     * @param dayGroups 화면에 보이는 카드 묶음 — 묶음 하나가 한 카드(안에 1~2개 요일).
     */
    fun render(
        ctx: Context,
        data: KidsScheduleData,
        dayGroups: List<List<LocalDate>>,
        todayDate: LocalDate,
        nowMinutes: Int?,
        hiddenCategories: Set<String>,
        title: String,
        subtitle: String,
    ): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val contentWdp = CARD_W_DP - PAD_DP * 2
        val contentWpx = (contentWdp * d).toInt().coerceAtLeast(1)

        // 1) 카드(그리드)들을 먼저 측정해 전체 높이를 구한다.
        val grids = ArrayList<TimetableGridView>()
        val gridHeightsDp = ArrayList<Float>()
        for (group in dayGroups) {
            val g = TimetableGridView(ctx).apply {
                this.data = data
                this.days = group
                this.hiddenCategories = hiddenCategories
                this.todayDate = todayDate
                this.nowMinutes = nowMinutes
            }
            g.measure(
                View.MeasureSpec.makeMeasureSpec(contentWpx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            grids.add(g)
            gridHeightsDp.add(g.measuredHeight / d)
        }

        // 2) 범례 높이 계산(가로로 접어 내려가며 최대 2줄). 기본 5종 + 사용자가 추가한 카테고리.
        val legendItems = data.settings.categories.map { c -> c.id to categoryDisplayName(ctx, data, c.id) }
        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f * d
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val swatch = 8f * d
        val itemGap = 8f * d
        val legendLines = layoutLegend(legendItems, legendPaint, contentWpx.toFloat(), swatch, itemGap)
        val legendLineH = 14f * d
        val legendHdp = legendLines.size * 14f + 4f

        val totalDp = HEADER_DP + gridHeightsDp.sum() + GAP_DP * grids.size + legendHdp + FOOTER_DP
        val heightPx = ceil(totalDp * TARGET_DENSITY).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(IMAGE_WIDTH_PX, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val scale = TARGET_DENSITY / d
        canvas.scale(scale, scale)
        // 캔버스 좌표계는 이제 “뷰 픽셀(= dp × 기기 밀도)” 단위다.
        canvas.drawColor(ctx.col(R.color.ground))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.col(R.color.text_primary)
            textSize = 17f * d
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.col(R.color.text_secondary)
            textSize = 11.5f * d
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(title, PAD_DP * d, 24f * d, titlePaint)
        canvas.drawText(subtitle, PAD_DP * d, 44f * d, subPaint)

        var yDp = HEADER_DP
        for ((i, g) in grids.withIndex()) {
            canvas.save()
            canvas.translate(PAD_DP * d, yDp * d)
            g.draw(canvas)
            canvas.restore()
            yDp += gridHeightsDp[i] + GAP_DP
        }

        // 3) 범례
        var ly = yDp + 4f * d
        val swatchPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (line in legendLines) {
            var x = PAD_DP * d
            for (item in line) {
                val (id, name) = item
                swatchPaint.color = ctx.col(categoryBgRes(data, id))
                canvas.drawRoundRect(
                    RectF(x, ly + (12f * d - swatch) / 2f, x + swatch, ly + (12f * d + swatch) / 2f),
                    2f * d, 2f * d, swatchPaint,
                )
                legendPaint.color = ctx.col(categoryFgRes(data, id))
                val base = ly + 12f * d / 2f - (legendPaint.ascent() + legendPaint.descent()) / 2f
                canvas.drawText(name, x + swatch + 3f * d, base, legendPaint)
                x += swatch + 3f * d + legendPaint.measureText(name) + itemGap
            }
            ly += legendLineH
        }
        return bmp
    }

    private fun layoutLegend(
        items: List<Pair<String, String>>,
        paint: Paint,
        maxWidth: Float,
        swatch: Float,
        gap: Float,
    ): List<List<Pair<String, String>>> {
        val lines = ArrayList<ArrayList<Pair<String, String>>>()
        var cur = ArrayList<Pair<String, String>>()
        var x = 0f
        for (item in items) {
            val w = swatch + 3f * paint.textSize / 3f + paint.measureText(item.second)
            if (cur.isNotEmpty() && x + w > maxWidth) {
                lines.add(cur)
                cur = ArrayList()
                x = 0f
            }
            cur.add(item)
            x += w + gap
        }
        if (cur.isNotEmpty()) lines.add(cur)
        return lines
    }

    /** 비트맵을 PNG 파일로 저장한다. */
    fun writePng(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
    }
}
