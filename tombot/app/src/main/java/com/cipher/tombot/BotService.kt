package com.cipher.tombot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.media.Image
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.Toast
import kotlin.math.abs

class BotService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var button: Button? = null
    private var running = false
    private var lane = 1
    private var lastMove = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            CaptureService.reader?.acquireLatestImage()?.use { decide(it) }
            handler.postDelayed(this, Config.TICK_MS)
        }
    }

    override fun onServiceConnected() {
        val b = Button(this).apply { text = "ПРОХОЖДЕНИЕ: ВЫКЛ" }
        b.setOnClickListener { toggle() }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; y = 200 }
        getSystemService(WindowManager::class.java).addView(b, lp)
        button = b
    }

    private fun toggle() {
        if (!running && CaptureService.reader == null) {
            Toast.makeText(this, "Сначала разреши захват экрана", Toast.LENGTH_SHORT).show()
            return
        }
        running = !running
        button?.text = if (running) "ПРОХОЖДЕНИЕ: ВКЛ" else "ПРОХОЖДЕНИЕ: ВЫКЛ"
        handler.removeCallbacks(tick)
        if (running) { lane = 1; handler.post(tick) }
    }

    private fun pixel(img: Image, fx: Float, fy: Float): Int {
        val p = img.planes[0]
        val x = (fx * img.width).toInt().coerceIn(0, img.width - 1)
        val y = (fy * img.height).toInt().coerceIn(0, img.height - 1)
        val i = y * p.rowStride + x * p.pixelStride
        val buf = p.buffer
        return Color.rgb(buf.get(i).toInt() and 255,
            buf.get(i + 1).toInt() and 255, buf.get(i + 2).toInt() and 255)
    }

    private fun isGold(c: Int) =
        Color.red(c) > 200 && Color.green(c) > 150 && Color.blue(c) < 90

    private fun blocked(img: Image, i: Int, road: Int): Boolean {
        var hits = 0
        for (dx in -2..2) for (dy in -2..2) {
            val c = pixel(img, Config.LANE_X[i] + dx * 0.012f, Config.LOOK_Y + dy * 0.008f)
            val d = abs(Color.red(c) - Color.red(road)) +
                abs(Color.green(c) - Color.green(road)) +
                abs(Color.blue(c) - Color.blue(road))
            if (d > Config.DIFF && !isGold(c)) hits++
        }
        return hits > 12
    }

    private fun decide(img: Image) {
        val now = SystemClock.uptimeMillis()
        if (now - lastMove < Config.COOLDOWN_MS) return
        val road = pixel(img, Config.ROAD_X, Config.ROAD_Y)
        if (!blocked(img, lane, road)) return
        val free = listOf(lane - 1, lane + 1).firstOrNull { it in 0..2 && !blocked(img, it, road) }
        if (free != null) {
            swipe(if (free < lane) -1 else 1, 0)
            lane = free
        } else {
            swipe(0, -1) // jump
        }
        lastMove = now
    }

    private fun swipe(dx: Int, dy: Int) {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.5f
        val y = dm.heightPixels * 0.7f
        val len = dm.widthPixels * 0.3f
        val path = Path().apply { moveTo(x, y); lineTo(x + dx * len, y + dy * len) }
        dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60)).build(), null, null)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        button?.let { getSystemService(WindowManager::class.java).removeView(it) }
        super.onDestroy()
    }
}
