package com.github.zlvideoreel.ui

import android.view.View
import android.view.animation.OvershootInterpolator

/** 点赞回弹动画。 */
object ZLLikeBounce {

    private const val UP_MS = 120L
    private const val DOWN_MS = 160L
    private const val PEAK = 1.32f

    /** 播放点赞回弹。 */
    @JvmStatic
    fun play(view: View) {
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.animate()
            .scaleX(PEAK)
            .scaleY(PEAK)
            .setDuration(UP_MS)
            .setInterpolator(OvershootInterpolator(2.2f))
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(DOWN_MS)
                    .setInterpolator(null)
                    .start()
            }
            .start()
    }
}
