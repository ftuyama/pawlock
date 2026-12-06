package br.pawlock.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max

/** Retângulos verdes em cima dos gatos. Tocar numa caixa abre a nomeação. */
class OverlayView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    /** `label` é o nome (ou "?"); `open` diz se essa gata pode abrir. */
    class Box(val id: Long, val rect: RectF, val label: String, val known: Boolean, val open: Boolean)

    private val boxes = ArrayList<Box>()
    private var frameWidth = 0
    private var frameHeight = 0

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4f)
        color = GREEN
    }

    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = dp(14f)
    }

    var onTap: ((Box) -> Unit)? = null

    fun setFrame(width: Int, height: Int, boxes: List<Box>) {
        frameWidth = width
        frameHeight = height
        this.boxes.clear()
        this.boxes.addAll(boxes)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (frameWidth == 0 || frameHeight == 0) return
        for (box in boxes) {
            val rect = project(box.rect)
            canvas.drawRect(rect, boxPaint)
            drawChip(canvas, rect, box)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            boxes.lastOrNull { project(it.rect).contains(event.x, event.y) }?.let { onTap?.invoke(it) }
        }
        return true
    }

    private fun drawChip(canvas: Canvas, rect: RectF, box: Box) {
        val text = if (box.known) box.label else "?"
        val padding = dp(6f)
        val height = textPaint.textSize + padding * 2
        val width = textPaint.measureText(text) + padding * 2

        val top = if (rect.top - height >= 0) rect.top - height else rect.top
        val chip = RectF(rect.left, top, rect.left + width, top + height)

        chipPaint.color = when {
            box.known && box.open -> GREEN
            box.known -> AMBER
            else -> GRAY
        }
        canvas.drawRoundRect(chip, dp(4f), dp(4f), chipPaint)

        val baseline = chip.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, chip.left + padding, baseline, textPaint)
    }

    /** Preview é FILL_CENTER: mesma escala e mesmo recorte do PreviewView. */
    private fun project(source: RectF): RectF {
        val scale = max(width.toFloat() / frameWidth, height.toFloat() / frameHeight)
        val dx = (width - frameWidth * scale) / 2f
        val dy = (height - frameHeight * scale) / 2f
        return RectF(
            source.left * scale + dx,
            source.top * scale + dy,
            source.right * scale + dx,
            source.bottom * scale + dy,
        )
    }

    private fun dp(value: Float) = value * resources.displayMetrics.density

    private companion object {
        const val GREEN = 0xFF00E676.toInt()
        const val AMBER = 0xFFFFC400.toInt()
        const val GRAY = 0xFF9E9E9E.toInt()
    }
}
