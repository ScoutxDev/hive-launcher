package dev.hive.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.hive.launcher.data.ALL_WIDGET_OPTIONS
import dev.hive.launcher.data.AppInfo
import dev.hive.launcher.data.AppRepository
import dev.hive.launcher.data.BOTTOM_WIDGET_OPTIONS
import dev.hive.launcher.data.DockEntry
import dev.hive.launcher.data.IconStyle
import dev.hive.launcher.data.LauncherSettings
import dev.hive.launcher.data.LauncherStore
import dev.hive.launcher.data.PageConfig
import dev.hive.launcher.data.PlaytimeState
import dev.hive.launcher.data.UpdateInfo
import dev.hive.launcher.data.defaultPages
import dev.hive.launcher.data.fittingWidgets
import dev.hive.launcher.data.widgetsFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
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

    private val _editMode = MutableStateFlow(false)
    val editMode: StateFlow<Boolean> = _editMode.asStateFlow()

    private val _pageOrders = MutableStateFlow(store.loadPageOrders())
    val pageOrders: StateFlow<Map<Int, List<String>>> = _pageOrders.asStateFlow()

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _updateChecking = MutableStateFlow(false)
    val updateChecking: StateFlow<Boolean> = _updateChecking.asStateFlow()

    private val _updateDownloading = MutableStateFlow(false)
    val updateDownloading: StateFlow<Boolean> = _updateDownloading.asStateFlow()

    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()

    val currentVersion: String = runCatching {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        info.versionName ?: "0.0.0"
    }.getOrDefault("0.0.0")

    private var lastUpdateCheckAt: Long = 0L

    private var pendingPackage: String? = null
    private var pendingIsGame: Boolean = false
    private var pendingStartedAt: Long = 0L

    init {
        if (store.loadPages() == null) {
            store.savePages(defaultPages())
        }
        normalizeStoredWidgets()
        refreshApps()
        checkForUpdates()
    }

    private fun normalizeStoredWidgets() {
        val settings = _settings.value
        val top = settings.widgets
            .distinct()
            .filter { id -> ALL_WIDGET_OPTIONS.any { it.id == id } }
            .let { ids -> if (widgetsFit(ids)) ids else fittingWidgets(ids) }
        val bottom = settings.bottomWidgets
            .distinct()
            .filter { id -> BOTTOM_WIDGET_OPTIONS.any { it.id == id } }
        if (top != settings.widgets || bottom != settings.bottomWidgets) {
            updateSettings { it.copy(widgets = top, bottomWidgets = bottom) }
        }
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
        if (value.isNotBlank()) _editMode.value = false
    }

    fun setEditMode(enabled: Boolean) {
        _editMode.value = enabled
    }

    fun setPageEditorVisible(visible: Boolean) {
        _showPageEditor.value = visible
    }

    fun addWidget(id: String) {
        if (ALL_WIDGET_OPTIONS.none { it.id == id }) return
        if (id in _settings.value.widgets) return
        val next = _settings.value.widgets + id
        if (!widgetsFit(next)) return
        updateSettings { it.copy(widgets = next) }
    }

    fun removeWidget(id: String) {
        updateSettings { it.copy(widgets = it.widgets.filterNot { widget -> widget == id }) }
    }

    fun setWidgetOrder(order: List<String>) {
        val normalized = order
            .distinct()
            .filter { id -> ALL_WIDGET_OPTIONS.any { it.id == id } }
        if (!widgetsFit(normalized)) return
        updateSettings { it.copy(widgets = normalized) }
    }

    fun addBottomWidget(id: String) {
        if (BOTTOM_WIDGET_OPTIONS.none { it.id == id }) return
        if (id in _settings.value.bottomWidgets) return
        updateSettings { it.copy(bottomWidgets = it.bottomWidgets + id) }
    }

    fun removeBottomWidget(id: String) {
        updateSettings { it.copy(bottomWidgets = it.bottomWidgets.filterNot { widget -> widget == id }) }
    }

    fun setBottomWidgetOrder(order: List<String>) {
        val normalized = order
            .distinct()
            .filter { id -> BOTTOM_WIDGET_OPTIONS.any { it.id == id } }
        updateSettings { it.copy(bottomWidgets = normalized) }
    }

    fun setPageOrder(pageIndex: Int, order: List<String>) {
        val next = _pageOrders.value.toMutableMap().apply { put(pageIndex, order) }
        _pageOrders.value = next
        store.savePageOrders(next)
    }

    fun reorderDock(newDock: List<DockEntry>) {
        _dock.value = newDock
        store.saveDock(newDock)
    }

    /**
     * Drops one dock app onto another: both are removed from the dock and a
     * named folder is placed where the first of them lived.
     */
    fun createFolderFromDockApps(sourcePackage: String, targetPackage: String, name: String) {
        if (sourcePackage == targetPackage) return
        val dock = _dock.value
        val sourceIndex = dock.indexOfFirst { !it.isFolder && it.name == sourcePackage }
        val targetIndex = dock.indexOfFirst { !it.isFolder && it.name == targetPackage }
        if (sourceIndex < 0 || targetIndex < 0) return

        val baseName = name.trim().take(14).ifEmpty { "Folder" }
        var uniqueName = baseName
        var suffix = 2
        while (dock.any { it.isFolder && it.name == uniqueName }) {
            val tail = " $suffix"
            uniqueName = baseName.take((14 - tail.length).coerceAtLeast(1)) + tail
            suffix++
        }

        val folder = DockEntry.folder(uniqueName, listOf(sourcePackage, targetPackage))
        val insertAt = minOf(sourceIndex, targetIndex)
        val nextDock = mutableListOf<DockEntry>()
        dock.forEachIndexed { index, entry ->
            val isDroppedApp = !entry.isFolder &&
                (entry.name == sourcePackage || entry.name == targetPackage)
            if (isDroppedApp) {
                if (index == insertAt) nextDock.add(folder)
            } else {
                nextDock.add(entry)
            }
        }
        _dock.value = nextDock
        store.saveDock(nextDock)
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
        _editMode.value = false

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

        _pageOrders.value = emptyMap()
        store.savePageOrders(emptyMap())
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

    // ---- updates ----

    fun checkForUpdates(force: Boolean = false) {
        if (_updateChecking.value) return
        val now = System.currentTimeMillis()
        if (!force && now - lastUpdateCheckAt < 6 * 60 * 60 * 1000L) return
        lastUpdateCheckAt = now
        _updateChecking.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val latest = runCatching { fetchLatestUpdate() }.getOrNull()
            withContext(Dispatchers.Main) {
                _updateChecking.value = false
                if (latest == null) {
                    _updateMessage.value = "Couldn't check for updates"
                    return@withContext
                }
                if (isNewerVersion(latest.version, currentVersion)) {
                    _updateInfo.value = latest
                    _updateMessage.value = "Update available: v${latest.version}"
                } else {
                    _updateInfo.value = null
                    _updateMessage.value = "You're up to date"
                }
            }
        }
    }

    fun downloadAndInstallUpdate(info: UpdateInfo) {
        if (_updateDownloading.value) return
        if (info.downloadUrl.isBlank()) {
            openReleasePage(info.releaseUrl)
            return
        }
        _updateDownloading.value = true
        _updateMessage.value = "Downloading update…"
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "updates").apply { mkdirs() }
            val file = File(dir, "hive-launcher-${info.version}.apk")
            val ok = downloadFile(info.downloadUrl, file)
            withContext(Dispatchers.Main) {
                _updateDownloading.value = false
                if (ok) {
                    _updateMessage.value = "Update downloaded — opening installer"
                    launchInstaller(file)
                } else {
                    _updateMessage.value = "Update download failed"
                }
            }
        }
    }

    private fun fetchLatestUpdate(): UpdateInfo? {
        val connection = URL("https://api.github.com/repos/ScoutxDev/hive-launcher/releases/latest")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "HiveLauncher")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val version = json.optString("tag_name", "").trim().removePrefix("v")
            if (version.isEmpty()) return null

            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        if (apkUrl.isNotEmpty()) break
                    }
                }
            }
            return UpdateInfo(
                version = version,
                downloadUrl = apkUrl,
                releaseUrl = json.optString("html_url", ""),
            )
        } catch (_: Exception) {
            return null
        } finally {
            connection.disconnect()
        }
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = Regex("\\d+").findAll(latest)
            .map { it.value.toIntOrNull() ?: 0 }.toList()
        val currentParts = Regex("\\d+").findAll(current)
            .map { it.value.toIntOrNull() ?: 0 }.toList()
        val size = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until size) {
            val a = latestParts.getOrElse(i) { 0 }
            val b = currentParts.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun downloadFile(urlString: String, dest: File): Boolean {
        var current = urlString
        repeat(6) {
            val connection = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "HiveLauncher")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) return false
                current = URL(URL(current), location).toString()
            } else if (code == 200) {
                return try {
                    connection.inputStream.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                } catch (_: Exception) {
                    false
                } finally {
                    connection.disconnect()
                }
            } else {
                connection.disconnect()
                return false
            }
        }
        return false
    }

    private fun launchInstaller(file: File) {
        val context = appContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(settingsIntent) }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun openReleasePage(url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    companion object {
        const val HIVE_SETTINGS_PACKAGE = "dev.hive.launcher.settings"
    }
}
