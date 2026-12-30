package com.fatix.fatipain.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

@Composable
fun FatiTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark)
        darkColorScheme(primary = Color(0xFF7FE0D4), surface = Color(0xFF242A38), background = Color(0xFF151923))
    else
        lightColorScheme(primary = Color(0xFF00695F), surface = Color(0xFFF8FAFF), background = Color(0xFFCDD3DF))
    MaterialTheme(colorScheme = colors, content = content)
}

/** Translucent floating panel. Scrolls sideways on narrow phones. */
@Composable
fun GlassBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        contentColor = MaterialTheme.colorScheme.onSurface,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.White.copy(0.6f), Color.White.copy(0.08f))))
    ) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}
