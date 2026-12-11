package com.example.btl_android.metrics

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.example.btl_android.R
import java.text.DecimalFormat
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

class HealthMetricChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.health_muted)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics)
    }
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.health_border)
        strokeWidth = dp(1f)
    }
    private val seriesPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp(2.5f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val primaryColor = ContextCompat.getColor(context, R.color.health_blue)
    private val secondaryColor = ContextCompat.getColor(context, R.color.metric_secondary_color)
    private val plot = RectF()
    private val path = Path()
    private var points: List<MetricPoint> = emptyList()
    private var selectedIndex: Int = -1
    internal var onPointSelected: ((Long) -> Unit)? = null

    private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/yy", locale)
    private val clockFormat = DateTimeFormatter.ofPattern("HH:mm:ss", locale)
    private val axisNumber = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 2
        isGroupingUsed = false
    }
    private val compactNumber = DecimalFormat("0.#E0")

    internal fun render(points: List<MetricPoint>, selectedIndex: Int) {
        this.points = points
        this.selectedIndex = selectedIndex
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.isEmpty()) return
        val values = points.flatMap { listOfNotNull(it.primary, it.secondary) }
        val least = values.min()
        val greatest = values.max()
        val gap = maxOf((greatest - least) * 0.12, maxOf(0.1, abs(greatest) * 0.015))
        val minimum = (least - gap).coerceAtLeast(0.0)
        val maximum = (greatest + gap).coerceAtMost(Double.MAX_VALUE)
        val scale = maximum - minimum
        val marks = (0..3).map { index ->
            val ratio = index / 3.0
            val value = minimum + scale * (1 - ratio)
            val formatted = if (value >= 100_000) compactNumber.format(value) else axisNumber.format(value)
            ratio.toFloat() to formatted
        }

        val labelHeight = label.fontMetrics.run { descent - ascent }
        val margin = marks.maxOf { label.measureText(it.second) } + dp(8f)
        plot.set(
            paddingLeft + maxOf(margin, dp(32f)),
            paddingTop + labelHeight,
            width - paddingRight - dp(14f),
            height - paddingBottom - labelHeight * 2 - dp(10f),
        )
        if (plot.width() <= 0f || plot.height() <= 0f) return

        label.textAlign = Paint.Align.RIGHT
        for ((ratio, value) in marks) {
            val y = plot.top + ratio * plot.height()
            canvas.drawLine(plot.left, y, plot.right, y, grid)
            canvas.drawText(value, plot.left - dp(6f), y - (label.ascent() + label.descent()) / 2, label)
        }
        val selected = points.getOrNull(selectedIndex)
        selected?.let {
            val x = xAt(it.measuredAt)
            canvas.drawLine(x, plot.top, x, plot.bottom, grid)
        }
        drawSeries(canvas, primaryColor, minimum, scale) { it.primary }
        if (points.any { it.secondary != null }) drawSeries(canvas, secondaryColor, minimum, scale) { it.secondary }
        drawTimeLabels(canvas, labelHeight)
    }

    private fun drawSeries(
        canvas: Canvas,
        color: Int,
        minimum: Double,
        scale: Double,
        valueOf: (MetricPoint) -> Double?,
    ) {
        fun yAt(value: Double) = plot.bottom - ((value - minimum) / scale).toFloat() * plot.height()

        path.reset()
        var hasPoint = false
        seriesPaint.color = color
        seriesPaint.style = Paint.Style.STROKE
        for (point in points) {
            val value = valueOf(point)
            if (value == null) {
                hasPoint = false
                continue
            }
            val x = xAt(point.measuredAt)
            val y = yAt(value)
            if (hasPoint) path.lineTo(x, y) else path.moveTo(x, y)
            hasPoint = true
        }
        canvas.drawPath(path, seriesPaint)
        seriesPaint.style = Paint.Style.FILL
        for ((index, point) in points.withIndex()) {
            val value = valueOf(point) ?: continue
            val radius = dp(if (index == selectedIndex) 5f else 2.8f)
            canvas.drawCircle(xAt(point.measuredAt), yAt(value), radius, seriesPaint)
        }
    }

    private fun drawTimeLabels(canvas: Canvas, lineHeight: Float) {
        val first = points.first()
        val last = points.last()
        val middle = points.asSequence().filter {
            val portion = (xAt(it.measuredAt) - plot.left) / plot.width()
            portion in 0.36f..0.64f
        }.minByOrNull { abs(xAt(it.measuredAt) - plot.centerX()) }
        val ticks = if (first.measuredAt == last.measuredAt) listOf(last) else listOfNotNull(first, middle, last)
        label.textAlign = Paint.Align.CENTER
        val zone = ZoneId.systemDefault()
        var lastLabelRight = -1f
        for (tick in ticks) {
            val local = Instant.ofEpochMilli(tick.measuredAt).atZone(zone)
            val date = local.format(dayFormat)
            val time = local.format(clockFormat)
            val half = maxOf(label.measureText(date), label.measureText(time)) / 2
            val start = paddingLeft + half
            val end = width - paddingRight - half
            val x = xAt(tick.measuredAt).coerceIn(start, maxOf(start, end))
            if (x - half < lastLabelRight + dp(6f)) continue
            val baseline = plot.bottom + lineHeight + dp(4f)
            canvas.drawText(date, x, baseline, label)
            canvas.drawText(time, x, baseline + lineHeight, label)
            lastLabelRight = x + half
        }
    }

    private fun xAt(time: Long): Float {
        val start = points.first().measuredAt.toDouble()
        val span = points.last().measuredAt.toDouble() - start
        if (span == 0.0) return plot.centerX()
        return plot.left + ((time.toDouble() - start) / span).toFloat() * plot.width()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (points.isEmpty()) return false
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> plot.contains(event.x, event.y)
            MotionEvent.ACTION_UP -> {
                points.minByOrNull { abs(xAt(it.measuredAt) - event.x) }?.let { onPointSelected?.invoke(it.id) }
                performClick()
                true
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_CANCEL -> true
            else -> super.onTouchEvent(event)
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun dp(value: Float) = value * resources.displayMetrics.density

    private companion object {
        val locale: Locale = Locale.forLanguageTag("vi-VN")
    }
}
