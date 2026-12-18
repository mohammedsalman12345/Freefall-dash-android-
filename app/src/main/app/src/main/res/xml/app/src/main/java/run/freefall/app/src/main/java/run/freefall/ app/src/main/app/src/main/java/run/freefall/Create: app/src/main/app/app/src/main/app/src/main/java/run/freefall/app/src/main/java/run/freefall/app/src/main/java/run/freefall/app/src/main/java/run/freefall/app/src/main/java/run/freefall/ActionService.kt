
package run.freefall

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.io.ByteArrayOutputStream

class ActionService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ActionService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen updates will be handled when requested.
    }

    override fun onInterrupt() {
        // Nothing to interrupt in this read-only version.
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    // Reads visible screen text.
    // Password fields and their contents are skipped.
    fun screenText(): String {
        val result = StringBuilder()

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 20) return

            if (!node.isPassword) {
                val value = node.text?.toString()
                    ?: node.contentDescription?.toString()

                if (!value.isNullOrBlank()) {
                    result.append(value.take(100))
                    result.append('\n')
                }
            }

            for (i in 0 until node.childCount) {
                walk(node.getChild(i), depth + 1)
            }
        }

        walk(rootInActiveWindow, 0)

        return result.toString().take(4000)
    }

    fun focusedIsPassword(): Boolean {
        val focused = rootInActiveWindow
            ?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

        return focused?.isPassword == true
    }

    // Takes a screenshot on supported Android versions.
    fun frame(callback: (String?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            callback(null)
            return
        }

        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {

                override fun onSuccess(result: ScreenshotResult) {
                    try {
                        val hardwareBitmap = Bitmap.wrapHardwareBuffer(
                            result.hardwareBuffer,
                            result.colorSpace
                        )

                        val bitmap = hardwareBitmap?.copy(
                            Bitmap.Config.ARGB_8888,
                            false
                        )

                        result.hardwareBuffer.close()

                        if (bitmap == null) {
                            callback(null)
                            return
                        }

                        val scale = minOf(
                            1f,
                            1280f / maxOf(bitmap.width, bitmap.height)
                        )

                        val width = (bitmap.width * scale)
                            .toInt().coerceAtLeast(1)

                        val height = (bitmap.height * scale)
                            .toInt().coerceAtLeast(1)

                        val smallBitmap = Bitmap.createScaledBitmap(
                            bitmap,
                            width,
                            height,
                            true
                        )

                        val output = ByteArrayOutputStream()

                        smallBitmap.compress(
                            Bitmap.CompressFormat.JPEG,
                            70,
                            output
                        )

                        callback(
                            Base64.encodeToString(
                                output.toByteArray(),
                                Base64.NO_WRAP
                            )
                        )

                        bitmap.recycle()
                        smallBitmap.recycle()

                    } catch (e: Exception) {
                        callback(null)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    callback(null)
                }
            }
        )
    }
}
