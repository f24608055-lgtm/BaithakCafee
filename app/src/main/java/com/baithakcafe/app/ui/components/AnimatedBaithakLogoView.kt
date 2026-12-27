package com.baithakcafe.app.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom animated Baithak Café brand emblem for the startup splash screen.
 * Draws an ornate double-ring crest, artisan chai cup & saucer, rising animated
 * steam wisps, pulsing ambient halo, and a subtle brass shimmer sweep.
 */
class AnimatedBaithakLogoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var ringProgress = 0f
    private var innerRingAlpha = 0f
    private var cupScale = 0f
    private var cupAlpha = 0f
    private var steamPhase = 0f
    private var steamVisibility = 0f
    private var haloPulse = 0f
    private var shimmerProgress = -0.6f

    private val animators = mutableListOf<ValueAnimator>()

    private val goldColor = Color.parseColor("#F7A81B")
    private val goldSoft = Color.parseColor("#FFD98A")
    private val creamColor = Color.parseColor("#FFFFFF")
    private val espressoMid = Color.parseColor("#0B4432")
    private val espressoDeep = Color.parseColor("#07301F")

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val medallionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = espressoMid
        style = Paint.Style.FILL
    }

    private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldSoft
        style = Paint.Style.STROKE
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldColor
        style = Paint.Style.FILL
    }

    private val cupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = creamColor
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldColor
        style = Paint.Style.FILL
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldSoft
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val saucerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = goldSoft
        style = Paint.Style.FILL
    }

    private val saucerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = espressoDeep
        style = Paint.Style.FILL
        alpha = 90
    }

    private val steamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = creamColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val outerArcRect = RectF()
    private val innerArcRect = RectF()
    private val cupPath = Path()
    private val handlePath = Path()
    private val rimRect = RectF()
    private val saucerRect = RectF()
    private val steamPath = Path()
    private val clipPath = Path()

    fun startAnimation(onIntroComplete: (() -> Unit)? = null) {
        stopAnimation()

        // 1. Draw outer gold crest ring (0 -> 1)
        val ringAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 850L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                ringProgress = it.animatedValue as Float
                innerRingAlpha = ((ringProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                invalidate()
            }
        }

        // 2. Pop in artisan cup with gentle overshoot
        val cupAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 250L
            duration = 750L
            interpolator = OvershootInterpolator(1.35f)
            addUpdateListener {
                cupScale = it.animatedValue as Float
                cupAlpha = (it.animatedFraction * 1.4f).coerceIn(0f, 1f)
                invalidate()
            }
        }

        // 3. Fade in steam
        val steamFadeAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 650L
            duration = 550L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                steamVisibility = it.animatedValue as Float
                invalidate()
            }
        }

        // 4. Shimmer sweep across medallion
        val shimmerAnim = ValueAnimator.ofFloat(-0.6f, 1.6f).apply {
            startDelay = 950L
            duration = 850L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                shimmerProgress = it.animatedValue as Float
                invalidate()
            }
        }

        // 5. Continuous organic rising steam loop
        val steamLoop = ValueAnimator.ofFloat(0f, (2f * PI).toFloat()).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                steamPhase = it.animatedValue as Float
                invalidate()
            }
        }

        // 6. Subtle halo breathing pulse
        val haloLoop = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2400L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                haloPulse = it.animatedValue as Float
                invalidate()
            }
        }

        animators.addAll(listOf(ringAnim, cupAnim, steamFadeAnim, shimmerAnim, steamLoop, haloLoop))
        animators.forEach { it.start() }

        postDelayed({
            onIntroComplete?.invoke()
        }, 1450L)
    }

    fun stopAnimation() {
        animators.forEach { it.cancel() }
        animators.clear()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val baseRadius = (minOf(w, h) / 2f) * 0.78f

        // Ambient breathing halo behind medallion
        val haloRadius = baseRadius * (1.16f + haloPulse * 0.12f)
        haloPaint.color = goldColor
        haloPaint.alpha = (22 + (haloPulse * 20)).toInt()
        canvas.drawCircle(cx, cy, haloRadius, haloPaint)

        // Medallion base disc
        val discScale = (0.85f + ringProgress * 0.15f).coerceIn(0f, 1f)
        val medallionRadius = baseRadius * 0.90f * discScale
        canvas.drawCircle(cx, cy, medallionRadius, medallionPaint)

        // Outer drawn brass arc
        val outerR = baseRadius * 0.98f
        outerArcRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        outerRingPaint.strokeWidth = baseRadius * 0.048f
        canvas.drawArc(outerArcRect, -90f, 360f * ringProgress, false, outerRingPaint)

        // Inner thin ornamental ring + cardinal brass diamonds/dots
        if (innerRingAlpha > 0f) {
            val innerR = baseRadius * 0.83f
            innerArcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
            innerRingPaint.strokeWidth = baseRadius * 0.016f
            innerRingPaint.alpha = (innerRingAlpha * 170).toInt()
            canvas.drawCircle(cx, cy, innerR, innerRingPaint)

            dotPaint.alpha = (innerRingAlpha * 230).toInt()
            val dotR = baseRadius * 0.03f
            for (angleDeg in listOf(0, 90, 180, 270)) {
                val rad = Math.toRadians(angleDeg.toDouble())
                val dx = cx + (outerR * cos(rad)).toFloat()
                val dy = cy + (outerR * sin(rad)).toFloat()
                canvas.drawCircle(dx, dy, dotR, dotPaint)
            }
        }

        // Cup + saucer group scaled from center
        if (cupAlpha > 0f) {
            canvas.save()
            canvas.scale(cupScale, cupScale, cx, cy + baseRadius * 0.12f)

            val alphaInt = (cupAlpha * 255).toInt().coerceIn(0, 255)
            cupPaint.alpha = alphaInt
            rimPaint.alpha = alphaInt
            handlePaint.alpha = alphaInt
            saucerPaint.alpha = alphaInt
            saucerShadowPaint.alpha = (cupAlpha * 95).toInt().coerceIn(0, 95)

            // Cup dimensions relative to emblem radius
            val cupTop = cy - baseRadius * 0.08f
            val cupBottom = cy + baseRadius * 0.34f
            val cupHalfWTop = baseRadius * 0.33f
            val cupHalfWBot = baseRadius * 0.22f
            val cupCenterX = cx - baseRadius * 0.03f

            // Subtle saucer shadow
            canvas.drawOval(
                cupCenterX - baseRadius * 0.44f,
                cupBottom + baseRadius * 0.06f,
                cupCenterX + baseRadius * 0.44f,
                cupBottom + baseRadius * 0.18f,
                saucerShadowPaint
            )

            // Saucer
            saucerRect.set(
                cupCenterX - baseRadius * 0.46f,
                cupBottom + baseRadius * 0.03f,
                cupCenterX + baseRadius * 0.46f,
                cupBottom + baseRadius * 0.14f
            )
            canvas.drawRoundRect(saucerRect, baseRadius * 0.08f, baseRadius * 0.08f, saucerPaint)

            // Handle
            handlePaint.strokeWidth = baseRadius * 0.065f
            handlePath.reset()
            handlePath.moveTo(cupCenterX + cupHalfWTop - baseRadius * 0.02f, cupTop + baseRadius * 0.07f)
            handlePath.cubicTo(
                cupCenterX + cupHalfWTop + baseRadius * 0.20f, cupTop + baseRadius * 0.07f,
                cupCenterX + cupHalfWTop + baseRadius * 0.19f, cupBottom - baseRadius * 0.09f,
                cupCenterX + cupHalfWBot + baseRadius * 0.02f, cupBottom - baseRadius * 0.08f
            )
            canvas.drawPath(handlePath, handlePaint)

            // Cup body (smooth curved chalice)
            cupPath.reset()
            cupPath.moveTo(cupCenterX - cupHalfWTop, cupTop)
            cupPath.lineTo(cupCenterX + cupHalfWTop, cupTop)
            cupPath.cubicTo(
                cupCenterX + cupHalfWTop, cupBottom - baseRadius * 0.04f,
                cupCenterX + cupHalfWBot, cupBottom,
                cupCenterX, cupBottom
            )
            cupPath.cubicTo(
                cupCenterX - cupHalfWBot, cupBottom,
                cupCenterX - cupHalfWTop, cupBottom - baseRadius * 0.04f,
                cupCenterX - cupHalfWTop, cupTop
            )
            cupPath.close()
            canvas.drawPath(cupPath, cupPaint)

            // Golden brass rim
            rimRect.set(
                cupCenterX - cupHalfWTop - baseRadius * 0.03f,
                cupTop - baseRadius * 0.035f,
                cupCenterX + cupHalfWTop + baseRadius * 0.03f,
                cupTop + baseRadius * 0.03f
            )
            canvas.drawRoundRect(rimRect, baseRadius * 0.03f, baseRadius * 0.03f, rimPaint)

            canvas.restore()
        }

        // Animated curling steam wisps above the cup
        if (steamVisibility > 0f) {
            val cupCenterX = cx - baseRadius * 0.03f
            val steamBaseY = cy - baseRadius * 0.16f
            val offsets = listOf(-0.18f, 0f, 0.18f)
            val heights = listOf(0.28f, 0.36f, 0.28f)
            steamPaint.strokeWidth = baseRadius * 0.042f

            offsets.forEachIndexed { idx, xFrac ->
                val phaseOffset = idx * 1.15f
                val wave = sin(steamPhase + phaseOffset)
                val drift = cos(steamPhase + phaseOffset) * baseRadius * 0.04f
                val lift = ((steamPhase + phaseOffset) % (2f * PI.toFloat())) / (2f * PI.toFloat())
                val fadeAlpha = (sin(lift * PI.toFloat()) * steamVisibility * 220f).toInt().coerceIn(0, 220)

                val sx = cupCenterX + baseRadius * xFrac
                val sh = baseRadius * heights[idx]
                val yStart = steamBaseY - lift * baseRadius * 0.07f
                val yEnd = yStart - sh

                steamPath.reset()
                steamPath.moveTo(sx, yStart)
                steamPath.cubicTo(
                    sx - baseRadius * 0.07f + drift, yStart - sh * 0.33f,
                    sx + baseRadius * 0.07f - drift + wave * baseRadius * 0.03f, yStart - sh * 0.66f,
                    sx + wave * baseRadius * 0.025f, yEnd
                )

                steamPaint.color = if (idx == 1) creamColor else goldSoft
                steamPaint.alpha = fadeAlpha
                canvas.drawPath(steamPath, steamPaint)
            }
        }

        // Shimmer sweep clipped inside medallion
        if (shimmerProgress in -0.5f..1.5f) {
            canvas.save()
            clipPath.reset()
            clipPath.addCircle(cx, cy, medallionRadius, Path.Direction.CW)
            canvas.clipPath(clipPath)

            val startX = cx - medallionRadius + shimmerProgress * (medallionRadius * 2f)
            val bandW = medallionRadius * 0.55f
            shimmerPaint.shader = LinearGradient(
                startX - bandW, cy - medallionRadius,
                startX + bandW, cy + medallionRadius,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(46, 255, 240, 210),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                cx - medallionRadius, cy - medallionRadius,
                cx + medallionRadius, cy + medallionRadius,
                shimmerPaint
            )
            canvas.restore()
        }
    }
}
