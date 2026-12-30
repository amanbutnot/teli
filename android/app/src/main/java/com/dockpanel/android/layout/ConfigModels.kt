package com.dockpanel.android.layout

import org.json.JSONArray
import org.json.JSONObject

data class NavConfig(
    val showLabels: Boolean = true,
    val showIndicators: Boolean = true,
    val compact: Boolean = false
)

data class PerfConfig(
    val profile: String = "balanced",
    val targetAnimFps: Int = 30,
    val showDebugOverlay: Boolean = false
)

data class WidgetConfig(
    val id: String,
    val type: String,
    val title: String,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val settings: JSONObject = JSONObject(),
    val themeOverrides: JSONObject? = null
)

data class GridLayout(
    val cols: Int,
    val rows: Int,
    val widgets: List<WidgetConfig>
)

data class PageConfig(
    val id: String,
    val title: String,
    val icon: String,
    val primary: Boolean,
    val themeOverrides: JSONObject? = null,
    val landscape: GridLayout,
    val portrait: GridLayout
)

data class DockPanelConfig(
    val schemaVersion: Int,
    val revision: Int,
    val profileName: String,
    val activeThemeId: String,
    val activePageId: String,
    val orientationMode: String,
    val reducedMotion: Boolean,
    val hapticsEnabled: Boolean,
    val soundEnabled: Boolean,
    val previewSampleData: Boolean,
    val nav: NavConfig,
    val perf: PerfConfig,
    val pages: List<PageConfig>
) {
    fun pageById(id: String): PageConfig? = pages.firstOrNull { it.id == id }
    fun primaryPages(): List<PageConfig> = pages.filter { it.primary }

    fun toJson(): JSONObject {
        val pagesArr = JSONArray()
        for (p in pages) {
            pagesArr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("icon", p.icon)
                put("primary", p.primary)
                if (p.themeOverrides != null) put("themeOverrides", p.themeOverrides)
                put("landscape", gridToJson(p.landscape))
                put("portrait", gridToJson(p.portrait))
            })
        }
        return JSONObject().apply {
            put("schemaVersion", schemaVersion)
            put("revision", revision)
            put("profileName", profileName)
            put("activeThemeId", activeThemeId)
            put("activePageId", activePageId)
            put("orientationMode", orientationMode)
            put("reducedMotion", reducedMotion)
            put("hapticsEnabled", hapticsEnabled)
            put("soundEnabled", soundEnabled)
            put("previewSampleData", previewSampleData)
            put("nav", JSONObject().apply {
                put("showLabels", nav.showLabels)
                put("showIndicators", nav.showIndicators)
                put("compact", nav.compact)
            })
            put("perf", JSONObject().apply {
                put("profile", perf.profile)
                put("targetAnimFps", perf.targetAnimFps)
                put("showDebugOverlay", perf.showDebugOverlay)
            })
            put("pages", pagesArr)
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1

        private fun gridToJson(g: GridLayout): JSONObject {
            val arr = JSONArray()
            for (w in g.widgets) {
                arr.put(JSONObject().apply {
                    put("id", w.id)
                    put("type", w.type)
                    put("title", w.title)
                    put("col", w.col)
                    put("row", w.row)
                    put("colSpan", w.colSpan)
                    put("rowSpan", w.rowSpan)
                    put("settings", w.settings)
                    if (w.themeOverrides != null) put("themeOverrides", w.themeOverrides)
                })
            }
            return JSONObject().apply {
                put("cols", g.cols)
                put("rows", g.rows)
                put("widgets", arr)
            }
        }

        fun parseAndValidate(obj: JSONObject): Result<DockPanelConfig> {
            return try {
                val sv = obj.optInt("schemaVersion", -1)
                if (sv != SCHEMA_VERSION) {
                    return Result.failure(IllegalArgumentException("Unsupported schemaVersion: $sv"))
                }
                val rev = obj.optInt("revision", 0)
                if (rev < 1) {
                    return Result.failure(IllegalArgumentException("Invalid revision: $rev"))
                }
                val profileName = obj.optString("profileName", "").trim()
                val activeThemeId = obj.optString("activeThemeId", "").trim()
                val activePageId = obj.optString("activePageId", "").trim()
                if (profileName.isEmpty() || activeThemeId.isEmpty() || activePageId.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Missing profileName, activeThemeId, or activePageId"))
                }
                val orientMode = obj.optString("orientationMode", "auto").ifEmpty { "auto" }
                if (orientMode !in setOf("auto", "landscape", "portrait")) {
                    return Result.failure(IllegalArgumentException("Invalid orientationMode: $orientMode"))
                }

                val pagesArr = obj.optJSONArray("pages")
                    ?: return Result.failure(IllegalArgumentException("Missing pages array"))
                if (pagesArr.length() == 0) {
                    return Result.failure(IllegalArgumentException("Pages array cannot be empty"))
                }

                val pages = ArrayList<PageConfig>(pagesArr.length())
                val seenPageIds = HashSet<String>()
                for (i in 0 until pagesArr.length()) {
                    val po = pagesArr.optJSONObject(i)
                        ?: return Result.failure(IllegalArgumentException("Page[$i] is not an object"))
                    val pid = po.optString("id", "").trim()
                    val title = po.optString("title", "").trim()
                    if (pid.isEmpty() || title.isEmpty()) {
                        return Result.failure(IllegalArgumentException("Page[$i] missing id or title"))
                    }
                    if (!seenPageIds.add(pid)) {
                        return Result.failure(IllegalArgumentException("Duplicate page id: $pid"))
                    }
                    val landObj = po.optJSONObject("landscape")
                        ?: return Result.failure(IllegalArgumentException("Page $pid missing landscape layout"))
                    val portObj = po.optJSONObject("portrait")
                        ?: return Result.failure(IllegalArgumentException("Page $pid missing portrait layout"))
                    val land = parseGrid(pid, "landscape", landObj)
                    val port = parseGrid(pid, "portrait", portObj)
                    pages.add(
                        PageConfig(
                            id = pid,
                            title = title,
                            icon = po.optString("icon", "grid"),
                            primary = po.optBoolean("primary", true),
                            themeOverrides = po.optJSONObject("themeOverrides"),
                            landscape = land,
                            portrait = port
                        )
                    )
                }

                if (!seenPageIds.contains(activePageId)) {
                    return Result.failure(IllegalArgumentException("activePageId '$activePageId' not found in pages"))
                }

                val navObj = obj.optJSONObject("nav") ?: JSONObject()
                val perfObj = obj.optJSONObject("perf") ?: JSONObject()

                Result.success(
                    DockPanelConfig(
                        schemaVersion = sv,
                        revision = rev,
                        profileName = profileName,
                        activeThemeId = activeThemeId,
                        activePageId = activePageId,
                        orientationMode = orientMode,
                        reducedMotion = obj.optBoolean("reducedMotion", false),
                        hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                        soundEnabled = obj.optBoolean("soundEnabled", false),
                        previewSampleData = obj.optBoolean("previewSampleData", false),
                        nav = NavConfig(
                            showLabels = navObj.optBoolean("showLabels", true),
                            showIndicators = navObj.optBoolean("showIndicators", true),
                            compact = navObj.optBoolean("compact", false)
                        ),
                        perf = PerfConfig(
                            profile = perfObj.optString("profile", "balanced"),
                            targetAnimFps = perfObj.optInt("targetAnimFps", 30).coerceIn(15, 60),
                            showDebugOverlay = perfObj.optBoolean("showDebugOverlay", false)
                        ),
                        pages = pages
                    )
                )
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

        private fun parseGrid(pageId: String, orient: String, g: JSONObject): GridLayout {
            val cols = g.optInt("cols", 0)
            val rows = g.optInt("rows", 0)
            if (cols !in 1..24 || rows !in 1..24) {
                throw IllegalArgumentException("Page $pageId/$orient invalid grid ${cols}x${rows}")
            }
            val arr = g.optJSONArray("widgets") ?: JSONArray()
            val occupied = arrayOfNulls<String>(cols * rows)
            val seenIds = HashSet<String>()
            val widgets = ArrayList<WidgetConfig>(arr.length())
            for (i in 0 until arr.length()) {
                val wo = arr.optJSONObject(i)
                    ?: throw IllegalArgumentException("Page $pageId/$orient widget[$i] invalid")
                val id = wo.optString("id", "").trim()
                val type = wo.optString("type", "").trim()
                if (id.isEmpty() || type.isEmpty()) {
                    throw IllegalArgumentException("Page $pageId/$orient widget missing id/type")
                }
                if (!seenIds.add(id)) {
                    throw IllegalArgumentException("Page $pageId/$orient duplicate widget id '$id'")
                }
                val col = wo.optInt("col", -1)
                val row = wo.optInt("row", -1)
                val cs = wo.optInt("colSpan", 0)
                val rs = wo.optInt("rowSpan", 0)
                if (col < 0 || row < 0 || cs < 1 || rs < 1 || col + cs > cols || row + rs > rows) {
                    throw IllegalArgumentException("Page $pageId/$orient widget '$id' out of bounds")
                }
                for (r in row until row + rs) {
                    for (c in col until col + cs) {
                        val idx = r * cols + c
                        val prev = occupied[idx]
                        if (prev != null) {
                            throw IllegalArgumentException("Page $pageId/$orient widget '$id' collides with '$prev'")
                        }
                        occupied[idx] = id
                    }
                }
                widgets.add(
                    WidgetConfig(
                        id = id,
                        type = type,
                        title = wo.optString("title", ""),
                        col = col,
                        row = row,
                        colSpan = cs,
                        rowSpan = rs,
                        settings = wo.optJSONObject("settings") ?: JSONObject(),
                        themeOverrides = wo.optJSONObject("themeOverrides")
                    )
                )
            }
            return GridLayout(cols, rows, widgets)
        }

        fun defaultConfig(): DockPanelConfig {
            fun w(id: String, type: String, title: String, c: Int, r: Int, cs: Int, rs: Int, s: JSONObject = JSONObject()) =
                WidgetConfig(id, type, title, c, r, cs, rs, s)

            return DockPanelConfig(
                schemaVersion = SCHEMA_VERSION,
                revision = 1,
                profileName = "Default Desk",
                activeThemeId = "expressive_dark",
                activePageId = "system",
                orientationMode = "auto",
                reducedMotion = false,
                hapticsEnabled = true,
                soundEnabled = false,
                previewSampleData = false,
                nav = NavConfig(showLabels = true, showIndicators = true, compact = false),
                perf = PerfConfig(profile = "balanced", targetAnimFps = 30, showDebugOverlay = false),
                pages = listOf(
                    PageConfig(
                        id = "system",
                        title = "System",
                        icon = "grid",
                        primary = true,
                        landscape = GridLayout(
                            12, 6, listOf(
                                w("sys_clock", "system_clock", "TIME", 0, 0, 5, 3),
                                w("sys_mac", "mac_status", "MAC HOST", 0, 3, 5, 3),
                                w("sys_cpu", "metric_gauge", "CPU", 5, 0, 4, 3, JSONObject().put("metric", "cpu").put("unit", "%").put("sampleValue", 24).put("tone", "accent")),
                                w("sys_mem", "metric_gauge", "MEMORY", 9, 0, 3, 3, JSONObject().put("metric", "memory").put("unit", "%").put("sampleValue", 58).put("tone", "secondary")),
                                w("sys_gpu", "metric_gauge", "GPU", 5, 3, 2, 3, JSONObject().put("metric", "gpu").put("unit", "%").put("sampleValue", 12).put("tone", "success")),
                                w("sys_net", "metric_sparkline", "NET", 7, 3, 3, 3, JSONObject().put("metric", "network").put("unit", "MB/s")),
                                w("sys_therm", "metric_gauge", "TEMP", 10, 3, 2, 3, JSONObject().put("metric", "thermal").put("unit", "°C").put("sampleValue", 41).put("tone", "warning"))
                            )
                        ),
                        portrait = GridLayout(
                            6, 10, listOf(
                                w("p_sys_clock", "system_clock", "TIME", 0, 0, 6, 2),
                                w("p_sys_mac", "mac_status", "MAC HOST", 0, 2, 6, 2),
                                w("p_sys_cpu", "metric_gauge", "CPU", 0, 4, 3, 2, JSONObject().put("metric", "cpu").put("unit", "%").put("sampleValue", 24).put("tone", "accent")),
                                w("p_sys_mem", "metric_gauge", "MEMORY", 3, 4, 3, 2, JSONObject().put("metric", "memory").put("unit", "%").put("sampleValue", 58).put("tone", "secondary")),
                                w("p_sys_gpu", "metric_gauge", "GPU", 0, 6, 3, 2, JSONObject().put("metric", "gpu").put("unit", "%").put("sampleValue", 12).put("tone", "success")),
                                w("p_sys_therm", "metric_gauge", "TEMP", 3, 6, 3, 2, JSONObject().put("metric", "thermal").put("unit", "°C").put("sampleValue", 41).put("tone", "warning")),
                                w("p_sys_net", "metric_sparkline", "NETWORK", 0, 8, 6, 2, JSONObject().put("metric", "network").put("unit", "MB/s"))
                            )
                        )
                    ),
                    PageConfig(
                        id = "controls",
                        title = "Controls",
                        icon = "sliders",
                        primary = true,
                        landscape = GridLayout(
                            12, 6, listOf(
                                w("ctl_ping", "action_button", "Ping Mac", 0, 0, 3, 2, JSONObject().put("actionId", "dockpanel.test.ping_mac").put("subtitle", "LIVE USB").put("icon", "bolt").put("tone", "success")),
                                w("ctl_theme", "action_button", "Theme", 3, 0, 3, 2, JSONObject().put("actionId", "local.toggle_theme").put("subtitle", "LOCAL").put("icon", "palette").put("tone", "accent")),
                                w("ctl_diag", "action_button", "Diagnostics", 6, 0, 3, 2, JSONObject().put("actionId", "local.open_diagnostics").put("subtitle", "PAGE").put("icon", "pulse").put("tone", "secondary")),
                                w("ctl_lock", "action_button", "Lock Mac", 9, 0, 3, 2, JSONObject().put("actionId", "future.lock_mac").put("subtitle", "S4").put("icon", "lock").put("available", false)),
                                w("ctl_slider", "slider_control", "LOCAL LEVEL", 0, 2, 5, 2, JSONObject().put("min", 0).put("max", 100).put("value", 64).put("unit", "%").put("note", "Local gesture test")),
                                w("ctl_knob", "knob_control", "DIAL TEST", 5, 2, 3, 4, JSONObject().put("min", 0).put("max", 100).put("value", 45).put("unit", "%")),
                                w("ctl_shot", "action_button", "Screenshot", 8, 2, 4, 2, JSONObject().put("actionId", "future.screenshot").put("subtitle", "S4").put("icon", "camera").put("available", false)),
                                w("ctl_haptics", "toggle_control", "Haptics", 0, 4, 3, 2, JSONObject().put("key", "hapticsEnabled").put("subtitle", "LOCAL")),
                                w("ctl_motion", "toggle_control", "Calm Motion", 3, 4, 2, 2, JSONObject().put("key", "reducedMotion").put("subtitle", "LOCAL")),
                                w("ctl_preview", "toggle_control", "Preview Data", 8, 4, 4, 2, JSONObject().put("key", "previewSampleData").put("subtitle", "DEV ONLY"))
                            )
                        ),
                        portrait = GridLayout(
                            6, 10, listOf(
                                w("p_ctl_ping", "action_button", "Ping Mac", 0, 0, 3, 2, JSONObject().put("actionId", "dockpanel.test.ping_mac").put("subtitle", "LIVE USB").put("icon", "bolt").put("tone", "success")),
                                w("p_ctl_theme", "action_button", "Theme", 3, 0, 3, 2, JSONObject().put("actionId", "local.toggle_theme").put("subtitle", "LOCAL").put("icon", "palette").put("tone", "accent")),
                                w("p_ctl_diag", "action_button", "Diagnostics", 0, 2, 3, 2, JSONObject().put("actionId", "local.open_diagnostics").put("subtitle", "PAGE").put("icon", "pulse").put("tone", "secondary")),
                                w("p_ctl_lock", "action_button", "Lock Mac", 3, 2, 3, 2, JSONObject().put("actionId", "future.lock_mac").put("subtitle", "S4").put("icon", "lock").put("available", false)),
                                w("p_ctl_slider", "slider_control", "LOCAL LEVEL", 0, 4, 6, 2, JSONObject().put("min", 0).put("max", 100).put("value", 64).put("unit", "%").put("note", "Local gesture test")),
                                w("p_ctl_knob", "knob_control", "DIAL TEST", 0, 6, 3, 4, JSONObject().put("min", 0).put("max", 100).put("value", 45).put("unit", "%")),
                                w("p_ctl_haptics", "toggle_control", "Haptics", 3, 6, 3, 2, JSONObject().put("key", "hapticsEnabled").put("subtitle", "LOCAL")),
                                w("p_ctl_motion", "toggle_control", "Calm Motion", 3, 8, 3, 2, JSONObject().put("key", "reducedMotion").put("subtitle", "LOCAL"))
                            )
                        )
                    ),
                    PageConfig(
                        id = "media",
                        title = "Media",
                        icon = "music",
                        primary = true,
                        landscape = GridLayout(12, 6, listOf(w("med_deck", "media_deck", "NOW PLAYING", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_med_deck", "media_deck", "NOW PLAYING", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "focus",
                        title = "Focus",
                        icon = "clock",
                        primary = true,
                        landscape = GridLayout(
                            12, 6, listOf(
                                w("foc_clock", "system_clock", "LOCAL CLOCK", 0, 0, 6, 3),
                                w("foc_pomo", "placeholder_card", "POMODORO", 6, 0, 6, 3, JSONObject().put("subtitle", "Timer engine arrives in Session 8").put("badge", "S8")),
                                w("foc_notes", "placeholder_card", "QUICK NOTES", 0, 3, 4, 3, JSONObject().put("subtitle", "Synced notes").put("badge", "S8")),
                                w("foc_rem", "placeholder_card", "REMINDERS", 4, 3, 4, 3, JSONObject().put("subtitle", "Upcoming items").put("badge", "S8")),
                                w("foc_weather", "placeholder_card", "WEATHER", 8, 3, 4, 3, JSONObject().put("subtitle", "Mac-fetched forecast").put("badge", "S8"))
                            )
                        ),
                        portrait = GridLayout(
                            6, 10, listOf(
                                w("p_foc_clock", "system_clock", "LOCAL CLOCK", 0, 0, 6, 3),
                                w("p_foc_pomo", "placeholder_card", "POMODORO", 0, 3, 6, 2, JSONObject().put("subtitle", "Timer engine arrives in Session 8").put("badge", "S8")),
                                w("p_foc_notes", "placeholder_card", "QUICK NOTES", 0, 5, 6, 2, JSONObject().put("subtitle", "Synced notes").put("badge", "S8")),
                                w("p_foc_weather", "placeholder_card", "WEATHER & REMINDERS", 0, 7, 6, 3, JSONObject().put("subtitle", "Arrives in Session 8").put("badge", "S8"))
                            )
                        )
                    ),
                    PageConfig(
                        id = "touchpad",
                        title = "Touchpad",
                        icon = "touch",
                        primary = true,
                        landscape = GridLayout(
                            12, 6, listOf(
                                w("tp_area", "placeholder_card", "MAC TOUCHPAD", 0, 0, 12, 6, JSONObject().put("subtitle", "Low-latency CGEvent pointer & gesture control arrives in Session 4").put("badge", "SESSION 4").put("large", true))
                            )
                        ),
                        portrait = GridLayout(
                            6, 10, listOf(
                                w("p_tp_area", "placeholder_card", "MAC TOUCHPAD", 0, 0, 6, 10, JSONObject().put("subtitle", "Low-latency CGEvent pointer & gesture control arrives in Session 4").put("badge", "SESSION 4").put("large", true))
                            )
                        )
                    ),
                    PageConfig(
                        id = "diagnostics",
                        title = "Diagnostics",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("diag_panel", "diagnostics_panel", "DIAGNOSTICS", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_diag_panel", "diagnostics_panel", "DIAGNOSTICS", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "cpu_detail",
                        title = "CPU Detail",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("det_cpu", "cpu_detail", "CPU & PER-CORE (M4)", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_det_cpu", "cpu_detail", "CPU & PER-CORE (M4)", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "mem_detail",
                        title = "Memory Detail",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("det_mem", "mem_detail", "UNIFIED MEMORY", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_det_mem", "mem_detail", "UNIFIED MEMORY", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "net_detail",
                        title = "Network Detail",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("det_net", "net_detail", "NETWORK THROUGHPUT", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_det_net", "net_detail", "NETWORK THROUGHPUT", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "storage_detail",
                        title = "Storage Detail",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("det_sto", "storage_detail", "SSD STORAGE (APFS)", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_det_sto", "storage_detail", "SSD STORAGE (APFS)", 0, 0, 6, 10)))
                    ),
                    PageConfig(
                        id = "gpu_detail",
                        title = "GPU & Thermal",
                        icon = "pulse",
                        primary = false,
                        landscape = GridLayout(12, 6, listOf(w("det_gpu", "gpu_detail", "GPU & THERMALS", 0, 0, 12, 6))),
                        portrait = GridLayout(6, 10, listOf(w("p_det_gpu", "gpu_detail", "GPU & THERMALS", 0, 0, 6, 10)))
                    )
                )
            )
        }
    }
}
