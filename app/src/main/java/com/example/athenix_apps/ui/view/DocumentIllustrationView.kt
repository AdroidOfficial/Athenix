package com.example.athenix_apps.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.athenix_apps.R

class DocumentIllustrationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val docPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.white)
    }

    private val docStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = ContextCompat.getColor(context, R.color.outline_variant)
    }

    private val textLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.outline_variant)
    }

    private val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.outline_variant)
    }

    private val scanLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.coral)
    }

    private val docPath = Path()
    private val foldPath = Path()
    private val scanLinePath = Path()
    private var showScanLine = false

    init {
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.DocumentIllustrationView)
            try {
                showScanLine = ta.getBoolean(R.styleable.DocumentIllustrationView_showScanLine, false)
            } finally {
                ta.recycle()
            }
        }
    }

    fun setShowScanLine(show: Boolean) {
        showScanLine = show
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = (width * 1.414f).toInt() // A4 ratio
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = measuredWidth.toFloat()
        val height = measuredHeight.toFloat()
        val padding = width * 0.05f
        val docWidth = width - padding * 2
        val docHeight = height - padding * 2
        val left = padding
        val top = padding
        val right = left + docWidth
        val bottom = top + docHeight
        val foldSize = docWidth * 0.15f

        // Document rectangle
        docPath.reset()
        docPath.addRect(left, top, right, bottom, Path.Direction.CW)
        canvas.drawPath(docPath, docPaint)
        canvas.drawPath(docPath, docStrokePaint)

        // Folded corner (top-right)
        foldPath.reset()
        foldPath.moveTo(right - foldSize, top)
        foldPath.lineTo(right, top)
        foldPath.lineTo(right, top + foldSize)
        foldPath.close()
        canvas.drawPath(foldPath, foldPaint)

        // Text lines
        val lineCount = 6
        val lineSpacing = docHeight / (lineCount + 1)
        val lineWidth = docWidth * 0.7f
        val lineHeight = 2f
        val lineStartX = left + docWidth * 0.1f

        for (i in 1..lineCount) {
            val y = top + i * lineSpacing
            canvas.drawRect(
                lineStartX,
                y - lineHeight / 2,
                lineStartX + lineWidth,
                y + lineHeight / 2,
                textLinePaint
            )
        }

        // Scan line (centered horizontally)
        if (showScanLine) {
            val scanLineHeight = 3f
            val scanLineWidth = docWidth * 0.8f
            val scanLineX = left + docWidth * 0.1f
            val scanLineY = top + docHeight / 2

            scanLinePath.reset()
            val cornerRadius = scanLineHeight / 2
            val rect = RectF(scanLineX, scanLineY, scanLineX + scanLineWidth, scanLineY + scanLineHeight)
            scanLinePath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
            canvas.drawPath(scanLinePath, scanLinePaint)
        }
    }
}