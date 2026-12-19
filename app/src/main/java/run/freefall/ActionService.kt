package run.freefall

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.AccessibilityService.TakeScreenshotCallback
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

class ActionService : AccessibilityService() {

    companion object { @Volatile var instance: ActionService? = null }

    @Volatile var frameW = 1280
    @Volatile var frameH = 1280

    override fun onServiceConnected() { instance = this }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun screenText(): String {
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 25) return
            if (!n.isPassword) {
                val t = n.text?.toString() ?: n.contentDescription?.toString()
                if (!t.isNullOrBlank()) sb.append(t.take(80)).append('\n')
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(rootInActiveWindow, 0)
        return sb.toString().take(4000)
    }

    fun focusedIsPassword(): Boolean =
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.isPassword == true

    fun textAt(fx: Int, fy: Int): String {
        val x = sx(fx)
        val y = sy(fy)
        var found = ""
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.contains(x, y) && !n.isPassword) {
                val t = n.text?.toString() ?: n.contentDescription?.toString()
                if (!t.isNullOrBlank()) found += " $t"
            }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(rootInActiveWindow)
        return found
    }

    suspend fun frame(): String? = suspendCancellableCoroutine { cont ->
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(r: ScreenshotResult) {
                    val hw = Bitmap.wrapHardwareBuffer(r.hardwareBuffer, r.colorSpace)
                    val soft = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    r.hardwareBuffer.close()
                    if (soft == null) { cont.resume(null); return }
                    val k = 1280f / maxOf(soft.width, soft.height)
                    val small = Bitmap.createScaledBitmap(
                        soft, (soft.width * k).toInt(), (soft.height * k).toInt(), true)
                    frameW = small.width
                    frameH = small.height
                    val out = ByteArrayOutputStream()
                    small.compress(Bitmap.CompressFormat.JPEG, 70, out)
                    cont.resume(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                }
                override fun onFailure(code: Int) { cont.resume(null) }
            })
    }

    private suspend fun gesture(path: Path, ms: Long): Boolean =
        suspendCancellableCoroutine { cont ->
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
            val ok = dispatchGesture(g, object : GestureResultCallback() {
                override fun onCompleted(d: GestureDescription?) { cont.resume(true) }
                override fun onCancelled(d: GestureDescription?) { cont.resume(false) }
            }, null)
            if (!ok) cont.resume(false)
        }

    private fun sx(x: Int) = x * resources.displayMetrics.widthPixels / frameW
    private fun sy(y: Int) = y * resources.displayMetrics.heightPixels / frameH

    suspend fun run(c: Command): Boolean = when (c) {
        is Command.Click -> {
            var ok = true
            repeat(c.times) {
                val p = Path().apply { moveTo(sx(c.x).toFloat(), sy(c.y).toFloat()) }
                ok = gesture(p, 50) && ok
            }
            ok
        }
        is Command.Drag -> gesture(Path().apply {
            moveTo(sx(c.x1).toFloat(), sy(c.y1).toFloat())
            lineTo(sx(c.x2).toFloat(), sy(c.y2).toFloat())
        }, 300)
        is Command.Scroll -> gesture(Path().apply {
            moveTo(sx(c.x).toFloat(), sy(c.y).toFloat())
            lineTo(sx(c.x - c.dx).toFloat(), sy(c.y - c.dy).toFloat())
        }, 250)
        is Command.Type -> {
            val n = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    (n?.text?.toString() ?: "") + c.text)
            }
            n?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) == true
        }
        is Command.Press -> when (c.key) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            else -> false
        }
        is Command.Open -> {
            val pm = packageManager
            val app = pm.getInstalledApplications(0).firstOrNull {
                pm.getApplicationLabel(it).toString().equals(c.target, true)
            }
            val i = app?.let { pm.getLaunchIntentForPackage(it.packageName) }
            if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); true } else false
        }
        else -> true
    }
}
