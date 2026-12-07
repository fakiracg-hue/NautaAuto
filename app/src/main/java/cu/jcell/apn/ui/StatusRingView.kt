package cu.jcell.apn.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import cu.jcell.apn.R

/** Anillo de estado: gira mientras trabaja y se cierra con un icono al terminar. */
class StatusRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    enum class Mode { LOADING, OK, WARN, ERROR }

    private val density = resources.displayMetrics.density
    private val strokeWidth = 10f * density
    private val rect = RectF()

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = this@StatusRingView.strokeWidth; color = 0x22FFFFFF
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = this@StatusRingView.strokeWidth; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = this@StatusRingView.strokeWidth * 2.2f
        strokeCap = Paint.Cap.ROUND; alpha = 60
    }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 8f * density
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    private var mode = Mode.LOADING
    private var angle = 0f
    private var fill = 0f

    private val spinner = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1300
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { angle = it.animatedValue as Float; invalidate() }
    }
    private var filler: ValueAnimator? = null

    private val cyan = ContextCompat.getColor(context, R.color.cyan)
    private val purple = ContextCompat.getColor(context, R.color.purple)
    private val okColor = ContextCompat.getColor(context, R.color.ok)
    private val warnColor = ContextCompat.getColor(context, R.color.warn)
    private val errColor = ContextCompat.getColor(context, R.color.err)

    fun setMode(newMode: Mode) {
        if (newMode == mode && (newMode == Mode.LOADING || fill > 0f)) return
        mode = newMode
        filler?.cancel()
        if (mode == Mode.LOADING) {
            fill = 0f
            if (isAttachedToWindow) spinner.start()
        } else {
            spinner.cancel()
            filler = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 700
                interpolator = DecelerateInterpolator()
                addUpdateListener { fill = it.animatedValue as Float; invalidate() }
                start()
            }
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (mode == Mode.LOADING) spinner.start()
    }

    override fun onDetachedFromWindow() {
        spinner.cancel()
        filler?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = strokeWidth * 1.6f
        rect.set(pad, pad, w - pad, h - pad)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawOval(rect, track)

        if (mode == Mode.LOADING) {
            val shader = SweepGradient(cx, cy, intArrayOf(0x007C4DFF, purple, cyan), floatArrayOf(0f, 0.55f, 0.75f))
            arc.shader = shader
            glow.shader = shader
            canvas.save()
            canvas.rotate(angle, cx, cy)
            canvas.drawArc(rect, 0f, 270f, false, glow)
            canvas.drawArc(rect, 0f, 270f, false, arc)
            canvas.restore()
            return
        }

        val color = when (mode) {
            Mode.OK -> okColor
            Mode.WARN -> warnColor
            else -> errColor
        }
        arc.shader = null; glow.shader = null
        arc.color = color
        glow.color = color; glow.alpha = 60
        canvas.drawArc(rect, -90f, 360f * fill, false, glow)
        canvas.drawArc(rect, -90f, 360f * fill, false, arc)

        val r = rect.width() / 2f
        icon.color = color
        icon.alpha = (255 * fill).toInt()
        dot.color = color
        dot.alpha = (255 * fill).toInt()
        path.reset()
        when (mode) {
            Mode.OK -> {
                path.moveTo(cx - 0.36f * r, cy + 0.02f * r)
                path.lineTo(cx - 0.10f * r, cy + 0.30f * r)
                path.lineTo(cx + 0.38f * r, cy - 0.26f * r)
                canvas.drawPath(path, icon)
            }
            Mode.WARN -> {
                path.moveTo(cx, cy - 0.40f * r)
                path.lineTo(cx, cy + 0.08f * r)
                canvas.drawPath(path, icon)
                canvas.drawCircle(cx, cy + 0.36f * r, 5f * density, dot)
            }
            else -> {
                path.moveTo(cx - 0.3f * r, cy - 0.3f * r); path.lineTo(cx + 0.3f * r, cy + 0.3f * r)
                path.moveTo(cx + 0.3f * r, cy - 0.3f * r); path.lineTo(cx - 0.3f * r, cy + 0.3f * r)
                canvas.drawPath(path, icon)
            }
        }
    }
}
