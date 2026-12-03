package com.nxd4s.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nxd4s.app.ui.NxD4sApp
import com.nxd4s.app.ui.theme.NxD4STheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NxD4STheme {
                NxD4sApp()
            }
        }
    }
}
