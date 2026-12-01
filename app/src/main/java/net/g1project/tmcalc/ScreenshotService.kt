package net.g1project.tmcalc

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.view.Display
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

/**
 * 계산 버튼을 누를 때만 스크린샷 한 장을 찍기 위한 접근성 서비스 (Android 11+).
 * 화면 공유(MediaProjection)처럼 계속 화면을 복사하지 않아 게임이 느려지지 않는다.
 * 접근성 이벤트는 받지 않는다 (res/xml/screenshot_service.xml).
 */
class ScreenshotService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    /** 현재 화면을 찍어 메인 스레드로 돌려준다. 실패하면 bitmap 은 null, errorCode 는 ERROR_TAKE_SCREENSHOT_* */
    fun capture(onResult: (bitmap: Bitmap?, errorCode: Int) -> Unit) {
        // 계산 레이어가 켜져 있을 때만 찍는다 (접근성이 켜져 있어도 레이어를 끄면 캡처는 절대 일어나지 않음)
        if (!OverlayService.running) return onResult(null, -1)
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val hb = result.hardwareBuffer
                // 하드웨어 비트맵은 getPixel 이 안 되므로 일반 비트맵으로 복사한다
                val bmp = runCatching {
                    val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                    hw?.copy(Bitmap.Config.ARGB_8888, false).also { hw?.recycle() }
                }.getOrNull()
                hb.close()
                onResult(bmp, 0)
            }

            override fun onFailure(errorCode: Int) = onResult(null, errorCode)
        })
    }

    /** 게임 창만 찍기가 이 폰에서 되는지: null = 아직 모름, false = 안 됨 (이번 실행 동안 전체 화면 방식) */
    private var windowOk: Boolean? = null

    /**
     * 게임 창 하나만 찍는다 (Android 14+). 우리 창(버튼·결과 창)은 안 찍혀서 숨길 필요가 없다 = 깜빡임 없음.
     * 창 목록은 게임 창을 고르는 데만 쓰고, 창 안의 글자·입력은 읽지 않는다.
     * 안 되면 (14 미만, 창 못 찾음, 실패, 까만 화면) bitmap = null → 부른 쪽이 숨기고 전체 화면으로 찍는다.
     */
    fun captureGame(onResult: (bitmap: Bitmap?) -> Unit) {
        if (!OverlayService.running) return onResult(null)
        if (Build.VERSION.SDK_INT < 34 || windowOk == false) return onResult(null)
        val w = runCatching {
            windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName?.toString() != packageName }
                .sortedWith(compareByDescending<AccessibilityWindowInfo> { it.isActive || it.isFocused }.thenByDescending { val r = android.graphics.Rect(); it.getBoundsInScreen(r); r.width() * r.height() })
                .firstOrNull()
        }.getOrNull()
        if (w == null) { windowOk = false; return onResult(null) }
        runCatching {
            takeScreenshotOfWindow(w.id, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val hb = result.hardwareBuffer
                    val bmp = runCatching {
                        val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                        hw?.copy(Bitmap.Config.ARGB_8888, false).also { hw?.recycle() }
                    }.getOrNull()
                    hb.close()
                    // 게임 그림(SurfaceView)이 안 찍혀 까맣게 나오는 폰이면 전체 화면 방식으로
                    if (bmp == null || isBlank(bmp)) { bmp?.recycle(); windowOk = false; onResult(null) }
                    else { windowOk = true; onResult(bmp) }
                }
                override fun onFailure(errorCode: Int) { if (windowOk != true) windowOk = false; onResult(null) }
            })
        }.onFailure { windowOk = false; onResult(null) }
    }

    /** 거의 다 까만(또는 한 색) 화면인지: 격자로 몇 점만 본다 */
    private fun isBlank(b: Bitmap): Boolean {
        if (b.width < 50 || b.height < 50) return true
        var lit = 0; var n = 0
        for (i in 1..12) for (j in 1..12) {
            val c = b.getPixel(b.width * i / 13, b.height * j / 13); n++
            if (((c shr 16) and 255) + ((c shr 8) and 255) + (c and 255) > 60) lit++
        }
        return lit < n / 20
    }

    companion object {
        @Volatile
        var instance: ScreenshotService? = null

        /** 게임 창만 찍기 가능한지: null = 안드로이드 14 미만 또는 접근성 꺼짐, false = 창 목록 권한이 아직 없음(껐다 켜면 됨), true = 됨 */
        fun windowCapable(): Boolean? {
            val s = instance ?: return null
            if (Build.VERSION.SDK_INT < 34) return null
            val caps = runCatching { s.serviceInfo.capabilities }.getOrNull() ?: return null
            return caps and android.accessibilityservice.AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT != 0
        }
    }
}
