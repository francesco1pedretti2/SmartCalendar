package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.EventCategory
import com.example.ui.theme.AppAppearance
import com.example.ui.theme.BirthdayDiamond
import com.example.ui.theme.ExamAmber
import com.example.ui.theme.GeneralViolet
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.HomeworkCyan
import com.example.ui.theme.LocalAppAppearance
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class GlassFocusMode {
    CALENDAR,
    COMPOSER,
    EXAM_ALERT,
    BIRTHDAY_GLOW,
    CHECK_IN,
    SETTINGS
}

@Immutable
data class PowerMotionStatus(
    val isPowerSaveMode: Boolean = false,
    val batteryPercent: Int? = null,
    val isLowBattery: Boolean = false
) {
    val isAutoReduced: Boolean
        get() = isPowerSaveMode || isLowBattery
}

@Composable
fun rememberPowerMotionStatus(): PowerMotionStatus {
    return rememberPowerMotionStatusState().value
}

@Composable
fun rememberPowerMotionStatusState(): State<PowerMotionStatus> {
    val context = LocalContext.current

    fun readStickyStatus(): PowerMotionStatus {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true

        val batteryIntent = try {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else null
        val lowBat = pct != null && pct < 20
        return PowerMotionStatus(
            isPowerSaveMode = isPowerSave,
            batteryPercent = pct,
            isLowBattery = lowBat
        )
    }

    val statusState = remember(context) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        mutableStateOf(
            PowerMotionStatus(isPowerSaveMode = powerManager?.isPowerSaveMode == true)
        )
    }

    LaunchedEffect(context) {
        val asyncStatus = withContext(Dispatchers.IO) { readStickyStatus() }
        if (asyncStatus != statusState.value) {
            statusState.value = asyncStatus
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val next = readStickyStatus()
                if (next != statusState.value) {
                    statusState.value = next
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
            // Safe fallback for preview/unit test hosts
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
                // Already unregistered or preview host
            }
        }
    }

    return statusState
}

@Immutable
data class LiquidGlassState(
    val focusMode: GlassFocusMode = GlassFocusMode.CALENDAR,
    val reduceMotion: Boolean = false
)

/**
 * Holds State<T> objects (not raw unwrapped values) so Modifier.Node Draw phase
 * can read animated touch position, press strength & aurora phase directly with zero Compose recompositions.
 */
@Stable
class GlassLightingStates(
    val touchOffset: State<Offset>,
    val hasTouch: State<Boolean>,
    val pressStrength: State<Float>,
    val driftPhase: State<Float>,
    val focusAccent: State<Color>,
    val secondaryAccent: State<Color>
)

private val DefaultGlassLightingStates = GlassLightingStates(
    touchOffset = mutableStateOf(Offset(540f, 680f)),
    hasTouch = mutableStateOf(false),
    pressStrength = mutableStateOf(0f),
    driftPhase = mutableStateOf(0f),
    focusAccent = mutableStateOf(Color(0xFF38BDF8)),
    secondaryAccent = mutableStateOf(Color(0xFF00E5B4))
)

val LocalLiquidGlassState = compositionLocalOf { LiquidGlassState() }
val LocalGlassLightingStates = staticCompositionLocalOf { DefaultGlassLightingStates }

@Composable
fun EventCategory.luminousColor(): Color = LocalAppAppearance.current.colorFor(this)

fun EventCategory.defaultLuminousColor(): Color = when (this) {
    EventCategory.BIRTHDAY -> BirthdayDiamond
    EventCategory.EXAM -> ExamAmber
    EventCategory.HOMEWORK -> HomeworkCyan
    EventCategory.GENERAL -> GeneralViolet
}

