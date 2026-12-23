package dev.hive.launcher.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Monitor
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.hive.launcher.LauncherViewModel
import dev.hive.launcher.data.ALL_WIDGET_OPTIONS
import dev.hive.launcher.data.AppInfo
import dev.hive.launcher.data.BOTTOM_WIDGET_OPTIONS
import dev.hive.launcher.data.DockEntry
import dev.hive.launcher.data.IconStyle
import dev.hive.launcher.data.LauncherSettings
import dev.hive.launcher.data.PageType
import dev.hive.launcher.data.PlaytimeState
import dev.hive.launcher.data.WIDGET_GRID_COLUMNS
import dev.hive.launcher.data.WIDGET_GRID_ROWS
import dev.hive.launcher.data.widgetPlacements
import dev.hive.launcher.data.widgetsFit
import dev.hive.launcher.ui.theme.HiveLauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

data class LauncherPalette(
    val dark: Boolean,
    val ink: Color,
    val inkMuted: Color,
    val glass: Color,
    val glassBorder: Color,
    val scrim: Color,
    val accent: Color,
    val card: Color,
)

private fun launcherPalette(dark: Boolean): LauncherPalette = if (dark) {
    LauncherPalette(
        dark = true,
        ink = Color.White,
        inkMuted = Color.White.copy(alpha = 0.72f),
        glass = Color.White.copy(alpha = 0.13f),
        glassBorder = Color.White.copy(alpha = 0.22f),
        scrim = Color(0xFF080B12).copy(alpha = 0.94f),
        accent = Color(0xFFFFC94A),
        card = Color(0xFF121722),
    )
} else {
    LauncherPalette(
        dark = false,
        ink = Color(0xFF0B1220),
        inkMuted = Color(0xFF0B1220).copy(alpha = 0.62f),
        glass = Color.White.copy(alpha = 0.55f),
        glassBorder = Color.White.copy(alpha = 0.8f),
        scrim = Color(0xFFF8FAFF).copy(alpha = 0.95f),
        accent = Color(0xFFFFB703),
        card = Color(0xFFF7F9FC),
    )
}

data class WallpaperColors(
    val background: List<Color>,
    val blobs: List<Color>,
)

class DragController {
    var activeKey by mutableStateOf<String?>(null)
    var dragOffset by mutableStateOf(Offset.Zero)
    var pointerRoot by mutableStateOf(Offset.Zero)
    val bounds = mutableStateMapOf<String, Rect>()
}

@Composable
private fun rememberEditWiggle(): State<Float> =
    rememberInfiniteTransition(label = "edit-mode").animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "edit-mode-angle",
    )

fun wallpaperColors(preset: String, dark: Boolean): WallpaperColors {
    val darkBg = listOf(Color(0xFF060A18), Color(0xFF0B1330), Color(0xFF05070E))
    val lightBg = listOf(Color(0xFFEEF3FF), Color(0xFFF7F0FF), Color(0xFFE9F6FF))
    val darkMono = listOf(Color(0xFF0F0F0F), Color(0xFF1B1B1B), Color(0xFF050505))
    val lightMono = listOf(Color(0xFFF2F2F2), Color(0xFFE6E6E6), Color(0xFFFAFAFA))

    val background = when {
        preset == "mono" && dark -> darkMono
        preset == "mono" -> lightMono
        dark -> darkBg
        else -> lightBg
    }
    val blobs = when (preset) {
        "sunset" -> if (dark) {
            listOf(Color(0xFFFF9D5C), Color(0xFFFF5EA8), Color(0xFF9B6BFF))
        } else {
            listOf(Color(0xFFFFD2B0), Color(0xFFFFC4D8), Color(0xFFD6C6FF))
        }
        "mint" -> if (dark) {
            listOf(Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFA3E635))
        } else {
            listOf(Color(0xFF9EE7FF), Color(0xFFB8FFD9), Color(0xFFE4FFB3))
        }
        "mono" -> if (dark) {
            listOf(Color(0xFF9AA4B2), Color(0xFF4B5563), Color(0xFF6B7280))
        } else {
            listOf(Color(0xFFD1D5DB), Color(0xFF9CA3AF), Color(0xFFE5E7EB))
        }
        else -> if (dark) {
            listOf(Color(0xFF2F7BFF), Color(0xFFB14BFF), Color(0xFF22D3EE))
        } else {
            listOf(Color(0xFFFFC2E2), Color(0xFFB8D4FF), Color(0xFFC8FFF0))
        }
    }
    return WallpaperColors(background, blobs)
}

