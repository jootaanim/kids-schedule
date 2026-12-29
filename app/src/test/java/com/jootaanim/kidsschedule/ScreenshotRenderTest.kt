package com.jootaanim.kidsschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.Purchase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime

/**
 * Robolectric API 35 · 1080×1920(xhdpi 아님 xxhdpi 360×640dp) 환경에서 핵심 화면 4장을 실제로 렌더해 PNG 로 저장한다.
 * v1.0.1: 광고 제거 카드(`remove-ads`)와 구매 후 화면(`ad-removed`)도 함께 렌더한다.
 * 저장 위치: downloads/kids-schedule-store-v1.0.2/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotRenderTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDateTime.of(2026, 12, 28, 15, 45) // 월요일 15:45 — 빨간 현재 시간 줄이 보이는 시각

    private val outDir: File
        get() {
            val env = System.getenv("SCREENSHOT_OUT_DIR")
            val candidates = listOfNotNull(
                env?.takeIf { it.isNotBlank() }?.let { File(it) },
                File("/workspace/downloads/kids-schedule-store-v1.0.2/screenshots")
                    .takeIf { File("/workspace/downloads").isDirectory },
                File("build/screenshots"),
            )
            for (dir in candidates) {
                if (dir.isDirectory || dir.mkdirs()) return dir
            }
            return File("build/screenshots").apply { mkdirs() }
        }

    @Before
    fun setUp() {
        AppClock.overrideNow = today
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("billing_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ScheduleStore(ctx).save(SampleData.build(ctx))
    }

    @After
    fun tearDown() {
        AppClock.reset()
        ctx.getSharedPreferences(ScheduleStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("billing_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun idle(rounds: Int = 3) {
        repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
    }

    private fun launch(): MainActivity {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()
        return controller.get()
    }

    private fun layoutFull(act: MainActivity) {
        val decor = act.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, 1080, 1920)
        idle()
    }

    private fun captureBitmap(act: MainActivity): Bitmap {
        layoutFull(act)
        val decor = act.window.decorView
        val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 244, 246))
        decor.draw(canvas)
        return bmp
    }

    private fun save(bmp: Bitmap, name: String): File {
        val file = File(outDir, name)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        assertTrue(file.length() > 10_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
        return file
    }

    private fun clickTag(act: MainActivity, tag: String) {
        val v = findTag(act.window.decorView, tag) ?: error("view not found: $tag")
        v.performClick()
        idle()
    }

    private fun findTag(root: View, tag: String): View? {
        if (root.tag == tag) return root
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) {
                findTag(root.getChildAt(i), tag)?.let { return it }
            }
        }
        return null
    }

    @Test
    fun renderCoreScreens() {
        val act = launch()
        idle()

        // 01 오늘 + 빨간 현재 시간 줄
        save(captureBitmap(act), "01_today_redline.png")

        // 02 월·화 나란히 보기
        clickTag(act, "seg_1")
        save(captureBitmap(act), "02_montue.png")

        // 03 전체 주간 보기
        clickTag(act, "seg_3")
        save(captureBitmap(act), "03_all_week.png")

        // 04 설정 화면
        clickTag(act, "tab_settings")
        save(captureBitmap(act), "04_add_edit_or_settings.png")

        // 04b 일정 추가 다이얼로그(오늘 17:00 빈 칸 탭)
        clickTag(act, "tab_schedule")
        clickTag(act, "seg_0")
        act.showEventEditor(existing = null, prefillDate = today.toLocalDate(), prefillChildId = "c1", prefillSlotMin = 17 * 60)
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("editor dialog shown", dialog)
        val dDecor = dialog.window!!.decorView
        dDecor.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val dw = dDecor.measuredWidth
        val dh = dDecor.measuredHeight
        assertTrue("dialog measured width > 0", dw > 0)
        dDecor.layout(0, 0, dw, dh)
        idle()
        val base = captureBitmap(act)
        val composed = base.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(composed)
        c.drawColor(Color.argb(120, 0, 0, 0))
        val left = ((1080 - dw) / 2).coerceAtLeast(0)
        val top = ((1920 - dh) / 2).coerceAtLeast(0).coerceAtMost((1920 - dh).coerceAtLeast(0))
        c.save()
        c.translate(left.toFloat(), top.toFloat())
        dDecor.draw(c)
        c.restore()
        save(composed, "04b_add_edit_dialog.png")
    }

    // ───────────── v1.0.1 인앱 결제: 광고 제거 카드 ─────────────

    /** 설정 화면을 아래로 스크롤해 `광고 제거` 카드가 화면에 들어오게 한다. */
    private fun scrollToRemoveAdsCard(act: MainActivity) {
        layoutFull(act)
        val scroll = act.pageScroll ?: return
        val card = findTag(act.window.decorView, "remove_ads_card") ?: return
        var top = 0
        var v: View? = card
        while (v != null && v !== scroll) {
            top += v.top
            v = v.parent as? View
        }
        scroll.scrollTo(0, (top - 120).coerceAtLeast(0))
        layoutFull(act)
    }

    @Test
    fun renderRemoveAdsScreens() {
        val act = launch()
        clickTag(act, "tab_settings")
        // Play 연결·상품 조회가 끝난 보통 상태(광고 제거 · ₩2,900)
        act.billing.simulateConnectedForTest("₩2,900")
        idle()
        scrollToRemoveAdsCard(act)
        save(captureBitmap(act), "remove-ads.png")

        // 구매 완료 → `광고 제거 완료 ✓` 배지 · 즉시 배너 숨김
        val ok: BillingResult = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.OK).build()
        val purchase = Purchase(
            """{"orderId":"GPA.1234-5678-1234-56789","packageName":"com.jootaanim.kidsschedule",""" +
                """"productId":"remove_ads","purchaseTime":1767000000000,"purchaseState":0,""" +
                """"purchaseToken":"tok-screenshot-001","acknowledged":false}""",
            "sig"
        )
        act.billing.simulatePurchasesUpdatedForTest(ok, listOf(purchase))
        idle()
        scrollToRemoveAdsCard(act)
        assertEquals(View.GONE, findTag(act.window.decorView, "banner_slot")?.visibility)
        assertEquals(View.VISIBLE, findTag(act.window.decorView, "remove_ads_badge")?.visibility)
        save(captureBitmap(act), "ad-removed.png")
    }
}
