package com.github.zlvideoreel.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.max

/** 底部可拖进度。 */
class ZLVideoReelProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    init {
        isClickable = true
        isFocusable = true
    }

    /** 进度拖动回调。 */
    interface ScrubListener {
        /** 开始拖动。 */
        fun onScrubStart(fraction: Float)

        /** 拖动中。 */
        fun onScrubMove(fraction: Float)

        /** 松手确认 seek。 */
        fun onScrubEnd(fraction: Float)
    }

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x4DFFFFFF
        style = Paint.Style.FILL
    }
    private val bufferedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x80FFFFFF.toInt()
        style = Paint.Style.FILL
    }
    private val playedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }
    private val rect = RectF()
    private var playedFraction = 0f
    private var bufferedFraction = 0f
    private var scrubbing = false
    private var dragDecided = false
    private var dragHorizontal = false
    private var downX = 0f
    private var downY = 0f
    private var scrubListener: ScrubListener? = null
    private var seekEnabled = true

    /** 是否正在拖动。 */
    val isScrubbing: Boolean
        get() = scrubbing

    /** 设置拖动监听。 */
    fun setScrubListener(listener: ScrubListener?) {
        scrubListener = listener
    }

    /** 是否允许拖动 seek。 */
    fun setSeekEnabled(enabled: Boolean) {
        seekEnabled = enabled
        if (!enabled && scrubbing) {
            endScrub(commit = false)
        }
    }

    /** 设置已播与缓冲比例 0～1。 */
    fun setProgress(played: Float, buffered: Float) {
        if (scrubbing) return
        playedFraction = played.coerceIn(0f, 1f)
        bufferedFraction = buffered.coerceIn(0f, 1f)
        invalidate()
    }

    /** 清零。 */
    fun reset() {
        if (scrubbing) endScrub(commit = false)
        playedFraction = 0f
        bufferedFraction = 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        // 视觉偏细。
        val barH = if (scrubbing) max(3f * density, h * 0.28f) else max(1.5f * density, h * 0.16f)
        val top = (h - barH) / 2f
        val r = barH / 2f

        rect.set(0f, top, w, top + barH)
        canvas.drawRoundRect(rect, r, r, trackPaint)
        if (bufferedFraction > 0f) {
            rect.set(0f, top, w * bufferedFraction, top + barH)
            canvas.drawRoundRect(rect, r, r, bufferedPaint)
        }
        if (playedFraction > 0f) {
            rect.set(0f, top, w * playedFraction, top + barH)
            canvas.drawRoundRect(rect, r, r, playedPaint)
        }
        val thumbR = if (scrubbing) max(5f * density, h * 0.32f) else max(3f * density, h * 0.22f)
        val cx = (w * playedFraction).coerceIn(thumbR, w - thumbR)
        canvas.drawCircle(cx, h / 2f, thumbR, thumbPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!seekEnabled || !isEnabled || width <= 0) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragDecided = false
                dragHorizontal = false
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (!dragDecided) {
                    if (abs(dx) < touchSlop && abs(dy) < touchSlop) return true
                    dragDecided = true
                    dragHorizontal = abs(dx) >= abs(dy)
                    if (!dragHorizontal) {
                        // 竖向手势交还父级。
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    }
                    beginScrub(fractionForX(event.x))
                } else if (dragHorizontal && scrubbing) {
                    updateScrub(fractionForX(event.x))
                }
                return dragHorizontal
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val commit = event.actionMasked == MotionEvent.ACTION_UP
                if (scrubbing) {
                    if (commit) updateScrub(fractionForX(event.x))
                    endScrub(commit = commit)
                } else if (commit && !dragDecided) {
                    // 轻点轨道：直接跳转
                    beginScrub(fractionForX(event.x))
                    endScrub(commit = true)
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun fractionForX(x: Float): Float {
        if (width <= 0) return 0f
        return (x / width.toFloat()).coerceIn(0f, 1f)
    }

    private fun beginScrub(fraction: Float) {
        scrubbing = true
        playedFraction = fraction
        invalidate()
        scrubListener?.onScrubStart(fraction)
    }

    private fun updateScrub(fraction: Float) {
        playedFraction = fraction
        invalidate()
        scrubListener?.onScrubMove(fraction)
    }

    private fun endScrub(commit: Boolean) {
        val fraction = playedFraction
        scrubbing = false
        dragDecided = false
        dragHorizontal = false
        invalidate()
        if (commit) {
            scrubListener?.onScrubEnd(fraction)
        }
    }
}
