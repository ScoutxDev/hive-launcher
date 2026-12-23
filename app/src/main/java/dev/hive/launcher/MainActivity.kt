package dev.hive.launcher

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        updateSecondaryDisplay()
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
