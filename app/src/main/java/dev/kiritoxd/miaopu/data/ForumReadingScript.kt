package dev.kiritoxd.miaopu.data

import java.net.URI

/**
 * 帖子正文阅读样式注入脚本。字号/行距经 URL 参数（mfs/mls）传入，
 * 仅对帖子页生效；SPA 路由变化由 MutationObserver 兜底重应用。
 */
internal fun forumReadingScript(url: String): String? {
    val query = runCatching { URI(url).query }.getOrNull() ?: return null
    val params = query.split('&').mapNotNull { pair ->
        val key = pair.substringBefore('=')
        val value = pair.substringAfter('=', "")
        if (key == "mfs" || key == "mls") key to value else null
    }.toMap()
    val size = params["mfs"]?.toIntOrNull()?.coerceIn(13, 22) ?: return null
    val spacing = params["mls"]?.toFloatOrNull()?.coerceIn(1.3f, 2.4f) ?: 1.7f
    return """
        (function() {
          if (!/\/bbs\/\d+/.test(location.pathname)) return;
          var apply = function() {
            var roots = document.querySelectorAll('.thread-content, .post-content, .bbs-content, [class*="thread-detail"], [class*="content-detail"], article');
            if (!roots.length) roots = [document.body];
            roots.forEach(function(root) {
              root.querySelectorAll('p, div, span, li').forEach(function(el) {
                if (el.querySelector('img, video')) return;
                if (!el.textContent || !el.textContent.trim()) return;
                el.style.setProperty('font-size', '${size}px', 'important');
                el.style.setProperty('line-height', '$spacing', 'important');
              });
            });
          };
          apply();
          if (!window.__miaopuReadingObserver) {
            var timer = null;
            window.__miaopuReadingObserver = new MutationObserver(function() {
              clearTimeout(timer); timer = setTimeout(apply, 300);
            });
            window.__miaopuReadingObserver.observe(document.body, { childList: true, subtree: true });
          }
        })();
    """.trimIndent()
}