package com.fatix.fatipain.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Original icons: a gradient face over a soft drop shadow. */
fun icon(path: String, top: Long, bottom: Long): ImageVector {
    val nodes = addPathNodes(path)
    return ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f)
        .addGroup(translationY = 1.3f)
        .addPath(nodes, PathFillType.EvenOdd, fill = SolidColor(Color.Black.copy(alpha = 0.35f)))
        .clearGroup()
        .addPath(nodes, PathFillType.EvenOdd, fill = Brush.linearGradient(listOf(Color(top), Color(bottom)), Offset.Zero, Offset(24f, 24f)))
        .build()
}

object StudioIcons {
    val Undo = icon("M9 4L3 10L9 16V12H13C16 12 17 14 17 20C21 14 20 8 13 8H9Z", 0xFF9FF3E8, 0xFF12897D)
    val Redo = icon("M15 4L21 10L15 16V12H11C8 12 7 14 7 20C3 14 4 8 11 8H15Z", 0xFF9FF3E8, 0xFF12897D)
    val Layers = icon("M12 2L22 7L12 12L2 7ZM4 11L12 15L20 11L22 12L12 17L2 12ZM4 16L12 20L20 16L22 17L12 22L2 17Z", 0xFFC8B6FF, 0xFF5E48C9)
    val File = icon("M3 5H10L12 8H21V20H3Z", 0xFFFFE08A, 0xFFE08A1E)
    val New = icon("M10 3H14V10H21V14H14V21H10V14H3V10H10Z", 0xFFB7F7A8, 0xFF2E9C4B)
    val Fit = icon("M3 3H10V6H6V10H3ZM14 3H21V10H18V6H14ZM3 14H6V18H10V21H3ZM18 14H21V21H14V18H18Z", 0xFFA9D8FF, 0xFF2B6FD6)
    val Theme = icon("M14 3C4 3 1 17 11 21C16 23 21 20 22 16C13 18 8 9 14 3Z", 0xFFFFF1B0, 0xFFD9972B)
    val Brush = icon("M20 2L22 4L12 16L8 12ZM7 13L11 17C10 22 6 22 2 21C5 19 3 14 7 13Z", 0xFFFFFFFF, 0xFFB8C0CC)
    val Eraser = icon("M14 3L22 11L13 20H7L2 15ZM6 14L4 15L8 18H11Z", 0xFFFFFFFF, 0xFFB8C0CC)
    val Eye = icon("M1 12C5 4 19 4 23 12C19 20 5 20 1 12ZM12 8A4 4 0 1 0 12.1 8Z", 0xFFFFC2D4, 0xFFD6457A)
}

@Composable
fun IconAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f).widthIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(icon, null, Modifier.size(26.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
