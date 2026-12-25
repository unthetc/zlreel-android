package com.github.zlvideoreel.ui

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/** 单页播放控件。 */
internal class ZLVideoReelPlaybackChrome(
    private val playerView: PlayerView,
    private val loading: ProgressBar,
    private val poster: ImageView?,
    private val progress: ZLVideoReelProgressView,
    private val playIcon: ImageView,
    private val scrubTimeLabel: TextView?,
    private val showLoading: Boolean,
    private val showProgressBar: Boolean,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: Player? = null
    /** 是否已有画面。 */
    private var hasRenderableFrame = false
    private var lastLiveSeekMs = 0L

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            markRenderableFrame()
            refreshChrome()
            tickProgress()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncRenderableFromPlayer()
            refreshChrome()
            tickProgress()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) markRenderableFrame()
            refreshChrome()
            if (isPlaying) scheduleProgress()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            refreshChrome()
        }

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                syncRenderableFromPlayer()
                refreshChrome()
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                events.contains(Player.EVENT_POSITION_DISCONTINUITY)
            ) {
                tickProgress()
            }
        }
    }

    private val scrubListener = object : ZLVideoReelProgressView.ScrubListener {
        override fun onScrubStart(fraction: Float) {
            showScrubTime(fraction)
        }

        override fun onScrubMove(fraction: Float) {
            showScrubTime(fraction)
            seekToFraction(fraction, throttle = true)
        }

        override fun onScrubEnd(fraction: Float) {
            hideScrubTime()
            seekToFraction(fraction, throttle = false)
            scheduleProgress()
        }
    }

    private val progressTick = object : Runnable {
        override fun run() {
            if (activeChrome !== this@ZLVideoReelPlaybackChrome) return
            tickProgress()
            if (player != null) {
                mainHandler.postDelayed(this, 100L)
            }
        }
    }

    /** 绑定播放器。 */
    fun attach() {
        activeChrome?.releaseOwnership(resetProgress = false)
        activeChrome = this

        val p = playerView.player ?: return
        player?.removeListener(listener)
        player = p
        lastLiveSeekMs = 0L
        // 恢复画面状态。
        syncRenderableFromPlayer()
        if (showProgressBar) {
            progress.visibility = View.VISIBLE
            progress.setSeekEnabled(true)
            progress.setScrubListener(scrubListener)
        } else {
            progress.setSeekEnabled(false)
            progress.setScrubListener(null)
        }
        p.addListener(listener)
        refreshChrome()
        scheduleProgress()
        tickProgress()
    }

    /** 解绑播放控件。 */
    fun detach() {
        releaseOwnership(resetProgress = activeChrome === this)
    }

    private fun releaseOwnership(resetProgress: Boolean) {
        mainHandler.removeCallbacks(progressTick)
        player?.removeListener(listener)
        player = null
        loading.visibility = View.GONE
        playIcon.visibility = View.GONE
        if (activeChrome === this) {
            activeChrome = null
            progress.setScrubListener(null)
            hideScrubTime()
            if (resetProgress && showProgressBar) {
                progress.reset()
            }
        }
    }

    private fun markRenderableFrame() {
        hasRenderableFrame = true
        poster?.visibility = View.GONE
    }

    /** 判断是否已有画面。 */
    private fun syncRenderableFromPlayer() {
        val p = player ?: return
        val state = p.playbackState
        if (state == Player.STATE_READY || state == Player.STATE_ENDED) {
            markRenderableFrame()
            return
        }
        val size = p.videoSize
        if (size.width > 0 && size.height > 0 && state != Player.STATE_IDLE) {
            markRenderableFrame()
        }
    }

    private fun showScrubTime(fraction: Float) {
        val label = scrubTimeLabel ?: return
        val duration = resolvedDuration(player ?: return)
        if (duration <= 0L) {
            hideScrubTime()
            return
        }
        val position = (duration * fraction.coerceIn(0f, 1f)).toLong()
        label.text = "${formatClock(position, padMinute = true)}/${formatClock(duration, padMinute = false)}"
        label.visibility = View.VISIBLE
    }

    private fun hideScrubTime() {
        scrubTimeLabel?.visibility = View.GONE
    }

    private fun formatClock(ms: Long, padMinute: Boolean): String {
        val totalSec = (ms / 1000L).toInt().coerceAtLeast(0)
        val m = totalSec / 60
        val s = totalSec % 60
        return if (padMinute) "%02d:%02d".format(m, s) else "%d:%02d".format(m, s)
    }

    private fun refreshChrome() {
        val p = player
        if (p == null) {
            loading.visibility = View.GONE
            playIcon.visibility = View.GONE
            return
        }
        // 缓冲状态。
        val buffering = p.playWhenReady && p.playbackState == Player.STATE_BUFFERING
        if (showLoading && buffering) {
            loading.visibility = View.VISIBLE
            playIcon.visibility = View.GONE
            return
        }
        loading.visibility = View.GONE
        val paused = !p.playWhenReady
        playIcon.visibility =
            if (paused && hasRenderableFrame) View.VISIBLE else View.GONE
    }

    private fun scheduleProgress() {
        mainHandler.removeCallbacks(progressTick)
        if (!showProgressBar) return
        mainHandler.post(progressTick)
    }

    private fun tickProgress() {
        if (!showProgressBar || activeChrome !== this || progress.isScrubbing) return
        val p = player ?: return
        val duration = resolvedDuration(p)
        if (duration <= 0L) return
        val d = duration.toFloat()
        progress.setProgress(
            played = p.currentPosition.coerceIn(0L, duration) / d,
            buffered = p.bufferedPosition.coerceIn(0L, duration) / d,
        )
    }

    private fun seekToFraction(fraction: Float, throttle: Boolean) {
        val p = player ?: return
        val duration = resolvedDuration(p)
        if (duration <= 0L) return
        if (throttle) {
            val now = SystemClock.uptimeMillis()
            if (now - lastLiveSeekMs < 80L) return
            lastLiveSeekMs = now
        }
        val clamped = fraction.coerceIn(0f, 1f)
        val target = (duration * clamped).toLong().coerceIn(0L, duration)
        p.seekTo(target)
        if (!throttle) {
            progress.setProgress(
                played = clamped,
                buffered = p.bufferedPosition.coerceIn(0L, duration) / duration.toFloat(),
            )
        }
    }

    private fun resolvedDuration(p: Player): Long {
        val d = p.duration
        if (d > 0L) return d
        val content = p.contentDuration
        return if (content > 0L) content else -1L
    }

    companion object {
        @Volatile
        private var activeChrome: ZLVideoReelPlaybackChrome? = null
    }
}
