package dev.hive.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dev.hive.launcher.ui.LauncherScreen

/**
 * The single entry point and the device home screen.
 *
 * Registering CATEGORY_HOME in the manifest makes this activity the launcher;
 * Android offers it as a default home app choice.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LauncherScreen(viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        // Finish any pending play-session timing and pick up newly installed apps.
        viewModel.onLauncherResumed()
        viewModel.refreshApps()
    }
}
