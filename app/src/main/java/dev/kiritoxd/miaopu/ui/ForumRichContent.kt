package dev.kiritoxd.miaopu.ui

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.kiritoxd.miaopu.data.HupuUrls
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 用 WebView 渲染虎扑富文本片段（图片/表情/视频），高度经 JS 桥随内容自适应。
 * 只加载数据 HTML，拦截一切页面导航；字号行距走阅读设置。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ForumRichContent(
    html: String,
    fontSize: Int,
    lineSpacing: Float,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val textColor = colors.onSurface.toCss()
    val quoteBg = colors.onSurface.copy(alpha = 0.05f).toCss()
    val transparent = Color.Transparent.toArgb()
    val density = LocalDensity.current
    var heightPx by remember(html) { mutableIntStateOf(0) }
    val wrapped = remember(html, fontSize, lineSpacing, textColor, quoteBg) {
        wrapForumHtml(html, fontSize, lineSpacing, textColor, quoteBg)
    }
    val heightDp = with(density) { heightPx.toDp() }.coerceAtLeast(1.dp)
    AndroidView(
        modifier = modifier.fillMaxWidth().height(heightDp),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(transparent)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.userAgentString = "Miaopu/1.0"
                addJavascriptInterface(object : Any() {
                    @JavascriptInterface
                    fun onHeight(h: Int) {
                        post { heightPx = (h * resources.displayMetrics.density).toInt() }
                    }
                }, "MiaopuHeight")
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
                }
                loadDataWithBaseURL(HupuUrls.FORUM_BASE, wrapped, "text/html", "utf-8", null)
            }
        },
        update = { view ->
            view.loadDataWithBaseURL(HupuUrls.FORUM_BASE, wrapped, "text/html", "utf-8", null)
        },
    )
}

private fun Color.toCss(): String {
    val r = (red * 255).toInt()
    val g = (green * 255).toInt()
    val b = (blue * 255).toInt()
    return "rgba($r,$g,$b,$alpha)"
}

internal fun wrapForumHtml(html: String, fontSize: Int, lineSpacing: Float, textColor: String, quoteBg: String): String = """
    <!DOCTYPE html><html><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
      html, body { margin: 0; padding: 0; background: transparent; }
      body { font-size: ${fontSize}px; line-height: $lineSpacing; color: $textColor;
             font-family: sans-serif; word-break: break-word; }
      p { margin: 0.45em 0; }
      img { max-width: 100%; height: auto; border-radius: 10px; display: block; margin: 8px auto; }
      blockquote { background: $quoteBg; border-radius: 10px; padding: 8px 10px; margin: 6px 0; }
      video { max-width: 100%; }
      a { color: inherit; text-decoration: none; }
    </style></head>
    <body><div id="content">$html</div>
    <script>
      function report() {
        var h = document.getElementById('content').scrollHeight;
        window.MiaopuHeight && window.MiaopuHeight.onHeight(h);
      }
      window.addEventListener('load', report);
      new ResizeObserver(report).observe(document.getElementById('content'));
    </script></body></html>
""".trimIndent()