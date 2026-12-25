package com.github.zlvideoreel

import android.app.Activity
import com.github.zlvideoreel.model.ZLVideoReelItem

/** 竖滑事件回调。 */
interface ZLVideoReelCallbacks {
    /** 关闭竖滑。 */
    fun onClose() {}

    /** 当前页变化。 */
    fun onPageChanged(index: Int, item: ZLVideoReelItem) {}

    /** 发布者头像回调。 */
    fun onPublisherClick(host: Activity, item: ZLVideoReelItem) {}

    /** 点赞回调。 */
    fun onLikeClick(host: Activity, item: ZLVideoReelItem) {}

    /** 评论回调。 */
    fun onCommentClick(host: Activity, item: ZLVideoReelItem) {}

    /** 转发/分享回调。 */
    fun onShareClick(host: Activity, item: ZLVideoReelItem) {}

    /** 近底续页回调。 */
    fun onLoadMore(requestId: String) {}
}
