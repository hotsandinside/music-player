package com.vanya.player.ui

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

// ---------- Стекло: размытая обложка на фоне ----------

/** Фон темы «Стекло»: обложка текущего трека, размытая и приглушённая. */
@Composable
fun GlassBackdrop(path: String?, accent: Color, modifier: Modifier = Modifier) {
    val ink = Color(0xFF0A0A10)
    Box(modifier.fillMaxSize().background(ink)) {
        Crossfade(targetState = path, animationSpec = tween(900), label = "backdrop") { p ->
            val bitmap by produceState<ImageBitmap?>(ArtworkCache.peek(p, false), p) {
                value = ArtworkCache.load(p, false)
            }
            val b = bitmap
            if (b != null) {
                val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                Image(
                    bitmap = b,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.35f
                            scaleY = 1.35f
                        }
                        .then(if (canBlur) Modifier.blur(56.dp) else Modifier)
                        .alpha(if (canBlur) 0.9f else 0.25f),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.35f), ink),
                                center = Offset(200f, -100f),
                                radius = 1400f,
                            ),
                        ),
                )
            }
        }
        // Приглушаем, чтобы текст читался; внизу темнее.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ink.copy(alpha = 0.55f),
                        0.5f to ink.copy(alpha = 0.72f),
                        1f to ink.copy(alpha = 0.9f),
                    ),
                ),
        )
    }
}

/** Панель в стиле текущей темы: стеклянная, бумажная или тональная. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color? = null,
    shape: Shape? = null,
    content: @Composable () -> Unit,
) {
    val look = LocalLook.current
    val s = shape ?: look.cardShape
    val c = color ?: look.panelColor()
    val border: BorderStroke? = look.panelBorder()
    val inner: @Composable () -> Unit = {
        if (look.glass) {
            Box(
                Modifier.background(
                    Brush.verticalGradient(
                        0f to GlassWhite.copy(alpha = 0.10f),
                        0.45f to Color.Transparent,
                    ),
                ),
            ) { content() }
        } else {
            content()
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = s, color = c, border = border, content = inner)
    } else {
        Surface(modifier = modifier, shape = s, color = c, border = border, content = inner)
    }
}

/** Стеклянный модификатор для произвольного контейнера. */
fun Modifier.glassSurface(shape: Shape): Modifier = this
    .clip(shape)
    .background(GlassWhite.copy(alpha = 0.10f))
    .background(Brush.verticalGradient(0f to GlassWhite.copy(alpha = 0.10f), 0.5f to Color.Transparent))
    .border(1.dp, GlassWhite.copy(alpha = 0.18f), shape)

// ---------- Экспрессив: кнопка-«печенье», меняющая форму ----------

/**
 * Форма между «печеньем» с фестонами (t = 0) и мягким квадратом (t = 1).
 * При паузе — печенье, при игре — квадрат; переход пружинит.
 */
fun morphShape(t: Float, scallops: Int = 10): Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val base = minOf(cx, cy)
    val steps = 240
    for (i in 0..steps) {
        val a = (i.toDouble() / steps) * 2 * PI
        // Печенье: радиус колеблется вокруг базового.
        val cookie = base * (0.92 + 0.08 * cos(scallops * a))
        // Сквиркл: суперэллипс со степенью 4.
        val c = abs(cos(a))
        val s = abs(sin(a))
        val squircle = base / (c.pow(4.0) + s.pow(4.0)).pow(0.25)
        val r = cookie * (1 - t) + squircle * t
        val x = (cx + r * cos(a)).toFloat()
        val y = (cy + r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
fun rememberMorph(playing: Boolean): Float {
    val t by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "morph",
    )
    return t
}

// ---------- Прогресс: волнистый, тонкий или обычный ----------

enum class SliderStyle { WAVY, THIN, ROUND }

/**
 * Полоса прогресса с перетаскиванием. В «Экспрессиве» пройденная часть идёт волной,
 * пока играет музыка; в «Слоновой кости» — тонкая линия.
 */
@Composable
fun TrackSlider(
    fraction: Float,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    playing: Boolean,
    style: SliderStyle,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
) {
    val current by rememberUpdatedState(onChange)
    val finished by rememberUpdatedState(onChangeFinished)
    val wave = rememberInfiniteTransition(label = "wave")
    val phase by wave.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "phase",
    )
    val amp by animateFloatAsState(
        targetValue = if (style == SliderStyle.WAVY && playing) 1f else 0f,
        animationSpec = tween(500),
        label = "amp",
    )
    val height = when (style) {
        SliderStyle.WAVY -> 44.dp
        SliderStyle.THIN -> 32.dp
        SliderStyle.ROUND -> 36.dp
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { o ->
                        current((o.x / size.width).coerceIn(0f, 1f))
                        finished()
                    },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> current((o.x / size.width).coerceIn(0f, 1f)) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        current((change.position.x / size.width).coerceIn(0f, 1f))
                    },
                    onDragEnd = { finished() },
                    onDragCancel = { finished() },
                )
            },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val x = (w * fraction.coerceIn(0f, 1f))
        val stroke = when (style) {
            SliderStyle.THIN -> 2.dp.toPx()
            SliderStyle.ROUND -> 5.dp.toPx()
            SliderStyle.WAVY -> 5.dp.toPx()
        }
        val gap = if (style == SliderStyle.THIN) 0f else 7.dp.toPx()

        // Остаток.
        if (x + gap < w) {
            drawLine(inactiveColor, Offset(x + gap, cy), Offset(w, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        // Пройденная часть.
        val end = (x - gap).coerceAtLeast(0f)
        if (style == SliderStyle.WAVY && amp > 0.01f && end > 2f) {
            val amplitude = 4.dp.toPx() * amp
            val length = 22.dp.toPx()
            val path = Path()
            var px = 0f
            path.moveTo(0f, cy + (amplitude * sin(phase)).toFloat())
            while (px < end) {
                px = (px + 3f).coerceAtMost(end)
                val y = cy + amplitude * sin((px / length) * 2f * PI.toFloat() + phase)
                path.lineTo(px, y)
            }
            drawPath(path, activeColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
        } else if (end > 0f) {
            drawLine(activeColor, Offset(0f, cy), Offset(end, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        // Бегунок.
        when (style) {
            SliderStyle.THIN -> drawCircle(activeColor, radius = 6.dp.toPx(), center = Offset(x, cy))
            else -> {
                val tw = 4.dp.toPx()
                val th = if (style == SliderStyle.WAVY) 30.dp.toPx() else 22.dp.toPx()
                drawRoundRect(
                    activeColor,
                    topLeft = Offset(x - tw / 2, cy - th / 2),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(tw / 2, tw / 2),
                )
            }
        }
    }
}