// Single-pass Adreno 710 AGSL fluid aurora + luminous silk ribbon + bokeh + live touch caustic ripple shader (API 33+)
private const val LIQUID_AURORA_AGSL = """
    uniform float2 uResolution;
    uniform float2 uTouch;
    uniform float uTime;
    uniform float uMotion;
    uniform float uPress;
    uniform half4 uDeep;
    uniform half4 uSurface;
    uniform half4 uPrimary;
    uniform half4 uSecondary;
    uniform half4 uTertiary;

    half4 main(float2 fragCoord) {
        float2 res = max(uResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;

        half3 baseCol = mix(uDeep.rgb, uSurface.rgb, half(clamp(uv.y * 0.85 + 0.08 * sin(uv.x * 3.14159 + 0.4), 0.0, 1.0)));

        float2 tUv = uTouch / res;
        float driftX = sin(uTime) * 0.11 * uMotion;
        float driftY = cos(uTime * 0.8) * 0.08 * uMotion;

        // Subtle deep obsidian ambient aurora depth (never bright or whitewashed)
        float2 p1 = float2(0.18 + driftX, 0.16 + driftY);
        float2 d1 = (uv - p1) * float2(aspect, 1.0);
        float w1 = exp(-dot(d1, d1) * 2.8);

        float2 p2 = float2(0.84 - driftX * 1.1, 0.74 - driftY);
        float2 d2 = (uv - p2) * float2(aspect, 1.0);
        float w2 = exp(-dot(d2, d2) * 2.7);

        float2 p3 = float2(0.54 + cos(uTime * 0.7) * 0.14 * uMotion, 0.44 + sin(uTime * 0.9) * 0.11 * uMotion);
        float2 d3 = (uv - p3) * float2(aspect, 1.0);
        float w3 = exp(-dot(d3, d3) * 3.6);

        // Touch-only realistic refraction glow (zero hotspot at rest)
        float2 dt = (uv - tUv) * float2(aspect, 1.0);
        float distT = sqrt(dot(dt, dt));
        float touchGain = uPress * 0.44 * mix(0.5, 1.0, uMotion);
        float wt = exp(-distT * distT * 7.5) * touchGain;
        float ringRadius = 0.06 + uPress * 0.11;
        float rippleRing = exp(-pow(distT - ringRadius, 2.0) * 78.0) * (uPress * 0.14) * uMotion;

        float2 cDist = (uv - float2(0.5, 0.5)) * float2(aspect * 0.85, 1.0);
        float centerAtten = mix(0.58, 1.0, smoothstep(0.12, 0.80, length(cDist)));

        half3 col = baseCol;
        col += uPrimary.rgb * half((w1 * 0.16) * centerAtten);
        col += uSecondary.rgb * half((w2 * 0.15) * centerAtten);
        col += uTertiary.rgb * half((w3 * 0.08) * centerAtten + rippleRing);
        col += mix(uPrimary.rgb, uTertiary.rgb, half(0.5)) * half(wt * 0.34);

        return half4(clamp(col, half3(0.0), half3(1.0)), half(1.0));
    }
"""

@Volatile
private var cachedAuroraRuntimeShader: RuntimeShader? = null

fun prewarmLiquidAuroraShader(): RuntimeShader? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    ) {
        return null
    }
    return cachedAuroraRuntimeShader ?: runCatching {
        RuntimeShader(LIQUID_AURORA_AGSL).also { cachedAuroraRuntimeShader = it }
    }.getOrNull()
}

