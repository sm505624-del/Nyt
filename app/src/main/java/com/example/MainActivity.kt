package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CartoonStudioScreen
import com.example.ui.theme.CartoonMotionStudioTheme
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#141724")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#141724"))
        )
        setContent {
            CartoonMotionStudioTheme {
                val studioViewModel: StudioViewModel = viewModel()
                CartoonStudioScreen(viewModel = studioViewModel)
            }
        }
    }
}