@Composable
fun LauncherScreen(
    viewModel: LauncherViewModel = viewModel(),
    showControlPanel: Boolean = true,
    onRequestDefaultHome: () -> Unit = {},
) {
    val apps by viewModel.apps.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val pages by viewModel.pages.collectAsState()
    val dock by viewModel.dock.collectAsState()
    val perAppStyle by viewModel.perAppStyle.collectAsState()
    val customIcons by viewModel.customIcons.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val playtime by viewModel.playtime.collectAsState()
    val activePage by viewModel.activePage.collectAsState()
    val query by viewModel.query.collectAsState()
    val showPageEditor by viewModel.showPageEditor.collectAsState()
    val editMode by viewModel.editMode.collectAsState()
    val pageOrders by viewModel.pageOrders.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
    val updateChecking by viewModel.updateChecking.collectAsState()
    val updateDownloading by viewModel.updateDownloading.collectAsState()
    val updateMessage by viewModel.updateMessage.collectAsState()

    val dark = settings.theme != "light"
    val palette = remember(dark) { launcherPalette(dark) }

    var showSettings by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<AppInfo?>(null) }
    var openFolderName by remember { mutableStateOf<String?>(null) }
    var dismissedUpdateVersion by remember { mutableStateOf<String?>(null) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showBottomWidgetPicker by remember { mutableStateOf(false) }
    var pendingFolderApps by remember { mutableStateOf<Pair<String, String>?>(null) }

    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    if (!view.isInEditMode) {
        SideEffect {
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val searchText = query.trim()
    val showingSearch = searchText.isNotEmpty()

    val launchOrOpen: (AppInfo) -> Unit = { app ->
        if (app.isHiveSettings) {
            showSettings = true
        } else {
            viewModel.launchApp(app)
        }
    }
    val handleAppTap: (AppInfo) -> Unit = { app ->
        if (editMode) editingApp = app else launchOrOpen(app)
    }
    val handleAppLongPress: (AppInfo) -> Unit = { viewModel.setEditMode(true) }

    val wiggle = rememberEditWiggle()

    HiveLauncherTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize()) {
            Wallpaper(settings = settings, palette = palette, modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    val pagerState = rememberPagerState(
                        initialPage = activePage,
                        pageCount = { pages.size.coerceAtLeast(1) },
                    )
                    LaunchedEffect(activePage) {
                        if (pages.isNotEmpty() && activePage in pages.indices &&
                            pagerState.currentPage != activePage
                        ) {
                            pagerState.scrollToPage(activePage)
                        }
                    }
                    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, pages.size) {
                        if (!pagerState.isScrollInProgress) {
                            val settled = pagerState.currentPage
                            if (settled in pages.indices && settled != activePage) {
                                viewModel.setActivePage(settled)
                            }
                        }
                    }

                    if (showingSearch) {
                        AppsGrid(
                            apps = apps.filter { it.label.contains(searchText, ignoreCase = true) },
                            settings = settings,
                            perAppStyle = perAppStyle,
                            customIcons = customIcons,
                            palette = palette,
                            onAppClick = handleAppTap,
                            onAppLongClick = { },
                            editMode = false,
                            wiggle = wiggle,
                            onReorder = { },
                        )
                    } else if (pages.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = !editMode,
                        ) { pageIndex ->
                            val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                            when (page.type) {
                                PageType.WIDGETS -> WidgetsDashboard(
                                    apps = apps,
                                    recent = recent,
                                    playtime = playtime,
                                    settings = settings,
                                    perAppStyle = perAppStyle,
                                    customIcons = customIcons,
                                    palette = palette,
                                    onLaunch = launchOrOpen,
                                    editMode = editMode,
                                    wiggle = wiggle,
                                    onEnterEditMode = { viewModel.setEditMode(true) },
                                    onRemoveWidget = viewModel::removeWidget,
                                    onReorderWidgets = viewModel::setWidgetOrder,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                else -> AppsGrid(
                                    apps = orderApps(
                                        pageBaseApps(apps, page.type),
                                        pageOrders[pageIndex],
                                    ),
                                    settings = settings,
                                    perAppStyle = perAppStyle,
                                    customIcons = customIcons,
                                    palette = palette,
                                    onAppClick = handleAppTap,
                                    onAppLongClick = handleAppLongPress,
                                    editMode = editMode,
                                    wiggle = wiggle,
                                    onReorder = { newOrder ->
                                        viewModel.setPageOrder(pageIndex, newOrder)
                                    },
                                )
                            }
                        }
                    }

                    if (editMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.card.copy(alpha = 0.92f))
                                .border(1.dp, palette.glassBorder, RoundedCornerShape(999.dp))
                                .tapToDismiss { viewModel.setEditMode(false) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Done",
                                color = palette.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.card.copy(alpha = 0.92f))
                                .border(1.dp, palette.glassBorder, CircleShape)
                                .clickable { showWidgetPicker = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add widget",
                                tint = palette.ink,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                if (settings.dockVisible && dock.isNotEmpty()) {
                    Dock(
                        dock = dock,
                        apps = apps,
                        settings = settings,
                        perAppStyle = perAppStyle,
                        customIcons = customIcons,
                        palette = palette,
                        onAppClick = handleAppTap,
                        onAppLongClick = handleAppLongPress,
                        onFolderClick = { entry -> openFolderName = entry.name },
                        editMode = editMode,
                        wiggle = wiggle,
                        onReorderDock = viewModel::reorderDock,
                        onDropAppsTogether = { source, target ->
                            pendingFolderApps = source to target
                        },
                    )
                }

                if (showControlPanel) {
                    BottomControlPanel(
                        pages = pages,
                        activePage = activePage,
                        query = query,
                        palette = palette,
                        apps = apps,
                        settings = settings,
                        perAppStyle = perAppStyle,
                        customIcons = customIcons,
                        recent = recent,
                        onAppClick = launchOrOpen,
                        editMode = editMode,
                        wiggle = wiggle,
                        onEnterEditMode = { viewModel.setEditMode(true) },
                        onReorderBottomWidgets = viewModel::setBottomWidgetOrder,
                        onRemoveBottomWidget = viewModel::removeBottomWidget,
                        onAddBottomWidget = { showBottomWidgetPicker = true },
                        onPageSelected = { index ->
                            viewModel.setActivePage(index)
                            viewModel.setQuery("")
                        },
                        onQueryChange = viewModel::setQuery,
                        onEditPages = { viewModel.setPageEditorVisible(true) },
                    )
                }
            }

            val folder = openFolderName?.let { name -> dock.firstOrNull { it.isFolder && it.name == name } }
            if (folder != null) {
                FolderOverlay(
                    folder = folder,
                    apps = apps,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    palette = palette,
                    onDismiss = { openFolderName = null },
                    onAppClick = { app ->
                        openFolderName = null
                        launchOrOpen(app)
                    },
                    onAppLongClick = { app ->
                        openFolderName = null
                        editingApp = app
                    },
                )
            }

            editingApp?.let { app ->
                AppEditorOverlay(
                    app = app,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    palette = palette,
                    onDismiss = { editingApp = null },
                    onStyleSelected = { style -> viewModel.setPerAppStyle(app.packageName, style) },
                    onUpload = { uri -> viewModel.setCustomIcon(app.packageName, uri) },
                    onClear = { viewModel.clearCustomIcon(app.packageName) },
                )
            }

            if (showPageEditor) {
                PageEditorOverlay(
                    pages = pages,
                    palette = palette,
                    onDismiss = { viewModel.setPageEditorVisible(false) },
                    onSave = { newPages ->
                        viewModel.updatePages(newPages)
                        viewModel.setPageEditorVisible(false)
                    },
                )
            }

            if (showSettings) {
                SettingsOverlay(
                    settings = settings,
                    palette = palette,
                    currentVersion = viewModel.currentVersion,
                    updateInfo = updateInfo,
                    updateChecking = updateChecking,
                    updateDownloading = updateDownloading,
                    updateMessage = updateMessage,
                    onDismiss = { showSettings = false },
                    onTheme = viewModel::setTheme,
                    onWallpaper = viewModel::setWallpaper,
                    onUploadWallpaper = viewModel::setCustomWallpaper,
                    onClearWallpaper = viewModel::clearCustomWallpaper,
                    onIconStyle = viewModel::setIconStyle,
                    onLabels = viewModel::setLabels,
                    onDockVisible = viewModel::setDockVisible,
                    onGlassBlur = viewModel::setGlassBlur,
                    onReduceMotion = viewModel::setReduceMotion,
                    onReset = viewModel::resetCustomizations,
                    onRequestDefaultHome = onRequestDefaultHome,
                    onCheckUpdates = { viewModel.checkForUpdates(force = true) },
                    onInstallUpdate = { info -> viewModel.downloadAndInstallUpdate(info) },
                )
            }

            if (showWidgetPicker) {
                val availableTopWidgets = remember(settings.widgets) {
                    ALL_WIDGET_OPTIONS.filter { option ->
                        option.id !in settings.widgets &&
                            widgetsFit(settings.widgets + option.id)
                    }
                }
                val allTopWidgetsAdded = remember(settings.widgets) {
                    ALL_WIDGET_OPTIONS.all { option -> option.id in settings.widgets }
                }
                WidgetPickerOverlay(
                    availableWidgets = availableTopWidgets,
                    palette = palette,
                    emptyMessage = if (allTopWidgetsAdded) {
                        "All widgets are already added"
                    } else {
                        "No room. Remove a widget first."
                    },
                    onAdd = { id ->
                        viewModel.addWidget(id)
                        showWidgetPicker = false
                        if (pages.getOrNull(activePage)?.type != PageType.WIDGETS) {
                            val widgetPage = pages.indexOfFirst { it.type == PageType.WIDGETS }
                            if (widgetPage >= 0) {
                                viewModel.setActivePage(widgetPage)
                                viewModel.setQuery("")
                            }
                        }
                    },
                    onDismiss = { showWidgetPicker = false },
                )
            }

            if (showBottomWidgetPicker) {
                WidgetPickerOverlay(
                    availableWidgets = BOTTOM_WIDGET_OPTIONS.filter { option ->
                        option.id !in settings.bottomWidgets
                    },
                    palette = palette,
                    onAdd = { id ->
                        viewModel.addBottomWidget(id)
                        showBottomWidgetPicker = false
                    },
                    onDismiss = { showBottomWidgetPicker = false },
                )
            }

            pendingFolderApps?.let { (source, target) ->
                FolderNamePromptOverlay(
                    palette = palette,
                    onDismiss = { pendingFolderApps = null },
                    onCreate = { name ->
                        viewModel.createFolderFromDockApps(source, target, name)
                        pendingFolderApps = null
                    },
                )
            }

            updateInfo?.let { info ->
                if (info.version != dismissedUpdateVersion) {
                    UpdateOverlay(
                        currentVersion = viewModel.currentVersion,
                        version = info.version,
                        downloading = updateDownloading,
                        message = updateMessage,
                        palette = palette,
                        onUpdate = { viewModel.downloadAndInstallUpdate(info) },
                        onDismiss = { dismissedUpdateVersion = info.version },
                    )
                }
            }
        }
    }
}

