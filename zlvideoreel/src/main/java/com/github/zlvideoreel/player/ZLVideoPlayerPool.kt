package com.github.zlvideoreel.player

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.lang.ref.WeakReference
import java.util.LinkedHashMap

/** 播放器池。 */
class ZLVideoPlayerPool(
    context: Context,
    private val maxSize: Int,
    private val loopCurrent: Boolean,
) {
    private val appContext = context.applicationContext
    private val players = object : LinkedHashMap<String, ExoPlayer>(maxSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ExoPlayer>?): Boolean {
            if (size <= maxSize) return false
            // 保护正在播放的播放器。
            if (eldest?.key == activeKey) return false
            eldest?.key?.let { attachedViews.remove(it) }
            eldest?.value?.let { releasePlayer(it) }
            return true
        }
    }
    private val attachedViews = HashMap<String, WeakReference<PlayerView>>()
    private var activeKey: String? = null

    /** 取得播放器。 */
    fun prepare(key: String, videoUrl: String): ExoPlayer {
        assertMainThread()
        val existing = players[key]
        if (existing != null) {
            val current = existing.currentMediaItem?.localConfiguration?.uri?.toString()
            if (current != videoUrl) {
                existing.playWhenReady = false
                existing.setMediaItem(MediaItem.fromUri(videoUrl))
                existing.prepare()
            }
            return existing
        }
        val player = ExoPlayer.Builder(appContext).build().apply {
            repeatMode = if (loopCurrent) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            playWhenReady = false
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
        }
        players[key] = player
        return player
    }

    /** 挂载播放器。 */
    fun attach(key: String, playerView: PlayerView) {
        assertMainThread()
        val player = players[key] ?: return
        val previous = attachedViews[key]?.get()
        if (previous === playerView && playerView.player === player) {
            return
        }
        if (previous != null && previous !== playerView) {
            PlayerView.switchTargetView(player, previous, playerView)
        } else {
            playerView.player = player
        }
        attachedViews[key] = WeakReference(playerView)
    }

    /** 播放指定项。 */
    fun playOnly(key: String) {
        assertMainThread()
        activeKey = key
        players.forEach { (k, p) ->
            if (k == key) {
                val bound = attachedViews[k]?.get()?.player === p
                if (bound) {
                    p.playWhenReady = true
                    p.play()
                }
            } else {
                p.playWhenReady = false
                p.pause()
            }
        }
    }

    /** 挂载并播放。 */
    fun attachAndPlay(key: String, playerView: PlayerView) {
        attach(key, playerView)
        activeKey = key
        playerView.post {
            if (attachedViews[key]?.get() !== playerView) return@post
            playOnly(key)
        }
    }

    /** 暂停全部。 */
    fun pauseAll() {
        assertMainThread()
        activeKey = null
        players.values.forEach {
            it.playWhenReady = false
            it.pause()
        }
    }

    /** 暂停指定 key。 */
    fun pauseKey(key: String) {
        assertMainThread()
        players[key]?.let {
            it.playWhenReady = false
            it.pause()
        }
        if (activeKey == key) activeKey = null
    }

    /** 停止并拆卸播放器。 */
    fun detachView(key: String, playerView: PlayerView) {
        assertMainThread()
        val attached = attachedViews[key]?.get()
        if (attached === playerView) {
            playerView.player = null
            attachedViews.remove(key)
        } else if (playerView.player != null) {
            playerView.player = null
        }
        players[key]?.let {
            it.playWhenReady = false
            it.pause()
        }
        if (activeKey == key) activeKey = null
    }

    /** 切换播放/暂停。 */
    fun togglePlayPause(key: String) {
        assertMainThread()
        val player = players[key] ?: return
        if (player.playWhenReady && (player.isPlaying || player.playbackState == Player.STATE_BUFFERING)) {
            player.pause()
            player.playWhenReady = false
            if (activeKey == key) activeKey = null
        } else {
            val view = attachedViews[key]?.get()
            if (view != null) {
                attachAndPlay(key, view)
            }
        }
    }

    /** 释放池内全部。 */
    fun releaseAll() {
        assertMainThread()
        activeKey = null
        attachedViews.values.forEach { it.get()?.player = null }
        attachedViews.clear()
        val snapshot = players.values.toList()
        players.clear()
        snapshot.forEach { releasePlayer(it) }
    }

    private fun releasePlayer(player: ExoPlayer) {
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
        player.release()
    }

    private fun assertMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "ZLVideoPlayerPool must be used on main thread"
        }
    }
}
