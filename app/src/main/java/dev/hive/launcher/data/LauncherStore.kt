package dev.hive.launcher.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Small SharedPreferences-backed store. Everything is local to the device;
 * custom image files live in the app's internal files directory.
 */
class LauncherStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("hive_launcher", Context.MODE_PRIVATE)

    fun loadSettings(): LauncherSettings = LauncherSettings(
        theme = prefs.getString("theme", "dark") ?: "dark",
        wallpaper = prefs.getString("wallpaper", "aurora") ?: "aurora",
        iconStyle = IconStyle.fromKey(prefs.getString("icon_style", null)),
        labels = prefs.getBoolean("labels", true),
        dockVisible = prefs.getBoolean("dock_visible", true),
        glassBlur = prefs.getBoolean("glass_blur", true),
        reduceMotion = prefs.getBoolean("reduce_motion", false),
        customWallpaperPath = prefs.getString("custom_wallpaper", null),
        widgets = loadWidgets(),
        bottomWidgets = loadBottomWidgets(),
    )

    fun saveSettings(settings: LauncherSettings) {
        prefs.edit()
            .putString("theme", settings.theme)
            .putString("wallpaper", settings.wallpaper)
            .putString("icon_style", settings.iconStyle.key)
            .putBoolean("labels", settings.labels)
            .putBoolean("dock_visible", settings.dockVisible)
            .putBoolean("glass_blur", settings.glassBlur)
            .putBoolean("reduce_motion", settings.reduceMotion)
            .putString("custom_wallpaper", settings.customWallpaperPath)
            .putString("widgets", writeStringList(settings.widgets).toString())
            .putString("bottom_widgets", writeStringList(settings.bottomWidgets).toString())
            .apply()
    }

    private fun loadWidgets(): List<String> {
        val raw = prefs.getString("widgets", null) ?: return DEFAULT_WIDGETS
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotEmpty()) result.add(value)
            }
            result
        } catch (_: Exception) {
            DEFAULT_WIDGETS
        }
    }

    private fun loadBottomWidgets(): List<String> {
        val raw = prefs.getString("bottom_widgets", null) ?: return DEFAULT_BOTTOM_WIDGETS
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotEmpty()) result.add(value)
            }
            result
        } catch (_: Exception) {
            DEFAULT_BOTTOM_WIDGETS
        }
    }

    fun loadPageOrders(): Map<Int, List<String>> {
        val raw = prefs.getString("page_orders", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Int, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val index = key.toIntOrNull() ?: continue
                val array = obj.optJSONArray(key) ?: continue
                val packages = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    val value = array.optString(i, "")
                    if (value.isNotEmpty()) packages.add(value)
                }
                result[index] = packages
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun savePageOrders(orders: Map<Int, List<String>>) {
        val obj = JSONObject()
        orders.forEach { (index, packages) ->
            obj.put(index.toString(), writeStringList(packages))
        }
        prefs.edit().putString("page_orders", obj.toString()).apply()
    }

    private fun writeStringList(values: List<String>): JSONArray {
        val array = JSONArray()
        values.forEach { array.put(it) }
        return array
    }

    fun loadPages(): List<PageConfig>? {
        val raw = prefs.getString("pages", null) ?: return null
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<PageConfig>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                result.add(
                    PageConfig(
                        name = item.optString("name", "Page ${i + 1}"),
                        type = PageType.fromKey(item.optString("type", "")),
                    ),
                )
            }
            if (result.isEmpty()) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun savePages(pages: List<PageConfig>) {
        val array = JSONArray()
        pages.forEach { array.put(JSONObject().put("name", it.name).put("type", it.type.key)) }
        prefs.edit().putString("pages", array.toString()).apply()
    }

    fun loadDock(): List<DockEntry>? {
        val raw = prefs.getString("dock", null) ?: return null
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<DockEntry>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val name = item.optString("name", "")
                if (name.isEmpty()) continue
                val appsArray = item.optJSONArray("apps")
                val apps = mutableListOf<String>()
                if (appsArray != null) {
                    for (j in 0 until appsArray.length()) {
                        val value = appsArray.optString(j, "")
                        if (value.isNotEmpty()) apps.add(value)
                    }
                }
                result.add(
                    DockEntry(
                        type = item.optString("type", "app"),
                        name = name,
                        apps = apps,
                    ),
                )
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    fun saveDock(dock: List<DockEntry>) {
        val array = JSONArray()
        dock.forEach { entry ->
            val apps = JSONArray()
            entry.apps.forEach { apps.put(it) }
            array.put(
                JSONObject()
                    .put("type", entry.type)
                    .put("name", entry.name)
                    .put("apps", apps),
            )
        }
        prefs.edit().putString("dock", array.toString()).apply()
    }

    fun isDockInitialized(): Boolean = prefs.getBoolean("dock_initialized", false)
    fun markDockInitialized() {
        prefs.edit().putBoolean("dock_initialized", true).apply()
    }

    fun loadPerAppStyle(): Map<String, IconStyle> {
        val raw = prefs.getString("per_app_style", "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, IconStyle>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = IconStyle.fromKey(obj.optString(key, ""))
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun savePerAppStyle(styles: Map<String, IconStyle>) {
        val obj = JSONObject()
        styles.forEach { (key, value) -> obj.put(key, value.key) }
        prefs.edit().putString("per_app_style", obj.toString()).apply()
    }

    fun loadCustomIcons(): Map<String, String> {
        val raw = prefs.getString("custom_icons", "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optString(key, "")
                if (value.isNotEmpty()) result[key] = value
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveCustomIcons(icons: Map<String, String>) {
        val obj = JSONObject()
        icons.forEach { (key, value) -> obj.put(key, value) }
        prefs.edit().putString("custom_icons", obj.toString()).apply()
    }

    fun loadRecent(): List<String> {
        val raw = prefs.getString("recent", "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotEmpty()) result.add(value)
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecent(recent: List<String>) {
        val array = JSONArray()
        recent.forEach { array.put(it) }
        prefs.edit().putString("recent", array.toString()).apply()
    }

    fun loadPlaytime(): PlaytimeState {
        val raw = prefs.getString("playtime", null) ?: return PlaytimeState()
        return try {
            val obj = JSONObject(raw)
            PlaytimeState(
                byDay = readIntMap(obj.optJSONObject("byDay")),
                totalByPackage = readIntMap(obj.optJSONObject("total")),
                lastPlayed = readLongMap(obj.optJSONObject("last")),
            )
        } catch (_: Exception) {
            PlaytimeState()
        }
    }

    fun savePlaytime(state: PlaytimeState) {
        val obj = JSONObject()
            .put("byDay", writeIntMap(state.byDay))
            .put("total", writeIntMap(state.totalByPackage))
            .put("last", writeLongMap(state.lastPlayed))
        prefs.edit().putString("playtime", obj.toString()).apply()
    }

    /**
     * Copies an image picked from the device into internal storage so the
     * launcher owns it and does not depend on a transient content URI.
     */
    fun importImage(uri: Uri, fileName: String): String? {
        return try {
            val target = File(appContext.filesDir, fileName)
            val input = appContext.contentResolver.openInputStream(uri) ?: return null
            input.use { source ->
                target.outputStream().use { sink -> source.copyTo(sink) }
            }
            target.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).delete()
        } catch (_: Exception) {
            // Ignore cleanup failures.
        }
    }

    private fun readIntMap(obj: JSONObject?): Map<String, Int> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = obj.optInt(key, 0)
        }
        return result
    }

    private fun readLongMap(obj: JSONObject?): Map<String, Long> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = obj.optLong(key, 0L)
        }
        return result
    }

    private fun writeIntMap(map: Map<String, Int>): JSONObject {
        val obj = JSONObject()
        map.forEach { (key, value) -> obj.put(key, value) }
        return obj
    }

    private fun writeLongMap(map: Map<String, Long>): JSONObject {
        val obj = JSONObject()
        map.forEach { (key, value) -> obj.put(key, value) }
        return obj
    }
}
