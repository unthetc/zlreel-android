package com.github.zlvideoreel.ui

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView

/** 竖滑吸附布局。 */
internal class ZLVideoReelSnapLayoutManager(
    context: Context,
) : LinearLayoutManager(context, VERTICAL, false) {

    private val snapHelper = PagerSnapHelper()
    private var pageListener: ZLVideoReelPageListener? = null
    private var drift = 0

    private val attachListener = object : RecyclerView.OnChildAttachStateChangeListener {
        override fun onChildViewAttachedToWindow(view: View) {
            // 官方：仅一页贴住时 init
            if (pageListener != null && childCount == 1) {
                pageListener?.onInitComplete()
            }
        }

        override fun onChildViewDetachedFromWindow(view: View) {
            val position = getPosition(view)
            if (position == RecyclerView.NO_POSITION) return
            pageListener?.onPageRelease(isNext = drift >= 0, position = position)
        }
    }

    /** 设置页监听。 */
    fun setPageListener(listener: ZLVideoReelPageListener?) {
        pageListener = listener
    }

    /** 当前吸附页 position。 */
    fun findSnapPosition(): Int {
        val snap = snapHelper.findSnapView(this) ?: return RecyclerView.NO_POSITION
        return getPosition(snap)
    }

    override fun onAttachedToWindow(view: RecyclerView?) {
        super.onAttachedToWindow(view)
        snapHelper.attachToRecyclerView(view)
        view?.addOnChildAttachStateChangeListener(attachListener)
    }

    override fun onDetachedFromWindow(view: RecyclerView?, recycler: RecyclerView.Recycler?) {
        view?.removeOnChildAttachStateChangeListener(attachListener)
        snapHelper.attachToRecyclerView(null)
        pageListener = null
        super.onDetachedFromWindow(view, recycler)
    }

    override fun onScrollStateChanged(state: Int) {
        super.onScrollStateChanged(state)
        if (state != RecyclerView.SCROLL_STATE_IDLE) return
        val snap = snapHelper.findSnapView(this) ?: return
        val position = getPosition(snap)
        if (position == RecyclerView.NO_POSITION) return
        // 以 snap 页为准回调。
        pageListener?.onPageSelected(position, position == itemCount - 1)
    }

    override fun scrollVerticallyBy(
        dy: Int,
        recycler: RecyclerView.Recycler?,
        state: RecyclerView.State?,
    ): Int {
        drift = dy
        return super.scrollVerticallyBy(dy, recycler, state)
    }
}
