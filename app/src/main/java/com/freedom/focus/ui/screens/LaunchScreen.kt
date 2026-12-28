package com.freedom.focus.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freedom.focus.ui.theme.FreedomColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private data class OrbitParticle(
    var angle: Float,
    var radiusFactor: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val alpha: Float
)

private data class BurstParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val size: Float,
    val color: Color
)

private data class TouchRipple(
    val x: Float,
    val y: Float,
    var radius: Float,
    var alpha: Float
)

/**
 * Interactive animated launch screen for Freedom:
 * - Touch/drag anywhere to attract glowing orbital particles and spawn expanding ripples.
 * - Animated broken-chain focus ring sweeps open with a spring-loaded Freedom spark.
 * - Tap the CTA or Hold the center emblem to charge & shatter into a particle burst into Home.
 * - Subtle Skip chip in top-right keeps repeat launches under 1 second (zero bloat).
 */
@Composable
fun LaunchScreen(
    onFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val introProgress = remember { Animatable(0f) }
    val wordmarkScale = remember { Animatable(0.72f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var isHolding by remember { mutableStateOf(false) }
    var holdCharge by remember { mutableFloatStateOf(0f) }
    var isBursting by remember { mutableStateOf(false) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var canvasCenter by remember { mutableStateOf(Offset.Zero) }
    var canvasMinDim by remember { mutableFloatStateOf(600f) }

    val orbits = remember {
        List(44) { idx ->
            OrbitParticle(
                angle = (idx * 2f * PI.toFloat()) / 44f + Random.nextFloat() * 0.25f,
                radiusFactor = 0.26f + Random.nextFloat() * 0.22f,
                speed = (0.25f + Random.nextFloat() * 0.65f) * if (idx % 3 == 0) -1f else 1f,
                size = 2.2f + Random.nextFloat() * 4.5f,
                color = when {
                    idx % 5 == 0 -> FreedomColors.Secondary
                    idx % 2 == 0 -> FreedomColors.Accent
                    else -> Color(0xFF99F6E4)
                },
                alpha = 0.35f + Random.nextFloat() * 0.55f
            )
        }
    }
    val bursts = remember { mutableStateListOf<BurstParticle>() }
    val ripples = remember { mutableStateListOf<TouchRipple>() }

    val infinite = rememberInfiniteTransition(label = "launch_breath")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing)
        ),
        label = "spin"
    )

    fun triggerLaunchBurst(origin: Offset) {
        if (isBursting) return
        isBursting = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        repeat(64) { i ->
            val a = (i * 2f * PI.toFloat() / 64f) + Random.nextFloat() * 0.2f
            val speed = 6f + Random.nextFloat() * 20f
            bursts.add(
                BurstParticle(
                    x = origin.x,
                    y = origin.y,
                    vx = cos(a) * speed,
                    vy = sin(a) * speed,
                    life = 1f,
                    size = 4f + Random.nextFloat() * 8f,
                    color = when {
                        i % 4 == 0 -> FreedomColors.Secondary
                        i % 3 == 0 -> Color.White
                        else -> FreedomColors.Accent
                    }
                )
            )
        }
        ripples.add(TouchRipple(origin.x, origin.y, 24f, 0.9f))
        scope.launch {
            launch { exitScale.animateTo(1.12f, tween(520, easing = FastOutSlowInEasing)) }
            delay(180)
            exitAlpha.animateTo(0f, tween(380))
            onFinished()
        }
    }

    // Intro entrance animation
    LaunchedEffect(Unit) {
        launch { introProgress.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
        delay(220)
        launch { wordmarkAlpha.animateTo(1f, tween(550)) }
        launch {
            wordmarkScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
    }

    // Physics loop (60fps frame-driven)
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns

                val speedBoost = 1f + holdCharge * 4.5f
                for (p in orbits) {
                    p.angle += p.speed * dt * speedBoost
                }

                if (isHolding && !isBursting) {
                    holdCharge = (holdCharge + dt * 1.15f).coerceAtMost(1f)
                    if (holdCharge >= 1f) {
                        triggerLaunchBurst(canvasCenter)
                    }
                } else if (!isBursting && holdCharge > 0f) {
                    holdCharge = (holdCharge - dt * 1.6f).coerceAtLeast(0f)
                }

                val bIter = bursts.listIterator()
                while (bIter.hasNext()) {
                    val b = bIter.next()
                    b.x += b.vx
                    b.y += b.vy
                    b.vx *= 0.96f
                    b.vy *= 0.96f
                    b.life -= dt * 1.45f
                    if (b.life <= 0f) bIter.remove()
                }

                val rIter = ripples.listIterator()
                while (rIter.hasNext()) {
                    val r = rIter.next()
                    r.radius += dt * if (isBursting) 920f else 340f
                    r.alpha -= dt * 1.4f
                    if (r.alpha <= 0f) rIter.remove()
                }

                frameTick = ns
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .scale(exitScale.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E292E), FreedomColors.Bg, Color(0xFF060A0F)),
                    radius = 1200f
                )
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        touchPoint = offset
                        ripples.add(TouchRipple(offset.x, offset.y, 12f, 0.7f))
                        val distToCenter = hypot(
                            offset.x - canvasCenter.x,
                            offset.y - canvasCenter.y
                        )
                        if (distToCenter < canvasMinDim * 0.28f) {
                            isHolding = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        tryAwaitRelease()
                        isHolding = false
                        touchPoint = null
                    },
                    onTap = { offset ->
                        val distToCenter = hypot(
                            offset.x - canvasCenter.x,
                            offset.y - canvasCenter.y
                        )
                        if (distToCenter < canvasMinDim * 0.22f && !isBursting) {
                            ripples.add(TouchRipple(offset.x, offset.y, 16f, 0.85f))
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        touchPoint = offset
                        ripples.add(TouchRipple(offset.x, offset.y, 10f, 0.6f))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        touchPoint = change.position
                    },
                    onDragEnd = { touchPoint = null },
                    onDragCancel = { touchPoint = null }
                )
            }
    ) {
        // Full-screen interactive Canvas layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick so Canvas invalidates every frame smoothly
            if (frameTick < 0L) return@Canvas
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val minDim = size.minDimension
            canvasCenter = center
            canvasMinDim = minDim

            val touch = touchPoint

            // Subtle ambient glow aura behind emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        FreedomColors.Accent.copy(alpha = 0.20f + holdCharge * 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * (0.40f + holdCharge * 0.14f) * pulse
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Orbiting interactive particles (pulled toward user's finger on touch/drag!)
            for (p in orbits) {
                val baseR = minDim * p.radiusFactor * (1f - holdCharge * 0.35f) * introProgress.value
                var px = center.x + cos(p.angle) * baseR
                var py = center.y + sin(p.angle) * baseR

                if (touch != null) {
                    val dx = touch.x - px
                    val dy = touch.y - py
                    val d = hypot(dx, dy)
                    if (d < 340f && d > 1f) {
                        val pull = (1f - d / 340f) * 85f
                        px += (dx / d) * pull
                        py += (dy / d) * pull
                        drawLine(
                            color = FreedomColors.Accent.copy(alpha = (1f - d / 340f) * 0.28f),
                            start = Offset(px, py),
                            end = touch,
                            strokeWidth = 1.4f
                        )
                    }
                }
                drawCircle(
                    color = p.color.copy(alpha = p.alpha * introProgress.value),
                    radius = p.size * (1f + holdCharge * 0.45f),
                    center = Offset(px, py)
                )
            }

            // Outer rotating dashed/segmented halo
            val haloR = minDim * 0.255f * pulse
            rotate(degrees = spinDeg, pivot = center) {
                for (i in 0 until 12) {
                    drawArc(
                        color = FreedomColors.Accent.copy(alpha = 0.18f),
                        startAngle = i * 30f,
                        sweepAngle = 12f,
                        useCenter = false,
                        topLeft = Offset(center.x - haloR, center.y - haloR),
                        size = Size(haloR * 2f, haloR * 2f),
                        style = Stroke(width = 3f, cap = StrokeCap.Round)
                    )
                }
            }

            // Main Freedom Open-Ring Emblem (animates drawing open on launch)
            val ringR = minDim * 0.175f * (1f + holdCharge * 0.08f)
            val arcSweep = 300f * introProgress.value
            drawArc(
                color = FreedomColors.Border.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 14f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        FreedomColors.Accent,
                        Color(0xFF5EEAD4),
                        FreedomColors.Secondary,
                        FreedomColors.Accent
                    ),
                    center = center
                ),
                startAngle = -70f,
                sweepAngle = arcSweep,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 16f, cap = StrokeCap.Round)
            )

            // Hold-to-charge inner radial ring
            if (holdCharge > 0.01f) {
                val chargeR = ringR * 0.72f
                drawArc(
                    color = FreedomColors.Secondary,
                    startAngle = -90f,
                    sweepAngle = 360f * holdCharge,
                    useCenter = false,
                    topLeft = Offset(center.x - chargeR, center.y - chargeR),
                    size = Size(chargeR * 2f, chargeR * 2f),
                    style = Stroke(width = 10f, cap = StrokeCap.Round)
                )
            }

            // Rising Freedom spark diamond at the open gap
            val sparkAngle = -125f * (PI.toFloat() / 180f)
            val sx = center.x + cos(sparkAngle) * ringR
            val sy = center.y + sin(sparkAngle) * ringR
            val dSize = 18f * introProgress.value * pulse
            val sparkPath = Path().apply {
                moveTo(sx, sy - dSize * 1.3f)
                lineTo(sx + dSize * 0.85f, sy)
                lineTo(sx, sy + dSize * 1.3f)
                lineTo(sx - dSize * 0.85f, sy)
                close()
            }
            drawPath(sparkPath, color = FreedomColors.Secondary)

            // Calm center core dot
            drawCircle(
                color = FreedomColors.Text.copy(alpha = introProgress.value),
                radius = 12f * pulse * (1f + holdCharge * 0.7f),
                center = center
            )

            // Expanding touch ripples
            for (r in ripples) {
                drawCircle(
                    color = FreedomColors.Accent.copy(alpha = r.alpha.coerceIn(0f, 1f)),
                    radius = r.radius,
                    center = Offset(r.x, r.y),
                    style = Stroke(width = 3.5f)
                )
            }

            // Launch burst particles
            for (b in bursts) {
                drawCircle(
                    color = b.color.copy(alpha = b.life.coerceIn(0f, 1f)),
                    radius = b.size * b.life.coerceAtLeast(0.2f),
                    center = Offset(b.x, b.y)
                )
            }
        }

        // Top bar: Free/Open-source badge + instant Skip button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = FreedomColors.Accent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "MIT OPEN SOURCE · FREE FOREVER",
                    color = FreedomColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = FreedomColors.SurfaceAlt.copy(alpha = 0.7f),
                modifier = Modifier.clickable { onFinished() }
            ) {
                Text(
                    text = "Skip",
                    color = FreedomColors.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom wordmark + interactive CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 28.dp, vertical = 48.dp)
                .alpha(wordmarkAlpha.value)
                .scale(wordmarkScale.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Freedom",
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                color = FreedomColors.Text
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Drag the stars or hold the ring to begin.\nNo subscriptions. No trackers. Safe for UPI.",
                style = MaterialTheme.typography.bodyMedium,
                color = FreedomColors.Muted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FreedomColors.Accent,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clickable { triggerLaunchBurst(canvasCenter) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isHolding) "Charging... ${(holdCharge * 100).toInt()}%" else "Start Focusing",
                        color = FreedomColors.AccentText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
