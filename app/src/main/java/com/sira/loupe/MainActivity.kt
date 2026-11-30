package com.sira.loupe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sira.loupe.ui.LoupeRoot
import com.sira.loupe.ui.theme.LoupeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LoupeTheme {
                LoupeRoot()
            }
        }
    }
}
