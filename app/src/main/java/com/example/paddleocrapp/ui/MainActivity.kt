package com.example.paddleocrapp.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.paddleocrapp.ui.screen.MainScreen
import com.example.paddleocrapp.ui.screen.RecognitionScreen
import com.example.paddleocrapp.ui.screen.RegionOCRScreen
import com.example.paddleocrapp.ui.screen.SettingsScreen
import com.example.paddleocrapp.ui.theme.PaddleOCRTheme

object Routes {
    const val MAIN = "main"
    const val RECOGNITION = "recognition"
    const val REGION_OCR = "region_ocr"
    const val SETTINGS = "settings"
}

/**
 * 主界面 - 单 Activity + Compose Navigation
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaddleOCRTheme {
                val navController = rememberNavController()
                AppNavHost(navController)
            }
        }
    }
}

@Composable
fun AppNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) { MainScreen(navController) }
        composable(Routes.RECOGNITION) { RecognitionScreen(navController) }
        composable(Routes.REGION_OCR) { RegionOCRScreen(navController) }
        composable(Routes.SETTINGS) { SettingsScreen(navController) }
    }
}
