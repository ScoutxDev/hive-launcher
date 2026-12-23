package dev.hive.launcher.data

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A single launchable app shown in the launcher.
 */
data class AppInfo(
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val icon: ImageBitmap?,
    val isGame: Boolean = false,
    val glyph: String = "apps",
    val isHiveSettings: Boolean = false,
)

enum class IconStyle(val key: String, val label: String) {
    MINIMAL("minimal", "Minimal"),
    GENERIC("generic", "Generic"),
    COLOR("color", "Color");

    companion object {
        fun fromKey(key: String?): IconStyle = entries.firstOrNull { it.key == key } ?: MINIMAL
    }
}

enum class PageType(val key: String, val label: String) {
    WIDGETS("widgets", "Widgets"),
    GAMES("games", "Games & emulators"),
    TOOLS("tools", "Tools"),
    ALL("all", "All apps");

    companion object {
        fun fromKey(key: String?): PageType = entries.firstOrNull { it.key == key } ?: WIDGETS
    }
}

data class PageConfig(
    val name: String,
    val type: PageType,
)

/**
 * One item in the dock. `type` is either "app" (name = package name) or
 * "folder" (name = folder name, apps = package names).
 */
data class DockEntry(
    val type: String,
    val name: String,
    val apps: List<String> = emptyList(),
) {
    val isFolder: Boolean get() = type == "folder"

    companion object {
        fun app(packageName: String) = DockEntry(type = "app", name = packageName)
        fun folder(name: String, apps: List<String>) = DockEntry(type = "folder", name = name, apps = apps)
    }
}

val DEFAULT_WIDGETS = listOf("continue", "playtime", "battery")

data class WidgetOption(
    val id: String,
    val title: String,
    val description: String,
)

val ALL_WIDGET_OPTIONS = listOf(
    WidgetOption("continue", "Continue Playing", "Resume the last game"),
    WidgetOption("playtime", "Playtime", "Weekly playtime chart"),
    WidgetOption("battery", "Battery", "Battery level and status"),
    WidgetOption("weather", "Weather", "Current conditions"),
    WidgetOption("recent", "Recent", "Recently launched apps"),
)

val BOTTOM_WIDGET_OPTIONS = ALL_WIDGET_OPTIONS.filter { it.id == "weather" || it.id == "recent" }

val DEFAULT_BOTTOM_WIDGETS = listOf("weather", "recent")

const val WIDGET_GRID_COLUMNS = 2
const val WIDGET_GRID_ROWS = 2

data class WidgetPlacement(
    val id: String,
    val row: Int,
    val column: Int,
    val columnSpan: Int,
)

/** Column span for the current widget set (Continue Playing is a full-width 2x1). */
fun widgetColumnSpan(id: String): Int = if (id == "continue") WIDGET_GRID_COLUMNS else 1

/**
 * Packs widget ids into the fixed 2x2 grid. 1x1 widgets backfill empty cells so
 * changing the order (or dropping a widget on another) never needs a third row.
 */
fun widgetPlacements(ids: List<String>): List<WidgetPlacement> {
    val occupied = Array(WIDGET_GRID_ROWS) { BooleanArray(WIDGET_GRID_COLUMNS) }
    val placements = mutableListOf<WidgetPlacement>()

    for (id in ids) {
        val span = widgetColumnSpan(id)
        if (span >= WIDGET_GRID_COLUMNS) {
            for (row in 0 until WIDGET_GRID_ROWS) {
                if (occupied[row].none { it }) {
                    occupied[row].fill(true)
                    placements.add(WidgetPlacement(id, row, 0, WIDGET_GRID_COLUMNS))
                    break
                }
            }
        } else {
            var placed = false
            outer@ for (row in 0 until WIDGET_GRID_ROWS) {
                for (column in 0 until WIDGET_GRID_COLUMNS) {
                    if (!occupied[row][column]) {
                        occupied[row][column] = true
                        placements.add(WidgetPlacement(id, row, column, 1))
                        placed = true
                        break@outer
                    }
                }
            }
            if (!placed) continue
        }
    }

    return placements.sortedWith(compareBy({ it.row }, { it.column }))
}

fun widgetsFit(ids: List<String>): Boolean = widgetPlacements(ids).size == ids.size

/** Drops any widgets that would overflow the fixed 2x2 grid, preserving order. */
fun fittingWidgets(ids: List<String>): List<String> {
    val placed = widgetPlacements(ids).map { it.id }.toSet()
    return ids.filter { it in placed }
}

data class LauncherSettings(
    val theme: String = "dark",
    val wallpaper: String = "aurora",
    val iconStyle: IconStyle = IconStyle.MINIMAL,
    val labels: Boolean = true,
    val dockVisible: Boolean = true,
    val glassBlur: Boolean = true,
    val reduceMotion: Boolean = false,
    val customWallpaperPath: String? = null,
    val widgets: List<String> = DEFAULT_WIDGETS,
    val bottomWidgets: List<String> = DEFAULT_BOTTOM_WIDGETS,
)

data class PlaytimeState(
    val byDay: Map<String, Int> = emptyMap(),
    val totalByPackage: Map<String, Int> = emptyMap(),
    val lastPlayed: Map<String, Long> = emptyMap(),
)

data class UpdateInfo(
    val version: String,
    val downloadUrl: String,
    val releaseUrl: String,
)

fun defaultPages(): List<PageConfig> = listOf(
    PageConfig("Home", PageType.WIDGETS),
    PageConfig("Games", PageType.GAMES),
    PageConfig("Tools", PageType.TOOLS),
)
