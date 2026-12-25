package com.github.zlvideoreel.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.RecyclerView
import com.github.zlvideoreel.R
import com.github.zlvideoreel.player.ZLVideoPlayerPool
import com.github.zlvideoreel.session.ZLVideoReelSession
import com.github.zlvideoreel.session.ZLVideoReelSessionStore

/** 全屏竖滑页。 */
class ZLVideoReelActivity : AppCompatActivity(), ZLVideoReelPageListener {

    private var requestId: String = ""
    private var session: ZLVideoReelSession? = null
    private var pool: ZLVideoPlayerPool? = null
    private var adapter: ZLVideoReelPagerAdapter? = null
    private var listView: RecyclerView? = null
    private var layoutManager: ZLVideoReelSnapLayoutManager? = null
    private var currentPosition: Int = -1
    private var loadMoreSentForSize: Int = -1
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveWindow()
        setContentView(R.layout.zl_video_reel_activity)

        requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        val session = ZLVideoReelSessionStore.get(requestId)
        if (session == null || session.items.isEmpty()) {
            finish()
            return
        }
        this.session = session

        val closeBtn = findViewById<ImageButton>(R.id.zl_reel_close)
        val progress = findViewById<ZLVideoReelProgressView>(R.id.zl_reel_progress)
        val scrubTime = findViewById<TextView>(R.id.zl_reel_scrub_time)
        progress.visibility =
            if (session.config.ui.showProgressBar) View.VISIBLE else View.GONE
        scrubTime.visibility = View.GONE

        ViewCompat.setOnApplyWindowInsetsListener(closeBtn) { v, insets ->
            val bars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
            val lp = v.layoutParams as ViewGroup.MarginLayoutParams
            lp.topMargin = bars.top + 8.dp
            v.layoutParams = lp
            insets
        }

        val config = session.config
        val pool = ZLVideoPlayerPool(
            context = this,
            maxSize = config.playerPoolSize.coerceAtLeast(3),
            loopCurrent = config.loopCurrent,
        )
        this.pool = pool

        val adapter = ZLVideoReelPagerAdapter(
            config = config,
            pool = pool,
            progressView = progress,
            scrubTimeLabel = scrubTime,
            onTogglePlay = { item -> pool.togglePlayPause(item.id) },
            onPublisher = { item -> session.callbacks.onPublisherClick(this, item) },
            onLike = { item -> session.callbacks.onLikeClick(this, item) },
            onComment = { item -> session.callbacks.onCommentClick(this, item) },
            onShare = { item -> session.callbacks.onShareClick(this, item) },
        )
        this.adapter = adapter
        adapter.submitList(session.items.toList())

        val layoutManager = ZLVideoReelSnapLayoutManager(this)
        layoutManager.setPageListener(this)
        this.layoutManager = layoutManager

        val list = findViewById<RecyclerView>(R.id.zl_reel_list)
        listView = list
        list.setHasFixedSize(true)
        list.itemAnimator = null
        list.layoutManager = layoutManager
        list.adapter = adapter
        adapter.bindRecyclerView(list)

        // 接收底部 inset。
        ViewCompat.setOnApplyWindowInsetsListener(progress) { v, insets ->
            val nav = resolveBottomSystemInset(insets)
            val progressLp = v.layoutParams as ViewGroup.MarginLayoutParams
            progressLp.bottomMargin = PROGRESS_ABOVE_NAV_DP.dp + nav
            v.layoutParams = progressLp
            val tipLp = scrubTime.layoutParams as ViewGroup.MarginLayoutParams
            tipLp.bottomMargin = SCRUB_TIP_ABOVE_NAV_DP.dp + nav
            scrubTime.layoutParams = tipLp
            adapter.applyBottomSystemInset(nav)
            insets
        }
        ViewCompat.requestApplyInsets(progress)

        val start = session.startIndex.coerceIn(0, adapter.itemCountOrZero() - 1)
        list.scrollToPosition(start)

        session.onListSizeChanged = {
            val old = adapter.itemCountOrZero()
            adapter.submitList(session.items.toList())
            if (session.items.size > old) {
                loadMoreSentForSize = -1
            }
        }
        session.onItemPatched = { index, item ->
            adapter.patchItem(index, item)
        }

        closeBtn.setOnClickListener { closeReel() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = closeReel()
            },
        )
    }

    override fun onInitComplete() {
        playPosition(layoutManager?.findSnapPosition()?.takeIf { it >= 0 } ?: 0)
    }

    override fun onPageRelease(isNext: Boolean, position: Int) {
        adapter?.releasePlayingIfMatch(position, currentPosition)
    }

    override fun onPageSelected(position: Int, isBottom: Boolean) {
        if (currentPosition == position) return
        // 先记下目标页。
        val previous = currentPosition
        currentPosition = position
        if (previous >= 0) {
            adapter?.releasePlayingIfMatch(previous, previous)
        }
        playPosition(position)
        val session = session ?: return
        adapter?.itemAt(position)?.let { session.callbacks.onPageChanged(position, it) }
        maybeLoadMore(position, session, session.config.loadMoreThreshold)
    }

    override fun onPause() {
        super.onPause()
        // 半屏评论等叠层。
        if (session?.holdPlayback != true) {
            pool?.pauseAll()
        }
    }

    override fun onResume() {
        super.onResume()
        val session = session ?: return
        session.holdPlayback = false
        if (session.config.autoPlay && currentPosition >= 0) {
            listView?.post { playPosition(currentPosition) }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        session?.onListSizeChanged = null
        session?.onItemPatched = null
        pool?.releaseAll()
        pool = null
        if (isFinishing) {
            // 确保关闭会话。
            session?.callbacks?.onClose()
            ZLVideoReelSessionStore.remove(requestId)
        }
        super.onDestroy()
    }

    /** 播放指定页。 */
    private fun playPosition(position: Int, attempt: Int = 0) {
        val session = session ?: return
        if (!session.config.autoPlay) return
        val ok = adapter?.autoPlayAt(position) == true
        if (ok) {
            currentPosition = position
            return
        }
        if (attempt < 20) {
            mainHandler.postDelayed({ playPosition(position, attempt + 1) }, 32L)
        }
    }

    private fun closeReel() {
        finish()
    }

    private fun maybeLoadMore(position: Int, session: ZLVideoReelSession, threshold: Int) {
        val size = session.items.size
        if (size <= 0) return
        if (position < size - threshold) return
        if (loadMoreSentForSize == size) return
        loadMoreSentForSize = size
        session.callbacks.onLoadMore(requestId)
    }

    /** 边到边沉浸。 */
    private fun applyImmersiveWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    /** 底系统避让高度。 */
    private fun resolveBottomSystemInset(insets: WindowInsetsCompat): Int {
        val bars = insets.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout(),
        ).bottom
        val tappable = insets.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.tappableElement(),
        ).bottom
        return maxOf(bars, tappable)
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_REQUEST_ID = "zl_video_reel_request_id"

        /** 进度条底边距导航栏（dp）。 */
        private const val PROGRESS_ABOVE_NAV_DP = 8

        /** 时间提示底边距。 */
        private const val SCRUB_TIP_ABOVE_NAV_DP = 44

        /** 构造打开 Intent。 */
        fun createIntent(context: Context, requestId: String): Intent {
            return Intent(context, ZLVideoReelActivity::class.java)
                .putExtra(EXTRA_REQUEST_ID, requestId)
        }
    }
}
