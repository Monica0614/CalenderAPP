package com.example.calendarapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.animation.ValueAnimator
import android.graphics.RectF
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat

class BorderProgressView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = ContextCompat.getColor(context, R.color.brand_blue)
    }

    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var scaleAnimator: ValueAnimator? = null

    fun startAnimationWithJelly() {
        // 1️⃣ 边框画圈动画（保持匀速）
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 400
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }

        // 2️⃣ 果冻缩放动画（带回弹）
        scaleAnimator?.cancel()
        scaleAnimator = ValueAnimator.ofFloat(1f, 0.85f, 1.05f, 1f).apply {
            duration = 400
            interpolator = LinearInterpolator() // 自己控制关键帧，效果更自然
            addUpdateListener {
                val scale = it.animatedValue as Float
                scaleX = scale
                scaleY = scale
            }
            start()
        }

        visibility = View.VISIBLE
    }

    fun reset() {
        animator?.cancel()
        scaleAnimator?.cancel()
        progress = 0f
        scaleX = 1f
        scaleY = 1f
        visibility = View.GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val padding = paint.strokeWidth / 2
        val rect = RectF(padding, padding, width - padding, height - padding)

        val perimeter = 2 * (rect.width() + rect.height())
        val drawLength = perimeter * progress
        var remaining = drawLength

        // 上边
        val top = rect.width()
        if (remaining <= top) {
            canvas.drawLine(rect.left, rect.top, rect.left + remaining, rect.top, paint)
            return
        } else {
            canvas.drawLine(rect.left, rect.top, rect.right, rect.top, paint)
            remaining -= top
        }

        // 右边
        val right = rect.height()
        if (remaining <= right) {
            canvas.drawLine(rect.right, rect.top, rect.right, rect.top + remaining, paint)
            return
        } else {
            canvas.drawLine(rect.right, rect.top, rect.right, rect.bottom, paint)
            remaining -= right
        }

        // 下边
        val bottom = rect.width()
        if (remaining <= bottom) {
            canvas.drawLine(rect.right, rect.bottom, rect.right - remaining, rect.bottom, paint)
            return
        } else {
            canvas.drawLine(rect.right, rect.bottom, rect.left, rect.bottom, paint)
            remaining -= bottom
        }

        // 左边
        val left = rect.height()
        if (remaining <= left) {
            canvas.drawLine(rect.left, rect.bottom, rect.left, rect.bottom - remaining, paint)
        } else {
            canvas.drawLine(rect.left, rect.bottom, rect.left, rect.top, paint)
        }
    }
}
