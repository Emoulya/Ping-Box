package com.pingbox.app.ui.applock

import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxSpacing

/**
 * Layar kunci aplikasi berbasis biometrik perangkat dan kredensial layar (PIN/pola).
 */
@Composable
fun AppLockScreen(
    canAuthenticate: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val authLauncher = rememberAuthenticationLauncher { result ->
        when (result) {
            is AuthenticationResult.Success -> {
                errorMessage = null
                onUnlocked()
            }
            is AuthenticationResult.Error -> {
                errorMessage = "Verifikasi belum selesai. Coba lagi untuk membuka arsip"
            }
            else -> Unit
        }
    }

    val launchPrompt = remember(authLauncher, canAuthenticate) {
        {
            if (canAuthenticate) {
                val request = AuthenticationRequest.Biometric.Builder(
                    "Buka kunci PingBox",
                    AuthenticationRequest.Biometric.Fallback.DeviceCredential
                )
                    .setSubtitle("Verifikasi identitas untuk mengakses arsip notifikasi")
                    .build()
                authLauncher.launch(request)
            } else {
                errorMessage = "Kunci perangkat belum diatur di sistem"
            }
        }
    }

    LaunchedEffect(canAuthenticate) {
        if (canAuthenticate) {
            launchPrompt()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PingBoxColors.InkDeepest)
            .safeDrawingPadding()
            .padding(PingBoxSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val iconShape = RoundedCornerShape(PingBoxSpacing.CardRadius)
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(iconShape)
                .background(PingBoxColors.InkCard)
                .border(1.dp, PingBoxColors.InkHairlineStrong, iconShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PingBoxIcons.Lock,
                contentDescription = null,
                tint = PingBoxColors.AmberAccent,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(PingBoxSpacing.lg))

        Text(
            text = "PingBox terkunci",
            style = MaterialTheme.typography.titleLarge,
            color = PingBoxColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(PingBoxSpacing.xs))

        Text(
            text = "Seluruh riwayat notifikasi disimpan terenkripsi secara luring di perangkat ini",
            style = MaterialTheme.typography.bodyMedium,
            color = PingBoxColors.TextSecondary,
            textAlign = TextAlign.Center
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(PingBoxSpacing.md))
            Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = PingBoxColors.Negative,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(PingBoxSpacing.xl))

        Button(
            onClick = launchPrompt,
            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = PingBoxColors.AmberAccent,
                contentColor = PingBoxColors.AmberOnAccent
            ),
            contentPadding = PaddingValues(
                horizontal = PingBoxSpacing.lg,
                vertical = PingBoxSpacing.sm
            )
        ) {
            Text(
                text = "Buka kunci arsip",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
