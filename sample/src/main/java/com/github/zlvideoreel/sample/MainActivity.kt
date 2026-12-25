package com.github.zlvideoreel.sample

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.github.zlvideoreel.ZLVideoReel
import com.github.zlvideoreel.ZLVideoReelCallbacks
import com.github.zlvideoreel.config.ZLVideoReelConfiguration
import com.github.zlvideoreel.model.ZLVideoReelItem
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sample 竖滑入口。 */
class MainActivity : AppCompatActivity() {

    private var nextPageUrl: String? = null
    private var loadingMore = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<MaterialButton>(R.id.btn_open).setOnClickListener { openKaiyanReel() }
    }

    /** 打开竖滑示例。 */
    private fun openKaiyanReel() {
        val btn = findViewById<MaterialButton>(R.id.btn_open)
        btn.isEnabled = false
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { KaiyanDemoFeed.loadInitial() }
            }
            btn.isEnabled = true
            result.onSuccess { (items, next) ->
                if (items.isEmpty()) {
                    toast(getString(R.string.kaiyan_empty))
                    return@onSuccess
                }
                nextPageUrl = next
                openReel(items)
            }.onFailure {
                toast(getString(R.string.kaiyan_failed, it.message ?: "error"))
            }
        }
    }

    /** 打开组件竖滑。 */
    private fun openReel(items: List<ZLVideoReelItem>) {
        ZLVideoReel.open(
            activity = this,
            items = items,
            startIndex = 0,
            config = ZLVideoReelConfiguration.default(),
            callbacks = object : ZLVideoReelCallbacks {
                override fun onLoadMore(requestId: String) {
                    appendMore(requestId)
                }

                override fun onLikeClick(host: android.app.Activity, item: ZLVideoReelItem) {
                    toast(getString(R.string.like_toast, item.id))
                }

                override fun onCommentClick(host: android.app.Activity, item: ZLVideoReelItem) {
                    toast(getString(R.string.comment_toast, item.id))
                }

                override fun onShareClick(host: android.app.Activity, item: ZLVideoReelItem) {
                    toast(getString(R.string.share_toast, item.id))
                }
            },
        )
    }

    /** 续页追加开眼数据。 */
    private fun appendMore(requestId: String) {
        if (loadingMore) return
        loadingMore = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { KaiyanDemoFeed.loadMore(nextPageUrl) }
            }
            loadingMore = false
            result.onSuccess { (more, next) ->
                nextPageUrl = next
                if (more.isNotEmpty()) {
                    ZLVideoReel.append(requestId, more)
                }
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
