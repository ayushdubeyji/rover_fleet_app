package com.roverfleet.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roverfleet.app.ui.screens.RoverFleetApp
import com.roverfleet.app.ui.theme.AetherRoverTheme
import com.roverfleet.app.viewmodel.RoverFleetViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val fleetViewModel: RoverFleetViewModel = viewModel()
            AetherRoverTheme {
                RoverFleetApp(viewModel = fleetViewModel)
            }
        }
    }
}
