package run.freefall

import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button

object Overlay {
    private var view: Button? = null

    fun show(onStop: () -> Unit) {
        val svc = ActionService.instance ?: return
        hide()
        val wm = svc.getSystemService(WindowManager::class.java)
        val b = Button(svc).apply {
            text = "Stop"
            setOnClickListener { onStop(); hide() }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            y = 200
        }
        wm.addView(b, lp)
        view = b
    }

    fun hide() {
        val v = view ?: return
        try {
            ActionService.instance
                ?.getSystemService(WindowManager::class.java)
                ?.removeView(v)
        } catch (e: Exception) {
        }
        view = null
    }
}
