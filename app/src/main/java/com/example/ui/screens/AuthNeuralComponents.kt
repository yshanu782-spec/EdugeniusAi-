package com.example.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EduElectricBlue
import com.example.ui.theme.EduLavenderAccent
import com.example.ui.theme.EduRoyalPurple
import com.example.ui.theme.InkBlue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SaffronAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun isReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

private data class AmbientParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val phase: Float,
    val speed: Float,
    val isBlue: Boolean
)

private val AMBIENT_PARTICLES = listOf(
    AmbientParticle(0.11f, 0.14f, 2.8f, 0.3f, 1.0f, true),
    AmbientParticle(0.86f, 0.12f, 2.4f, 1.8f, 0.8f, false),
    AmbientParticle(0.24f, 0.27f, 2.0f, 3.1f, 1.1f, false),
    AmbientParticle(0.76f, 0.24f, 3.0f, 0.9f, 0.9f, true),
    AmbientParticle(0.08f, 0.48f, 2.6f, 4.4f, 0.7f, false),
    AmbientParticle(0.92f, 0.52f, 2.2f, 2.2f, 1.2f, true),
    AmbientParticle(0.17f, 0.74f, 2.5f, 5.1f, 0.9f, true),
    AmbientParticle(0.83f, 0.78f, 2.8f, 1.3f, 1.0f, false),
    AmbientParticle(0.38f, 0.91f, 2.0f, 3.9f, 0.8f, true),
    AmbientParticle(0.68f, 0.89f, 2.2f, 2.7f, 1.1f, false)
)

