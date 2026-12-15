package dev.kiritoxd.miaopu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val FONT_SIZES = listOf(14, 16, 18, 20)
private val LINE_SPACINGS = listOf(1.4f, 1.7f, 2.0f)

private fun fontLevel(size: Int): Int = FONT_SIZES.indexOf(size).let { if (it >= 0) it else 1 }

private fun spacingLevel(spacing: Float): Int =
    LINE_SPACINGS.indices.minByOrNull { kotlin.math.abs(LINE_SPACINGS[it] - spacing) } ?: 1

/** 帖子阅读设置：字号与行距，选择即时生效并持久化。 */
@Composable
fun ForumReadingSettingsScreen(viewModel: MiaopuViewModel) {
    Scaffold(containerColor = MiuixTheme.colorScheme.surface, topBar = {
        SmallTopAppBar(title = "阅读设置", navigationIcon = {
            TopBarIconButton(onClick = viewModel::goBack) { Icon(MiaopuIcons.ChevronLeft, "返回帖子") }
        })
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "preview") {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Column {
                        Text("预览效果", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Text(
                            "遇事不决就来步行街，JRs 的智慧总能给你一点新的角度。字号与行距调整后，这里会即时展示效果。",
                            modifier = Modifier.padding(top = 8.dp),
                            fontSize = viewModel.forumFontSize.sp,
                            lineHeight = (viewModel.forumFontSize * viewModel.forumLineSpacing).sp,
                        )
                    }
                }
            }
            item(key = "font-heading") { SectionHeading("字号") }
            item(key = "font-size") {
                ReadingChoiceCard(
                    options = listOf("小", "标准", "大", "特大"),
                    selected = fontLevel(viewModel.forumFontSize),
                    onSelect = { viewModel.updateForumFontSize(FONT_SIZES[it]) },
                )
            }
            item(key = "spacing-heading") { SectionHeading("行距") }
            item(key = "line-spacing") {
                ReadingChoiceCard(
                    options = listOf("紧凑", "标准", "宽松"),
                    selected = spacingLevel(viewModel.forumLineSpacing),
                    onSelect = { viewModel.updateForumLineSpacing(LINE_SPACINGS[it]) },
                )
            }
            item(key = "hint") {
                Text(
                    "设置会应用到帖子正文页面，重新打开帖子后生效",
                    Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun ReadingChoiceCard(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { index, label ->
                Box(
                    Modifier.weight(1f)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (index == selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.1f)
                            else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.045f),
                        )
                        .clickable(role = Role.RadioButton) { onSelect(index) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (index == selected) MiuixTheme.colorScheme.primary
                        else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}