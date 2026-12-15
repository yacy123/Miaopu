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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.kiritoxd.miaopu.data.ForumCategory
import dev.kiritoxd.miaopu.data.ForumTopic
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ForumSettingsScreen(viewModel: MiaopuViewModel) {
    // 0 = 列表，3/4 = 每行网格列数。
    var columns by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(containerColor = MiuixTheme.colorScheme.surface, topBar = {
        SmallTopAppBar(title = "板块管理", navigationIcon = {
            TopBarIconButton(onClick = viewModel::goBack) { Icon(MiaopuIcons.ChevronLeft, "返回社区") }
        })
    }) { padding ->
        when (val state = viewModel.forum.catalogState) {
            null, LoadState.Loading -> LoadingPane(
                "正在加载社区板块",
                Modifier.fillMaxSize().padding(padding),
            )
            is LoadState.Failed -> ErrorPane(
                message = state.message,
                retryable = state.retryable,
                onRetry = viewModel.forum::refreshCatalog,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            is LoadState.Ready -> {
                val hidden = viewModel.hiddenForumTopics
                val toggle: (ForumTopic) -> Unit = viewModel::toggleForumTopic
                if (columns == 0) {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        item(key = "controls") { SettingsControls(viewModel, columns) { columns = it } }
                        state.value.forEach { category ->
                            item(key = "settings-cate-${category.name}", contentType = "heading") {
                                CategoryHeading(category, hidden, viewModel::toggleForumCategory)
                            }
                            item(key = "settings-topics-${category.name}", contentType = "card") {
                                Card(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    cornerRadius = 18.dp,
                                    insideMargin = PaddingValues(horizontal = 12.dp),
                                ) {
                                    category.topics.forEachIndexed { index, topic ->
                                        if (index > 0) Box(
                                            Modifier.fillMaxWidth().height(0.5.dp)
                                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                                        )
                                        ForumSettingsRow(topic, topic.id !in hidden) { toggle(topic) }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "controls", span = { GridItemSpan(maxLineSpan) }) {
                            SettingsControls(viewModel, columns) { columns = it }
                        }
                        state.value.forEach { category ->
                            item(key = "settings-cate-${category.name}", span = { GridItemSpan(maxLineSpan) }) {
                                CategoryHeading(category, hidden, viewModel::toggleForumCategory)
                            }
                            items(category.topics, key = { "settings-grid-${it.id}" }) { topic ->
                                ForumSettingsCell(topic, topic.id !in hidden) { toggle(topic) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsControls(viewModel: MiaopuViewModel, columns: Int, onColumns: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "勾选的板块会显示在社区页",
                Modifier.weight(1f),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TextButton(
                "全选",
                onClick = viewModel::resetForumTopics,
                minHeight = 28.dp,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            )
            TextButton(
                "全不选",
                onClick = viewModel::hideAllForumTopics,
                minHeight = 28.dp,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "展示样式",
                Modifier.weight(1f),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            DetailOrderSelector(
                selected = when (columns) { 3 -> 1; 4 -> 2; else -> 0 },
                labels = listOf("列表", "一行3个", "一行4个"),
                onSelect = { onColumns(when (it) { 1 -> 3; 2 -> 4; else -> 0 }) },
            )
        }
    }
}

@Composable
private fun CategoryHeading(
    category: ForumCategory,
    hidden: Set<Long>,
    onToggleCategory: (ForumCategory) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            category.name,
            Modifier.weight(1f),
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.Bold,
        )
        val allVisible = category.topics.none { it.id in hidden }
        TextButton(
            if (allVisible) "全不选" else "全选",
            onClick = { onToggleCategory(category) },
            minHeight = 28.dp,
            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        )
    }
}

@Composable
private fun ForumSettingsRow(topic: ForumTopic, visible: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopicLogo(topic, 38.dp)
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
        IconButton(onClick = onToggle, modifier = Modifier.semantics {
            contentDescription = "${if (visible) "隐藏" else "显示"}${topic.name}"
        }) {
            CheckMark(visible)
        }
    }
}

@Composable
private fun ForumSettingsCell(topic: ForumTopic, visible: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "${if (visible) "隐藏" else "显示"}${topic.name}"
        },
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        onClick = onToggle,
        showIndication = true,
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TopicLogo(topic, 40.dp)
            Text(
                topic.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            CheckMark(visible)
        }
    }
}

@Composable
private fun TopicLogo(topic: ForumTopic, size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (topic.logoUrl != null) {
            AsyncImage(topic.logoUrl, contentDescription = null, Modifier.size(size - 4.dp))
        } else {
            Text(
                topic.name.take(1),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun CheckMark(visible: Boolean) {
    Box(
        Modifier.size(24.dp).background(
            if (visible) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.primary.copy(alpha = 0.08f),
            CircleShape,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (visible) MiaopuIcons.Check else MiaopuIcons.Plus,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (visible) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.primary,
        )
    }
}