package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.data.AppLockManager
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AppLockOverlay(
    title: String,
    subtitle: String,
    appLockManager: AppLockManager,
    biometricEnabled: Boolean,
    hasPin: Boolean,
    onUnlocked: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showPinPad by remember(hasPin, biometricEnabled) {
        mutableStateOf(hasPin && (!biometricEnabled || !AppLockManager.canUseBiometricOrDeviceCredential(context)))
    }

    fun launchBiometric() {
        val act = activity ?: return
        errorMsg = null
        AppLockManager.promptUnlock(
            activity = act,
            title = title,
            subtitle = subtitle,
            hasFallbackPin = hasPin,
            onSuccess = onUnlocked,
            onErrorOrFallback = { msg, usePin ->
                if (usePin) {
                    showPinPad = true
                }
                if (!msg.isNullOrBlank()) {
                    errorMsg = msg
                }
            }
        )
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && activity != null && AppLockManager.canUseBiometricOrDeviceCredential(context)) {
            launchBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(appearance.backgroundDeep.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    cornerRadius = 28.dp,
                    tintColor = appearance.primaryAccent,
                    baseAlpha = 0f,
                    highlightAlpha = 0.62f,
                    borderWidth = 1.2.dp
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .liquidGlassSurface(
                        shape = CircleShape,
                        cornerRadius = 32.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (biometricEnabled) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = appearance.primaryAccent,
                    modifier = Modifier.size(34.dp)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            errorMsg?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassError,
                    textAlign = TextAlign.Center
                )
            }

            if (showPinPad && hasPin) {
                // 4-dot PIN indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    repeat(4) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) appearance.primaryAccent else GlassWhite.copy(alpha = 0.18f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (filled) appearance.tertiaryAccent else GlassWhite.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                        )
                    }
                }

                // Numeric keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "BIO" -> {
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = biometricEnabled && activity != null) {
                                                    launchBiometric()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (biometricEnabled) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Fingerprint,
                                                    contentDescription = "Impronta digitale",
                                                    tint = appearance.tertiaryAccent,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                    }
                                    "DEL" -> {
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (pinInput.isNotEmpty()) {
                                                        pinInput = pinInput.dropLast(1)
                                                        errorMsg = null
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Cancella cifra",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                                                .liquidGlassSurface(
                                                    shape = CircleShape,
                                                    cornerRadius = 29.dp,
                                                    tintColor = appearance.secondaryAccent,
                                                    baseAlpha = 0f
                                                )
                                                .clickable {
                                                    if (pinInput.length < 4) {
                                                        val next = pinInput + key
                                                        pinInput = next
                                                        errorMsg = null
                                                        if (next.length == 4) {
                                                            if (appLockManager.verifyPin(next)) {
                                                                pinInput = ""
                                                                onUnlocked()
                                                            } else {
                                                                errorMsg = "PIN errato, riprova."
                                                                pinInput = ""
                                                            }
                                                        }
                                                    }
                                                }
                                                .testTag("lock_pin_key_$key"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                GlassPrimaryCtaPill(
                    text = "Sblocca con Impronta / Schermo",
                    accent = appearance.primaryAccent,
                    leadingIcon = Icons.Rounded.Fingerprint,
                    onClick = { launchBiometric() },
                    height = 50.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("biometric_unlock_button")
                )
                if (hasPin) {
                    TextButton(
                        onClick = { showPinPad = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Usa PIN a 4 cifre", color = appearance.tertiaryAccent)
                    }
                }
            }

            if (onCancel != null) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Indietro", color = TextMuted)
                }
            }
        }
    }
}
