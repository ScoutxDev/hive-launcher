@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hive.launcher.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hive.launcher.data.AppInfo
import dev.hive.launcher.data.DockEntry
import dev.hive.launcher.data.IconStyle
import dev.hive.launcher.data.LauncherSettings
import dev.hive.launcher.data.PageConfig
import dev.hive.launcher.data.PageType
import dev.hive.launcher.data.UpdateInfo
import dev.hive.launcher.data.WidgetOption

@Composable
fun Modifier.tapToDismiss(onDismiss: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onDismiss,
)

/** Stops taps on the overlay card from reaching the dismissable scrim behind it. */
fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) {
    detectTapGestures { }
}

@Composable
fun FolderOverlay(
    folder: DockEntry,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onDismiss: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
) {
    val contained = folder.apps.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(28.dp))
                .consumeTaps()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(folder.name, color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
            }
            if (contained.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Empty folder", color = palette.inkMuted, fontSize = 12.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 76.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    gridItems(contained, key = { it.packageName }) { app ->
                        AppTile(
                            app = app,
                            settings = settings,
                            perAppStyle = perAppStyle,
                            customIcons = customIcons,
                            palette = palette,
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongClick(app) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PageEditorOverlay(
    pages: List<PageConfig>,
    palette: LauncherPalette,
    onDismiss: () -> Unit,
    onSave: (List<PageConfig>) -> Unit,
) {
    var draft by remember(pages) { mutableStateOf(pages) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
        ) {
            Text("Customize pages", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            draft.forEachIndexed { index, page ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Page ${index + 1}",
                            color = palette.inkMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(64.dp),
                        )
                        OutlinedTextField(
                            value = page.name,
                            onValueChange = { value ->
                                val updated = draft.toMutableList()
                                updated[index] = page.copy(name = value.take(14))
                                draft = updated
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PageType.entries.forEach { type ->
                            FilterChip(
                                selected = page.type == type,
                                onClick = {
                                    val updated = draft.toMutableList()
                                    updated[index] = page.copy(type = type)
                                    draft = updated
                                },
                                label = { Text(type.label, fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(6.dp))
                Button(onClick = { onSave(draft) }) { Text("Save") }
            }
        }
    }
}

@Composable
fun FolderEditorOverlay(
    apps: List<AppInfo>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onDismiss: () -> Unit,
    onAdd: (String, List<String>) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .padding(18.dp),
        ) {
            Text("New dock folder", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(14) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Folder name") },
            )
            Spacer(Modifier.height(8.dp))
            if (apps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No apps yet", color = palette.inkMuted, fontSize = 12.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 74.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItems(apps, key = { it.packageName }) { app ->
                        val isSelected = app.packageName in selected
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) palette.accent.copy(alpha = 0.18f) else Color.Transparent,
                                )
                                .border(
                                    if (isSelected) 1.dp else 0.dp,
                                    palette.accent,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    selected = if (app.packageName in selected) {
                                        selected - app.packageName
                                    } else {
                                        selected + app.packageName
                                    }
                                }
                                .padding(6.dp),
                        ) {
                            AppIcon(
                                app = app,
                                settings = settings,
                                perAppStyle = perAppStyle,
                                customIcons = customIcons,
                                palette = palette,
                                size = 42.dp,
                            )
                            if (settings.labels) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = app.label,
                                    color = palette.ink,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(6.dp))
                Button(onClick = { onAdd(name, selected.toList()) }) { Text("Add to dock") }
            }
        }
    }
}

@Composable
fun AppEditorOverlay(
    app: AppInfo,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onDismiss: () -> Unit,
    onStyleSelected: (IconStyle?) -> Unit,
    onUpload: (Uri) -> Unit,
    onClear: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUpload(uri)
    }
    val currentStyle = perAppStyle[app.packageName]
    val hasCustom = customIcons.containsKey(app.packageName)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Customize app", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(app.label, color = palette.inkMuted, fontSize = 11.sp)
                }
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(
                    app = app,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    palette = palette,
                    size = 64.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "ICON STYLE",
                        color = palette.inkMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = currentStyle == null,
                            onClick = { onStyleSelected(null) },
                            label = { Text("Default", fontSize = 11.sp) },
                        )
                        IconStyle.entries.forEach { style ->
                            FilterChip(
                                selected = currentStyle == style,
                                onClick = { onStyleSelected(style) },
                                label = { Text(style.label, fontSize = 11.sp) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniButton(text = "Upload", palette = palette) { picker.launch("image/*") }
                        MiniButton(text = "Remove", palette = palette, enabled = hasCustom, onClick = onClear)
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetPickerOverlay(
    availableWidgets: List<WidgetOption>,
    palette: LauncherPalette,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
    emptyMessage: String = "All widgets are already added",
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Add a widget",
                    color = palette.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(6.dp))
            if (availableWidgets.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(emptyMessage, color = palette.inkMuted, fontSize = 12.sp)
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    availableWidgets.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAdd(option.id) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    color = palette.ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = option.description,
                                    color = palette.inkMuted,
                                    fontSize = 10.sp,
                                )
                            }
                            Text(
                                text = "Add",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FolderNamePromptOverlay(
    palette: LauncherPalette,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .padding(20.dp),
        ) {
            Text(
                text = "Name your folder",
                color = palette.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Drag one app onto another to group them.",
                color = palette.inkMuted,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(14) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Folder name") },
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { onCreate(name) },
                    enabled = name.isNotBlank(),
                ) {
                    Text("Create")
                }
            }
        }
    }
}

