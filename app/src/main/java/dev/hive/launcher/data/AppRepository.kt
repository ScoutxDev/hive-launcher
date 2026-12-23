package dev.hive.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Queries the PackageManager for launchable apps and converts their icons into
 * ImageBitmaps for Compose.
 */
object AppRepository {

    private val emulatorHints = listOf(
        "retroarch", "dolphin", "ppsspp", "duckstation", "aether", "melonds", "citra",
        "mupen", "flycast", "redream", "reicast", "yaba", "pizza", "emulator", "epsxe",
    )

    fun loadLaunchableApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val selfPackage = context.packageName

        return resolved
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val packageName = activityInfo.packageName
                if (packageName == selfPackage) return@mapNotNull null

                val label = resolveInfo.loadLabel(pm).toString()
                val isGame = activityInfo.applicationInfo?.category == ApplicationInfo.CATEGORY_GAME ||
                    isEmulator(packageName, label)

                AppInfo(
                    label = label,
                    packageName = packageName,
                    componentName = ComponentName(packageName, activityInfo.name),
                    icon = resolveInfo.loadIcon(pm).toImageBitmap(),
                    isGame = isGame,
                    glyph = glyphFor(packageName, label, isGame),
                    isHiveSettings = false,
                )
            }
            .distinctBy { it.componentName.flattenToString() }
            .sortedBy { it.label.lowercase() }
    }

    private fun isEmulator(packageName: String, label: String): Boolean {
        val pkg = packageName.lowercase()
        val lbl = label.lowercase()
        return emulatorHints.any { pkg.contains(it) || lbl.contains(it) }
    }

    /** Picks a simple outline glyph for the monochrome/minimal icon style. */
    private fun glyphFor(packageName: String, label: String, isGame: Boolean): String {
        val pkg = packageName.lowercase()
        val lbl = label.lowercase()
        return when {
            pkg.contains("retroarch") || lbl.contains("retroarch") -> "gamepad"
            pkg.contains("dolphin") || lbl.contains("dolphin") -> "screen"
            pkg.contains("ppsspp") || lbl.contains("ppsspp") -> "handheld"
            lbl.contains("settings") || pkg.contains("settings") || lbl.contains("设置") -> "gear"
            lbl.contains("files") || pkg.contains("documentsui") || lbl.contains("文件") -> "folder"
            lbl.contains("camera") || pkg.contains("camera") || lbl.contains("相机") -> "camera"
            lbl.contains("photo") || lbl.contains("gallery") || pkg.contains("gallery") || lbl.contains("相册") -> "image"
            lbl.contains("music") || lbl.contains("audio") || lbl.contains("音乐") -> "music"
            lbl.contains("clock") || lbl.contains("alarm") || pkg.contains("deskclock") || lbl.contains("时钟") -> "clock"
            lbl.contains("calculator") || pkg.contains("calculator") || lbl.contains("计算器") -> "calculator"
            lbl.contains("notes") || lbl.contains("note ") || lbl.contains("keep") || lbl.contains("笔记") -> "note"
            lbl.contains("store") || lbl.contains("market") || lbl.contains("shop") || lbl.contains("商店") -> "bag"
            lbl.contains("browser") || lbl.contains("chrome") || lbl.contains("internet") || lbl.contains("浏览器") -> "globe"
            isGame -> "gamepad"
            else -> "apps"
        }
    }
}

private fun Drawable.toImageBitmap(): ImageBitmap {
    if (this is BitmapDrawable) {
        bitmap?.let { return it.asImageBitmap() }
    }
    val width = if (intrinsicWidth > 0) intrinsicWidth else 256
    val height = if (intrinsicHeight > 0) intrinsicHeight else 256
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, width, height)
    draw(canvas)
    return bitmap.asImageBitmap()
}