@Composable
fun PremiumAuthBackground(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val phase: Float
    val wavePhase: Float
    if (reducedMotion) {
        phase = 0f
        wavePhase = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "authPremiumBg")
        phase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambientPhase"
        ).value
        wavePhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        ).value
    }

    val topNavy = if (darkTheme) Color(0xFF040714) else Color(0xFFF3F2FC)
    val midNavy = if (darkTheme) Color(0xFF090E2A) else Color(0xFFEBE8FA)
    val deepPurple = if (darkTheme) Color(0xFF170F3C) else Color(0xFFE3DDF9)
    val bottomNavy = if (darkTheme) Color(0xFF06091B) else Color(0xFFF5F4FD)

    val glowBlue = if (darkTheme) EduElectricBlue.copy(alpha = 0.28f) else InkBlue.copy(alpha = 0.14f)
    val glowPurple = if (darkTheme) EduRoyalPurple.copy(alpha = 0.34f) else SaffronAmber.copy(alpha = 0.15f)
    val glowSoft = if (darkTheme) EduLavenderAccent.copy(alpha = 0.12f) else Color(0xFF8B5CF6).copy(alpha = 0.08f)
    val waveStroke1 = if (darkTheme) EduElectricBlue.copy(alpha = 0.13f) else InkBlue.copy(alpha = 0.08f)
    val waveStroke2 = if (darkTheme) EduRoyalPurple.copy(alpha = 0.18f) else SaffronAmber.copy(alpha = 0.10f)
    val particleBlue = if (darkTheme) Color(0xFF7BB1FF) else InkBlue
    val particlePurple = if (darkTheme) EduLavenderAccent else SaffronAmber

    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(topNavy, midNavy, deepPurple, bottomNavy),
                    start = Offset.Zero,
                    end = Offset(800f, 1800f)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-center radial aura behind the Hero AI Orb
            val auraCenter = Offset(
                x = w * 0.50f + sin(phase * 0.6f) * 16f,
                y = h * 0.21f + cos(phase * 0.6f) * 12f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowPurple, glowBlue.copy(alpha = if (darkTheme) 0.16f else 0.08f), Color.Transparent),
                    center = auraCenter,
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = auraCenter
            )

            // Secondary bottom-right soft royal purple glow
            val brCenter = Offset(
                x = w * 0.88f + cos(phase * 0.7f) * 20f,
                y = h * 0.82f + sin(phase * 0.7f) * 16f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowSoft, Color.Transparent),
                    center = brCenter,
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = brCenter
            )

            // Subtle moving gradient wave lines
            val steps = 14
            wavePath.reset()
            val y1 = h * 0.42f
            for (i in 0..steps) {
                val x = (w / steps) * i
                val t = (i.toFloat() / steps) * (2f * PI).toFloat()
                val y = y1 + sin(t + wavePhase) * 28f
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = waveStroke1,
                style = Stroke(width = 2.0f, cap = StrokeCap.Round)
            )

            wavePath.reset()
            val y2 = h * 0.68f
            for (i in 0..steps) {
                val x = (w / steps) * i
                val t = (i.toFloat() / steps) * (2f * PI).toFloat()
                val y = y2 + cos(t - wavePhase * 0.85f) * 32f
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = waveStroke2,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )

            // Very subtle sparse ambient glowing particles
            for (p in AMBIENT_PARTICLES) {
                val px = w * p.xFrac + sin(phase * p.speed + p.phase) * 14f
                val py = h * p.yFrac + cos(phase * p.speed * 0.8f + p.phase) * 11f
                val twinkle = if (reducedMotion) 0.7f else 0.45f + 0.50f * (0.5f + 0.5f * sin(phase * 2.2f + p.phase))
                val c = if (p.isBlue) particleBlue else particlePurple
                drawCircle(
                    color = c.copy(alpha = twinkle * if (darkTheme) 0.20f else 0.12f),
                    radius = p.radius * 3.4f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = c.copy(alpha = twinkle * if (darkTheme) 0.78f else 0.45f),
                    radius = p.radius,
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
fun FuturisticAiOrb(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    orbSize: Dp = 132.dp,
    modifier: Modifier = Modifier
) {
    val floatY: Float
    val breathScale: Float
    val rotDeg: Float
    if (reducedMotion) {
        floatY = 0f
        breathScale = 1f
        rotDeg = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "aiOrb")
        floatY = infinite.animateFloat(
            initialValue = -5.5f,
            targetValue = 5.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbFloat"
        ).value
        breathScale = infinite.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbBreath"
        ).value
        rotDeg = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbRot"
        ).value
    }

    val blue = if (darkTheme) EduElectricBlue else InkBlue
    val purple = if (darkTheme) EduRoyalPurple else SaffronAmber
    val lavender = if (darkTheme) EduLavenderAccent else Color(0xFF9333EA)

    Box(
        modifier = modifier
            .size(orbSize)
            .graphicsLayer {
                translationY = floatY.dp.toPx()
                scaleX = breathScale
                scaleY = breathScale
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.44f

            // Outer atmospheric glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        purple.copy(alpha = if (darkTheme) 0.45f else 0.25f),
                        blue.copy(alpha = if (darkTheme) 0.22f else 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r * 1.32f
                ),
                radius = r * 1.32f,
                center = center
            )

            // Tilted energy orbital ring 1
            rotate(degrees = 24f + rotDeg * 0.25f, pivot = center) {
                drawOval(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, blue.copy(alpha = 0.85f), lavender.copy(alpha = 0.9f), Color.Transparent),
                        center = center
                    ),
                    topLeft = Offset(center.x - r * 1.12f, center.y - r * 0.44f),
                    size = Size(r * 2.24f, r * 0.88f),
                    style = Stroke(width = 2.6f)
                )
            }

            // Tilted energy orbital ring 2
            rotate(degrees = -34f - rotDeg * 0.18f, pivot = center) {
                drawOval(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, purple.copy(alpha = 0.9f), blue.copy(alpha = 0.65f), Color.Transparent),
                        center = center
                    ),
                    topLeft = Offset(center.x - r * 1.06f, center.y - r * 0.36f),
                    size = Size(r * 2.12f, r * 0.72f),
                    style = Stroke(width = 2.0f)
                )
            }

            // Subtle orbiting luminous beads
            for (k in 0 until 4) {
                val angle = Math.toRadians((rotDeg + k * 90.0)).toFloat()
                val bx = center.x + cos(angle) * r * 0.98f
                val by = center.y + sin(angle) * r * 0.98f
                drawCircle(
                    color = (if (k % 2 == 0) blue else lavender).copy(alpha = 0.28f),
                    radius = 9f,
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = if (k % 2 == 0) Color.White else lavender,
                    radius = 3.2f,
                    center = Offset(bx, by)
                )
            }

            // Deep glass core sphere
            val sphereR = r * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7CAEFF),
                        blue,
                        purple,
                        Color(0xFF151245)
                    ),
                    center = Offset(center.x - sphereR * 0.28f, center.y - sphereR * 0.30f),
                    radius = sphereR * 1.48f
                ),
                radius = sphereR,
                center = center
            )

            // Fine neural mesh inside the orb
            val nodeCount = 6
            val meshPts = Array(nodeCount) { i ->
                val a = Math.toRadians((rotDeg * 0.4f + i * (360f / nodeCount)).toDouble()).toFloat()
                Offset(
                    x = center.x + cos(a) * sphereR * 0.56f,
                    y = center.y + sin(a) * sphereR * 0.56f
                )
            }
            for (i in 0 until nodeCount) {
                drawLine(
                    color = Color.White.copy(alpha = 0.32f),
                    start = center,
                    end = meshPts[i],
                    strokeWidth = 1.2f
                )
                drawLine(
                    color = lavender.copy(alpha = 0.30f),
                    start = meshPts[i],
                    end = meshPts[(i + 1) % nodeCount],
                    strokeWidth = 1.0f
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 2.6f,
                    center = meshPts[i]
                )
            }

            // Crisp outer glass rim highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        blue.copy(alpha = 0.35f),
                        purple.copy(alpha = 0.55f)
                    ),
                    start = Offset(center.x - sphereR, center.y - sphereR),
                    end = Offset(center.x + sphereR, center.y + sphereR)
                ),
                radius = sphereR,
                center = center,
                style = Stroke(width = 1.8f)
            )

            // Soft specular light reflection arc (top-left)
            drawArc(
                color = Color.White.copy(alpha = 0.55f),
                startAngle = 205f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(center.x - sphereR * 0.82f, center.y - sphereR * 0.82f),
                size = Size(sphereR * 1.64f, sphereR * 1.64f),
                style = Stroke(width = 2.8f, cap = StrokeCap.Round)
            )

            // Central 4-point AI star core
            val starR = sphereR * 0.34f
            val innerR = starR * 0.30f
            val star = Path().apply {
                for (i in 0 until 8) {
                    val rr = if (i % 2 == 0) starR else innerR
                    val a = i * (PI.toFloat() / 4f) - (PI.toFloat() / 2f)
                    val px = center.x + cos(a) * rr
                    val py = center.y + sin(a) * rr
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = star, color = Color.White)
        }
    }
}

