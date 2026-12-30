package com.syllabiai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.syllabiai.app.ui.navigation.SyllabiAppRoot
import com.syllabiai.app.ui.theme.SyllabiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SyllabiTheme {
                SyllabiAppRoot()
            }
        }
    }
}
