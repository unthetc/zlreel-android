package com.github.zlvideoreel.model

import java.io.Serializable

/** 竖滑条目。 */
data class ZLVideoReelItem(
    /** 稳定业务 id（分页去重）。 */
    val id: String,
    /** 播放地址。 */
    val videoUrl: String,
    /** 封面图。 */
    val posterUrl: String? = null,
    /** 作者名。 */
    val authorName: String? = null,
    /** 发布者头像。 */
    val publisherAvatarUrl: String? = null,
    /** 文案。 */
    val caption: String? = null,
    /** 是否已赞（展示用）。 */
    val liked: Boolean = false,
    /** 赞数。 */
    val likeCount: Int? = null,
    /** 评论数。 */
    val commentCount: Int? = null,
    /** 转发数。 */
    val shareCount: Int? = null,
) : Serializable {

    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(videoUrl.isNotBlank()) { "videoUrl must not be blank" }
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}