@Composable
fun GradientBrandTitle(
    text: String,
    style: TextStyle,
    darkTheme: Boolean,
    textAlign: TextAlign = TextAlign.Center
) {
    val brush = remember(darkTheme) {
        if (darkTheme) {
            Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFF9AC2FF), EduLavenderAccent)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(InkBlue, SaffronAmber, Color(0xFF4F46E5))
            )
        }
    }
    Text(
        text = text,
        style = style.copy(brush = brush),
        textAlign = textAlign
    )
}

@Composable
fun PremiumGlassCard(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgColor = if (darkTheme) {
        Color(0xFF0E1535).copy(alpha = 0.72f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }
    val borderBrush = if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                EduElectricBlue.copy(alpha = 0.36f),
                EduRoyalPurple.copy(alpha = 0.34f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                InkBlue.copy(alpha = 0.22f),
                SaffronAmber.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.90f)
            )
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = if (darkTheme) 16.dp else 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            content = content
        )
    }
}

@Composable
fun PremiumAuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String = ""
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val glowColor by animateColorAsState(
        targetValue = when {
            errorText != null -> MaterialTheme.colorScheme.error
            focused && darkTheme -> EduElectricBlue
            focused -> InkBlue
            darkTheme -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        },
        animationSpec = tween(200),
        label = "fieldGlow"
    )

    val containerBg = if (darkTheme) {
        Color(0xFF131B3E).copy(alpha = if (focused) 0.92f else 0.72f)
    } else {
        Color(0xFFF6F5FE)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            leadingIcon = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (focused) {
                        if (darkTheme) EduLavenderAccent else InkBlue
                    } else {
                        if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = if (isPassword && onTogglePasswordVisibility != null) {
                {
                    IconButton(onClick = onTogglePasswordVisibility) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else null,
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            isError = errorText != null,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = containerBg,
                unfocusedContainerColor = containerBg,
                errorContainerColor = containerBg,
                focusedBorderColor = glowColor,
                unfocusedBorderColor = glowColor,
                errorBorderColor = MaterialTheme.colorScheme.error,
                focusedTextColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface,
                focusedLabelColor = if (darkTheme) EduLavenderAccent else InkBlue,
                unfocusedLabelColor = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant,
                cursorColor = if (darkTheme) EduElectricBlue else InkBlue
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
        )

        AnimatedVisibility(
            visible = errorText != null,
            enter = fadeIn() + expandVertically(),
            exit = shrinkVertically()
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun PremiumGradientButton(
    text: String,
    isLoading: Boolean,
    reducedMotion: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSuccess: Boolean = false,
    successText: String = "Success",
    enabled: Boolean = true,
    testTag: String = ""
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !isLoading && !isSuccess) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "gradBtnScale"
    )

    val shift: Float = if (reducedMotion || isLoading || isSuccess || !enabled) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "gradBtnSheen")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sheen"
        ).value
    }

    val start = when {
        isSuccess -> Color(0xFF0F8A65)
        darkTheme -> EduElectricBlue
        else -> InkBlue
    }
    val end = when {
        isSuccess -> Color(0xFF10B981)
        darkTheme -> EduRoyalPurple
        else -> SaffronAmber
    }
    val mid = if (isSuccess) Color(0xFF059669) else Color(0xFF5A65F7)

    val brush = Brush.horizontalGradient(
        0f to start,
        (0.32f + shift * 0.34f) to mid,
        1f to end
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brush, alpha = if (enabled) 1f else 0.55f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.28f)),
                enabled = enabled && !isLoading && !isSuccess,
                role = Role.Button,
                onClick = onClick
            )
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = when {
                isSuccess -> "SUCCESS"
                isLoading -> "LOADING"
                else -> "IDLE"
            },
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(150))
            },
            label = "primBtnContent"
        ) { state ->
            when (state) {
                "SUCCESS" -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = successText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                "LOADING" -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Please wait…",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }

                else -> Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun GoogleAuthButton(
    text: String,
    isLoading: Boolean,
    isSuccess: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "google_sign_in_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !isLoading && !isSuccess) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "googleBtnScale"
    )

    val bg = when {
        isSuccess -> Color(0xFF0F8A65)
        darkTheme -> Color.White.copy(alpha = 0.08f)
        else -> Color.White
    }
    val border = if (isSuccess) {
        Color(0xFF10B981)
    } else if (darkTheme) {
        Color.White.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }
    val contentColor = if (isSuccess || darkTheme) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.16f)),
                enabled = !isLoading && !isSuccess,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = when {
                isSuccess -> "SUCCESS"
                isLoading -> "LOADING"
                else -> "IDLE"
            },
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "googleBtnState"
        ) { state ->
            when (state) {
                "SUCCESS" -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Google sign-in successful",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Welcome back!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                "LOADING" -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Connecting Google…",
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                }

                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "G",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = InkBlue
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
fun OrDivider(darkTheme: Boolean) {
    val lineColor = if (darkTheme) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant
    val labelColor = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor)
        Text(
            text = "OR",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor)
    }
}

@Composable
fun AuthNoticeBanner(
    message: String,
    isError: Boolean,
    isSuccess: Boolean = false,
    darkTheme: Boolean = true
) {
    val bg = when {
        isSuccess && darkTheme -> Color(0xFF0F8A65).copy(alpha = 0.22f)
        isSuccess -> Color(0xFFD6F4E8)
        isError -> MaterialTheme.colorScheme.errorContainer
        darkTheme -> EduElectricBlue.copy(alpha = 0.16f)
        else -> Color(0xFFE8EEFF)
    }
    val border = when {
        isSuccess -> Color(0xFF10B981).copy(alpha = 0.5f)
        isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else -> (if (darkTheme) EduLavenderAccent else InkBlue).copy(alpha = 0.4f)
    }
    val fg = when {
        isSuccess && darkTheme -> Color(0xFFBDF7E3)
        isSuccess -> Color(0xFF063A2A)
        isError -> MaterialTheme.colorScheme.onErrorContainer
        darkTheme -> Color(0xFFE6EEFF)
        else -> Color(0xFF0C2468)
    }
    val icon = when {
        isSuccess -> Icons.Rounded.CheckCircle
        isError -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Info
    }

    Surface(
        color = bg,
        border = BorderStroke(1.dp, border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}
