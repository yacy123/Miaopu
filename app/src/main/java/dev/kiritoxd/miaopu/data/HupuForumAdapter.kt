package dev.kiritoxd.miaopu.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

data class ForumTopic(
    val id: Long,
    val name: String,
    val logoUrl: String?,
    val memberCount: String?,
)

data class ForumCategory(
    val name: String,
    val topics: List<ForumTopic>,
)

data class ForumThread(
    val tid: Long,
    val title: String,
    val author: String,
    val replies: Int,
    val recommends: Int,
    val time: String,
    val isVideo: Boolean,
)

data class ForumThreadPage(
    val topicName: String,
    val threads: List<ForumThread>,
    val nextCursor: Long?,
)

data class ForumReply(
    val pid: String,
    val author: String,
    val avatarUrl: String?,
    val contentHtml: String,
    val lights: Int,
    val replyCount: Int,
    val floor: Int,
    val time: String,
    val isAuthor: Boolean,
    val quoteAuthor: String?,
    val quoteHtml: String?,
)

data class ForumThreadDetail(
    val tid: Long,
    val title: String,
    val author: String,
    val authorAvatarUrl: String?,
    val publishTime: String,
    val topicName: String,
    val contentHtml: String,
    val replyCount: Int,
    val lightCount: Int,
    val hotReplies: List<ForumReply>,
    val replies: List<ForumReply>,
    val totalReplyPages: Int,
    val loadedReplyPages: Int,
)

/**
 * Reads the community catalog and thread lists from Hupu's mobile web pages.
 * The pages are server-rendered Next.js documents whose `__NEXT_DATA__` block
 * carries the full JSON payload, so no signed app API is required.
 */
class HupuForumAdapter {
    suspend fun categories(): AdapterResult<List<ForumCategory>> =
        getAndParse(HupuUrls.forumZoneUrl(), "hupu.forum.zone", ::parseForumCategories)

    suspend fun threads(topicId: Long, cursor: Long? = null): AdapterResult<ForumThreadPage> =
        getAndParse(HupuUrls.forumZoneUrl(topicId, cursor), "hupu.forum.threads.$topicId", ::parseForumThreadPage)

    suspend fun threadDetail(tid: Long, page: Int = 1): AdapterResult<ForumThreadDetail> {
        val endpoint = "${HupuUrls.FORUM_BASE}/api/v1/bbs-thread/$tid" + if (page > 1) "?page=$page" else ""
        val request = Request.Builder().url(endpoint)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        val response = try {
            HupuHttpTransport.execute(request, HupuHttpTransport.redirectableClient)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            return AdapterResult.failure("hupu.forum.thread.$tid", AdapterStatus.TRANSIENT_FAILURE, error.message ?: "网络连接失败", true)
        }
        val source = "hupu.forum.thread.$tid"
        val status = response.status
        return when {
            status !in 200..299 ->
                AdapterResult.failure(source, AdapterStatus.TRANSIENT_FAILURE, "虎扑服务暂时不可用", true, status)
            else -> withContext(Dispatchers.Default) {
                runCatching { parseForumThreadDetail(response.body, tid, page) }.fold(
                    onSuccess = { AdapterResult.success(source, it) },
                    onFailure = {
                        AdapterResult.failure(source, AdapterStatus.INVALID_RESPONSE, it.message ?: "帖子数据格式已变化", false, status)
                    },
                )
            }
        }
    }

