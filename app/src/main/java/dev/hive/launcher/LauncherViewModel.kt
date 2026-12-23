package dev.hive.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.hive.launcher.data.AppInfo
import dev.hive.launcher.data.AppRepository
import dev.hive.launcher.data.DockEntry
import dev.hive.launcher.data.IconStyle
import dev.hive.launcher.data.LauncherSettings
import dev.hive.launcher.data.LauncherStore
import dev.hive.launcher.data.PageConfig
import dev.hive.launcher.data.PlaytimeState
import dev.hive.launcher.data.defaultPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = LauncherStore(application)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private val _pages = MutableStateFlow(store.loadPages() ?: defaultPages())
    val pages: StateFlow<List<PageConfig>> = _pages.asStateFlow()

    private val _dock = MutableStateFlow(store.loadDock() ?: emptyList())
    val dock: StateFlow<List<DockEntry>> = _dock.asStateFlow()

    private val _perAppStyle = MutableStateFlow(store.loadPerAppStyle())
    val perAppStyle: StateFlow<Map<String, IconStyle>> = _perAppStyle.asStateFlow()

    private val _customIcons = MutableStateFlow(store.loadCustomIcons())
    val customIcons: StateFlow<Map<String, String>> = _customIcons.asStateFlow()

    private val _recent = MutableStateFlow(store.loadRecent())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    private val _playtime = MutableStateFlow(store.loadPlaytime())
    val playtime: StateFlow<PlaytimeState> = _playtime.asStateFlow()

    private val _activePage = MutableStateFlow(0)
    val activePage: StateFlow<Int> = _activePage.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _showPageEditor = MutableStateFlow(false)
    val showPageEditor: StateFlow<Boolean> = _showPageEditor.asStateFlow()

    private var pendingPackage: String? = null
    private var pendingIsGame: Boolean = false
    private var pendingStartedAt: Long = 0L

    init {
        if (store.loadPages() == null) {
            store.savePages(defaultPages())
        }
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = runCatching { AppRepository.loadLaunchableApps(appContext) }
                .getOrDefault(emptyList())
            val hiveSettings = AppInfo(
                label = "Hive Settings",
                packageName = HIVE_SETTINGS_PACKAGE,
                componentName = ComponentName(appContext.packageName, "dev.hive.launcher.MainActivity"),
                icon = null,
                isGame = false,
                glyph = "gear",
                isHiveSettings = true,
            )
            val all = (loaded + hiveSettings).sortedBy { it.label.lowercase() }
            _apps.value = all

            if (!store.isDockInitialized()) {
                val initial = buildDefaultDock(all)
                _dock.value = initial
                store.saveDock(initial)
                store.markDockInitialized()
            }
        }
    }

    private fun buildDefaultDock(all: List<AppInfo>): List<DockEntry> {
        val result = mutableListOf<DockEntry>()
        val used = mutableSetOf<String>()

        all.firstOrNull { it.isHiveSettings }?.let {
            result.add(DockEntry.app(it.packageName))
            used.add(it.packageName)
        }

        val preferred = listOf(
            "retroarch", "dolphin", "ppsspp", "browser", "camera", "photos",
            "music", "files", "clock", "calculator", "notes", "store",
        )
        preferred.forEach { keyword ->
            if (result.size < 12) {
                val match = all.firstOrNull { app ->
                    !app.isHiveSettings &&
                        app.packageName !in used &&
                        (app.packageName.lowercase().contains(keyword) ||
                            app.label.lowercase().contains(keyword))
                }
                if (match != null) {
                    result.add(DockEntry.app(match.packageName))
                    used.add(match.packageName)
                }
            }
        }
        if (result.size < 8) {
            all.forEach { app ->
                if (result.size < 10 && !app.isHiveSettings && app.packageName !in used) {
                    result.add(DockEntry.app(app.packageName))
                    used.add(app.packageName)
                }
            }
        }
        return result
    }

    // ---- settings ----

    private fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        store.saveSettings(next)
    }

    fun setTheme(theme: String) = updateSettings { it.copy(theme = theme) }

    fun setWallpaper(preset: String) {
        val old = _settings.value.customWallpaperPath
        updateSettings { it.copy(wallpaper = preset, customWallpaperPath = null) }
        if (old != null) store.deleteFile(old)
    }

    fun setIconStyle(style: IconStyle) = updateSettings { it.copy(iconStyle = style) }
    fun setLabels(value: Boolean) = updateSettings { it.copy(labels = value) }
    fun setDockVisible(value: Boolean) = updateSettings { it.copy(dockVisible = value) }
    fun setGlassBlur(value: Boolean) = updateSettings { it.copy(glassBlur = value) }
    fun setReduceMotion(value: Boolean) = updateSettings { it.copy(reduceMotion = value) }

    fun setCustomWallpaper(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = "wallpaper_${System.currentTimeMillis()}.img"
            val path = store.importImage(uri, fileName) ?: return@launch
            val old = _settings.value.customWallpaperPath
            val next = _settings.value.copy(customWallpaperPath = path)
            _settings.value = next
            store.saveSettings(next)
            if (old != null && old != path) store.deleteFile(old)
        }
    }

    fun clearCustomWallpaper() {
        val old = _settings.value.customWallpaperPath
        updateSettings { it.copy(customWallpaperPath = null) }
        if (old != null) store.deleteFile(old)
    }

    // ---- per-app icon customization ----

    fun setPerAppStyle(packageName: String, style: IconStyle?) {
        val next = _perAppStyle.value.toMutableMap()
        if (style == null) next.remove(packageName) else next[packageName] = style
        _perAppStyle.value = next
        store.savePerAppStyle(next)
    }

    fun setCustomIcon(packageName: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = "icon_${packageName.hashCode()}_${System.currentTimeMillis()}.img"
            val path = store.importImage(uri, fileName) ?: return@launch
            val old = _customIcons.value[packageName]
            val next = _customIcons.value.toMutableMap().apply { put(packageName, path) }
            _customIcons.value = next
            store.saveCustomIcons(next)
            if (old != null && old != path) store.deleteFile(old)
        }
    }

    fun clearCustomIcon(packageName: String) {
        val old = _customIcons.value[packageName]
        val next = _customIcons.value.toMutableMap().apply { remove(packageName) }
        _customIcons.value = next
        store.saveCustomIcons(next)
        if (old != null) store.deleteFile(old)
    }

    // ---- pages / dock ----

    fun updatePages(newPages: List<PageConfig>) {
        if (newPages.isEmpty()) return
        val normalized = newPages.mapIndexed { index, page ->
            page.copy(name = page.name.trim().take(14).ifEmpty { "Page ${index + 1}" })
        }
        _pages.value = normalized
        store.savePages(normalized)
        if (_activePage.value >= normalized.size) _activePage.value = normalized.size - 1
    }

    fun setActivePage(index: Int) {
        val size = _pages.value.size
        if (size == 0) return
        _activePage.value = index.coerceIn(0, size - 1)
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setPageEditorVisible(visible: Boolean) {
        _showPageEditor.value = visible
    }

    fun addFolder(name: String, appPackages: List<String>) {
        val cleanName = name.trim().take(14).ifEmpty { "Folder" }
        val next = _dock.value + DockEntry.folder(cleanName, appPackages)
        _dock.value = next
        store.saveDock(next)
    }

    fun resetCustomizations() {
        val oldWallpaper = _settings.value.customWallpaperPath
        val oldIcons = _customIcons.value.values.toList()

        val defaults = LauncherSettings()
        _settings.value = defaults
        store.saveSettings(defaults)

        val pages = defaultPages()
        _pages.value = pages
        store.savePages(pages)
        _activePage.value = 0
        _query.value = ""
        _showPageEditor.value = false

        val dock = buildDefaultDock(_apps.value)
        _dock.value = dock
        store.saveDock(dock)
        store.markDockInitialized()

        _perAppStyle.value = emptyMap()
        store.savePerAppStyle(emptyMap())
        _customIcons.value = emptyMap()
        store.saveCustomIcons(emptyMap())
        oldIcons.forEach { store.deleteFile(it) }
        if (oldWallpaper != null) store.deleteFile(oldWallpaper)
    }

    // ---- launching + playtime ----

    fun launchApp(app: AppInfo) {
        if (app.isHiveSettings) return
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = app.componentName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        try {
            appContext.startActivity(intent)
            pendingPackage = app.packageName
            pendingIsGame = app.isGame
            pendingStartedAt = System.currentTimeMillis()
            addRecent(app.packageName)
            if (app.isGame) {
                val pt = _playtime.value
                val last = pt.lastPlayed.toMutableMap().apply {
                    put(app.packageName, System.currentTimeMillis())
                }
                val next = pt.copy(lastPlayed = last)
                _playtime.value = next
                store.savePlaytime(next)
            }
        } catch (_: Exception) {
            // App may have been uninstalled; the list refreshes on resume.
        }
    }

    private fun addRecent(packageName: String) {
        val next = (listOf(packageName) + _recent.value.filter { it != packageName }).take(12)
        _recent.value = next
        store.saveRecent(next)
    }

    fun onLauncherResumed() {
        val pkg = pendingPackage
        val startedAt = pendingStartedAt
        val wasGame = pendingIsGame
        pendingPackage = null
        pendingIsGame = false
        pendingStartedAt = 0L
        if (pkg == null || startedAt <= 0L) return
        if (!wasGame) return

        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 5_000L) return
        val minutes = max(1, (elapsed / 60_000L).toInt())
        val today = LocalDate.now().toString()
        val pt = _playtime.value
        val byDay = pt.byDay.toMutableMap().apply { put(today, (this[today] ?: 0) + minutes) }
        val totals = pt.totalByPackage.toMutableMap().apply { put(pkg, (this[pkg] ?: 0) + minutes) }
        val last = pt.lastPlayed.toMutableMap().apply { put(pkg, System.currentTimeMillis()) }
        val next = pt.copy(byDay = byDay, totalByPackage = totals, lastPlayed = last)
        _playtime.value = next
        store.savePlaytime(next)
    }

    companion object {
        const val HIVE_SETTINGS_PACKAGE = "dev.hive.launcher.settings"
    }
}