@Composable
fun LiquidAuroraContainer(
    focusMode: GlassFocusMode,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val rawTouchState = remember { mutableStateOf(Offset(540f, 680f)) }
    val hasTouchState = remember { mutableStateOf(false) }
    val isPointerDownState = remember { mutableStateOf(false) }

    val animatedTouchState = animateOffsetAsState(
        targetValue = if (reduceMotion) Offset(540f, 680f) else rawTouchState.value,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else {
            spring(
                dampingRatio = 0.70f,
                stiffness = 920f
            )
        },
        label = "liquid_touch_offset"
    )

    val pressStrengthState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (!reduceMotion && isPointerDownState.value) 1f else 0f,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else if (isPointerDownState.value) {
            spring(dampingRatio = 0.68f, stiffness = 720f)
        } else {
            spring(dampingRatio = 0.44f, stiffness = 320f)
        },
        label = "liquid_press_strength"
    )

    val primaryOrbColorState = animateColorAsState(
        targetValue = when (focusMode) {
            GlassFocusMode.CALENDAR -> appearance.secondaryAccent
            GlassFocusMode.COMPOSER -> appearance.primaryAccent
            GlassFocusMode.EXAM_ALERT -> appearance.colorFor(EventCategory.EXAM)
            GlassFocusMode.BIRTHDAY_GLOW -> appearance.colorFor(EventCategory.BIRTHDAY)
            GlassFocusMode.CHECK_IN -> appearance.tertiaryAccent
            GlassFocusMode.SETTINGS -> appearance.secondaryAccent
        },
        animationSpec = tween(if (reduceMotion) 0 else 440),
        label = "primary_orb"
    )

    val secondaryOrbColorState = animateColorAsState(
        targetValue = when (focusMode) {
            GlassFocusMode.CALENDAR -> appearance.tertiaryAccent
            GlassFocusMode.COMPOSER -> appearance.secondaryAccent
            GlassFocusMode.EXAM_ALERT -> appearance.primaryAccent
            GlassFocusMode.BIRTHDAY_GLOW -> appearance.skyHighlight
            GlassFocusMode.CHECK_IN -> appearance.primaryAccent
            GlassFocusMode.SETTINGS -> appearance.tertiaryAccent
        },
        animationSpec = tween(if (reduceMotion) 0 else 440),
        label = "secondary_orb"
    )

    val driftPhaseState = if (reduceMotion) {
        remember { mutableStateOf(0f) }
    } else {
        val infinite = rememberInfiniteTransition(label = "aurora_drift")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "drift_phase"
        )
    }

    val lightingStates = remember {
        GlassLightingStates(
            touchOffset = animatedTouchState,
            hasTouch = hasTouchState,
            pressStrength = pressStrengthState,
            driftPhase = driftPhaseState,
            focusAccent = primaryOrbColorState,
            secondaryAccent = secondaryOrbColorState
        )
    }

    val providedGlassState = remember(focusMode, reduceMotion) {
        LiquidGlassState(focusMode = focusMode, reduceMotion = reduceMotion)
    }

    val runtimeShader = remember { prewarmLiquidAuroraShader() }
    val auroraShaderBrush = remember(runtimeShader) { runtimeShader?.let { ShaderBrush(it) } }

    val isPixelGlitch = appearance.isPixelGlitchTheme
    val pixelGlitchCrtBrush = remember(isPixelGlitch) {
        if (!isPixelGlitch) null else runCatching {
            val bmp = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888).apply {
                // Phosphor cyber dots
                setPixel(0, 0, android.graphics.Color.argb(20, 0, 255, 204))
                setPixel(4, 0, android.graphics.Color.argb(16, 255, 0, 127))
                // Scanline row
                for (x in 0 until 8) {
                    setPixel(x, 3, android.graphics.Color.argb(34, 0, 0, 0))
                }
            }
            val shader = BitmapShader(
                bmp,
                Shader.TileMode.REPEAT,
                Shader.TileMode.REPEAT
            )
            ShaderBrush(shader)
        }.getOrNull()
    }

    val bgGradient = remember(appearance.backgroundDeep, appearance.backgroundSurface) {
        Brush.verticalGradient(
            colors = listOf(
                appearance.backgroundDeep,
                appearance.backgroundSurface,
                appearance.backgroundDeep
            )
        )
    }

    CompositionLocalProvider(
        LocalLiquidGlassState provides providedGlassState,
        LocalGlassLightingStates provides lightingStates
    ) {
        val containerModifier = if (reduceMotion) {
            modifier.fillMaxSize()
        } else {
            modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val active = event.changes.firstOrNull { it.pressed }
                            val first = active ?: event.changes.firstOrNull()
                            if (first != null) {
                                rawTouchState.value = first.position
                                if (!hasTouchState.value) {
                                    hasTouchState.value = true
                                }
                            }
                            val downNow = active != null
                            if (downNow != isPointerDownState.value) {
                                isPointerDownState.value = downNow
                            }
                        }
                    }
                }
        }

        Box(modifier = containerModifier) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val motionScale = if (reduceMotion) 0f else 1f
                val driftPhase = driftPhaseState.value
                val press = pressStrengthState.value
                val smoothTouch = if (reduceMotion || !hasTouchState.value) {
                    Offset(w * 0.5f, h * 0.32f)
                } else {
                    animatedTouchState.value
                }
                val primaryOrbColor = primaryOrbColorState.value
                val secondaryOrbColor = secondaryOrbColorState.value

                if (appearance.amoledBlackEnabled) {
                    drawRect(color = Color.Black)
                    val orb1Center = Offset(
                        x = w * 0.22f + (cos(driftPhase) * (w * 0.06f)) * motionScale,
                        y = h * 0.14f + (sin(driftPhase) * (h * 0.04f)) * motionScale
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryOrbColor.copy(alpha = 0.055f),
                                Color.Transparent
                            ),
                            center = orb1Center,
                            radius = (w * 0.62f).coerceAtLeast(80f)
                        ),
                        radius = (w * 0.62f).coerceAtLeast(80f),
                        center = orb1Center
                    )
                    if (!reduceMotion && press > 0.01f) {
                        val touchRadius = (w * (0.28f + press * 0.12f)).coerceAtLeast(48f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    appearance.skyHighlight.copy(alpha = press * 0.10f),
                                    Color.Transparent
                                ),
                                center = smoothTouch,
                                radius = touchRadius
                            ),
                            radius = touchRadius,
                            center = smoothTouch
                        )
                    }
                    return@Canvas
                }

                if (runtimeShader != null && auroraShaderBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && w > 0f && h > 0f) {
                    val shaderDrawn = runCatching {
                        runtimeShader.setFloatUniform("uResolution", w, h)
                        runtimeShader.setFloatUniform("uTouch", smoothTouch.x, smoothTouch.y)
                        runtimeShader.setFloatUniform("uTime", driftPhase)
                        runtimeShader.setFloatUniform("uMotion", motionScale)
                        runtimeShader.setFloatUniform("uPress", press)
                        runtimeShader.setColorUniform("uDeep", appearance.backgroundDeep.toPackedArgbInt())
                        runtimeShader.setColorUniform("uSurface", appearance.backgroundSurface.toPackedArgbInt())
                        runtimeShader.setColorUniform("uPrimary", primaryOrbColor.toPackedArgbInt())
                        runtimeShader.setColorUniform("uSecondary", secondaryOrbColor.toPackedArgbInt())
                        runtimeShader.setColorUniform("uTertiary", appearance.tertiaryAccent.toPackedArgbInt())
                        drawRect(brush = auroraShaderBrush)
                    }.isSuccess
                    if (shaderDrawn) {
                        pixelGlitchCrtBrush?.let { drawRect(brush = it) }
                        return@Canvas
                    }
                }

                // Fallback smooth gradient canvas for < API 33 or Robolectric
                drawRect(brush = bgGradient)

                val orb1Center = Offset(
                    x = w * 0.20f + (cos(driftPhase) * (w * 0.08f)) * motionScale,
                    y = h * 0.14f + (sin(driftPhase) * (h * 0.05f)) * motionScale
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryOrbColor.copy(alpha = 0.17f),
                            appearance.primaryAccent.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = orb1Center,
                        radius = (w * 0.72f).coerceAtLeast(80f)
                    ),
                    radius = (w * 0.72f).coerceAtLeast(80f),
                    center = orb1Center
                )

                val orb2Center = Offset(
                    x = w * 0.84f + (-sin(driftPhase) * (w * 0.09f)) * motionScale,
                    y = h * 0.76f + (cos(driftPhase) * (h * 0.05f)) * motionScale
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryOrbColor.copy(alpha = 0.15f),
                            appearance.primaryAccent.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = orb2Center,
                        radius = (w * 0.70f).coerceAtLeast(80f)
                    ),
                    radius = (w * 0.70f).coerceAtLeast(80f),
                    center = orb2Center
                )

                if (!reduceMotion && press > 0.01f) {
                    val touchRadius = (w * (0.34f + press * 0.14f)).coerceAtLeast(56f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                appearance.skyHighlight.copy(alpha = press * 0.18f),
                                appearance.tertiaryAccent.copy(alpha = press * 0.10f),
                                Color.Transparent
                            ),
                            center = smoothTouch,
                            radius = touchRadius
                        ),
                        radius = touchRadius,
                        center = smoothTouch
                    )
                }

                pixelGlitchCrtBrush?.let { drawRect(brush = it) }
            }

            content()
        }
    }
}

