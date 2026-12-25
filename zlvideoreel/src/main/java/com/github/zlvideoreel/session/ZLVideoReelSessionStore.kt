package com.github.zlvideoreel.session

import com.github.zlvideoreel.ZLVideoReelCallbacks
import com.github.zlvideoreel.config.ZLVideoReelConfiguration
import com.github.zlvideoreel.model.ZLVideoReelItem
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 竖滑启动会话。 */
internal object ZLVideoReelSessionStore {

    private val sessions = ConcurrentHashMap<String, ZLVideoReelSession>()

    /** 创建会话。 */
    fun create(
        items: List<ZLVideoReelItem>,
        startIndex: Int,
        config: ZLVideoReelConfiguration,
        callbacks: ZLVideoReelCallbacks,
    ): String {
        val id = UUID.randomUUID().toString()
        sessions[id] = ZLVideoReelSession(
            items = items.toMutableList(),
            startIndex = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
            config = config,
            callbacks = callbacks,
        )
        return id
    }

    /** 取会话。 */
    fun get(requestId: String): ZLVideoReelSession? = sessions[requestId]

    /** 移除会话。 */
    fun remove(requestId: String) {
        sessions.remove(requestId)
    }
}

/** 单次竖滑会话可变快照。 */
internal class ZLVideoReelSession(
    val items: MutableList<ZLVideoReelItem>,
    val startIndex: Int,
    val config: ZLVideoReelConfiguration,
    val callbacks: ZLVideoReelCallbacks,
) {
    /** 列表长度变化（续页）。 */
    var onListSizeChanged: (() -> Unit)? = null

    /** 单条替换（赞/评数）。 */
    var onItemPatched: ((index: Int, item: ZLVideoReelItem) -> Unit)? = null

    /** 半屏叠层时保持播放。 */
    @Volatile
    var holdPlayback: Boolean = false

    /** 追加去重后续页。 */
    fun append(more: List<ZLVideoReelItem>) {
        if (more.isEmpty()) return
        val known = items.map { it.id }.toHashSet()
        var changed = false
        more.forEach { item ->
            if (known.add(item.id)) {
                items.add(item)
                changed = true
            }
        }
        if (changed) onListSizeChanged?.invoke()
    }

    /** 替换单条展示。 */
    fun replace(item: ZLVideoReelItem) {
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            items[idx] = item
            onItemPatched?.invoke(idx, item)
        }
    }
}
