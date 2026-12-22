package com.applocker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/** A simple 3x3 pattern pad. Calls onPattern with e.g. "0-1-2-5" when the finger is lifted. */
class PatternView(context: Context) : View(context) {

    var onPattern: ((String) -> Unit)? = null

    private val picked = ArrayList<Int>()
    private var curX = 0f
    private var curY = 0f
    private var drawing = false

    private val idlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C8C8C8")
    }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111111")
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111111")
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private fun cx(i: Int) = width / 6f + (i % 3) * width / 3f
    private fun cy(i: Int) = height / 6f + (i / 3) * height / 3f

    private fun hit(x: Float, y: Float) {
        val r = width / 9f
        for (i in 0..8) {
            if (i in picked) continue
            val dx = x - cx(i)
            val dy = y - cy(i)
            if (dx * dx + dy * dy <= r * r) {
                picked.add(i)
                break
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                picked.clear()
                drawing = true
                curX = e.x
                curY = e.y
                hit(e.x, e.y)
            }
            MotionEvent.ACTION_MOVE -> {
                curX = e.x
                curY = e.y
                hit(e.x, e.y)
            }
            MotionEvent.ACTION_UP -> {
                drawing = false
                val p = picked.joinToString("-")
                picked.clear()
                if (p.isNotEmpty()) onPattern?.invoke(p)
            }
            MotionEvent.ACTION_CANCEL -> {
                drawing = false
                picked.clear()
            }
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (k in 0 until picked.size - 1) {
            canvas.drawLine(cx(picked[k]), cy(picked[k]), cx(picked[k + 1]), cy(picked[k + 1]), linePaint)
        }
        if (drawing && picked.isNotEmpty()) {
            val last = picked.last()
            canvas.drawLine(cx(last), cy(last), curX, curY, linePaint)
        }
        for (i in 0..8) {
            val on = i in picked
            canvas.drawCircle(cx(i), cy(i), if (on) width / 22f else width / 30f, if (on) activePaint else idlePaint)
        }
    }
}