/**
 * Local luminous Liquid Glass lighting host for ModalBottomSheet / ModalDrawerSheet / Dialog windows.
 * Tracks touch inside the separate overlay window so glass highlights chase the user's finger, and paints
 * a translucent frosted aurora veil behind nested cards so sheets never appear dark or flat.
 */
@Composable
fun LiquidGlassOverlayBox(
    accent: Color,
    shape: Shape,
    cornerRadius: Dp = 28.dp,
    borderWidth: Dp = 1.25.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalAppAppearance.current
    val parentGlass = LocalLiquidGlassState.current
    val reduceMotion = parentGlass.reduceMotion

    val rawTouchState = remember { mutableStateOf(Offset(540f, 360f)) }
    val hasTouchState = remember { mutableStateOf(false) }
    val isPointerDownState = remember { mutableStateOf(false) }

    val animatedTouchState = animateOffsetAsState(
        targetValue = if (reduceMotion) Offset(540f, 360f) else rawTouchState.value,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 920f)
        },
        label = "sheet_touch_offset"
    )
    val pressStrengthState = animateFloatAsState(
        targetValue = if (!reduceMotion && isPointerDownState.value) 1f else 0f,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else if (isPointerDownState.value) {
            spring(dampingRatio = 0.60f, stiffness = 780f)
        } else {
            spring(dampingRatio = 0.36f, stiffness = 340f)
        },
        label = "sheet_press_strength"
    )

    val focusAccentState = animateColorAsState(
        targetValue = accent,
        animationSpec = tween(if (reduceMotion) 0 else 320),
        label = "sheet_focus_accent"
    )
    val secondaryAccentState = animateColorAsState(
        targetValue = appearance.tertiaryAccent,
        animationSpec = tween(if (reduceMotion) 0 else 320),
        label = "sheet_secondary_accent"
    )
    val parentLighting = LocalGlassLightingStates.current
    val overlayLighting = remember(parentLighting) {
        GlassLightingStates(
            touchOffset = animatedTouchState,
            hasTouch = hasTouchState,
            pressStrength = pressStrengthState,
            driftPhase = parentLighting.driftPhase,
            focusAccent = focusAccentState,
            secondaryAccent = secondaryAccentState
        )
    }

    val touchModifier = if (reduceMotion) {
        modifier
    } else {
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    val first = active ?: event.changes.firstOrNull()
                    if (first != null) {
                        rawTouchState.value = first.position
                        if (!hasTouchState.value) hasTouchState.value = true
                    }
                    val downNow = active != null
                    if (downNow != isPointerDownState.value) {
                        isPointerDownState.value = downNow
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalGlassLightingStates provides overlayLighting) {
        Box(
            modifier = touchModifier.liquidGlassSurface(
                shape = shape,
                cornerRadius = cornerRadius,
                tintColor = accent,
                baseAlpha = 0.07f,
                highlightAlpha = 0.34f,
                borderWidth = borderWidth
            )
        ) {
            // Deep dark smoked crystal surface for sheets/drawers (minimal glow, zero white haze)
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                val clip = Path().apply {
                    when (val o = shape.createOutline(size, layoutDirection, this@Canvas)) {
                        is Outline.Rectangle -> addRect(o.rect)
                        is Outline.Rounded -> addRoundRect(o.roundRect)
                        is Outline.Generic -> addPath(o.path)
                    }
                }
                clipPath(clip) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                appearance.backgroundElevated.copy(alpha = 0.86f),
                                appearance.backgroundSurface.copy(alpha = 0.90f),
                                appearance.backgroundDeep.copy(alpha = 0.94f)
                            )
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.18f, h * 0.08f),
                            radius = (w * 0.72f).coerceAtLeast(80f)
                        ),
                        radius = (w * 0.72f).coerceAtLeast(80f),
                        center = Offset(w * 0.18f, h * 0.08f)
                    )
                }
            }
            content()
        }
    }
}

