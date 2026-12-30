package com.fatix.fatipain

import android.graphics.Color
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.fatix.fatipain.ui.FatiTheme

class MainActivity : ComponentActivity() {
    private val studio: StudioViewModel by viewModels()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            studio.engine.trimMemory()
            studio.frame.intValue++
        }
    }

    override fun onStop() {
        super.onStop()
        studio.save()
        studio.prefs.edit().putBoolean("dark", studio.dark).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SideEffect {
                val bars = if (studio.dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
            }
            FatiTheme(studio.dark) { StudioScreen(studio) }
        }
    }
}
