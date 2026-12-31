package com.museagent.launcher.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.museagent.launcher.data.CharacterLandmarks
import com.museagent.launcher.data.CharacterMode
import com.museagent.launcher.ui.theme.MuseColors
import kotlinx.coroutines.delay

@Composable
fun CharacterStage(
    characterMode: CharacterMode,
    customVideoUri: String,
    landmarks: CharacterLandmarks,
    audioAmplitude: Float,
    isListening: Boolean,
    isThinking: Boolean,
    onTapCharacter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val smoothAmp by animateFloatAsState(
        targetValue = audioAmplitude.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70),
        label = "mouthAmp"
    )

    val transition = rememberInfiniteTransition(label = "charIdle")
    val floatOffset by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    val auraPulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    var blinkClosed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            delay(3600L)
            blinkClosed = true
            delay(130L)
            blinkClosed = false
        }
    }

    val useCustomVideo = characterMode == CharacterMode.CUSTOM_VIDEO && customVideoUri.isNotBlank()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(230.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapCharacter
            )
    ) {
        // Outer reactive Liquid Glass aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.42f * auraPulse * (1f + smoothAmp * 0.12f)
            val auraColor = when {
                isListening -> MuseColors.MintGlow
                isThinking -> MuseColors.VioletGlow
                smoothAmp > 0.04f -> MuseColors.CyanGlow
                else -> MuseColors.VioletGlow
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = 0.42f + smoothAmp * 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.28f
                ),
                radius = baseRadius * 1.28f,
                center = center
            )
        }

        if (useCustomVideo) {
            Box(
                modifier = Modifier
                    .size(182.dp)
                    .clip(CircleShape)
            ) {
                MutedLoopVideoPlayer(videoUri = customVideoUri)

                // Tracked eye highlight + audio-synced mouth overlay on custom character video
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val leftEye = Offset(size.width * landmarks.leftEyeX, size.height * landmarks.leftEyeY)
                    val rightEye = Offset(size.width * landmarks.rightEyeX, size.height * landmarks.rightEyeY)
                    val mouthCenter = Offset(size.width * landmarks.mouthX, size.height * landmarks.mouthY)

                    // Subtle eye-tracking glint
                    drawCircle(
                        color = Color.White.copy(alpha = if (blinkClosed) 0.15f else 0.55f),
                        radius = 3.5f,
                        center = leftEye
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = if (blinkClosed) 0.15f else 0.55f),
                        radius = 3.5f,
                        center = rightEye
                    )

                    // Synced mouth overlay (only opens when audio is active; rests on silence)
                    if (smoothAmp > 0.03f) {
                        val mWidth = size.width * landmarks.mouthWidthRatio
                        val mHeight = (4f + smoothAmp * size.height * 0.085f)
                        drawRoundRect(
                            color = Color(0xFF141826).copy(alpha = 0.85f),
                            topLeft = Offset(mouthCenter.x - mWidth / 2f, mouthCenter.y - mHeight / 2f),
                            size = Size(mWidth, mHeight),
                            cornerRadius = CornerRadius(mHeight / 2f, mHeight / 2f)
                        )
                        drawRoundRect(
                            color = MuseColors.CyanGlow.copy(alpha = 0.75f),
                            topLeft = Offset(mouthCenter.x - mWidth / 2f, mouthCenter.y - mHeight / 2f),
                            size = Size(mWidth, mHeight),
                            cornerRadius = CornerRadius(mHeight / 2f, mHeight / 2f),
                            style = Stroke(width = 2.2f)
                        )
                    }
                }
            }
        } else {
            // Built-in animated Muse-style character
            Canvas(modifier = Modifier.size(188.dp)) {
                val c = Offset(center.x, center.y + floatOffset)
                val bodyR = size.minDimension * 0.42f

                // Glass sphere body
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8BE9FD).copy(alpha = 0.92f),
                            Color(0xFF5D5FEF).copy(alpha = 0.88f),
                            Color(0xFF191D3A).copy(alpha = 0.96f)
                        ),
                        center = Offset(c.x - bodyR * 0.25f, c.y - bodyR * 0.28f),
                        radius = bodyR * 1.4f
                    ),
                    radius = bodyR,
                    center = c
                )

                // Specular glass rim
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    ),
                    radius = bodyR,
                    center = c,
                    style = Stroke(width = 3f)
                )

                // Eyes (track slightly during listening/thinking and blink naturally)
                val gazeShiftY = if (isListening) -4f else if (isThinking) -2f else 0f
                val gazeShiftX = if (isThinking) 5f else 0f
                val eyeOffsetX = bodyR * 0.28f
                val eyeOffsetY = -bodyR * 0.10f + gazeShiftY
                val eyeRadius = bodyR * 0.11f

                listOf(-1f, 1f).forEach { side ->
                    val eyeCenter = Offset(c.x + side * eyeOffsetX + gazeShiftX, c.y + eyeOffsetY)
                    if (blinkClosed) {
                        drawLine(
                            color = Color.White,
                            start = Offset(eyeCenter.x - eyeRadius, eyeCenter.y),
                            end = Offset(eyeCenter.x + eyeRadius, eyeCenter.y),
                            strokeWidth = 4.5f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawCircle(
                            color = Color.White,
                            radius = eyeRadius,
                            center = eyeCenter
                        )
                        drawCircle(
                            color = MuseColors.CyanGlow,
                            radius = eyeRadius * 0.42f,
                            center = Offset(eyeCenter.x + gazeShiftX * 0.3f, eyeCenter.y)
                        )
                    }
                }

                // Mouth synchronized with audio intensity; gentle smile on silence
                val mouthCenter = Offset(c.x, c.y + bodyR * 0.26f)
                if (smoothAmp > 0.03f) {
                    val mW = bodyR * (0.36f + smoothAmp * 0.16f)
                    val mH = bodyR * (0.08f + smoothAmp * 0.32f)
                    drawRoundRect(
                        color = Color(0xFF0A0F1F),
                        topLeft = Offset(mouthCenter.x - mW / 2f, mouthCenter.y - mH / 2f),
                        size = Size(mW, mH),
                        cornerRadius = CornerRadius(mH / 2f, mH / 2f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f),
                        topLeft = Offset(mouthCenter.x - mW / 2f, mouthCenter.y - mH / 2f),
                        size = Size(mW, mH),
                        cornerRadius = CornerRadius(mH / 2f, mH / 2f),
                        style = Stroke(width = 3f)
                    )
                } else {
                    val smilePath = Path().apply {
                        moveTo(mouthCenter.x - bodyR * 0.18f, mouthCenter.y)
                        quadraticTo(
                            mouthCenter.x,
                            mouthCenter.y + bodyR * 0.12f,
                            mouthCenter.x + bodyR * 0.18f,
                            mouthCenter.y
                        )
                    }
                    drawPath(
                        path = smilePath,
                        color = Color.White.copy(alpha = 0.92f),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun MutedLoopVideoPlayer(videoUri: String) {
    val context = LocalContext.current
    var mediaPlayer by remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(videoUri) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        runCatching {
                            val mp = MediaPlayer().apply {
                                setDataSource(context, Uri.parse(videoUri))
                                setSurface(Surface(st))
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { it.start() }
                                prepareAsync()
                            }
                            mediaPlayer = mp
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching {
                            mediaPlayer?.stop()
                            mediaPlayer?.release()
                        }
                        mediaPlayer = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        }
    )
}
