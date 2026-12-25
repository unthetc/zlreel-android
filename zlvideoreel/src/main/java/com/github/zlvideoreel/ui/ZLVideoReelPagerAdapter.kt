package com.github.zlvideoreel.ui

import android.graphics.Color
import android.graphics.Outline
import android.graphics.PorterDuff
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.updatePadding
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.github.zlvideoreel.R
import com.github.zlvideoreel.config.ZLVideoReelConfiguration
import com.github.zlvideoreel.config.ZLVideoReelUIConfiguration
import com.github.zlvideoreel.model.ZLVideoReelItem
import com.github.zlvideoreel.player.ZLVideoPlayerPool

/** 竖滑列表适配器。 */
internal class ZLVideoReelPagerAdapter(
    private val config: ZLVideoReelConfiguration,
    private val pool: ZLVideoPlayerPool,
    /** Activity 层进度条。 */
    private val progressView: ZLVideoReelProgressView,
    /** 拖动时短暂显示的时间提示。 */
    private val scrubTimeLabel: TextView?,
    private val onTogglePlay: (ZLVideoReelItem) -> Unit,
    private val onPublisher: (ZLVideoReelItem) -> Unit,
    private val onLike: (ZLVideoReelItem) -> Unit,
    private val onComment: (ZLVideoReelItem) -> Unit,
    private val onShare: (ZLVideoReelItem) -> Unit,
) : RecyclerView.Adapter<ZLVideoReelPagerAdapter.PageVH>() {

    private val items = mutableListOf<ZLVideoReelItem>()
    private var listView: RecyclerView? = null
    /** 底系统栏 inset（px）。 */
    private var bottomSystemInsetPx: Int = 0

    /** 绑定列表。 */
    fun bindRecyclerView(recyclerView: RecyclerView) {
        listView = recyclerView
    }

    /** 分发底部 inset。 */
    fun applyBottomSystemInset(insetPx: Int) {
        val px = insetPx.coerceAtLeast(0)
        if (bottomSystemInsetPx == px) return
        bottomSystemInsetPx = px
        val list = listView ?: return
        for (i in 0 until list.childCount) {
            val vh = list.getChildViewHolder(list.getChildAt(i)) as? PageVH ?: continue
            vh.applyBottomChromeInset(px)
        }
    }

    /** 全量替换（续页等）。 */
    fun submitList(list: List<ZLVideoReelItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    /** 刷新互动数字。 */
    fun patchItem(index: Int, item: ZLVideoReelItem) {
        if (index !in items.indices) return
        if (items[index].id != item.id) return
        items[index] = item
        notifyItemChanged(index, PAYLOAD_ACTIONS)
    }

    /** 条数。 */
    fun itemCountOrZero(): Int = items.size

    /** 取条目。 */
    fun itemAt(index: Int): ZLVideoReelItem? = items.getOrNull(index)

    /** 播放可见页。 */
    fun autoPlayAt(position: Int): Boolean {
        if (position < 0 || position >= items.size) return false
        val list = listView ?: return false
        val item = items[position]
        val vh = list.findViewHolderForAdapterPosition(position) as? PageVH ?: return false
        val playerView = vh.playerView

        items.getOrNull(position + 1)?.let { pool.prepare(it.id, it.videoUrl) }
        items.getOrNull(position - 1)?.let { pool.prepare(it.id, it.videoUrl) }
        pool.prepare(item.id, item.videoUrl)
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        pool.attachAndPlay(item.id, playerView)
        vh.attachPlaybackChrome(config.ui, progressView, scrubTimeLabel)
        return true
    }

    /** 当前页被划走时释放。 */
    fun releasePlayingIfMatch(position: Int, currentPosition: Int) {
        if (position != currentPosition) return
        val item = items.getOrNull(position) ?: return
        pool.pauseKey(item.id)
        val list = listView ?: return
        val vh = list.findViewHolderForAdapterPosition(position) as? PageVH
        vh?.detachPlaybackChrome()
        vh?.let { pool.detachView(item.id, it.playerView) }
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageVH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.zl_video_reel_page, parent, false)
        view.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        return PageVH(view)
    }

    override fun onBindViewHolder(holder: PageVH, position: Int) {
        holder.bind(items[position], config, onTogglePlay, onPublisher, onLike, onComment, onShare)
        holder.applyBottomChromeInset(bottomSystemInsetPx)
    }

    override fun onBindViewHolder(holder: PageVH, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_ACTIONS)) {
            holder.bindActions(items[position], config.ui.themeColorArgb)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    override fun onViewRecycled(holder: PageVH) {
        holder.onRecycle(pool)
        super.onViewRecycled(holder)
    }

    /** 单页。 */
    class PageVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val playerView: PlayerView = itemView.findViewById(R.id.zl_reel_player)
        private val poster: ImageView = itemView.findViewById(R.id.zl_reel_poster)
        private val playIcon: ImageView = itemView.findViewById(R.id.zl_reel_play_icon)
        private val loading: ProgressBar = itemView.findViewById(R.id.zl_reel_loading)
        private val captionBlock: LinearLayout = itemView.findViewById(R.id.zl_reel_caption_block)
        private val author: TextView = itemView.findViewById(R.id.zl_reel_author)
        private val caption: TextView = itemView.findViewById(R.id.zl_reel_caption)
        private val actionColumn: LinearLayout = itemView.findViewById(R.id.zl_reel_action_column)
        private val publisherBtn: ImageView = itemView.findViewById(R.id.zl_reel_publisher)
        private val likeBtn: ImageView = itemView.findViewById(R.id.zl_reel_like)
        private val likeCount: TextView = itemView.findViewById(R.id.zl_reel_like_count)
        private val commentBtn: ImageView = itemView.findViewById(R.id.zl_reel_comment)
        private val commentCount: TextView = itemView.findViewById(R.id.zl_reel_comment_count)
        private val shareBtn: ImageView = itemView.findViewById(R.id.zl_reel_share)
        private val shareCount: TextView = itemView.findViewById(R.id.zl_reel_share_count)

        private var bound: ZLVideoReelItem? = null
        private var playbackChrome: ZLVideoReelPlaybackChrome? = null

        init {
            // 头像靠 Coil CircleCrop。
            publisherBtn.clipToOutline = true
            publisherBtn.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setOval(0, 0, v.width.coerceAtLeast(1), v.height.coerceAtLeast(1))
                }
            }
            // 图标软阴影。
            enableSoftDropShadow(likeBtn)
            enableSoftDropShadow(commentBtn)
            enableSoftDropShadow(shareBtn)
        }

        /** 绑定文案与点击。 */
        fun bind(
            item: ZLVideoReelItem,
            config: ZLVideoReelConfiguration,
            onTogglePlay: (ZLVideoReelItem) -> Unit,
            onPublisher: (ZLVideoReelItem) -> Unit,
            onLike: (ZLVideoReelItem) -> Unit,
            onComment: (ZLVideoReelItem) -> Unit,
            onShare: (ZLVideoReelItem) -> Unit,
        ) {
            bound = item
            detachPlaybackChrome()
            captionBlock.visibility = if (config.ui.showCaption) View.VISIBLE else View.GONE
            actionColumn.visibility = if (config.ui.showActionColumn) View.VISIBLE else View.GONE
            loading.visibility = View.GONE
            playIcon.visibility = View.GONE
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT

            author.text = item.authorName.orEmpty()
            author.visibility = if (item.authorName.isNullOrBlank()) View.GONE else View.VISIBLE
            caption.text = item.caption.orEmpty()
            caption.visibility = if (item.caption.isNullOrBlank()) View.GONE else View.VISIBLE

            bindActions(item, config.ui.themeColorArgb)

            poster.visibility = View.VISIBLE
            val posterUrl = item.posterUrl
            if (!posterUrl.isNullOrBlank()) {
                poster.load(posterUrl) { crossfade(false) }
            } else {
                poster.setImageDrawable(null)
            }

            // 点赞后条目变化。
            itemView.setOnClickListener { bound?.let(onTogglePlay) }
            publisherBtn.setOnClickListener { bound?.let(onPublisher) }
            likeBtn.setOnClickListener {
                ZLLikeBounce.play(likeBtn)
                bound?.let(onLike)
            }
            commentBtn.setOnClickListener { bound?.let(onComment) }
            shareBtn.setOnClickListener { bound?.let(onShare) }
        }

        /** 底栏 chrome 垫高。 */
        fun applyBottomChromeInset(navInsetPx: Int) {
            val density = itemView.resources.displayMetrics.density
            val captionPad = (CAPTION_ABOVE_NAV_DP * density).toInt() + navInsetPx
            val actionPad = (ACTION_ABOVE_NAV_DP * density).toInt() + navInsetPx
            captionBlock.updatePadding(bottom = captionPad)
            actionColumn.updatePadding(bottom = actionPad)
        }

        /** 更新互动状态。 */
        fun bindActions(item: ZLVideoReelItem, themeColorArgb: Int) {
            bound = item
            val avatar = item.publisherAvatarUrl?.trim().orEmpty()
            if (avatar.isNotEmpty()) {
                publisherBtn.visibility = View.VISIBLE
                publisherBtn.load(avatar) {
                    crossfade(false)
                    transformations(CircleCropTransformation())
                }
            } else {
                publisherBtn.visibility = View.GONE
                publisherBtn.setImageDrawable(null)
            }
            bindCount(likeCount, item.likeCount)
            bindCount(commentCount, item.commentCount)
            bindCount(shareCount, item.shareCount)
            likeBtn.setColorFilter(
                if (item.liked) themeColorArgb else Color.WHITE,
                PorterDuff.Mode.SRC_IN,
            )
            commentBtn.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            shareBtn.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }

        /** 开播后绑 chrome。 */
        fun attachPlaybackChrome(
            ui: ZLVideoReelUIConfiguration,
            progress: ZLVideoReelProgressView,
            scrubTime: TextView?,
        ) {
            val existing = playbackChrome
            if (existing != null) {
                existing.attach()
                return
            }
            playbackChrome = ZLVideoReelPlaybackChrome(
                playerView = playerView,
                loading = loading,
                poster = poster,
                progress = progress,
                playIcon = playIcon,
                scrubTimeLabel = scrubTime,
                showLoading = ui.showLoading,
                showProgressBar = ui.showProgressBar,
            ).also { it.attach() }
        }

        /** 停轮询。 */
        fun detachPlaybackChrome() {
            playbackChrome?.detach()
            playbackChrome = null
        }

        /** 回收时拆播放器。 */
        fun onRecycle(pool: ZLVideoPlayerPool) {
            detachPlaybackChrome()
            val item = bound
            if (item != null) {
                pool.detachView(item.id, playerView)
            }
            bound = null
        }

        private fun bindCount(view: TextView, count: Int?) {
            if (count == null) {
                view.visibility = View.GONE
            } else {
                view.visibility = View.VISIBLE
                view.text = count.toString()
            }
        }

        /** 图标软阴影。 */
        private fun enableSoftDropShadow(view: ImageView) {
            val density = view.resources.displayMetrics.density
            view.elevation = 3.5f * density
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    val inset = (v.width * 0.1f).toInt().coerceAtLeast(1)
                    outline.setOval(inset, inset, v.width - inset, v.height - inset)
                }
            }
            view.clipToOutline = false
        }
    }

    companion object {
        /** 仅刷新赞/评/转。 */
        const val PAYLOAD_ACTIONS = "actions"

        /** 说明相对导航栏的额外底垫（dp）。 */
        private const val CAPTION_ABOVE_NAV_DP = 40

        /** 侧栏相对导航栏的额外底垫（dp）。 */
        private const val ACTION_ABOVE_NAV_DP = 100
    }
}
