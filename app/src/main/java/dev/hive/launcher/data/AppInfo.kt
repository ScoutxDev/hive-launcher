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