@Composable
fun UpdateOverlay(
    currentVersion: String,
    version: String,
    downloading: Boolean,
    message: String?,
    palette: LauncherPalette,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(26.dp))
                .consumeTaps()
                .padding(20.dp),
        ) {
            Text(
                text = "Update available",
                color = palette.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Hive Launcher v$version is ready. You have v$currentVersion.",
                color = palette.inkMuted,
                fontSize = 12.sp,
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    color = palette.inkMuted,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Later") }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onUpdate,
                    enabled = !downloading,
                ) {
                    Text(if (downloading) "Downloading…" else "Update now")
                }
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    settings: LauncherSettings,
    palette: LauncherPalette,
    currentVersion: String,
    updateInfo: UpdateInfo?,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateMessage: String?,
    onDismiss: () -> Unit,
    onTheme: (String) -> Unit,
    onWallpaper: (String) -> Unit,
    onUploadWallpaper: (Uri) -> Unit,
    onClearWallpaper: () -> Unit,
    onIconStyle: (IconStyle) -> Unit,
    onLabels: (Boolean) -> Unit,
    onDockVisible: (Boolean) -> Unit,
    onGlassBlur: (Boolean) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onReset: () -> Unit,
    onRequestDefaultHome: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadWallpaper(uri)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapToDismiss(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.9f)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(28.dp))
                .consumeTaps()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Settings", color = palette.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(12.dp))
            SettingsCard(palette, "Appearance") {
                SettingRow("Theme", palette) {
                    SegmentPill("Dark", settings.theme == "dark", palette) { onTheme("dark") }
                    Spacer(Modifier.width(6.dp))
                    SegmentPill("Light", settings.theme == "light", palette) { onTheme("light") }
                }
                SettingRow("Wallpaper", palette) {
                    listOf("aurora", "sunset", "mint", "mono").forEach { preset ->
                        val selected = settings.customWallpaperPath == null && settings.wallpaper == preset
                        val blobs = wallpaperColors(preset, palette.dark).blobs
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(blobs))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) palette.accent else Color.White.copy(alpha = 0.25f),
                                    CircleShape,
                                )
                                .clickable { onWallpaper(preset) },
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
                SettingRow("Custom image", palette) {
                    MiniButton("Upload", palette) { picker.launch("image/*") }
                    Spacer(Modifier.width(8.dp))
                    MiniButton(
                        text = "Clear",
                        palette = palette,
                        enabled = settings.customWallpaperPath != null,
                        onClick = onClearWallpaper,
                    )
                }
                SettingRow("Icon style", palette) {
                    IconStyle.entries.forEach { style ->
                        SegmentPill(style.label, settings.iconStyle == style, palette) { onIconStyle(style) }
                        Spacer(Modifier.width(6.dp))
                    }
                }
                SettingRow("App labels", palette) {
                    TogglePill(settings.labels, palette) { onLabels(!settings.labels) }
                }
            }
            SettingsCard(palette, "Launcher") {
                SettingRow("Default home app", palette) {
                    MiniButton("Set default", palette) { onRequestDefaultHome() }
                }
            }
            SettingsCard(palette, "Dock") {
                SettingRow("Show dock", palette) {
                    TogglePill(settings.dockVisible, palette) { onDockVisible(!settings.dockVisible) }
                }
            }
            SettingsCard(palette, "Updates") {
                SettingRow("Installed version", palette) {
                    Text(
                        text = currentVersion,
                        color = palette.inkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                SettingRow("Check for updates", palette) {
                    MiniButton(
                        text = if (updateChecking) "Checking…" else "Check now",
                        palette = palette,
                        enabled = !updateChecking,
                    ) { onCheckUpdates() }
                }
                if (updateInfo != null) {
                    SettingRow("Update available", palette) {
                        MiniButton(
                            text = if (updateDownloading) "Downloading…" else "Install v${updateInfo.version}",
                            palette = palette,
                            enabled = !updateDownloading,
                        ) { onInstallUpdate(updateInfo) }
                    }
                }
                if (!updateMessage.isNullOrBlank()) {
                    Text(
                        text = updateMessage,
                        color = palette.inkMuted,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            SettingsCard(palette, "Performance") {
                SettingRow("Glass blur", palette) {
                    TogglePill(settings.glassBlur, palette) { onGlassBlur(!settings.glassBlur) }
                }
                SettingRow("Reduce motion", palette) {
                    TogglePill(settings.reduceMotion, palette) { onReduceMotion(!settings.reduceMotion) }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onReset) {
                Text("Reset customizations", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    palette: LauncherPalette,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.glass)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Text(
            text = title.uppercase(),
            color = palette.inkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun SettingRow(
    label: String,
    palette: LauncherPalette,
    control: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, content = control)
    }
}

@Composable
private fun SegmentPill(
    text: String,
    selected: Boolean,
    palette: LauncherPalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color.White.copy(alpha = 0.9f) else Color.Transparent)
            .border(
                1.dp,
                if (selected) Color.Transparent else palette.glassBorder,
                RoundedCornerShape(9.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFF0B1220) else palette.inkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TogglePill(
    value: Boolean,
    palette: LauncherPalette,
    onToggle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (value) Color(0xFF0A84FF) else palette.glass)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(999.dp))
            .clickable { onToggle() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (value) "On" else "Off",
            color = if (value) Color.White else palette.ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MiniButton(
    text: String,
    palette: LauncherPalette,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.glass)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = palette.ink.copy(alpha = if (enabled) 1f else 0.45f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
