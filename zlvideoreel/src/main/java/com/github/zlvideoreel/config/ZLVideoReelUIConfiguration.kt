package com.github.zlvideoreel.config

import java.io.Serializable

/** 竖滑品牌色与叠加层开关。 */
data class ZLVideoReelUIConfiguration(
    /** 主题色（赞等强调）。 */
    val themeColorArgb: Int = DEFAULT_THEME_ARGB,
    /** 显示右侧互动列（赞等）。 */
    val showActionColumn: Boolean = true,
    /** 显示底部作者与文案。 */
    val showCaption: Boolean = true,
    /** 底部进度条。 */
    val showProgressBar: Boolean = true,
    /** 缓冲/首帧前中心 loading。 */
    val showLoading: Boolean = true,
) : Serializable {

    companion object {
        private const val serialVersionUID = 1L

        /** 默认主题色 ARGB。 */
        const val DEFAULT_THEME_ARGB: Int = 0xFF07C160.toInt()

        /** 默认 UI。 */
        @JvmStatic
        fun default(): ZLVideoReelUIConfiguration = ZLVideoReelUIConfiguration()
    }
}
