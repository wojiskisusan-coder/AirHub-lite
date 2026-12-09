package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.CallStageBg
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SquircleCyan
import com.example.ui.theme.SquircleEmerald
import com.example.ui.theme.SquircleTeal
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object TelegramPatternBitmapCache {
    @Volatile
    private var cachedTile: ImageBitmap? = null

    suspend fun getOrRenderTile(context: Context, tileWidthPx: Int): ImageBitmap? {
        cachedTile?.let { return it }
        return withContext(Dispatchers.Default) {
            cachedTile?.let { return@withContext it }
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_telegram_pattern)
                ?: return@withContext null
            val targetW = tileWidthPx.coerceIn(320, 720)
            val targetH = (targetW * 2960f / 1440f).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetW, targetH)
            drawable.draw(canvas)
            val img = bitmap.asImageBitmap()
            cachedTile = img
            img
        }
    }
}

/**
 * Exact replica of `.chat-doodle-bg` and `.airhub-call-stage[data-call-bg="telegram-pattern"]`
 * from airhub-ai-studio `src/index.css` & `src/assets/pattern.svg`.
 */
@Composable
fun TelegramDoodleBackdrop(
    modifier: Modifier = Modifier,
    isCallStage: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tileWidthPx = remember(density) { with(density) { 420.dp.toPx().toInt() } }
    var patternTile by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(context, tileWidthPx) {
        patternTile = TelegramPatternBitmapCache.getOrRenderTile(context, tileWidthPx)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isCallStage) CallStageBg else ObsidianBg),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isCallStage) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF061318),
                            Color(0xFF091322),
                            Color(0xFF0D111D),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            EmeraldPrimary.copy(alpha = 0.26f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.16f),
                        radius = size.maxDimension * 0.65f,
                    ),
                    radius = size.maxDimension * 0.65f,
                    center = Offset(size.width * 0.22f, size.height * 0.16f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.82f, size.height * 0.84f),
                        radius = size.maxDimension * 0.58f,
                    ),
                    radius = size.maxDimension * 0.58f,
                    center = Offset(size.width * 0.82f, size.height * 0.84f),
                )
            } else {
                drawRect(color = ObsidianBg)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            EmeraldPrimary.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.maxDimension * 0.62f,
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(size.width * 0.18f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0EA5E9).copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.88f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.85f, size.height * 0.88f),
                )
            }

            val tile = patternTile
            if (tile != null) {
                val shader = ImageShader(
                    image = tile,
                    tileModeX = TileMode.Repeated,
                    tileModeY = TileMode.Repeated,
                )
                drawRect(
                    brush = ShaderBrush(shader),
                    alpha = if (isCallStage) 0.055f else 0.042f,
                )
            }
        }

        content()
    }
}

/**
 * Exact clone of `AirHubLogo.tsx` (emerald-to-cyan gradient squircle with speech-wave hub mark)
 * plus optional gentle floating animation matching AirHub Workspace.
 */
