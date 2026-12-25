package com.github.zlvideoreel.sample

import com.github.zlvideoreel.model.ZLVideoReelItem
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Sample 公开片源。 */
internal object KaiyanDemoFeed {

    private const val FEED = "http://baobab.kaiyanapp.com/api/v2/feed?num=0"
    private const val WEEKLY = "http://baobab.kaiyanapp.com/api/v4/rankList/videos?strategy=weekly"

    /** 加载首屏样片。 */
    fun loadInitial(): Pair<List<ZLVideoReelItem>, String?> {
        runCatching { fetchWeekly() }.getOrNull()?.takeIf { it.first.isNotEmpty() }?.let { return it }
        return fetchFeed(FEED)
    }

    /** 加载下一页样片。 */
    fun loadMore(nextPageUrl: String?): Pair<List<ZLVideoReelItem>, String?> {
        val url = nextPageUrl?.takeIf { it.isNotBlank() } ?: return fetchWeekly()
        return if (url.contains("rankList")) fetchWeekly() else fetchFeed(url)
    }

    private fun fetchWeekly(): Pair<List<ZLVideoReelItem>, String?> {
        val root = getJson(WEEKLY)
        val list = parseItemList(root.optJSONArray("itemList"))
        val next = root.optString("nextPageUrl").takeIf { it.isNotBlank() && it != "null" }
        return list to next
    }

    private fun fetchFeed(url: String): Pair<List<ZLVideoReelItem>, String?> {
        val root = getJson(url)
        val out = ArrayList<ZLVideoReelItem>()
        val issues = root.optJSONArray("issueList") ?: return emptyList<ZLVideoReelItem>() to null
        for (i in 0 until issues.length()) {
            val issue = issues.optJSONObject(i) ?: continue
            out += parseItemList(issue.optJSONArray("itemList"))
        }
        val next = root.optString("nextPageUrl").takeIf { it.isNotBlank() && it != "null" }
        return out to next
    }

    private fun parseItemList(arr: org.json.JSONArray?): List<ZLVideoReelItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<ZLVideoReelItem>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("type") != "video") continue
            val data = item.optJSONObject("data") ?: continue
            val playUrl = data.optString("playUrl").trim()
            if (playUrl.isEmpty()) continue
            val id = data.opt("id")?.toString()?.takeIf { it.isNotBlank() } ?: playUrl
            val cover = data.optJSONObject("cover")
            val poster = cover?.optString("feed")?.takeIf { it.isNotBlank() && it != "null" }
            val author = data.optJSONObject("author")?.optString("name")
                ?.takeIf { it.isNotBlank() && it != "null" }
            val title = data.optString("title").takeIf { it.isNotBlank() && it != "null" }
            val consumption = data.optJSONObject("consumption")
            val likeCount = consumption?.optInt("collectionCount")
            val commentCount = consumption?.optInt("replyCount")
            val shareCount = consumption?.optInt("shareCount")
            out += ZLVideoReelItem(
                id = "kaiyan_$id",
                videoUrl = playUrl,
                posterUrl = poster,
                authorName = author?.let { "@$it" },
                caption = title,
                liked = false,
                likeCount = likeCount,
                commentCount = commentCount,
                shareCount = shareCount,
            )
        }
        return out
    }

    private fun getJson(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ZLVideoReel-Sample/0.1")
        }
        conn.inputStream.use { input ->
            val text = input.bufferedReader().readText()
            return JSONObject(text)
        }
    }
}
