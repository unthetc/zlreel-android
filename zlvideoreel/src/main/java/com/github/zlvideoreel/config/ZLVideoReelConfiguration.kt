package com.github.zlvideoreel.config

import java.io.Serializable

/** 竖滑播放与分页行为配置。 */
data class ZLVideoReelConfiguration(
    /** 播放器池上限。 */
    val playerPoolSize: Int = DEFAULT_POOL_SIZE,
    /** 进入页是否自动播放。 */
    val autoPlay: Boolean = true,
    /** 播完是否循环当前条。 */
    val loopCurrent: Boolean = true,
    /** 续页阈值。 */
    val loadMoreThreshold: Int = 2,
    /** 品牌 UI。 */
    val ui: ZLVideoReelUIConfiguration = ZLVideoReelUIConfiguration.default(),
) : Serializable {

    init {
        require(playerPoolSize in 1..4) { "playerPoolSize must be in 1..4" }
        require(loadMoreThreshold >= 1) { "loadMoreThreshold must be >= 1" }
    }

    companion object {
        private const val serialVersionUID = 1L

        /** 默认播放器池大小。 */
        const val DEFAULT_POOL_SIZE: Int = 3

        /** 默认配置。 */
        @JvmStatic
        fun default(): ZLVideoReelConfiguration = ZLVideoReelConfiguration()
    }
}
