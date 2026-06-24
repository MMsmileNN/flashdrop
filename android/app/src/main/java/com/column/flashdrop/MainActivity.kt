package com.column.flashdrop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.column.flashdrop.ui.navigation.FlashDropNavGraph
import com.column.flashdrop.ui.theme.FlashDropTheme


class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            FlashDropTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FlashDropTheme.colors.bg,
                ) {
                    FlashDropNavGraph()
                }
            }
        }
    }
}