@Composable
fun Wallpaper(
    settings: LauncherSettings,
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
) {
    val colors = remember(settings.wallpaper, palette.dark) {
        wallpaperColors(settings.wallpaper, palette.dark)
    }
    val transition = rememberInfiniteTransition(label = "wallpaper")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wallpaper-progress",
    )
    val t = if (settings.reduceMotion) 0.5f else progress
    val customBitmap = rememberBitmap(settings.customWallpaperPath)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (settings.glassBlur) Modifier.blur(18.dp) else Modifier),
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = colors.background,
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    size = size,
                )
                val w = size.width
                val h = size.height
                val c0 = Offset(w * (0.18f + 0.05f * t), h * 0.18f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.blobs[0].copy(alpha = 0.85f), Color.Transparent),
                        center = c0,
                        radius = w * 0.6f,
                    ),
                    radius = w * 0.6f,
                    center = c0,
                )
                val c1 = Offset(w * (0.82f - 0.04f * t), h * 0.32f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.blobs[1].copy(alpha = 0.8f), Color.Transparent),
                        center = c1,
                        radius = w * 0.55f,
                    ),
                    radius = w * 0.55f,
                    center = c1,
                )
                val c2 = Offset(w * (0.55f + 0.06f * t), h * 0.95f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.blobs[2].copy(alpha = 0.75f), Color.Transparent),
                        center = c2,
                        radius = w * 0.65f,
                    ),
                    radius = w * 0.65f,
                    center = c2,
                )
            }
        }
    }
}

@Composable
fun rememberBitmap(path: String?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    return bitmap
}