private fun Color.toPackedArgbInt(): Int {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * High-craft glossy Liquid Glass surface implemented via Modifier.Node (zero Modifier.composed overhead).
 * Optimized for 120Hz displays: hero surfaces shimmer smoothly; inner pills & cells only redraw lighting
 * when interacted with, cutting idle GPU invalidations while flashing lively specular streaks on touch.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape,
    cornerRadius: Dp = 24.dp,
    tintColor: Color? = null,
    baseAlpha: Float = 0.14f,
    highlightAlpha: Float = 0.44f,
    borderWidth: Dp = 1.2.dp
): Modifier = this then LiquidGlassElement(
    shape = shape,
    cornerRadius = cornerRadius,
    tintColor = tintColor,
    baseAlpha = baseAlpha,
    highlightAlpha = highlightAlpha,
    borderWidth = borderWidth
)

private data class LiquidGlassElement(
    val shape: Shape,
    val cornerRadius: Dp,
    val tintColor: Color?,
    val baseAlpha: Float,
    val highlightAlpha: Float,
    val borderWidth: Dp
) : ModifierNodeElement<LiquidGlassNode>() {

    override fun create(): LiquidGlassNode = LiquidGlassNode(
        shape = shape,
        cornerRadius = cornerRadius,
        tintColor = tintColor,
        baseAlpha = baseAlpha,
        highlightAlpha = highlightAlpha,
        borderWidth = borderWidth
    )

    override fun update(node: LiquidGlassNode) {
        node.shape = shape
        node.cornerRadius = cornerRadius
        node.tintColor = tintColor
        node.baseAlpha = baseAlpha
        node.highlightAlpha = highlightAlpha
        node.borderWidth = borderWidth
        node.invalidateOutline()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassSurface"
        properties["cornerRadius"] = cornerRadius
        properties["tintColor"] = tintColor
        properties["baseAlpha"] = baseAlpha
        properties["highlightAlpha"] = highlightAlpha
        properties["borderWidth"] = borderWidth
    }
}

