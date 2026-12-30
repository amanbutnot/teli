package com.dockpanel.android.theme

import org.json.JSONObject

/**
 * Resolves global -> page -> widget theme inheritance with simple key caching.
 */
class ThemeResolver {
    private var globalTheme: ThemeTokens = ThemeCatalog.expressiveDark
    private val cache = HashMap<String, ThemeTokens>(16)

    fun setGlobalTheme(themeId: String) {
        val next = ThemeCatalog.byId(themeId)
        if (next != globalTheme) {
            globalTheme = next
            cache.clear()
        }
    }

    fun global(): ThemeTokens = globalTheme

    fun resolveForPage(pageId: String, pageOverrides: JSONObject?): ThemeTokens {
        if (pageOverrides == null || pageOverrides.length() == 0) return globalTheme
        val key = "p:$pageId"
        return cache.getOrPut(key) { globalTheme.withOverrides(pageOverrides) }
    }

    fun resolveForWidget(
        pageId: String,
        pageOverrides: JSONObject?,
        widgetId: String,
        widgetOverrides: JSONObject?
    ): ThemeTokens {
        val pageTheme = resolveForPage(pageId, pageOverrides)
        if (widgetOverrides == null || widgetOverrides.length() == 0) return pageTheme
        val key = "w:$pageId:$widgetId"
        return cache.getOrPut(key) { pageTheme.withOverrides(widgetOverrides) }
    }

    fun clearCache() {
        cache.clear()
    }
}
