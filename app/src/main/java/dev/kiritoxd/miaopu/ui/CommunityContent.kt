package dev.kiritoxd.miaopu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.kiritoxd.miaopu.data.ForumCategory
import dev.kiritoxd.miaopu.data.ForumTopic
import dev.kiritoxd.miaopu.data.filterHiddenTopics
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommunityContent(viewModel: MiaopuViewModel, innerPadding: PaddingValues) {
    LaunchedEffect(Unit) { viewModel.forum.ensureCatalog() }
    val bottomPadding = innerPadding.calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = innerPadding.calculateTopPadding()),
    ) {
        PageHeading(
            title = "社区",
            summary = "虎扑步行街与兴趣板块",
            actions = {
                Row {
                    TopBarIconButton(
                        onClick = viewModel::openForumSettings,
                        fill = MiuixTheme.colorScheme.surfaceContainer,
                    ) {
                        Icon(MiaopuIcons.Settings2, contentDescription = "管理板块")
                    }
                    Spacer(Modifier.width(8.dp))
                    TopBarIconButton(
                        onClick = viewModel.forum::refreshCatalog,
                        fill = MiuixTheme.colorScheme.surfaceContainer,
                    ) {
                        Icon(MiaopuIcons.RefreshCw, contentDescription = "刷新板块")
                    }
                }
            },
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (val state = viewModel.forum.catalogState) {
                null, LoadState.Loading -> LoadingPane(
                    "正在加载社区板块",
                    Modifier.fillMaxSize().padding(bottom = bottomPadding),
                )
                is LoadState.Failed -> ErrorPane(
                    message = state.message,
                    retryable = state.retryable,
                    onRetry = viewModel.forum::refreshCatalog,
                    modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
                )
                is LoadState.Ready -> {
                    val visible = state.value.filterHiddenTopics(viewModel.hiddenForumTopics)
                    if (visible.isEmpty()) EmptyPane(
                        "所有板块均已隐藏，点右上角管理按钮选择想看的板块",
                        Modifier.fillMaxSize().padding(bottom = bottomPadding),
                    ) else ForumCatalogList(
                        categories = visible,
                        bottomPadding = bottomPadding,
                        onOpen = viewModel::openForum,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForumCatalogList(
    categories: List<ForumCategory>,
    bottomPadding: Dp,
    onOpen: (ForumTopic) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        categories.forEach { category ->
            item(key = "forum-cate-${category.name}", contentType = "heading") {
                SectionHeading(category.name)
            }
            item(key = "forum-topics-${category.name}", contentType = "card") {
                ForumTopicCard(category.topics, onOpen)
            }
        }
    }
}

@Composable
private fun ForumTopicCard(topics: List<ForumTopic>, onOpen: (ForumTopic) -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(horizontal = 12.dp),
    ) {
        topics.forEachIndexed { index, topic ->
            if (index > 0) Box(
                Modifier.fillMaxWidth().height(0.5.dp)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
            )
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onOpen(topic) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (topic.logoUrl != null) {
                        AsyncImage(topic.logoUrl, contentDescription = null, Modifier.size(34.dp))
                    } else {
                        Text(
                            topic.name.take(1),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        topic.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    topic.memberCount?.let { count ->
                        Text(
                            "$count 关注",
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                Icon(
                    MiaopuIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}