@Composable
fun AppIcon(
    app: AppInfo,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    iconTint: Color = palette.ink,
) {
    val style = perAppStyle[app.packageName] ?: settings.iconStyle
    val customBitmap = rememberBitmap(customIcons[app.packageName])
    val isBitmap = customBitmap != null || (style == IconStyle.COLOR && app.icon != null)
    val containerBg = if (isBitmap) {
        Color.Transparent
    } else if (palette.dark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.White.copy(alpha = 0.6f)
    }
    val borderColor = if (palette.dark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerBg)
            .border(1.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            customBitmap != null -> Image(
                bitmap = customBitmap,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            style == IconStyle.COLOR && app.icon != null -> Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            style == IconStyle.GENERIC -> Icon(
                imageVector = genericIconFor(app),
                contentDescription = app.label,
                tint = iconTint,
                modifier = Modifier.size(size * 0.55f),
            )
            else -> Icon(
                imageVector = glyphIcon(app.glyph),
                contentDescription = app.label,
                tint = iconTint,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

private val genericIcons: List<ImageVector> = listOf(
    Icons.Outlined.Circle,
    Icons.Outlined.Square,
    Icons.Outlined.ChangeHistory,
    Icons.Outlined.Star,
    Icons.Outlined.Add,
    Icons.Outlined.FavoriteBorder,
    Icons.Outlined.Layers,
    Icons.Outlined.Waves,
)

private fun genericIconFor(app: AppInfo): ImageVector {
    val index = (app.packageName.hashCode() and 0x7fffffff) % genericIcons.size
    return genericIcons[index]
}

private fun glyphIcon(key: String): ImageVector = when (key) {
    "gamepad" -> Icons.Outlined.SportsEsports
    "screen" -> Icons.Outlined.Monitor
    "handheld" -> Icons.Outlined.PhoneAndroid
    "flag" -> Icons.Outlined.Flag
    "speed" -> Icons.Outlined.Speed
    "grid" -> Icons.Outlined.GridView
    "star" -> Icons.Outlined.Star
    "terrain" -> Icons.Outlined.Terrain
    "globe" -> Icons.Outlined.Public
    "camera" -> Icons.Outlined.PhotoCamera
    "image" -> Icons.Outlined.Photo
    "music" -> Icons.Outlined.MusicNote
    "folder" -> Icons.Outlined.Folder
    "gear" -> Icons.Outlined.Settings
    "clock" -> Icons.Outlined.AccessTime
    "calculator" -> Icons.Outlined.Calculate
    "note" -> Icons.Outlined.Description
    "bag" -> Icons.Outlined.ShoppingBag
    else -> Icons.Outlined.Apps
}

@Composable
fun AppTile(
    app: AppInfo,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (interactive) {
                    Modifier.pointerInput(app.packageName) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onLongPress = { onLongClick() },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(4.dp),
    ) {
        AppIcon(
            app = app,
            settings = settings,
            perAppStyle = perAppStyle,
            customIcons = customIcons,
            palette = palette,
        )
        if (settings.labels) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                color = palette.ink,
                fontSize = 11.sp,
                lineHeight = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AppsGrid(
    apps: List<AppInfo>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    editMode: Boolean,
    wiggle: State<Float>,
    onReorder: (List<String>) -> Unit,
) {
    if (apps.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No apps found", color = palette.inkMuted, fontSize = 14.sp)
        }
        return
    }
    val controller = remember { DragController() }

    fun finishDrag(draggedPackage: String) {
        val pointer = controller.pointerRoot
        val targetPackage = controller.bounds.entries
            .firstOrNull { (key, bounds) -> key != draggedPackage && bounds.contains(pointer) }
            ?.key
        controller.activeKey = null
        controller.dragOffset = Offset.Zero
        if (targetPackage == null) return
        val from = apps.indexOfFirst { it.packageName == draggedPackage }
        val to = apps.indexOfFirst { it.packageName == targetPackage }
        if (from < 0 || to < 0 || from == to) return
        val newOrder = apps.map { it.packageName }.toMutableList()
        val moved = newOrder.removeAt(from)
        newOrder.add(to.coerceIn(0, newOrder.size), moved)
        onReorder(newOrder)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 78.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        gridItems(apps, key = { it.componentName.flattenToString() }) { app ->
            val key = app.packageName
            var coords by remember(key) { mutableStateOf<LayoutCoordinates?>(null) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (controller.activeKey == key) 2f else 0f)
                    .onGloballyPositioned { layout ->
                        coords = layout
                        val topLeft = layout.localToRoot(Offset.Zero)
                        val size = layout.size
                        controller.bounds[key] = Rect(
                            topLeft.x,
                            topLeft.y,
                            topLeft.x + size.width,
                            topLeft.y + size.height,
                        )
                    }
                    .graphicsLayer {
                        rotationZ = if (editMode) wiggle.value else 0f
                        val dragging = controller.activeKey == key
                        translationX = if (dragging) controller.dragOffset.x else 0f
                        translationY = if (dragging) controller.dragOffset.y else 0f
                        scaleX = if (dragging) 1.08f else 1f
                        scaleY = if (dragging) 1.08f else 1f
                    }
                    .pointerInput(key, editMode) {
                        detectTapGestures(
                            onTap = { onAppClick(app) },
                            onLongPress = { if (!editMode) onAppLongClick(app) },
                        )
                    }
                    .then(
                        if (editMode) {
                            Modifier.pointerInput(key) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        controller.activeKey = key
                                        controller.dragOffset = Offset.Zero
                                        controller.pointerRoot = coords?.localToRoot(offset) ?: Offset.Zero
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        controller.dragOffset += dragAmount
                                        controller.pointerRoot += dragAmount
                                    },
                                    onDragEnd = { finishDrag(key) },
                                    onDragCancel = {
                                        controller.activeKey = null
                                        controller.dragOffset = Offset.Zero
                                    },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AppTile(
                    app = app,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    palette = palette,
                    onClick = { onAppClick(app) },
                    onLongClick = { if (!editMode) onAppLongClick(app) },
                    modifier = Modifier.fillMaxWidth(),
                    interactive = false,
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    palette: LauncherPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.glass)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp))
            .padding(12.dp),
        content = content,
    )
}

@Composable
fun WidgetsDashboard(
    apps: List<AppInfo>,
    recent: List<String>,
    playtime: PlaytimeState,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onLaunch: (AppInfo) -> Unit,
    editMode: Boolean,
    wiggle: State<Float>,
    onEnterEditMode: () -> Unit,
    onRemoveWidget: (String) -> Unit,
    onReorderWidgets: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val game = recent.asSequence()
        .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
        .firstOrNull { it.isGame }
        ?: apps.firstOrNull { it.isGame }

    val activeWidgets = remember(settings.widgets) {
        settings.widgets
            .filter { id -> ALL_WIDGET_OPTIONS.any { it.id == id } }
            .distinct()
    }
    val placements = remember(activeWidgets) { widgetPlacements(activeWidgets) }
    val rows = remember(placements) {
        (0 until WIDGET_GRID_ROWS).map { row ->
            placements.filter { it.row == row }.sortedBy { it.column }
        }
    }
    val controller = remember { DragController() }

    LaunchedEffect(editMode) {
        if (!editMode) {
            controller.activeKey = null
            controller.dragOffset = Offset.Zero
        }
    }

    fun finishDrag(draggedId: String) {
        val pointer = controller.pointerRoot
        val targetId = controller.bounds.entries
            .firstOrNull { (key, bounds) -> key != draggedId && bounds.contains(pointer) }
            ?.key
        controller.activeKey = null
        controller.dragOffset = Offset.Zero
        if (targetId == null) return
        val from = activeWidgets.indexOf(draggedId)
        val to = activeWidgets.indexOf(targetId)
        if (from < 0 || to < 0 || from == to) return
        val newOrder = activeWidgets.toMutableList()
        val moved = newOrder.removeAt(from)
        newOrder.add(to.coerceIn(0, newOrder.size), moved)
        onReorderWidgets(newOrder)
    }

    if (activeWidgets.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "No widgets",
                    color = palette.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (editMode) "Tap + to add a widget" else "Long press the Home page, then tap +",
                    color = palette.inkMuted,
                    fontSize = 11.sp,
                )
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val wide = rowItems.firstOrNull { it.columnSpan == WIDGET_GRID_COLUMNS }
                if (wide != null) {
                    DraggableWidgetCell(
                        widgetId = wide.id,
                        modifier = Modifier.fillMaxSize(),
                        editMode = editMode,
                        wiggle = wiggle,
                        controller = controller,
                        onEnterEditMode = onEnterEditMode,
                        onRemoveWidget = onRemoveWidget,
                        onDragEnd = { finishDrag(wide.id) },
                    ) {
                        WidgetCardContent(
                            widgetId = wide.id,
                            game = game,
                            playtime = playtime,
                            apps = apps,
                            recent = recent,
                            settings = settings,
                            perAppStyle = perAppStyle,
                            customIcons = customIcons,
                            palette = palette,
                            onLaunch = onLaunch,
                        )
                    }
                } else {
                    rowItems.forEach { placement ->
                        DraggableWidgetCell(
                            widgetId = placement.id,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            editMode = editMode,
                            wiggle = wiggle,
                            controller = controller,
                            onEnterEditMode = onEnterEditMode,
                            onRemoveWidget = onRemoveWidget,
                            onDragEnd = { finishDrag(placement.id) },
                        ) {
                            WidgetCardContent(
                                widgetId = placement.id,
                                game = game,
                                playtime = playtime,
                                apps = apps,
                                recent = recent,
                                settings = settings,
                                perAppStyle = perAppStyle,
                                customIcons = customIcons,
                                palette = palette,
                                onLaunch = onLaunch,
                            )
                        }
                    }
                    val remaining = WIDGET_GRID_COLUMNS - rowItems.sumOf { it.columnSpan }
                    repeat(remaining.coerceAtLeast(0)) {
                        Spacer(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableWidgetCell(
    widgetId: String,
    modifier: Modifier,
    editMode: Boolean,
    wiggle: State<Float>,
    controller: DragController,
    onEnterEditMode: () -> Unit,
    onRemoveWidget: (String) -> Unit,
    onDragEnd: () -> Unit,
    content: @Composable () -> Unit,
) {
    var coords by remember(widgetId) { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = modifier
            .zIndex(if (controller.activeKey == widgetId) 2f else 0f)
            .onGloballyPositioned { layout ->
                coords = layout
                val topLeft = layout.localToRoot(Offset.Zero)
                val size = layout.size
                controller.bounds[widgetId] = Rect(
                    topLeft.x,
                    topLeft.y,
                    topLeft.x + size.width,
                    topLeft.y + size.height,
                )
            }
            .graphicsLayer {
                val dragging = controller.activeKey == widgetId
                translationX = if (dragging) controller.dragOffset.x else 0f
                translationY = if (dragging) controller.dragOffset.y else 0f
                scaleX = if (dragging) 1.04f else 1f
                scaleY = if (dragging) 1.04f else 1f
            }
            .then(
                if (!editMode) {
                    Modifier.pointerInput(widgetId) {
                        detectTapGestures(onLongPress = { onEnterEditMode() })
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        WidgetSlot(editMode = editMode, wiggle = wiggle) { content() }
        if (editMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(widgetId) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                controller.activeKey = widgetId
                                controller.dragOffset = Offset.Zero
                                controller.pointerRoot = coords?.localToRoot(offset) ?: Offset.Zero
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                controller.dragOffset += dragAmount
                                controller.pointerRoot += dragAmount
                            },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = {
                                controller.activeKey = null
                                controller.dragOffset = Offset.Zero
                            },
                        )
                    },
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { onRemoveWidget(widgetId) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove widget",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun WidgetSlot(
    editMode: Boolean,
    wiggle: State<Float>,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = if (editMode) wiggle.value else 0f },
    ) {
        content()
    }
}

@Composable
private fun WidgetCardContent(
    widgetId: String,
    game: AppInfo?,
    playtime: PlaytimeState,
    apps: List<AppInfo>,
    recent: List<String>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onLaunch: (AppInfo) -> Unit,
) {
    when (widgetId) {
        "continue" -> ContinuePlayingCard(
            game = game,
            playtime = playtime,
            settings = settings,
            perAppStyle = perAppStyle,
            customIcons = customIcons,
            palette = palette,
            onLaunch = onLaunch,
            modifier = Modifier.fillMaxSize(),
        )
        "playtime" -> PlaytimeCard(
            playtime = playtime,
            palette = palette,
            modifier = Modifier.fillMaxSize(),
        )
        "battery" -> BatteryCard(
            palette = palette,
            modifier = Modifier.fillMaxSize(),
        )
        "weather" -> WeatherWidgetCard(
            palette = palette,
            modifier = Modifier.fillMaxSize(),
        )
        "recent" -> RecentWidgetCard(
            apps = apps,
            recent = recent,
            settings = settings,
            perAppStyle = perAppStyle,
            customIcons = customIcons,
            palette = palette,
            onLaunch = onLaunch,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun WeatherWidgetCard(
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier, palette = palette) {
        Text(
            text = "Weather",
            color = palette.inkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "72°",
            color = palette.ink,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Sunny · Cupertino",
            color = palette.inkMuted,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun RecentWidgetCard(
    apps: List<AppInfo>,
    recent: List<String>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onLaunch: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentApps = remember(recent, apps) {
        recent.asSequence()
            .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg && !it.isHiveSettings } }
            .take(3)
            .toList()
    }
    GlassCard(modifier = modifier, palette = palette) {
        Text(
            text = "Recent",
            color = palette.inkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(4.dp))
        if (recentApps.isEmpty()) {
            Text("No recent apps", color = palette.inkMuted, fontSize = 10.sp)
        } else {
            recentApps.forEach { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(app.packageName) {
                            detectTapGestures(onTap = { onLaunch(app) })
                        }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        app = app,
                        settings = settings,
                        perAppStyle = perAppStyle,
                        customIcons = customIcons,
                        palette = palette,
                        size = 26.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = app.label,
                        color = palette.ink,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuePlayingCard(
    game: AppInfo?,
    playtime: PlaytimeState,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onLaunch: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradient = remember(game?.packageName) { continueGradient(game?.packageName) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradient))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CONTINUE PLAYING",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            val last = game?.let { playtime.lastPlayed[it.packageName] } ?: 0L
            Text(
                text = if (last > 0L) timeAgo(last) else "Ready to play",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 10.sp,
            )
        }
        if (game == null) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Play a game and it will show up here",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(game.packageName) {
                        detectTapGestures(onTap = { onLaunch(game) })
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    app = game,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    palette = palette,
                    size = 64.dp,
                    iconTint = Color.White,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = game.label,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val total = playtime.totalByPackage[game.packageName] ?: 0
                    Text(
                        text = if (total > 0) "${formatDuration(total)} played" else "Tap to start",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onLaunch(game) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.92f),
                        contentColor = Color(0xFF0B1220),
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text("Resume", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PlaytimeCard(
    playtime: PlaytimeState,
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
) {
    val values = remember(playtime.byDay) { weekValues(playtime.byDay) }
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    val total = values.sum()
    val maxValue = max(1, values.maxOrNull() ?: 1)

    GlassCard(modifier = modifier, palette = palette) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Playtime", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("This week", color = palette.inkMuted, fontSize = 10.sp)
        }
        Text(
            text = formatDuration(total),
            color = palette.ink,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = if (total == 0) "Start a game to begin tracking" else "Keep it up",
            color = palette.inkMuted,
            fontSize = 10.sp,
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth().height(38.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            values.forEach { value ->
                val fraction = (value.toFloat() / maxValue).coerceAtLeast(0.08f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF5AC8FA), Color(0xFF0A84FF)),
                            ),
                        ),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    color = palette.inkMuted,
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BatteryCard(
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
) {
    val battery = rememberBatteryState()
    GlassCard(modifier = modifier, palette = palette) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Battery", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                text = if (battery.charging) "Charging" else "On battery",
                color = palette.inkMuted,
                fontSize = 10.sp,
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${battery.level}%",
                color = palette.ink,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            BatteryGlyph(level = battery.level, palette = palette)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.inkMuted.copy(alpha = 0.25f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(battery.level / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF34D399), Color(0xFF22D3EE)),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun BatteryGlyph(level: Int, palette: LauncherPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(20.dp)
                .border(1.5.dp, palette.inkMuted, RoundedCornerShape(6.dp))
                .padding(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF34D399)),
            )
        }
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                .background(palette.inkMuted),
        )
    }
}

private data class BatteryState(
    val level: Int = 0,
    val charging: Boolean = false,
)

@Composable
private fun rememberBatteryState(): BatteryState {
    val context = LocalContext.current
    val state by produceState(initialValue = BatteryState(), key1 = context) {
        while (true) {
            val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
            val charging = manager?.isCharging ?: false
            value = BatteryState(level.coerceIn(0, 100), charging)
            delay(30_000L)
        }
    }
    return state
}

private fun weekValues(byDay: Map<String, Int>): List<Int> {
    val today = LocalDate.now()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0..6).map { offset ->
        byDay[monday.plusDays(offset.toLong()).toString()] ?: 0
    }
}

private fun formatDuration(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

private fun timeAgo(millis: Long): String {
    val diff = System.currentTimeMillis() - millis
    val minutes = diff / 60_000L
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 1440L -> "${minutes / 60L}h ago"
        else -> "${minutes / 1440L}d ago"
    }
}

private val continueGradients: List<List<Color>> = listOf(
    listOf(Color(0xFF6D28D9), Color(0xFF4C1D95)),
    listOf(Color(0xFF0284C7), Color(0xFF0C4A6E)),
    listOf(Color(0xFFDC2626), Color(0xFF7F1D1D)),
    listOf(Color(0xFF16A34A), Color(0xFF14532D)),
    listOf(Color(0xFFF59E0B), Color(0xFF92400E)),
    listOf(Color(0xFFDB2777), Color(0xFF831843)),
    listOf(Color(0xFF4F46E5), Color(0xFF312E81)),
    listOf(Color(0xFF0891B2), Color(0xFF164E63)),
)

private fun continueGradient(packageName: String?): List<Color> {
    val key = packageName ?: "hive"
    return continueGradients[(key.hashCode() and 0x7fffffff) % continueGradients.size]
}

@Composable
fun Dock(
    dock: List<DockEntry>,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (DockEntry) -> Unit,
    editMode: Boolean,
    wiggle: State<Float>,
    onReorderDock: (List<DockEntry>) -> Unit,
    onDropAppsTogether: (String, String) -> Unit,
) {
    val controller = remember { DragController() }

    LaunchedEffect(editMode) {
        if (!editMode) {
            controller.activeKey = null
            controller.dragOffset = Offset.Zero
        }
    }

    fun finishDrag(entry: DockEntry, key: String) {
        val pointer = controller.pointerRoot
        val targetKey = controller.bounds.entries
            .firstOrNull { (otherKey, bounds) -> otherKey != key && bounds.contains(pointer) }
            ?.key
        controller.activeKey = null
        controller.dragOffset = Offset.Zero
        if (targetKey == null) return
        val targetEntry = dock.firstOrNull { dockKey(it) == targetKey } ?: return
        if (!targetEntry.isFolder) {
            onDropAppsTogether(entry.name, targetEntry.name)
        } else {
            val from = dock.indexOf(entry)
            val to = dock.indexOf(targetEntry)
            if (from >= 0 && to >= 0 && from != to) {
                val updated = dock.toMutableList()
                updated.removeAt(from)
                updated.add(to.coerceIn(0, updated.size), entry)
                onReorderDock(updated)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.glass)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(28.dp)),
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                userScrollEnabled = !editMode,
            ) {
                items(dock) { entry ->
                    if (entry.isFolder) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .graphicsLayer { rotationZ = if (editMode) wiggle.value else 0f }
                                .clip(CircleShape)
                                .background(
                                    if (palette.dark) Color.White.copy(alpha = 0.08f)
                                    else Color.White.copy(alpha = 0.3f),
                                )
                                .border(1.dp, palette.glassBorder, CircleShape)
                                .pointerInput(entry.name) {
                                    detectTapGestures(onTap = { onFolderClick(entry) })
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = entry.name,
                                color = palette.ink,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(4.dp),
                            )
                        }
                    } else {
                        val app = apps.firstOrNull { it.packageName == entry.name }
                        if (app != null) {
                            val key = "a:${app.packageName}"
                            var coords by remember(key) { mutableStateOf<LayoutCoordinates?>(null) }
                            Box(
                                modifier = Modifier
                                    .zIndex(if (controller.activeKey == key) 2f else 0f)
                                    .onGloballyPositioned { layout ->
                                        coords = layout
                                        val topLeft = layout.localToRoot(Offset.Zero)
                                        val size = layout.size
                                        controller.bounds[key] = Rect(
                                            topLeft.x,
                                            topLeft.y,
                                            topLeft.x + size.width,
                                            topLeft.y + size.height,
                                        )
                                    }
                                    .graphicsLayer {
                                        rotationZ = if (editMode) wiggle.value else 0f
                                        val dragging = controller.activeKey == key
                                        translationX = if (dragging) controller.dragOffset.x else 0f
                                        translationY = if (dragging) controller.dragOffset.y else 0f
                                        scaleX = if (dragging) 1.1f else 1f
                                        scaleY = if (dragging) 1.1f else 1f
                                    }
                                    .pointerInput(key, editMode) {
                                        detectTapGestures(
                                            onTap = { onAppClick(app) },
                                            onLongPress = { if (!editMode) onAppLongClick(app) },
                                        )
                                    }
                                    .then(
                                        if (editMode) {
                                            Modifier.pointerInput(key) {
                                                detectDragGestures(
                                                    onDragStart = { offset ->
                                                        controller.activeKey = key
                                                        controller.dragOffset = Offset.Zero
                                                        controller.pointerRoot = coords?.localToRoot(offset) ?: Offset.Zero
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        controller.dragOffset += dragAmount
                                                        controller.pointerRoot += dragAmount
                                                    },
                                                    onDragEnd = { finishDrag(entry, key) },
                                                    onDragCancel = {
                                                        controller.activeKey = null
                                                        controller.dragOffset = Offset.Zero
                                                    },
                                                )
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                AppIcon(
                                    app = app,
                                    settings = settings,
                                    perAppStyle = perAppStyle,
                                    customIcons = customIcons,
                                    palette = palette,
                                    size = 46.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BottomControlPanel(
    pages: List<dev.hive.launcher.data.PageConfig>,
    activePage: Int,
    query: String,
    palette: LauncherPalette,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    recent: List<String>,
    onAppClick: (AppInfo) -> Unit,
    editMode: Boolean,
    wiggle: State<Float>,
    onEnterEditMode: () -> Unit,
    onReorderBottomWidgets: (List<String>) -> Unit,
    onRemoveBottomWidget: (String) -> Unit,
    onAddBottomWidget: () -> Unit,
    onPageSelected: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onEditPages: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(palette.glass)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pages.forEachIndexed { index, page ->
                    val selected = index == activePage
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) palette.accent else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) palette.accent else palette.glassBorder,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { onPageSelected(index) }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = page.name,
                            color = if (selected) Color(0xFF0B1220) else palette.inkMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onEditPages) {
                Text("Edit pages", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search apps…", color = palette.inkMuted, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = palette.inkMuted,
                )
            },
        )
        val bottomWidgets = remember(settings.bottomWidgets) {
            settings.bottomWidgets
                .filter { id -> BOTTOM_WIDGET_OPTIONS.any { it.id == id } }
                .distinct()
        }
        val canAddBottomWidget = remember(settings.bottomWidgets) {
            BOTTOM_WIDGET_OPTIONS.any { option -> option.id !in settings.bottomWidgets }
        }
        val controller = remember { DragController() }

        LaunchedEffect(editMode) {
            if (!editMode) {
                controller.activeKey = null
                controller.dragOffset = Offset.Zero
            }
        }

        fun finishDrag(draggedId: String) {
            val pointer = controller.pointerRoot
            val targetId = controller.bounds.entries
                .firstOrNull { (key, bounds) -> key != draggedId && bounds.contains(pointer) }
                ?.key
            controller.activeKey = null
            controller.dragOffset = Offset.Zero
            if (targetId == null) return
            val from = bottomWidgets.indexOf(draggedId)
            val to = bottomWidgets.indexOf(targetId)
            if (from < 0 || to < 0 || from == to) return
            val newOrder = bottomWidgets.toMutableList()
            val moved = newOrder.removeAt(from)
            newOrder.add(to.coerceIn(0, newOrder.size), moved)
            onReorderBottomWidgets(newOrder)
        }

        if (bottomWidgets.isNotEmpty() || (editMode && canAddBottomWidget)) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bottomWidgets.isEmpty()) {
                    Text(
                        text = "No bottom widgets",
                        color = palette.inkMuted,
                        fontSize = 10.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                bottomWidgets.forEach { widgetId ->
                    var coords by remember(widgetId) { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .zIndex(if (controller.activeKey == widgetId) 2f else 0f)
                            .onGloballyPositioned { layout ->
                                coords = layout
                                val topLeft = layout.localToRoot(Offset.Zero)
                                val size = layout.size
                                controller.bounds[widgetId] = Rect(
                                    topLeft.x,
                                    topLeft.y,
                                    topLeft.x + size.width,
                                    topLeft.y + size.height,
                                )
                            }
                            .graphicsLayer {
                                rotationZ = if (editMode) wiggle.value else 0f
                                val dragging = controller.activeKey == widgetId
                                translationX = if (dragging) controller.dragOffset.x else 0f
                                translationY = if (dragging) controller.dragOffset.y else 0f
                                scaleX = if (dragging) 1.06f else 1f
                                scaleY = if (dragging) 1.06f else 1f
                            }
                            .then(
                                if (!editMode) {
                                    Modifier.pointerInput(widgetId) {
                                        detectTapGestures(onLongPress = { onEnterEditMode() })
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        when (widgetId) {
                            "weather" -> BottomWeatherCard(
                                palette = palette,
                                modifier = Modifier.fillMaxSize(),
                            )
                            "recent" -> BottomRecentCard(
                                apps = apps,
                                recent = recent,
                                settings = settings,
                                perAppStyle = perAppStyle,
                                customIcons = customIcons,
                                palette = palette,
                                onAppClick = onAppClick,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (editMode) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .pointerInput(widgetId) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                controller.activeKey = widgetId
                                                controller.dragOffset = Offset.Zero
                                                controller.pointerRoot = coords?.localToRoot(offset) ?: Offset.Zero
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                controller.dragOffset += dragAmount
                                                controller.pointerRoot += dragAmount
                                            },
                                            onDragEnd = { finishDrag(widgetId) },
                                            onDragCancel = {
                                                controller.activeKey = null
                                                controller.dragOffset = Offset.Zero
                                            },
                                        )
                                    },
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable { onRemoveBottomWidget(widgetId) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove widget",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
                if (editMode && canAddBottomWidget) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.card.copy(alpha = 0.9f))
                            .border(1.dp, palette.glassBorder, CircleShape)
                            .clickable { onAddBottomWidget() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add widget",
                            tint = palette.ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomWeatherCard(
    palette: LauncherPalette,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier, palette = palette) {
        Text(
            text = "Weather",
            color = palette.inkMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "72° Sunny",
            color = palette.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun BottomRecentCard(
    apps: List<AppInfo>,
    recent: List<String>,
    settings: LauncherSettings,
    perAppStyle: Map<String, IconStyle>,
    customIcons: Map<String, String>,
    palette: LauncherPalette,
    onAppClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier, palette = palette) {
        Text(
            text = "Recent",
            color = palette.inkMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(4.dp))
        val recentApps = remember(recent, apps) {
            recent.asSequence()
                .mapNotNull { pkg ->
                    apps.firstOrNull { it.packageName == pkg && !it.isHiveSettings }
                }
                .take(4)
                .toList()
        }
        if (recentApps.isEmpty()) {
            Text("No recent apps", color = palette.inkMuted, fontSize = 10.sp)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                recentApps.forEach { app ->
                    AppIcon(
                        app = app,
                        settings = settings,
                        perAppStyle = perAppStyle,
                        customIcons = customIcons,
                        palette = palette,
                        size = 26.dp,
                        modifier = Modifier.pointerInput(app.packageName) {
                            detectTapGestures(onTap = { onAppClick(app) })
                        },
                    )
                }
            }
        }
    }
}

private fun dockKey(entry: DockEntry): String = if (entry.isFolder) "f:${entry.name}" else "a:${entry.name}"

private fun pageBaseApps(apps: List<AppInfo>, type: PageType): List<AppInfo> = when (type) {
    PageType.GAMES -> apps.filter { it.isGame }
    PageType.TOOLS -> apps.filter { !it.isGame }
    PageType.ALL -> apps
    PageType.WIDGETS -> emptyList()
}

private fun orderApps(base: List<AppInfo>, order: List<String>?): List<AppInfo> {
    if (order == null) return base
    val index = order.withIndex().associate { (position, packageName) -> packageName to position }
    return base.sortedBy { index[it.packageName] ?: Int.MAX_VALUE }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Content for the secondary display on dual-screen devices (AYN Thor and
 * similar). It hosts the touch control panel (page tabs, search, edit pages).
 */
@Composable
fun SecondaryScreen(viewModel: LauncherViewModel) {
    val settings by viewModel.settings.collectAsState()
    val pages by viewModel.pages.collectAsState()
    val activePage by viewModel.activePage.collectAsState()
    val query by viewModel.query.collectAsState()
    val apps by viewModel.apps.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val perAppStyle by viewModel.perAppStyle.collectAsState()
    val customIcons by viewModel.customIcons.collectAsState()
    val editMode by viewModel.editMode.collectAsState()

    var showBottomWidgetPicker by remember { mutableStateOf(false) }

    val dark = settings.theme != "light"
    val palette = remember(dark) { launcherPalette(dark) }
    val wiggle = rememberEditWiggle()

    HiveLauncherTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize()) {
            Wallpaper(
                settings = settings,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Pages",
                        color = palette.ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (editMode) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.card.copy(alpha = 0.92f))
                                .border(1.dp, palette.glassBorder, RoundedCornerShape(999.dp))
                                .clickable { viewModel.setEditMode(false) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Done",
                                color = palette.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                BottomControlPanel(
                    pages = pages,
                    activePage = activePage,
                    query = query,
                    palette = palette,
                    apps = apps,
                    settings = settings,
                    perAppStyle = perAppStyle,
                    customIcons = customIcons,
                    recent = recent,
                    onAppClick = { app -> if (!app.isHiveSettings) viewModel.launchApp(app) },
                    editMode = editMode,
                    wiggle = wiggle,
                    onEnterEditMode = { viewModel.setEditMode(true) },
                    onReorderBottomWidgets = viewModel::setBottomWidgetOrder,
                    onRemoveBottomWidget = viewModel::removeBottomWidget,
                    onAddBottomWidget = { showBottomWidgetPicker = true },
                    onPageSelected = { index ->
                        viewModel.setActivePage(index)
                        viewModel.setQuery("")
                    },
                    onQueryChange = viewModel::setQuery,
                    onEditPages = { viewModel.setPageEditorVisible(true) },
                )
            }
            if (showBottomWidgetPicker) {
                WidgetPickerOverlay(
                    availableWidgets = BOTTOM_WIDGET_OPTIONS.filter { option ->
                        option.id !in settings.bottomWidgets
                    },
                    palette = palette,
                    onAdd = { id ->
                        viewModel.addBottomWidget(id)
                        showBottomWidgetPicker = false
                    },
                    onDismiss = { showBottomWidgetPicker = false },
                )
            }
        }
    }
}
