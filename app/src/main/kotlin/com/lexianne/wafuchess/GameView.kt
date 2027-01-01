package com.lexianne.wafuchess

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.lexianne.wafuchess.ui.GameUi
import com.lexianne.wafuchess.ui.Host
import java.time.LocalDate
import java.util.concurrent.Executors

/** Connects the game to Android: drawing, touch, storage and threads. */
@SuppressLint("ViewConstructor")
class GameView(context: Context) : View(context) {
    private val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val gfx = CanvasGfx()
    private var cutLeft = 0
    private var cutRight = 0

    private val host = object : Host {
        override fun now() = SystemClock.uptimeMillis()
        override fun epochDay() = LocalDate.now().toEpochDay()
        override fun save(text: String) = prefs.edit().putString("save", text).apply()
        override fun invalidate() = this@GameView.invalidate()
        override fun <T> background(work: () -> T, done: (T) -> Unit) {
            worker.execute {
                val result = work()
                main.post { done(result) }
            }
        }
    }

    val ui = GameUi(host, prefs.getString("save", null))

    /** Pixels per layout unit: the game always gets at least 640 by 360 units. */
    private val unit get() = minOf(width / 640f, height / 360f).coerceAtLeast(0.01f)

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= 28) {
            cutLeft = insets.displayCutout?.safeInsetLeft ?: 0
            cutRight = insets.displayCutout?.safeInsetRight ?: 0
            invalidate()
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        val u = unit
        ui.insetLeft = cutLeft / u
        ui.insetRight = cutRight / u
        gfx.begin(canvas, u)
        canvas.save()
        canvas.scale(u, u)
        ui.draw(gfx, width / u, height / u)
        canvas.restore()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x / unit
        val y = event.y / unit
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> ui.down(x, y)
            MotionEvent.ACTION_MOVE -> ui.drag(x, y)
            MotionEvent.ACTION_UP -> ui.up(x, y)
            MotionEvent.ACTION_CANCEL -> ui.cancel()
        }
        return true
    }
}
