package dev.kiritoxd.miaopu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kiritoxd.miaopu.data.ForumThread
import dev.kiritoxd.miaopu.data.ForumThreadPage
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun ForumScreen(viewModel: MiaopuViewModel, topicId: Long, topicName: String) {
    LaunchedEffect(topicId) { viewModel.forum.open(topicId) }
    val state = viewModel.forum.threadState
    val page = (state as? LoadState.Ready)?.value
    val listState = rememberLazyListState()
    Scaffold(containerColor = MiuixTheme.colorScheme.surface, topBar = {
        SmallTopAppBar(
            title = page?.topicName?.takeIf(String::isNotBlank) ?: topicName,
            navigationIcon = {
                TopBarIconButton(onClick = viewModel::goBack) { Icon(MiaopuIcons.ChevronLeft, "返回社区") }
            },
        )
    }) { padding ->
        if (page != null) {
            LaunchedEffect(topicId, page.threads.size, page.nextCursor, viewModel.forum.paginationError) {
                if (page.nextCursor == null || viewModel.forum.paginationError != null) return@LaunchedEffect
                snapshotFlow {
                    val layout = listState.layoutInfo
                    layout.totalItemsCount > 0 && (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3
                }.filter { it }.first()
                viewModel.forum.loadMore(topicId)
            }
        }
        when {
            state == null || state is LoadState.Loading -> LoadingPane(
                "正在加载帖子",
                Modifier.fillMaxSize().padding(padding),
            )
            state is LoadState.Failed -> ErrorPane(
                message = state.message,
                retryable = state.retryable,
                onRetry = { viewModel.forum.retry(topicId) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            page != null && page.threads.isEmpty() -> EmptyPane(
                "这个板块暂时没有帖子",
                Modifier.fillMaxSize().padding(padding),
            )
            page != null -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                state = listState,
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            ) {
                itemsIndexed(
                    items = page.threads,
                    key = { _, thread -> "forum-thread-${thread.tid}" },
                    contentType = { _, _ -> "thread" },
                ) { _, thread ->
                    ForumThreadCard(thread) { viewModel.openForumThread(thread) }
                }
                item(key = "pagination", contentType = "notice") {
                    when {
                        viewModel.forum.paginationError != null -> TextButton(
                            "重新加载帖子",
                            onClick = { viewModel.forum.loadMore(topicId) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        page.nextCursor != null -> Text(
                            if (viewModel.forum.isLoadingMore) "正在加载…" else "上滑加载更多",
                            Modifier.padding(16.dp),
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        else -> Text(
                            "已经到底啦",
                            Modifier.padding(16.dp),
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumThreadCard(thread: ForumThread, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics {
                role = Role.Button
                contentDescription = "查看帖子 ${thread.title}"
            },
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        cornerRadius = 16.dp,
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.title,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                )
                if (thread.isVideo) {
                    Spacer(Modifier.width(8.dp))
                    TagPill("视频")
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOf(thread.author, thread.time).filter(String::isNotBlank).joinToString(" · "),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (thread.recommends > 0) {
                    Icon(
                        LucideIcons.ThumbsUp,
                        contentDescription = "推荐",
                        modifier = Modifier.size(13.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        thread.recommends.toString(),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    "${thread.replies} 回复",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}