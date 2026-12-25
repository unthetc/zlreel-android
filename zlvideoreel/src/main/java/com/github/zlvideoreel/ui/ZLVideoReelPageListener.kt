package com.github.zlvideoreel.ui

/** 竖滑页回调。 */
internal interface ZLVideoReelPageListener {
    /** 首屏就绪。 */
    fun onInitComplete()

    /** 页划出释放。 */
    fun onPageRelease(isNext: Boolean, position: Int)

    /** 吸附选中。 */
    fun onPageSelected(position: Int, isBottom: Boolean)
}
