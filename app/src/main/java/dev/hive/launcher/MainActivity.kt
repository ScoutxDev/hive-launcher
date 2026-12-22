package dev.hive.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.hive.launcher.ui.LauncherScreen
import dev.hive.launcher.ui.theme.HiveLauncherTheme

/**
 * The single entry point and the device home screen.
 *
 * Registering [android.content.Intent.CATEGORY_HOME] in the manifest makes this
 * activity the launcher; Android offers it as a default home app choice.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HiveLauncherTheme {
                LauncherScreen()
            }
        }
    }
}
