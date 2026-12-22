package dev.hive.launcher.data

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A single launchable app shown in the home grid.
 */
data class AppInfo(
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val icon: ImageBitmap?,
)
