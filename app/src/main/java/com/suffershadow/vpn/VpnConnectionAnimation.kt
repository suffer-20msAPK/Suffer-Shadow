@file:OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)

package com.suffershadow.vpn

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

enum class VpnAnimationState {
    IDLE, CONNECTING, CONNECTED, FAILED
}

private val NeonRed = Color(0xFFFF1744)
private val NeonGreen = Color(0xFF00FF91)
private val DarkBg = Color(0xFF050507)

@Composable
fun VpnConnectionAnimation(
    state: VpnAnimationState,
    serverName: String,
    onCancel: () -> Unit,
    onBackToMenu: () -> Unit, // <-- YENİ EKLENDİ
    modifier: Modifier = Modifier
) {
    val view = LocalView.current

    val infinite = rememberInfiniteTransition(label = "vpn_core")

    val rotation by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing)),
        label = "rotation"
    )

    val pulse by infinite.animateFloat(
        initialValue = 0.88f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val glow by infinite.animateFloat(
        initialValue = 0.35f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "glow"
    )

    val success = state == VpnAnimationState.CONNECTED
    val failed = state == VpnAnimationState.FAILED
    val activeColor = if (success) NeonGreen else NeonRed

    var elapsed by remember(state) { mutableStateOf(0) }

    LaunchedEffect(state) {
        if (state == VpnAnimationState.CONNECTING) {
            elapsed = 0
            repeat(3600) {
                delay(1000)
                elapsed++
            }
        }
    }

    LaunchedEffect(state) {
        when (state) {
            VpnAnimationState.CONNECTING -> {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70).startTone(ToneGenerator.TONE_PROP_BEEP, 180) }
            }
            VpnAnimationState.CONNECTED -> {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80).startTone(ToneGenerator.TONE_PROP_ACK, 350) }
            }
            VpnAnimationState.FAILED -> {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            }
            else -> Unit
        }
    }

    Box(
        modifier = modifier.fillMaxSize().background(DarkBg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    listOf(activeColor.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width / 2, size.height * 0.42f),
                    radius = size.minDimension * 0.8f
                )
            )
            for (i in 0..12) {
                val y = size.height * i / 12f
                drawLine(Color.White.copy(alpha = 0.025f), Offset(0f, y), Offset(size.width, y), 1f)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(24.dp)
        ) {
            Text("SUFFER", fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp, color = Color.White)
            Text("SHADOW FAST VPN", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp, color = NeonRed)

            Spacer(Modifier.height(55.dp))

            Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val radius = size.minDimension * 0.34f

                    for (i in 0..2) {
                        val r = radius * (1.3f + i * 0.24f)
                        drawCircle(activeColor.copy(alpha = glow * (0.25f - i * 0.05f)), r, c, style = Stroke(8f))
                        drawArc(
                            activeColor, rotation + i * 90f, 245f - i * 35f, false,
                            Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2),
                            style = Stroke(width = if (i == 0) 5f else 2.5f, cap = StrokeCap.Round)
                        )
                    }

                    drawCircle(
                        Brush.radialGradient(listOf(Color.White, activeColor, activeColor.copy(alpha = 0.1f), Color.Transparent), c, radius * pulse),
                        radius * pulse, c
                    )
                    drawCircle(Color.White.copy(alpha = 0.8f), radius * 0.13f, c)

                    for (i in 0 until 8) {
                        val a = Math.toRadians((rotation + i * 45f).toDouble())
                        val r = radius * 1.7f
                        val p = Offset(c.x + cos(a).toFloat() * r, c.y + sin(a).toFloat() * r)
                        drawCircle(activeColor, 3.5f, p)
                    }
                }

                AnimatedContent(targetState = state, label = "core_icon") { current ->
                    Text(
                        when (current) {
                            VpnAnimationState.CONNECTED -> "✓"
                            VpnAnimationState.FAILED -> "!"
                            else -> "S"
                        },
                        color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(Modifier.height(35.dp))

            AnimatedContent(targetState = state, label = "status") { current ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (current) {
                            VpnAnimationState.IDLE -> "HAZIR"
                            VpnAnimationState.CONNECTING -> "BAĞLANTI KURULUYOR"
                            VpnAnimationState.CONNECTED -> "BAĞLANTI BAŞARILI"
                            VpnAnimationState.FAILED -> "BAĞLANTI BAŞARISIZ"
                        },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = when (current) {
                            VpnAnimationState.CONNECTED -> NeonGreen
                            VpnAnimationState.FAILED -> NeonRed
                            else -> Color.White
                        },
                        letterSpacing = 2.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        when (current) {
                            VpnAnimationState.CONNECTING -> "Güvenli tünel oluşturuluyor..."
                            VpnAnimationState.CONNECTED -> "Şifreli bağlantı aktif."
                            VpnAnimationState.FAILED -> "Sunucu bağlantısı kurulamadı."
                            else -> "VPN bağlantısı için hazır."
                        },
                        fontSize = 13.sp,
                        color = Color.LightGray
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF15151D))
                    .border(1.dp, activeColor.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                InfoLine("SUNUCU", serverName, activeColor)
                InfoLine("PROTOKOL", "Şifreli VPN", activeColor)
                InfoLine(
                    "SÜRE",
                    "${elapsed / 60}:${(elapsed % 60).toString().padStart(2, '0')}",
                    activeColor
                )

                Spacer(Modifier.height(18.dp))

                if (state == VpnAnimationState.CONNECTING) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = NeonRed,
                        trackColor = Color.DarkGray
                    )
                } else {
                    Box(
                        Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(activeColor)
                    )
                }
            }

            Spacer(Modifier.height(30.dp))

            if (state == VpnAnimationState.CONNECTING ||
                state == VpnAnimationState.CONNECTED ||
                state == VpnAnimationState.FAILED
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Sadece menüye döner, VPN'i kapatmaz
                    OutlinedButton(
                        onClick = onBackToMenu, // <-- BURAYI KULLANIYORUZ
                        border = BorderStroke(1.dp, Color.Gray),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.LightGray),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("‹ GERİ DÖN")
                    }
                    
                    // VPN'i kapatır
                    OutlinedButton(
                        onClick = onCancel,
                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (success) "BAĞLANTIYI KAPAT" else "İPTAL ET")
                    }
                }
            }

            Spacer(Modifier.height(25.dp))

            Text(
                "POWERED BY SUFFER SHADOW",
                color = Color.Gray,
                fontSize = 10.sp,
                letterSpacing = 3.sp
            )
        }
    }
}

@Composable
private fun InfoLine(
    title: String,
    value: String,
    color: Color
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