    private suspend fun <T> getAndParse(
        endpoint: String,
        source: String,
        parser: (String) -> T,
    ): AdapterResult<T> {
        val request = Request.Builder().url(endpoint)
            .header("Accept", "text/html")
            .header("User-Agent", USER_AGENT)
            .build()
        val response = try {
            HupuHttpTransport.execute(request, HupuHttpTransport.redirectableClient)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            return AdapterResult.failure(source, AdapterStatus.TRANSIENT_FAILURE, error.message ?: "网络连接失败", true)
        }
        val status = response.status
        return when {
            status !in 200..299 ->
                AdapterResult.failure(source, AdapterStatus.TRANSIENT_FAILURE, "虎扑服务暂时不可用", true, status)
            else -> withContext(Dispatchers.Default) {
                runCatching { parser(forumNextData(response.body)) }.fold(
                    onSuccess = { AdapterResult.success(source, it) },
                    onFailure = {
                        AdapterResult.failure(
                            source, AdapterStatus.INVALID_RESPONSE,
                            it.message ?: "虎扑页面格式已变化", false, status,
                        )
                    },
                )
            }
        }
    }

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Miaopu/1.0) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36"
    }
}

/** Extracts the embedded Next.js JSON payload from a server-rendered Hupu page. */
internal fun forumNextData(html: String): String {
    val marker = html.indexOf("__NEXT_DATA__")
    check(marker >= 0) { "虎扑页面缺少内嵌数据" }
    val start = html.indexOf('>', marker)
    val end = html.indexOf("</script>", start + 1)
    check(start >= 0 && end > start) { "虎扑页面数据块不完整" }
    return html.substring(start + 1, end)
}

internal fun parseForumCategories(nextData: String): List<ForumCategory> {
    val categories = JSONObject(nextData)
        .getJSONObject("props").getJSONObject("pageProps").getJSONArray("data")
    val result = ArrayList<ForumCategory>(categories.length())
    for (index in 0 until categories.length()) {
        val category = categories.getJSONObject(index)
        val topicArray = category.optJSONArray("topicList") ?: continue
        val topics = ArrayList<ForumTopic>(topicArray.length())
        for (topicIndex in 0 until topicArray.length()) {
            val topic = topicArray.getJSONObject(topicIndex)
            val id = topic.optLong("topicId", 0L)
            val name = topic.optString("topicName").takeIf(String::isNotBlank) ?: continue
            if (id <= 0L) continue
            topics.add(
                ForumTopic(
                    id = id,
                    name = name,
                    logoUrl = HupuUrls.imageUrl(topic.optString("topicLogo").takeIf(String::isNotBlank)),
                    memberCount = topic.optString("count").takeIf(String::isNotBlank),
                ),
            )
        }
        val name = category.optString("name").takeIf(String::isNotBlank) ?: continue
        if (topics.isNotEmpty()) result.add(ForumCategory(name, topics))
    }
    check(result.isNotEmpty()) { "虎扑板块列表为空" }
    return result
}

internal fun parseForumThreadPage(nextData: String): ForumThreadPage {
    val pageProps = JSONObject(nextData).getJSONObject("props").getJSONObject("pageProps")
    val postList = pageProps.getJSONObject("postList")
    val threadArray = postList.getJSONArray("topicThreads")
    val threads = ArrayList<ForumThread>(threadArray.length())
    for (index in 0 until threadArray.length()) {
        val thread = threadArray.getJSONObject(index)
        val tid = thread.optLong("tid", 0L)
        if (tid <= 0L) continue
        threads.add(
            ForumThread(
                tid = tid,
                title = thread.optString("title"),
                author = thread.optString("username"),
                replies = thread.optInt("replies"),
                recommends = thread.optInt("recommendNum"),
                time = thread.optString("time"),
                isVideo = thread.optBoolean("isVideo"),
            ),
        )
    }
    return ForumThreadPage(
        topicName = pageProps.optJSONObject("zoneData")?.optString("name").orEmpty(),
        threads = threads,
        nextCursor = postList.optLong("nextCursor", 0L).takeIf { it > 0L },
    )
}

/** Drops hidden topics and categories left empty, keeping the server's order. */
fun List<ForumCategory>.filterHiddenTopics(hidden: Set<Long>): List<ForumCategory> {
    if (hidden.isEmpty()) return this
    return mapNotNull { category ->
        val visible = category.topics.filterNot { it.id in hidden }
        if (visible.isEmpty()) null else category.copy(topics = visible)
    }
}

