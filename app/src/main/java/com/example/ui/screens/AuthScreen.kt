package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.model.EventCategory
import com.example.ui.components.AnimatedShimmerSweep
import com.example.ui.components.AuroraWaveGraphic
import com.example.ui.components.GlassBreathingAura
import com.example.ui.components.GlassFocusMode
import com.example.ui.components.GlassHairlineDivider
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.LiquidAuroraContainer
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.theme.GlassError
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueWithoutAccount: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val appearance = LocalAppAppearance.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showHero by remember { mutableStateOf(false) }
    var showFeatures by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHero = true
        kotlinx.coroutines.delay(70)
        showFeatures = true
        kotlinx.coroutines.delay(70)
        showActions = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Interactive buttons ready */ }
        )
    }

    LiquidAuroraContainer(focusMode = GlassFocusMode.CALENDAR) {
        val reduceMotion = LocalLiquidGlassState.current.reduceMotion
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero liquid glass artwork card with aurora waves, shimmer & animated emblem
                AnimatedVisibility(
                    visible = showHero,
                    enter = fadeIn(tween(320)) +
                        slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { -it / 4 } +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(320))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(206.dp)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(28.dp),
                                cornerRadius = 28.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0.14f,
                                highlightAlpha = 0.56f,
                                borderWidth = 1.15.dp
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_liquid_aurora_hero),
                            contentDescription = "Sfondo luminoso liquid glass SmartCalendar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(28.dp)),
                            alpha = 0.72f
                        )
                        AuroraWaveGraphic(
                            primaryAccent = appearance.primaryAccent,
                            secondaryAccent = appearance.secondaryAccent,
                            tertiaryAccent = appearance.tertiaryAccent,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.clip(RoundedCornerShape(28.dp))
                        )
                        AnimatedShimmerSweep(
                            tint = appearance.skyHighlight,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.clip(RoundedCornerShape(28.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassBreathingAura(
                                primaryAccent = appearance.primaryAccent,
                                tertiaryAccent = appearance.tertiaryAccent,
                                isActive = true,
                                reduceMotion = reduceMotion,
                                modifier = Modifier.size(44.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "SmartCalendar",
                                style = MaterialTheme.typography.displaySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Il tuo calendario scolastico in Liquid Glass",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showFeatures,
                    enter = fadeIn(tween(340)) +
                        slideInVertically(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)) { it / 5 }
                ) {

                // Feature highlights card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(26.dp),
                            cornerRadius = 26.dp,
                            tintColor = appearance.secondaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.54f,
                            borderWidth = 0.95.dp
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureRow(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = appearance.primaryAccent,
                        title = "Barra intelligente sotto il calendario",
                        subtitle = "Scrivi \"Compleanno di Marco\" (tutto il giorno), \"dalle 9 alle 11\" o \"dal 10 al 14 novembre\"."
                    )
                    GlassHairlineDivider()
                    FeatureRow(
                        icon = Icons.Rounded.School,
                        tint = appearance.tertiaryAccent,
                        title = "Check-in automatico dopo scuola",
                        subtitle = "Orario predefinito Lun–Ven personalizzabile: a fine lezioni ti chiede compiti e verifiche."
                    )
                    GlassHairlineDivider()
                    FeatureRow(
                        icon = Icons.Rounded.NotificationsActive,
                        tint = appearance.colorFor(EventCategory.EXAM),
                        title = "Avvisi intelligenti",
                        subtitle = "Compiti almeno 1 giorno prima; Verifiche 1 settimana, 3 giorni e 1 giorno prima."
                    )
                    GlassHairlineDivider()
                    FeatureRow(
                        icon = Icons.Rounded.CalendarMonth,
                        tint = appearance.skyHighlight,
                        title = "Cloud Google o uso locale",
                        subtitle = "Sincronizza nel cloud con Google oppure usa l'app subito in locale senza account."
                    )
                }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        color = GlassError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = GlassError
                            )
                            .padding(14.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showActions,
                    enter = fadeIn(tween(340)) +
                        slideInVertically(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)) { it / 4 }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassPrimaryCtaPill(
                            text = "Accedi con Google",
                            accent = appearance.primaryAccent,
                            isLoading = isLoading,
                            enabled = !isLoading,
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthCancelled = {
                                        isLoading = false
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            height = 54.dp,
                            cornerRadius = 20.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_sign_in_button")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.075f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    cornerRadius = 20.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.56f,
                                    borderWidth = 0.95.dp
                                )
                                .clickable(enabled = !isLoading, onClick = onContinueWithoutAccount)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("guest_mode_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = "Continua senza account Google",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Salva tutto in locale sul dispositivo (senza login)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthCancelled: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configurazione Google Sign-In mancante (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = context as? Activity
            if (activityContext == null) {
                onAuthError("Contesto Activity non disponibile per l'accesso.")
                return@launch
            }
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipo di credenziale imprevisto.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Accesso non riuscito. Riprova.")
        }
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
