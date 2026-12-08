package com.pingbox.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxSpacing

val LocalAppIconLoader = staticCompositionLocalOf<suspend (String) -> ImageBitmap?> {
    { null }
}

/**
 * Menampilkan ikon aplikasi berukuran seragam dalam bingkai sudut 8dp dan fallback monogram netral.
 */
@Composable
fun AppIconBox(
    packageName: String,
    appName: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val iconLoader = LocalAppIconLoader.current
    val bitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = iconLoader(packageName)
    }
    val shape = RoundedCornerShape(PingBoxSpacing.IconBoxRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(PingBoxColors.InkRaised)
            .border(1.dp, PingBoxColors.InkHairline, shape),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = bitmapState.value
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = appName,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(RoundedCornerShape(PingBoxSpacing.TagRadius)),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                text = appName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                style = MaterialTheme.typography.labelLarge,
                color = PingBoxColors.TextSecondary
            )
        }
    }
}