/** Cursor pages can repeat threads; keep first occurrence order like the comment feed. */
internal fun mergeForumThreads(existing: List<ForumThread>, incoming: List<ForumThread>): List<ForumThread> {
    if (incoming.isEmpty()) return existing
    val seen = HashSet<Long>((existing.size + incoming.size) * 2)
    val result = ArrayList<ForumThread>(existing.size + incoming.size)
    for (thread in existing) {
        if (seen.add(thread.tid)) result.add(thread)
    }
    for (thread in incoming) {
        if (seen.add(thread.tid)) result.add(thread)
    }
    return result
}

internal fun mergeForumReplies(existing: List<ForumReply>, incoming: List<ForumReply>): List<ForumReply> {
    if (incoming.isEmpty()) return existing
    val seen = HashSet<String>((existing.size + incoming.size) * 2)
    val result = ArrayList<ForumReply>(existing.size + incoming.size)
    for (reply in existing) {
        if (seen.add(reply.pid)) result.add(reply)
    }
    for (reply in incoming) {
        if (seen.add(reply.pid)) result.add(reply)
    }
    return result
}

/** 帖子详情 JSON API：/api/v1/bbs-thread/{tid}?page=N，无需登录与签名。 */
internal fun parseForumThreadDetail(json: String, tid: Long, page: Int): ForumThreadDetail {
    val root = JSONObject(json)
    check(root.optString("status") == "200") { root.optString("msg", "帖子加载失败") }
    val data = root.getJSONObject("data")
    val desc = data.getJSONObject("t_desc")
    val author = data.optJSONObject("t_author")
    val detail = data.optJSONObject("t_detail")
    val replies = ArrayList<ForumReply>()
    data.optJSONArray("r_list")?.let { array ->
        for (index in 0 until array.length()) {
            parseForumReply(array.getJSONObject(index))?.let(replies::add)
        }
    }
    val hotReplies = ArrayList<ForumReply>()
    data.optJSONArray("lr_list")?.let { array ->
        for (index in 0 until array.length()) {
            parseForumReply(array.getJSONObject(index))?.let(hotReplies::add)
        }
    }
    return ForumThreadDetail(
        tid = tid,
        title = desc.optString("title"),
        author = author?.optString("username").orEmpty(),
        authorAvatarUrl = HupuUrls.imageUrl(author?.optString("header")?.takeIf(String::isNotBlank)),
        publishTime = author?.optString("date").orEmpty(),
        topicName = detail?.optJSONObject("f_info")?.optString("name").orEmpty(),
        contentHtml = desc.optString("desc"),
        replyCount = detail?.optInt("replies") ?: replies.size,
        lightCount = detail?.optInt("lights") ?: 0,
        hotReplies = hotReplies,
        replies = replies,
        totalReplyPages = data.optInt("r_total_page", 1).coerceAtLeast(1),
        loadedReplyPages = page,
    )
}

private fun parseForumReply(reply: org.json.JSONObject): ForumReply? {
    val pid = reply.optString("pid").takeIf(String::isNotBlank) ?: return null
    if (reply.optBoolean("isDelete") || reply.optBoolean("isSelfDelete")) return null
    val user = reply.optJSONObject("user")
    val quote = reply.optJSONObject("quote_info")
    return ForumReply(
        pid = pid,
        author = user?.optString("username").orEmpty(),
        avatarUrl = HupuUrls.imageUrl(user?.optString("header")?.takeIf(String::isNotBlank)),
        contentHtml = reply.optString("content"),
        lights = reply.optString("light").toIntOrNull() ?: 0,
        replyCount = reply.optString("replies").toIntOrNull() ?: 0,
        floor = reply.optString("floor").toIntOrNull() ?: 0,
        time = user?.optString("date").orEmpty(),
        isAuthor = reply.optInt("is_lz") == 1,
        quoteAuthor = quote?.optString("username")?.takeIf(String::isNotBlank),
        quoteHtml = quote?.optString("content")?.takeIf(String::isNotBlank),
    )
}