private class LiquidGlassNode(
    var shape: Shape,
    var cornerRadius: Dp,
    var tintColor: Color?,
    var baseAlpha: Float,
    var highlightAlpha: Float,
    var borderWidth: Dp
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var windowPosition: Offset = Offset.Zero
    private var cachedSize: Size = Size.Unspecified
    private var cachedDirection: LayoutDirection? = null
    private var cachedShape: Shape? = null
    private var cachedOutline: Outline? = null
    private val clipPath = Path()

    // Cached Brush state to eliminate per-frame heap allocations on static/idle surfaces
    private var cachedWidth: Float = -1f
    private var cachedHeight: Float = -1f
    private var cachedEffectiveTint: Color = Color.Unspecified
    private var cachedSkyHighlight: Color = Color.Unspecified
    private var cachedTertiaryAccent: Color = Color.Unspecified
    private var cachedFocusAccent: Color = Color.Unspecified
    private var cachedSecondaryAccent: Color = Color.Unspecified
    private var cachedHighlightScale: Float = -1f
    private var cachedBaseScale: Float = -1f
    private var cachedBaseAlpha: Float = -1f
    private var cachedHighlightAlpha: Float = -1f
    private var cachedLightCenter: Offset = Offset.Unspecified
    private var cachedPressBoost: Float = -1f
    private var cachedEnergy: Float = -1f

    private var cachedBaseTintBrush: Brush? = null
    private var cachedMeniscusBrush: Brush? = null
    private var cachedSheenBrush: Brush? = null
    private var cachedBorderBrush: Brush? = null
    private var cachedPrismStreakBrush: Brush? = null
    private var cachedInnerEdgeBrush: Brush? = null
    private var cachedPixelShader: ShaderBrush? = null

    fun invalidateOutline() {
        cachedOutline = null
        cachedWidth = -1f
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val pos = coordinates.positionInWindow()
        if (pos != windowPosition) {
            windowPosition = pos
        }
    }

    private fun ContentDrawScope.resolveClipPath(size: Size, layoutDirection: LayoutDirection): Path {
        val outline = if (
            cachedOutline != null &&
            cachedSize == size &&
            cachedDirection == layoutDirection &&
            cachedShape == shape
        ) {
            cachedOutline!!
        } else {
            shape.createOutline(size, layoutDirection, this).also {
                cachedOutline = it
                cachedSize = size
                cachedDirection = layoutDirection
                cachedShape = shape
            }
        }
        clipPath.reset()
        when (outline) {
            is Outline.Rectangle -> clipPath.addRect(outline.rect)
            is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
            is Outline.Generic -> clipPath.addPath(outline.path)
        }
        return clipPath
    }

    override fun ContentDrawScope.draw() {
        val appearance: AppAppearance = currentValueOf(LocalAppAppearance)
        val glassState: LiquidGlassState = currentValueOf(LocalLiquidGlassState)
        val lighting: GlassLightingStates = currentValueOf(LocalGlassLightingStates)

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            drawContent()
            return
        }

        val effectiveTint = tintColor ?: appearance.primaryAccent
        val baseScale = appearance.glassIntensity.baseScale
        val highlightScale = appearance.glassIntensity.highlightScale
        val scaledHighlightAlpha = (highlightAlpha * highlightScale).coerceIn(0.28f, 1.0f)

        val crPx = cornerRadius.toPx().coerceIn(0f, minOf(w, h) * 0.5f)
        val cr = CornerRadius(crPx, crPx)
        val strokePx = borderWidth.toPx().coerceAtLeast(1.1f)

        val reduceMotion = glassState.reduceMotion
        val pressBoost = if (reduceMotion) 0f else lighting.pressStrength.value
        val activeFocusAccent = lighting.focusAccent.value
        val secondaryOrbAccent = lighting.secondaryAccent.value

        val defaultLight = Offset(x = w * 0.26f, y = h * 0.16f)
        val lightCenter = if (!reduceMotion && pressBoost > 0.005f && lighting.hasTouch.value) {
            val localTouch = lighting.touchOffset.value - windowPosition
            Offset(
                x = localTouch.x.coerceIn(-w * 0.35f, w * 1.35f),
                y = localTouch.y.coerceIn(-h * 0.35f, h * 1.35f)
            )
        } else {
            defaultLight
        }

        val center = Offset(w * 0.5f, h * 0.5f)
        val distToTouch = hypot(lightCenter.x - center.x, lightCenter.y - center.y)
        val touchProximity = (1f - (distToTouch / (maxOf(w, h) * 1.25f + 160f))).coerceIn(0f, 1f)
        // Strictly 0 at rest — specular sheen & interactive rim boost appear ONLY on touch
        val energy = if (!reduceMotion && pressBoost > 0.005f) {
            (touchProximity * pressBoost).coerceIn(0f, 1.0f)
        } else {
            0f
        }

        val staticGeomChanged = cachedWidth != w ||
            cachedHeight != h ||
            cachedEffectiveTint != effectiveTint ||
            cachedSkyHighlight != appearance.skyHighlight ||
            cachedTertiaryAccent != appearance.tertiaryAccent ||
            cachedBaseScale != baseScale ||
            cachedBaseAlpha != baseAlpha ||
            cachedHighlightScale != highlightScale ||
            cachedHighlightAlpha != highlightAlpha

        val dynamicChanged = staticGeomChanged ||
            cachedLightCenter != lightCenter ||
            cachedPressBoost != pressBoost ||
            cachedEnergy != energy ||
            cachedFocusAccent != activeFocusAccent ||
            cachedSecondaryAccent != secondaryOrbAccent

        if (staticGeomChanged) {
            // Deep smoked obsidian glass body (zero white glare at rest)
            val tintStrength = if (appearance.isPixelGlitchTheme) {
                0.20f
            } else if (baseAlpha >= 0.18f) {
                (baseAlpha * 0.42f * baseScale).coerceIn(0.08f, 0.22f)
            } else {
                (0.038f * baseScale).coerceIn(0.02f, 0.07f)
            }
            cachedBaseTintBrush = Brush.linearGradient(
                colors = listOf(
                    effectiveTint.copy(alpha = tintStrength),
                    appearance.backgroundElevated.copy(alpha = if (appearance.isPixelGlitchTheme) 0.32f else 0.16f),
                    appearance.backgroundSurface.copy(alpha = if (appearance.isPixelGlitchTheme) 0.25f else 0.12f)
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            )
        }

        if (dynamicChanged) {
            val dir = lightCenter - center
            val dirLen = hypot(dir.x, dir.y).coerceAtLeast(1f)
            val nx = dir.x / dirLen
            val ny = dir.y / dirLen
            val halfDiag = hypot(w * 0.5f, h * 0.5f).coerceAtLeast(24f)
            val borderStart = Offset(center.x + nx * halfDiag, center.y + ny * halfDiag)
            val borderEnd = Offset(center.x - nx * halfDiag, center.y - ny * halfDiag)

            // Realistic specular edge catchlight ONLY on touch
            cachedMeniscusBrush = if (energy > 0.01f) {
                Brush.verticalGradient(
                    colors = listOf(
                        lerp(effectiveTint, GlassWhite, 0.22f).copy(alpha = (0.11f * energy * highlightScale).coerceAtMost(0.16f)),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = (h * 0.20f).coerceIn(8f, 22f)
                )
            } else {
                null
            }

            // Realistic finger-tracking chromatic refraction sheen ONLY on touch
            cachedSheenBrush = if (energy > 0.01f) {
                val sheenRadius = (maxOf(w, h) * 0.72f).coerceAtLeast(84f)
                Brush.radialGradient(
                    colors = listOf(
                        appearance.skyHighlight.copy(alpha = (scaledHighlightAlpha * energy * 0.16f).coerceAtMost(0.18f)),
                        effectiveTint.copy(alpha = (scaledHighlightAlpha * energy * 0.14f).coerceAtMost(0.16f)),
                        Color.Transparent
                    ),
                    center = lightCenter,
                    radius = sheenRadius
                )
            } else {
                null
            }

            // Crisp understated dark-glass rim at rest; catches subtle realistic glint only on touch
            val restBorderAlpha = if (appearance.isPixelGlitchTheme) {
                0.48f
            } else {
                (0.22f * highlightScale).coerceIn(0.16f, 0.30f)
            }
            val touchBorderBoost = if (appearance.isPixelGlitchTheme) {
                energy * 0.44f
            } else {
                energy * 0.32f * highlightScale
            }
            val touchCornerColor = if (appearance.isPixelGlitchTheme) {
                Color(0xFFFF007F) // Electric neon pink bloom!
            } else {
                lerp(effectiveTint, GlassWhite, 0.25f)
            }
            cachedBorderBrush = Brush.linearGradient(
                colors = listOf(
                    (if (energy > 0.01f) touchCornerColor else effectiveTint)
                        .copy(alpha = (restBorderAlpha + touchBorderBoost).coerceAtMost(0.92f)),
                    effectiveTint.copy(alpha = (restBorderAlpha * 0.88f + touchBorderBoost * 0.60f).coerceAtMost(0.85f)),
                    (if (appearance.isPixelGlitchTheme) Color(0xFF00E5FF) else appearance.backgroundElevated)
                        .copy(alpha = if (appearance.isPixelGlitchTheme) 0.45f else 0.22f),
                    effectiveTint.copy(alpha = (restBorderAlpha * 0.65f).coerceAtMost(0.48f))
                ),
                start = borderStart,
                end = borderEnd
            )

            cachedPrismStreakBrush = null
            cachedInnerEdgeBrush = null

            cachedWidth = w
            cachedHeight = h
            cachedEffectiveTint = effectiveTint
            cachedSkyHighlight = appearance.skyHighlight
            cachedTertiaryAccent = appearance.tertiaryAccent
            cachedBaseScale = baseScale
            cachedBaseAlpha = baseAlpha
            cachedHighlightScale = highlightScale
            cachedHighlightAlpha = highlightAlpha
            cachedLightCenter = lightCenter
            cachedPressBoost = pressBoost
            cachedEnergy = energy
            cachedFocusAccent = activeFocusAccent
            cachedSecondaryAccent = secondaryOrbAccent
        }

        val clip = resolveClipPath(size, layoutDirection)
        clipPath(clip) {
            cachedBaseTintBrush?.let { drawRoundRect(brush = it, cornerRadius = cr) }
            if (appearance.isPixelGlitchTheme) {
                if (cachedPixelShader == null) {
                    cachedPixelShader = runCatching {
                        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                            setPixel(0, 0, android.graphics.Color.argb(24, 0, 255, 204))
                        }
                        val shader = BitmapShader(
                            bmp,
                            Shader.TileMode.REPEAT,
                            Shader.TileMode.REPEAT
                        )
                        ShaderBrush(shader)
                    }.getOrNull()
                }
                cachedPixelShader?.let { drawRoundRect(brush = it, cornerRadius = cr) }
            }
            cachedMeniscusBrush?.let { drawRoundRect(brush = it, cornerRadius = cr) }
            cachedSheenBrush?.let { drawRoundRect(brush = it, cornerRadius = cr) }
            this@draw.drawContent()
        }

        val outline = cachedOutline ?: shape.createOutline(size, layoutDirection, this)
        val strokeWidth = if (appearance.isPixelGlitchTheme) {
            strokePx.coerceIn(1.2.dp.toPx(), 1.7.dp.toPx())
        } else {
            strokePx.coerceAtMost(1.25.dp.toPx())
        }
        cachedBorderBrush?.let {
            drawOutline(
                outline = outline,
                brush = it,
                style = Stroke(width = strokeWidth)
            )
        }
    }
}
