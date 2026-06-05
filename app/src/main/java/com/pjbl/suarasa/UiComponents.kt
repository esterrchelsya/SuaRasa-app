package com.pjbl.suarasa

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController

/**
 * Debounced back navigation — mencegah popBackStack() terpanggil
 * berkali-kali saat tombol back di-tap cepat saat loading.
 */
@Composable
fun rememberSingleBackPress(navController: NavController): () -> Unit {
    var isNavigatingBack by remember { mutableStateOf(false) }
    return {
        if (!isNavigatingBack) {
            isNavigatingBack = true
            navController.popBackStack()
        }
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateX by transition.animateFloat(
        initialValue = -300f,
        targetValue  = 300f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val shimmerColors = listOf(
        Color(0xFFE8E0D8),
        Color(0xFFF5F0EB),
        Color(0xFFE8E0D8)
    )
    Box(
        modifier = modifier
            .background(
                brush = Brush.linearGradient(
                    colors = shimmerColors,
                    start  = Offset(translateX, 0f),
                    end    = Offset(translateX + 300f, 0f)
                )
            )
    )
}