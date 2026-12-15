package dev.kiritoxd.miaopu.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.kiritoxd.miaopu.data.ForumCategory
import dev.kiritoxd.miaopu.data.ForumThreadDetail
import dev.kiritoxd.miaopu.data.ForumThreadPage
import dev.kiritoxd.miaopu.data.HupuForumAdapter
import dev.kiritoxd.miaopu.data.mergeForumReplies
import dev.kiritoxd.miaopu.data.mergeForumThreads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Owns the community catalog and the active topic's thread list, mirroring the comment feed lifecycle. */
internal class ForumController(
    private val scope: CoroutineScope,
    private val adapter: HupuForumAdapter,
) {
    var catalogState: LoadState<List<ForumCategory>>? by mutableStateOf(null)
        private set
    var threadState: LoadState<ForumThreadPage>? by mutableStateOf(null)
        private set
    var isLoadingMore: Boolean by mutableStateOf(false)
        private set
    var paginationError: String? by mutableStateOf(null)
        private set

    private var catalogJob: Job? = null
    private var threadJob: Job? = null
    private var moreJob: Job? = null
    private var activeTopicId: Long? = null

    fun ensureCatalog() {
        if (catalogState == null && catalogJob?.isActive != true) refreshCatalog()
    }

    fun refreshCatalog() {
        catalogJob?.cancel()
        catalogState = LoadState.Loading
        catalogJob = scope.launch {
            val result = adapter.categories()
            catalogState = result.data?.let(LoadState<List<ForumCategory>>::Ready)
                ?: LoadState.Failed(result.error?.message ?: "加载板块失败", result.error?.retryable == true)
        }
    }

    fun open(topicId: Long) {
        if (activeTopicId == topicId && threadState != null) return
        activeTopicId = topicId
        threadJob?.cancel()
        moreJob?.cancel()
        isLoadingMore = false
        paginationError = null
        threadState = LoadState.Loading
        threadJob = scope.launch {
            val result = adapter.threads(topicId)
            if (activeTopicId != topicId) return@launch
            threadState = result.data?.let(LoadState<ForumThreadPage>::Ready)
                ?: LoadState.Failed(result.error?.message ?: "加载帖子失败", result.error?.retryable == true)
        }
    }

    fun retry(topicId: Long) {
        activeTopicId = null
        open(topicId)
    }

    fun loadMore(topicId: Long) {
        if (isLoadingMore || activeTopicId != topicId) return
        val current = (threadState as? LoadState.Ready)?.value ?: return
        val cursor = current.nextCursor ?: return
        isLoadingMore = true
        paginationError = null
        moreJob?.cancel()
        moreJob = scope.launch {
            try {
                val result = adapter.threads(topicId, cursor)
                if (activeTopicId != topicId) return@launch
                val next = result.data
                if (next == null) {
                    paginationError = result.error?.message ?: "加载更多帖子失败"
                } else {
                    val merged = mergeForumThreads(current.threads, next.threads)
                    threadState = LoadState.Ready(
                        next.copy(
                            threads = merged,
                            // 游标停滞或整页重复时终止翻页，避免“上滑没反应”。
                            nextCursor = next.nextCursor
                                ?.takeIf { it != cursor && merged.size > current.threads.size },
                        ),
                    )
                }
            } finally {
                if (activeTopicId == topicId) isLoadingMore = false
            }
        }
    }

    var detailState: LoadState<ForumThreadDetail>? by mutableStateOf(null)
        private set
    var isLoadingMoreReplies: Boolean by mutableStateOf(false)
        private set
    var replyPaginationError: String? by mutableStateOf(null)
        private set
    private var detailJob: Job? = null
    private var moreRepliesJob: Job? = null
    private var activeTid: Long? = null

    fun openThread(tid: Long) {
        if (activeTid == tid && detailState != null) return
        activeTid = tid
        detailJob?.cancel()
        moreRepliesJob?.cancel()
        isLoadingMoreReplies = false
        replyPaginationError = null
        detailState = LoadState.Loading
        detailJob = scope.launch {
            val result = adapter.threadDetail(tid)
            if (activeTid != tid) return@launch
            detailState = result.data?.let(LoadState<ForumThreadDetail>::Ready)
                ?: LoadState.Failed(result.error?.message ?: "加载帖子失败", result.error?.retryable == true)
        }
    }

    fun retryThread(tid: Long) {
        activeTid = null
        openThread(tid)
    }

    fun loadMoreReplies(tid: Long) {
        if (isLoadingMoreReplies || activeTid != tid) return
        val current = (detailState as? LoadState.Ready)?.value ?: return
        if (current.loadedReplyPages >= current.totalReplyPages) return
        isLoadingMoreReplies = true
        replyPaginationError = null
        moreRepliesJob?.cancel()
        moreRepliesJob = scope.launch {
            try {
                val nextPage = current.loadedReplyPages + 1
                val result = adapter.threadDetail(tid, nextPage)
                if (activeTid != tid) return@launch
                val next = result.data
                if (next == null) {
                    replyPaginationError = result.error?.message ?: "加载更多回复失败"
                } else {
                    detailState = LoadState.Ready(
                        current.copy(
                            replies = mergeForumReplies(current.replies, next.replies),
                            loadedReplyPages = nextPage,
                            totalReplyPages = maxOf(current.totalReplyPages, next.totalReplyPages),
                        ),
                    )
                }
            } finally {
                if (activeTid == tid) isLoadingMoreReplies = false
            }
        }
    }

    fun closeThread() {
        activeTid = null
        detailJob?.cancel()
        moreRepliesJob?.cancel()
        isLoadingMoreReplies = false
        replyPaginationError = null
    }

    fun closeThreads() {
        activeTopicId = null
        threadJob?.cancel()
        moreJob?.cancel()
        // Keep the last page visible during the pop transition, like the comment feed.
        isLoadingMore = false
        paginationError = null
    }
}