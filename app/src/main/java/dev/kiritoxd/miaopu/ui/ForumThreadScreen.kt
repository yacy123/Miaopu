package dev.kiritoxd.miaopu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.kiritoxd.miaopu.data.ForumReply
import dev.kiritoxd.miaopu.data.ForumThreadDetail
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ForumThreadScreen(viewModel: MiaopuViewModel, tid: Long, title: String) {
    LaunchedEffect(tid) { viewModel.forum.openThread(tid) }
    val state = viewModel.forum.detailState
    val detail = (state as? LoadState.Ready)?.value
    val listState = rememberLazyListState()
    Scaffold(containerColor = MiuixTheme.colorScheme.surface, topBar = {
        SmallTopAppBar(
            title = detail?.topicName?.takeIf(String::isNotBlank) ?: title.ifBlank { "帖子详情" },
            navigationIcon = {
                TopBarIconButton(onClick = viewModel::goBack) { Icon(MiaopuIcons.ChevronLeft, "返回板块") }
            },
            actions = {
                TopBarIconButton(onClick = viewModel::openForumReadingSettings) {
                    Icon(MiaopuIcons.Settings2, contentDescription = "阅读设置")
                }
            },
        )
    }) { padding ->
        if (detail != null) {
            LaunchedEffect(tid, detail.replies.size, detail.loadedReplyPages, viewModel.forum.replyPaginationError) {
                if (detail.loadedReplyPages >= detail.totalReplyPages || viewModel.forum.replyPaginationError != null) {
                    return@LaunchedEffect
                }
                snapshotFlow {
                    val layout = listState.layoutInfo
                    layout.totalItemsCount > 0 && (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 3
                }.filter { it }.first()
                viewModel.forum.loadMoreReplies(tid)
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
                onRetry = { viewModel.forum.retryThread(tid) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            detail != null -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                state = listState,
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            ) {
                item(key = "post", contentType = "post") { ThreadPostCard(detail, viewModel) }
                if (detail.hotReplies.isNotEmpty()) {
                    item(key = "hot-heading", contentType = "heading") { SectionHeading("热门回复") }
                    itemsIndexed(
                        items = detail.hotReplies,
                        key = { _, reply -> "hot-${reply.pid}" },
                        contentType = { _, _ -> "reply" },
                    ) { _, reply -> ForumReplyCard(reply, viewModel) }
                }
                item(key = "all-heading", contentType = "heading") { SectionHeading("全部回复 ${detail.replyCount}") }
                if (detail.replies.isEmpty()) {
                    item(key = "empty", contentType = "notice") {
                        Text(
                            "还没有回复",
                            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                itemsIndexed(
                    items = detail.replies,
                    key = { _, reply -> "reply-${reply.pid}" },
                    contentType = { _, _ -> "reply" },
                ) { _, reply -> ForumReplyCard(reply, viewModel) }
                item(key = "pagination", contentType = "notice") {
                    when {
                        viewModel.forum.replyPaginationError != null -> TextButton(
                            "重新加载回复",
                            onClick = { viewModel.forum.loadMoreReplies(tid) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        detail.loadedReplyPages < detail.totalReplyPages -> Text(
                            if (viewModel.forum.isLoadingMoreReplies) "正在加载…" else "上滑加载更多",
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
private fun ThreadPostCard(detail: ForumThreadDetail, viewModel: MiaopuViewModel) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(detail.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(detail.authorAvatarUrl, detail.author, 32.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(detail.author, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(detail.publishTime, detail.topicName).filter(String::isNotBlank).joinToString(" · "),
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    LucideIcons.ThumbsUp,
                    contentDescription = "亮了",
                    modifier = Modifier.size(13.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    detail.lightCount.toString(),
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (detail.contentHtml.isNotBlank()) {
                ForumRichContent(detail.contentHtml, viewModel.forumFontSize, viewModel.forumLineSpacing)
            }
        }
    }
}

@Composable
private fun ForumReplyCard(reply: ForumReply, viewModel: MiaopuViewModel) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(reply.avatarUrl, reply.author, 28.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            reply.author,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (reply.isAuthor) {
                            Spacer(Modifier.width(6.dp))
                            TagPill("楼主", contentColor = MiuixTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        listOf(reply.time, if (reply.floor > 0) "${reply.floor}楼" else "").filter(String::isNotBlank).joinToString(" · "),
                        fontSize = 10.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    LucideIcons.ThumbsUp,
                    contentDescription = "亮了",
                    modifier = Modifier.size(13.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(4.dp))
                Text(reply.lights.toString(), fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            if (reply.quoteAuthor != null && reply.quoteHtml != null) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        "回复 ${reply.quoteAuthor}：",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    ForumRichContent(
                        reply.quoteHtml,
                        (viewModel.forumFontSize - 2).coerceAtLeast(12),
                        viewModel.forumLineSpacing,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            ForumRichContent(reply.contentHtml, viewModel.forumFontSize, viewModel.forumLineSpacing)
            if (reply.replyCount > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "共 ${reply.replyCount} 条回复",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun Avatar(url: String?, name: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MiuixTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(url, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(name.take(1), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
        }
    }
}