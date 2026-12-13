package com.spartan30

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.WindowInfoTracker
import com.spartan30.ui.FoldState
import com.spartan30.ui.LocalFoldState
import com.spartan30.ui.SpartanApp
import com.spartan30.ui.theme.SpartanTheme

/** Single-activity host. All screens are Compose; state lives in activity-scoped ViewModels. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val layoutInfoFlow = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)
        setContent {
            val layoutInfo by layoutInfoFlow.collectAsStateWithLifecycle(initialValue = null)
            CompositionLocalProvider(LocalFoldState provides FoldState.from(layoutInfo)) {
                SpartanTheme {
                    SpartanApp()
                }
            }
        }
    }
}
