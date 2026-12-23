package dev.hive.launcher

import android.app.Presentation
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.hive.launcher.ui.LauncherScreen
import dev.hive.launcher.ui.SecondaryScreen

/**
 * The single entry point and the device home screen.
 *
 * Registering CATEGORY_HOME in the manifest makes this activity the launcher.
 * On dual-screen devices (such as the AYN Thor) the lower control panel is
 * rendered on the secondary display via Presentation; on single-screen
 * devices it falls back to the inline panel.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val secondaryActive = mutableStateOf(false)
    private var secondaryPresentation: Presentation? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("hive_launcher", Context.MODE_PRIVATE) }
    private var roleRequested = false

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { /* The role result is reflected by the system; nothing to handle here. */ }

    private val displayManager: DisplayManager by lazy {
        getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            updateSecondaryDisplay()
        }

        override fun onDisplayRemoved(displayId: Int) {
            updateSecondaryDisplay()
        }

        override fun onDisplayChanged(displayId: Int) {
            updateSecondaryDisplay()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LauncherScreen(
                viewModel = viewModel,
                showControlPanel = !secondaryActive.value,
                onRequestDefaultHome = { requestDefaultHome() },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        displayManager.registerDisplayListener(displayListener, mainHandler)
        updateSecondaryDisplay()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed()
        viewModel.refreshApps()
        maybePromptForDefaultHome()
        updateSecondaryDisplay()
    }

    private fun isDefaultHome(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            return roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java) ?: return
            if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) return
            if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                roleRequested = true
                roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            }
        } else {
            roleRequested = true
            runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        }
    }

    private fun maybePromptForDefaultHome() {
        if (roleRequested || isDefaultHome()) return
        if (!prefs.getBoolean("home_role_prompted", false)) {
            prefs.edit().putBoolean("home_role_prompted", true).apply()
            requestDefaultHome()
        }
    }

    override fun onStop() {
        super.onStop()
        displayManager.unregisterDisplayListener(displayListener)
        dismissSecondary()
    }

    private fun updateSecondaryDisplay() {
        val display = displayManager.displays.firstOrNull { candidate ->
            candidate.displayId != Display.DEFAULT_DISPLAY &&
                candidate.state == Display.STATE_ON
        }
        if (display == null) {
            dismissSecondary()
            return
        }

        val existing = secondaryPresentation
        if (existing != null &&
            existing.isShowing &&
            existing.display.displayId == display.displayId
        ) {
            secondaryActive.value = true
            return
        }

        dismissSecondary()
        try {
            val presentation = Presentation(this, display)
            val composeView = ComposeView(presentation.context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            }
            // A Presentation's window does not inherit the Activity's owners, so a
            // ComposeView hosted there must be given them explicitly or Compose
            // throws ("no ViewTreeLifecycleOwner") as soon as the second display attaches.
            composeView.setViewTreeLifecycleOwner(this)
            composeView.setViewTreeViewModelStoreOwner(this)
            composeView.setViewTreeSavedStateRegistryOwner(this)
            composeView.setContent { SecondaryScreen(viewModel) }
            presentation.setContentView(composeView)
            presentation.setOnDismissListener {
                if (secondaryPresentation === presentation) {
                    secondaryPresentation = null
                    secondaryActive.value = false
                }
            }
            presentation.show()
            secondaryPresentation = presentation
            secondaryActive.value = true
        } catch (_: Exception) {
            // The second display may be private or temporarily unavailable.
            dismissSecondary()
        }
    }

    private fun dismissSecondary() {
        try {
            secondaryPresentation?.dismiss()
        } catch (_: Exception) {
            // Ignore dismissal races.
        }
        secondaryPresentation = null
        secondaryActive.value = false
    }
}
