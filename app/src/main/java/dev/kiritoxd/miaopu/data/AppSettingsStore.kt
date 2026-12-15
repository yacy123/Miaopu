package dev.kiritoxd.miaopu.data

import android.content.Context

internal class AppSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("miaopu_app_settings", Context.MODE_PRIVATE)

    fun bottomBarStyle(): BottomBarStyle = BottomBarStyle.restore(
        value = preferences.getString(KEY_BOTTOM_BAR_STYLE, null),
        legacyFloating = preferences.getBoolean(KEY_FLOATING_NAVIGATION_BAR, false),
    )

    fun saveBottomBarStyle(style: BottomBarStyle) {
        preferences.edit().putString(KEY_BOTTOM_BAR_STYLE, style.name).apply()
    }

    fun hiddenForumTopics(): Set<Long> =
        preferences.getStringSet(KEY_HIDDEN_FORUM_TOPICS, emptySet()).orEmpty()
            .mapNotNull(String::toLongOrNull).toSet()

    fun saveHiddenForumTopics(ids: Set<Long>) {
        preferences.edit().putStringSet(KEY_HIDDEN_FORUM_TOPICS, ids.map(Long::toString).toSet()).apply()
    }

    fun forumFontSize(): Int = preferences.getInt(KEY_FORUM_FONT_SIZE, 16).coerceIn(13, 22)

    fun saveForumFontSize(size: Int) {
        preferences.edit().putInt(KEY_FORUM_FONT_SIZE, size.coerceIn(13, 22)).apply()
    }

    fun forumLineSpacing(): Float = preferences.getFloat(KEY_FORUM_LINE_SPACING, 1.7f).coerceIn(1.3f, 2.4f)

    fun saveForumLineSpacing(spacing: Float) {
        preferences.edit().putFloat(KEY_FORUM_LINE_SPACING, spacing.coerceIn(1.3f, 2.4f)).apply()
    }

    private companion object {
        const val KEY_FLOATING_NAVIGATION_BAR = "floating_navigation_bar"
        const val KEY_BOTTOM_BAR_STYLE = "bottom_bar_style"
        const val KEY_HIDDEN_FORUM_TOPICS = "hidden_forum_topics"
        const val KEY_FORUM_FONT_SIZE = "forum_font_size"
        const val KEY_FORUM_LINE_SPACING = "forum_line_spacing"
    }
}