@Composable
fun AirHubWorkspaceEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    floating: Boolean = false,
) {
    val floatY = if (floating) {
        val infiniteTransition = rememberInfiniteTransition(label = "emblemFloat")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -4.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "floatY",
        )
        anim
    } else {
        0f
    }

    val cornerRadiusRatio = 116f / 512f
    Box(
        modifier = modifier
            .offset(y = floatY.dp)
            .size(size)
            .shadow(
                elevation = 16.dp,
                ambientColor = EmeraldPrimary.copy(alpha = 0.45f),
                spotColor = CyanElectric.copy(alpha = 0.45f),
                clip = false,
            )
            .semantics { contentDescription = "AirHub Logo" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val scale = w / 512f
            val corner = w * cornerRadiusRatio

            // Squircle gradient base (#10b981 -> #0d9488 -> #06b6d4)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(SquircleEmerald, SquircleTeal, SquircleCyan),
                    start = Offset(48f * scale, 32f * scale),
                    end = Offset(464f * scale, 480f * scale),
                ),
                cornerRadius = CornerRadius(corner, corner),
            )

            // Subtle inner glass rim
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(14f * scale, 14f * scale),
                size = Size(484f * scale, 484f * scale),
                cornerRadius = CornerRadius(104f * scale, 104f * scale),
                style = Stroke(width = 8f * scale),
            )

            // Top gloss highlight
            val glossPath = Path().apply {
                moveTo(116f * scale, 14f * scale)
                lineTo(396f * scale, 14f * scale)
                cubicTo(
                    453.4f * scale, 14f * scale,
                    500f * scale, 60.6f * scale,
                    500f * scale, 118f * scale,
                )
                lineTo(500f * scale, 192f * scale)
                cubicTo(
                    418f * scale, 232f * scale,
                    340f * scale, 250f * scale,
                    256f * scale, 250f * scale,
                )
                cubicTo(
                    172f * scale, 250f * scale,
                    94f * scale, 232f * scale,
                    12f * scale, 192f * scale,
                )
                lineTo(12f * scale, 118f * scale)
                cubicTo(
                    12f * scale, 60.6f * scale,
                    58.6f * scale, 14f * scale,
                    116f * scale, 14f * scale,
                )
                close()
            }
            drawPath(
                path = glossPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0f),
                    ),
                    startY = 0f,
                    endY = 280f * scale,
                ),
            )

            // Crisp white speech bubble silhouette
            val bubblePath = Path().apply {
                moveTo(256f * scale, 112f * scale)
                cubicTo(172f * scale, 112f * scale, 104f * scale, 172.8f * scale, 104f * scale, 248f * scale)
                cubicTo(104f * scale, 282.4f * scale, 118.3f * scale, 313.8f * scale, 142f * scale, 337.8f * scale)
                lineTo(124f * scale, 402f * scale)
                lineTo(190.2f * scale, 378.2f * scale)
                cubicTo(210.8f * scale, 385.8f * scale, 233.1f * scale, 390f * scale, 256f * scale, 390f * scale)
                cubicTo(340f * scale, 390f * scale, 408f * scale, 329.2f * scale, 408f * scale, 254f * scale)
                cubicTo(408f * scale, 178.8f * scale, 340f * scale, 112f * scale, 256f * scale, 112f * scale)
                close()
            }
            drawPath(path = bubblePath, color = Color.White)

            // Inner signal waves
            val outerWave = Path().apply {
                moveTo(168f * scale, 230f * scale)
                quadraticTo(256f * scale, 152f * scale, 344f * scale, 230f * scale)
            }
            drawPath(
                path = outerWave,
                color = SquircleEmerald,
                style = Stroke(width = 26f * scale, cap = StrokeCap.Round),
            )

            val innerWave = Path().apply {
                moveTo(196f * scale, 276f * scale)
                quadraticTo(256f * scale, 212f * scale, 316f * scale, 276f * scale)
            }
            drawPath(
                path = innerWave,
                color = SquircleTeal,
                style = Stroke(width = 26f * scale, cap = StrokeCap.Round),
            )

            drawCircle(
                color = SquircleCyan,
                radius = 20f * scale,
                center = Offset(256f * scale, 306f * scale),
            )
        }
    }
}

/**
 * Gold verified shield badge seen next to "AirHub" in the top bar and workspace card.
 */
@Composable
fun AirHubVerifiedBadge(
    modifier: Modifier = Modifier,
    color: Color = com.example.ui.theme.GoldAccent,
    size: Dp = 18.dp,
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Verified" },
    ) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.44f
        drawCircle(color = color, radius = r, center = Offset(w / 2f, h / 2f))
        val check = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.66f)
            lineTo(w * 0.72f, h * 0.36f)
        }
        drawPath(
            path = check,
            color = TextPrimary,
            style = Stroke(width = w * 0.13f, cap = StrokeCap.Round),
        )
    }
}
