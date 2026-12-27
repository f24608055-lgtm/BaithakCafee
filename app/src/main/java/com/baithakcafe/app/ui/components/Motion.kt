package com.baithakcafe.app.ui.components

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView

/** The app's shared animation vocabulary. Durations scale with the phone's own animation settings. */
object Motion {

    val enabled: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    private fun View.px(dp: Int) = dp * resources.displayMetrics.density

    fun riseIn(view: View, delay: Long = 0, distanceDp: Int = 28) {
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = view.px(distanceDp)
        view.animate().alpha(1f).translationY(0f)
            .setStartDelay(delay).setDuration(380).setInterpolator(DecelerateInterpolator(2f)).start()
    }

    /** Brings the visible children in one after another. */
    fun stagger(group: ViewGroup, startDelay: Long = 0) {
        group.children.filter { it.isVisible }.forEachIndexed { i, child ->
            riseIn(child, startDelay + minOf(i, 8) * 55L)
        }
    }

    /** Entrance for the staff dashboards: every card of the main scroll area rises in turn. */
    fun enterDashboard(root: View) {
        val scroll = (root as? ViewGroup)?.children?.filterIsInstance<NestedScrollView>()?.firstOrNull() ?: return
        (scroll.getChildAt(0) as? ViewGroup)?.let { stagger(it, startDelay = 90) }
    }

    fun pop(view: View, from: Float = 0.6f) {
        view.animate().cancel()
        view.scaleX = from
        view.scaleY = from
        view.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(420)
            .setInterpolator(OvershootInterpolator(2.4f)).start()
    }

    fun shake(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val d = view.px(8)
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -d, d, -d * .6f, d * .6f, 0f).setDuration(380).start()
    }

    /** Endless gentle bobbing. The caller must cancel it when the view goes away. */
    fun float(view: View, distanceDp: Int = 7, duration: Long = 2200): ValueAnimator =
        ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -view.px(distanceDp)).apply {
            this.duration = duration
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

    /** Endless slow zoom for photos. The caller must cancel it when the view goes away. */
    fun drift(view: View): ValueAnimator = ValueAnimator.ofFloat(1f, 1.12f).apply {
        duration = 6000
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            view.scaleX = it.animatedValue as Float
            view.scaleY = it.animatedValue as Float
        }
        start()
    }

    /** Rolls a whole number from its current value to [target]. */
    fun countTo(view: TextView, target: Int) {
        val from = view.text.toString().toIntOrNull() ?: 0
        (view.tag as? ValueAnimator)?.cancel()
        if (from == target) {
            view.text = target.toString()
            return
        }
        view.tag = ValueAnimator.ofInt(from, target).apply {
            duration = 600
            interpolator = DecelerateInterpolator()
            addUpdateListener { view.text = it.animatedValue.toString() }
            start()
        }
    }
}
