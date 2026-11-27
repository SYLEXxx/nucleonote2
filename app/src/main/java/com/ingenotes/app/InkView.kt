package com.ingenotes.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.sqrt

class InkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Tool { PEN, HIGHLIGHTER, ERASER }

    sealed class Change {
        class Add(val stroke: Stroke) : Change()
        class Remove(val stroke: Stroke) : Change()
    }

    var page: Page? = null
    var tool = Tool.PEN
    var color: Int = 0xFF1A1A1A.toInt()
    var widthDp: Float = 4f
    var stylusOnly: Boolean = false
    var onInkChanged: (() -> Unit)? = null

    private val density = resources.displayMetrics.density

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = max(1f, density * 0.75f)
    }

    private var activeStroke: Stroke? = null
    private var gestureUsedStylus = false
    private val undoStack = ArrayDeque<Change>()
    private val redoStack = ArrayDeque<Change>()

    fun loadPage(p: Page?) {
        page = p
        activeStroke = null
        undoStack.clear()
        redoStack.clear()
        invalidate()
    }

    fun undo() = applyChange(undoStack, redoStack, true)

    fun redo() = applyChange(redoStack, undoStack, false)

    private fun applyChange(from: ArrayDeque<Change>, to: ArrayDeque<Change>, revert: Boolean) {
        val p = page ?: return
        val c = from.removeLastOrNull() ?: return
        when (c) {
            is Change.Add ->
                if (revert) p.strokes.remove(c.stroke) else p.strokes.add(c.stroke)
            is Change.Remove ->
                if (revert) p.strokes.add(c.stroke) else p.strokes.remove(c.stroke)
        }
        to.addLast(c)
        invalidate()
        onInkChanged?.invoke()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = page ?: return
        if (width <= 0) return
        drawPage(canvas, p, width.toFloat(), density)
    }

    fun drawPage(canvas: Canvas, p: Page, widthPx: Float, densityScale: Float) {
        canvas.drawColor(Color.WHITE)
        drawBackground(canvas, p.background, widthPx, canvas.height.toFloat(), densityScale)
        for (s in p.strokes) drawStroke(canvas, s, widthPx, densityScale)
        activeStroke?.let { drawStroke(canvas, it, widthPx, densityScale) }
    }

    private fun drawBackground(canvas: Canvas, bg: String, w: Float, h: Float, d: Float) {
        if (bg == Store.BG_BLANK) return
        val step = 34f * d
        if (bg == Store.BG_DOTS) {
            dotPaint.color = 0xFFB8C4CF.toInt()
            var y = step
            while (y < h) {
                var x = step
                while (x < w) {
                    canvas.drawCircle(x, y, d * 1.3f, dotPaint)
                    x += step
                }
                y += step
            }
            return
        }
        bgPaint.color = 0xFFD9E0E7.toInt()
        var y = step
        while (y < h) {
            canvas.drawLine(0f, y, w, y, bgPaint)
            y += step
        }
        if (bg == Store.BG_GRID) {
            var x = step
            while (x < w) {
                canvas.drawLine(x, 0f, x, h, bgPaint)
                x += step
            }
        } else {
            bgPaint.color = 0xFFE4B7B7.toInt()
            canvas.drawLine(64f * d, 0f, 64f * d, h, bgPaint)
        }
    }

    private fun drawStroke(canvas: Canvas, s: Stroke, w: Float, d: Float) {
        val base = s.widthDp * d
        val pts = s.points
        if (pts.isEmpty()) return
        strokePaint.color = s.color
        if (s.highlighter) {
            strokePaint.alpha = 80
            strokePaint.strokeWidth = base * 3f
            val path = Path()
            path.moveTo(pts[0].x * w, pts[0].y * w)
            for (i in 1 until pts.size) path.lineTo(pts[i].x * w, pts[i].y * w)
            canvas.drawPath(path, strokePaint)
            strokePaint.alpha = 255
            return
        }
        if (pts.size == 1) {
            val pt = pts[0]
            dotPaint.color = s.color
            canvas.drawCircle(pt.x * w, pt.y * w, base * (0.35f + 0.65f * pt.pressure) / 2f, dotPaint)
            return
        }
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val pressure = (a.pressure + b.pressure) / 2f
            strokePaint.strokeWidth = base * (0.35f + 0.65f * pressure)
            canvas.drawLine(a.x * w, a.y * w, b.x * w, b.y * w, strokePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val p = page ?: return false
        val primary = event.getToolType(0)
        val isStylus = primary == MotionEvent.TOOL_TYPE_STYLUS ||
            primary == MotionEvent.TOOL_TYPE_ERASER
        if (isStylus) gestureUsedStylus = true
        if (stylusOnly && !isStylus) return false
        if (gestureUsedStylus && !isStylus) return false

        val eraseGesture = tool == Tool.ERASER || primary == MotionEvent.TOOL_TYPE_ERASER

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (eraseGesture) {
                    eraseAt(p, event.x, event.y)
                } else {
                    val s = Stroke(color, widthDp, tool == Tool.HIGHLIGHTER)
                    addPoint(s, event.x, event.y, event.pressure)
                    activeStroke = s
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val s = activeStroke
                if (s != null) {
                    for (h in 0 until event.historySize) {
                        addPoint(
                            s,
                            event.getHistoricalX(0, h),
                            event.getHistoricalY(0, h),
                            event.getHistoricalPressure(0, h)
                        )
                    }
                    addPoint(s, event.x, event.y, event.pressure)
                    invalidate()
                } else if (eraseGesture) {
                    eraseAt(p, event.x, event.y)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val s = activeStroke
                activeStroke = null
                if (s != null && event.actionMasked == MotionEvent.ACTION_UP) {
                    if (s.points.size == 1) {
                        val pt = s.points[0]
                        s.points.add(PointN(pt.x + 0.002f, pt.y, pt.pressure))
                    }
                    p.strokes.add(s)
                    undoStack.addLast(Change.Add(s))
                    redoStack.clear()
                    onInkChanged?.invoke()
                    invalidate()
                }
                if (event.pointerCount <= 1) gestureUsedStylus = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun addPoint(s: Stroke, x: Float, y: Float, pressure: Float) {
        val w = width.toFloat()
        if (w <= 0f) return
        val last = s.points.lastOrNull()
        if (last != null) {
            val dx = x - last.x * w
            val dy = y - last.y * w
            if (dx * dx + dy * dy < 4f * density * density) return
        }
        s.points.add(PointN(x / w, y / w, pressure))
    }

    private fun eraseAt(p: Page, x: Float, y: Float) {
        val radius = 16f * density
        val w = width.toFloat()
        val it = p.strokes.iterator()
        var removed = false
        while (it.hasNext()) {
            val s = it.next()
            if (hitStroke(s, x, y, radius, w)) {
                it.remove()
                undoStack.addLast(Change.Remove(s))
                redoStack.clear()
                removed = true
            }
        }
        if (removed) {
            invalidate()
            onInkChanged?.invoke()
        }
    }

    private fun hitStroke(s: Stroke, x: Float, y: Float, radius: Float, w: Float): Boolean {
        val pts = s.points
        if (pts.size == 1) {
            val pt = pts[0]
            return dist(x, y, pt.x * w, pt.y * w) <= radius
        }
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            if (segDist(x, y, a.x * w, a.y * w, b.x * w, b.y * w) <= radius) return true
        }
        return false
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }

    private fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val abx = bx - ax
        val aby = by - ay
        val len2 = abx * abx + aby * aby
        if (len2 <= 0f) return dist(px, py, ax, ay)
        var t = ((px - ax) * abx + (py - ay) * aby) / len2
        t = t.coerceIn(0f, 1f)
        return dist(px, py, ax + t * abx, ay + t * aby)
    }

    companion object {
        val BACKGROUND_CYCLE = listOf(Store.BG_GRID, Store.BG_LINES, Store.BG_DOTS, Store.BG_BLANK)
        val BACKGROUND_LABELS = mapOf(
            Store.BG_GRID to "Quadrillé 5 mm",
            Store.BG_LINES to "Ligné (marge)",
            Store.BG_DOTS to "Pointillé",
            Store.BG_BLANK to "Blanc"
        )
    }
}
