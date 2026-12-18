package com.procut.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.procut.studio.ui.ProCutApp
import com.procut.studio.ui.theme.ProCutStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProCutStudioTheme {
                ProCutApp()
            }
        }
    }
}
