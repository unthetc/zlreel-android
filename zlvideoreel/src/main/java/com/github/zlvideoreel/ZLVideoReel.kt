package com.github.zlvideoreel

import android.app.Activity
import com.github.zlvideoreel.config.ZLVideoReelConfiguration
import com.github.zlvideoreel.model.ZLVideoReelItem
import com.github.zlvideoreel.session.ZLVideoReelSessionStore
import com.github.zlvideoreel.ui.ZLVideoReelActivity

/** 竖滑公开入口。 */
object ZLVideoReel {

    /** 全屏打开竖滑。 */
    @JvmStatic
    @JvmOverloads
    fun open(
        activity: Activity,
        items: List<ZLVideoReelItem>,
        startIndex: Int = 0,
        config: ZLVideoReelConfiguration = ZLVideoReelConfiguration.default(),
        callbacks: ZLVideoReelCallbacks = object : ZLVideoReelCallbacks {},
    ): String {
        require(items.isNotEmpty()) { "items must not be empty" }
        val requestId = ZLVideoReelSessionStore.create(items, startIndex, config, callbacks)
        activity.startActivity(ZLVideoReelActivity.createIntent(activity, requestId))
        return requestId
    }

    /** 向已打开会话追加条目（续页）。 */
    @JvmStatic
    fun append(requestId: String, more: List<ZLVideoReelItem>) {
        ZLVideoReelSessionStore.get(requestId)?.append(more)
    }

    /** 更新单条展示态（如赞）。 */
    @JvmStatic
    fun updateItem(requestId: String, item: ZLVideoReelItem) {
        ZLVideoReelSessionStore.get(requestId)?.replace(item)
    }

    /** 半屏叠层时保持播放。 */
    @JvmStatic
    fun setHoldPlayback(requestId: String, hold: Boolean) {
        ZLVideoReelSessionStore.get(requestId)?.holdPlayback = hold
    }
}
