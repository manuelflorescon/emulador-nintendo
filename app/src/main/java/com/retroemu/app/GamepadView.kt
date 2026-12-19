package com.retroemu.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

@SuppressLint("ViewConstructor")
class GamepadView(context: Context, private val controls: List<Control>) : View(context) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
    private val fillPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xDDFFFFFF.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }

    /** Qué control tiene "agarrado" cada dedo. */
    private val owner = HashMap<Int, Control>()
    /** Dedos encima de cada botón (para soltarlo solo cuando no quede ninguno). */
    private val buttonFingers = HashMap<Control.Button, Int>()
    /** Posición actual del dedo en cruceta/palanca, normalizada a [-1, 1]. */
    private val axis = HashMap<Control, Pair<Float, Float>>()

    init {
        isFocusable = false // que los mandos físicos sigan llegando al emulador
    }

    private fun cx(c: Control) = c.fx * width
    private fun cy(c: Control) = c.fy * height
    private fun r(c: Control) = c.fr * min(width, height)

    override fun onDraw(canvas: Canvas) {
        for (c in controls) {
            val x = cx(c); val y = cy(c); val r = r(c)
            when (c) {
                is Control.Button -> {
                    val pressed = (buttonFingers[c] ?: 0) > 0
                    canvas.drawCircle(x, y, r, if (pressed) fillPressed else fill)
                    canvas.drawCircle(x, y, r, stroke)
                    text.textSize = r * (if (c.label.length > 2) 0.5f else 0.8f)
                    canvas.drawText(c.label, x, y - (text.descent() + text.ascent()) / 2, text)
                }
                is Control.Dpad -> {
                    val arm = r / 3f
                    canvas.drawRect(x - arm, y - r, x + arm, y + r, fill)
                    canvas.drawRect(x - r, y - arm, x + r, y + arm, fill)
                    canvas.drawRect(x - arm, y - r, x + arm, y + r, stroke)
                    canvas.drawRect(x - r, y - arm, x + r, y + arm, stroke)
                    axis[c]?.let { (dx, dy) ->
                        canvas.drawCircle(x + dx * r * 0.66f, y + dy * r * 0.66f, arm, fillPressed)
                    }
                }
                is Control.Stick -> {
                    canvas.drawCircle(x, y, r, fill)
                    canvas.drawCircle(x, y, r, stroke)
                    val (dx, dy) = axis[c] ?: (0f to 0f)
                    canvas.drawCircle(x + dx * r, y + dy * r, r * 0.4f, fillPressed)
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val c = hit(e.getX(i), e.getY(i)) ?: return true
                owner[e.getPointerId(i)] = c
                when (c) {
                    is Control.Button -> press(c)
                    else -> move(c, e.getX(i), e.getY(i))
                }
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val c = owner[e.getPointerId(i)] ?: continue
                    if (c !is Control.Button) move(c, e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> release(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> owner.keys.toList().forEach { release(it) }
        }
        invalidate()
        return true
    }

    private fun hit(x: Float, y: Float): Control? =
        controls
            .map { it to hypot(x - cx(it), y - cy(it)) / r(it) }
            .filter { (_, d) -> d <= 1.25f } // zona táctil un poco más grande que el dibujo
            .minByOrNull { it.second }?.first

    private fun press(b: Control.Button) {
        val n = (buttonFingers[b] ?: 0) + 1
        buttonFingers[b] = n
        if (n == 1) b.onChange(true)
    }

    private fun release(pointerId: Int) {
        when (val c = owner.remove(pointerId) ?: return) {
            is Control.Button -> {
                val n = (buttonFingers[c] ?: 1) - 1
                buttonFingers[c] = n
                if (n == 0) c.onChange(false)
            }
            is Control.Dpad -> { axis.remove(c); c.onChange(0f, 0f) }
            is Control.Stick -> { axis.remove(c); c.onChange(0f, 0f) }
        }
    }

    private fun move(c: Control, x: Float, y: Float) {
        var dx = (x - cx(c)) / r(c)
        var dy = (y - cy(c)) / r(c)
        val len = hypot(dx, dy)
        when (c) {
            is Control.Dpad -> {
                // Zona muerta central y 8 direcciones
                val nx = if (len < 0.2f) 0f else if (abs(dx) / len > 0.38f) Math.signum(dx) else 0f
                val ny = if (len < 0.2f) 0f else if (abs(dy) / len > 0.38f) Math.signum(dy) else 0f
                if (axis[c] != (nx to ny)) {
                    axis[c] = nx to ny
                    c.onChange(nx, ny)
                }
            }
            is Control.Stick -> {
                if (len > 1f) { dx /= len; dy /= len }
                axis[c] = dx to dy
                c.onChange(dx, dy)
            }
            is Control.Button -> Unit
        }
    }
}
