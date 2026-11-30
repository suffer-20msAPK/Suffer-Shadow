@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.suffershadow.vpn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.security.MessageDigest

internal val ShadowBgDark = Color(0xFF050505)
internal val ShadowBgTop = Color(0xFF0F0F11)
internal val ShadowCardBg = Color(0xFF121418)
internal val ShadowCardBg2 = Color(0xFF1A1C23)
internal val ShadowRedNeon = Color(0xFFFF263D)
internal val ShadowRedDeep = Color(0xFF9F1227)

internal val BgDark = ShadowBgDark
internal val BgTop = ShadowBgTop
internal val CardBg = ShadowCardBg
internal val CardBg2 = ShadowCardBg2
internal val PurpleMain = ShadowRedNeon
internal val PurpleLight = Color(0xFFFF4658)
internal val PurpleDeep = ShadowRedDeep
internal val AccentGreen = Color(0xFF20E28B)  
internal val RedSoft = Color(0xFFFF4658)
internal val TextMuted = Color(0xFFA0A6B4)
internal val BorderPurple = Color(0xFF9F1227)

private const val SUPABASE_URL = "http://46.8.225.27:8080"
private const val SUPABASE_ANON_KEY = "sb_publishable_U8scDtQmhf830Pb5r65jxw_paP_dRRa"
private const val VPS_AUTH_TOKEN = "suffer_shadow_gizli_anahtar_123"

internal enum class FeedbackType { TAP, CONNECT, DISCONNECT, ERROR }

object NavRequest {
    var seq by mutableStateOf(0)
    var tab = 0
    var servers = false
}

class MainActivity : ComponentActivity() {
    private fun handleNav(i: Intent?) {
        if (i != null && i.hasExtra("tab")) {
            NavRequest.tab = i.getIntExtra("tab", 0).coerceIn(0, 2)
            NavRequest.servers = i.getBooleanExtra("servers", false)
            NavRequest.seq++
            i.removeExtra("tab")
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNav(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OverlayContext.activity = this
        handleNav(intent)
        setContent {
            SufferShadowTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    var showSplash by rememberSaveable { mutableStateOf(true) }
                    if (showSplash) {
                        SufferSplashIntro(onFinished = { showSplash = false })
                    } else {
                        AppRoot()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        OverlayContext.activity = null
        super.onDestroy()
    }
}

data class Server(
    val link: String, 
    val name: String, 
    val host: String, 
    val port: Int,
    val isBuiltIn: Boolean = false,
    val category: String = "custom"
)

fun parseServer(raw: String, isBuiltIn: Boolean = false, category: String = "custom"): Server? {
    val link = raw.trim()
    if (link.startsWith("http://") || link.startsWith("https://")) return null 

    return try {
        val name = if (link.contains("#")) URLDecoder.decode(link.substringAfter("#"), "UTF-8") else ""
        val body = link.substringBefore("#")
        val hostPort: String
        when {
            body.startsWith("vless://") -> {
                hostPort = body.substringAfter("@").substringBefore("?").substringBefore("/")
            }
            body.startsWith("ss://") -> {
                val rest = body.removePrefix("ss://").substringBefore("?")
                hostPort = if (rest.contains("@")) {
                    rest.substringAfterLast("@").substringBefore("/")
                } else {
                    val fixed = rest.substringBefore("/").replace('-', '+').replace('_', '/')
                    String(Base64.decode(fixed, Base64.DEFAULT)).substringAfterLast("@")
                }
            }
            else -> return null
        }
        val host = hostPort.substringBeforeLast(":").removePrefix("[").removeSuffix("]")
        val port = hostPort.substringAfterLast(":").trim().toInt()
        if (host.isEmpty() || port !in 1..65535) null else Server(link, name.ifEmpty { host }, host, port, isBuiltIn, category)
    } catch (_: Exception) {
        null
    }
}
private val NeonRed = Color(0xFFFF1538)
private val DeepRed = Color(0xFF790015)
private val Black = Color(0xFF050507)

private data class IntroParticle(
    val angle: Float,
    val distance: Float,
    val radius: Float,
    val speed: Float
)

@Composable
fun SufferSplashIntro(onFinished: () -> Unit) {
    val view = LocalView.current
    val coreScale = remember { Animatable(0.05f) }
    val logoScale = remember { Animatable(0.65f) }
    val logoAlpha = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val screenAlpha = remember { Animatable(1f) }

    val infinite = rememberInfiniteTransition(label = "intro_transition")

    val rotation by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 4500, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "rotation"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.90f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "pulse"
    )

    val particles = remember {
        val random = Random(42)
        List(55) {
            IntroParticle(
                angle = random.nextFloat() * 2f * PI.toFloat(),
                distance = 0.25f + random.nextFloat() * 0.65f,
                radius = 1f + random.nextFloat() * 3f,
                speed = 0.5f + random.nextFloat()
            )
        }
    }

    LaunchedEffect(Unit) {
        var sound: ToneGenerator? = null
        try {
            sound = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 75) }.getOrNull()
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            delay(350)
            coreScale.animateTo(1f, tween(850, easing = EaseOutBack))
            sound?.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
            delay(180)
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            sound?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
            launch { logoScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 230f)) }
            logoAlpha.animateTo(1f, tween(650))
            delay(250)
            subtitleAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            delay(1650)
            screenAlpha.animateTo(0f, tween(550))
            onFinished()
        } finally {
            runCatching { sound?.release() }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Black).alpha(screenAlpha.value),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val minDimension = min(size.width, size.height)
            val coreRadius = minDimension * 0.105f * coreScale.value * pulse

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(NeonRed.copy(alpha = 0.18f), DeepRed.copy(alpha = 0.09f), Black),
                    center = center, radius = minDimension * 0.8f
                )
            )

            if (coreScale.value > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.95f), NeonRed.copy(alpha = 0.75f), DeepRed.copy(alpha = 0.2f), Color.Transparent),
                        center = center, radius = coreRadius * 3f
                    ),
                    radius = coreRadius * 3f, center = center
                )
                for (i in 0..2) {
                    val radius = coreRadius * (1.7f + i * 0.55f)
                    drawArc(
                        color = NeonRed.copy(alpha = 0.9f - i * 0.2f),
                        startAngle = rotation * (if (i % 2 == 0) 1f else -1f) + i * 70f,
                        sweepAngle = 235f, useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                        style = Stroke(width = (4 - i).dp.toPx())
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, NeonRed, DeepRed, Color.Transparent), center = center, radius = coreRadius),
                    radius = coreRadius, center = center
                )
                particles.forEach { particle ->
                    val distance = coreRadius + minDimension * particle.distance * (0.65f + 0.35f * sin(Math.toRadians((rotation * particle.speed).toDouble())).toFloat())
                    val position = Offset(center.x + cos(particle.angle) * distance, center.y + sin(particle.angle) * distance)
                    drawCircle(
                        color = if (particle.radius > 2f) Color.White.copy(alpha = 0.8f) else NeonRed.copy(alpha = 0.8f),
                        radius = particle.radius.dp.toPx(), center = position
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = "SUFFER",
                modifier = Modifier.scale(logoScale.value).alpha(logoAlpha.value),
                color = Color.White, fontSize = 53.sp, fontWeight = FontWeight.Black,
                letterSpacing = 7.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(color = NeonRed, offset = Offset.Zero, blurRadius = 32f))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier.width(230.dp).height(2.dp).alpha(subtitleAlpha.value)
                    .background(Brush.horizontalGradient(colors = listOf(Color.Transparent, DeepRed, NeonRed, Color.White, NeonRed, DeepRed, Color.Transparent)))
            )
            Spacer(modifier = Modifier.height(13.dp))
            Text(
                text = "SHADOW FAST VPN",
                modifier = Modifier.alpha(subtitleAlpha.value),
                color = NeonRed, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(color = NeonRed, offset = Offset.Zero, blurRadius = 19f))
            )
            Spacer(modifier = Modifier.height(25.dp))
            Text(
                text = "NEXT GENERATION GAMING NETWORK",
                modifier = Modifier.alpha(subtitleAlpha.value * 0.7f),
                color = Color.LightGray, fontSize = 9.sp, letterSpacing = 2.sp, textAlign = TextAlign.Center
            )
        }
    }
}

fun fetchSubscriptionServers(url: String, onResult: (List<Server>) -> Unit) {
    thread {
        val list = mutableListOf<Server>()
        var responseText: String? = null
        val userAgents = listOf(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Happ/1.0", "SufferShadow/1.0", "Mozilla/5.0 (iPhone; CPU iPhone OS 16_0 like Mac OS X)"
        )
        for (ua in userAgents) {
            if (responseText != null) break
            try {
                val conn = java.net.URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", ua)
                conn.setRequestProperty("Accept", "*/*")
                conn.instanceFollowRedirects = true
                if (conn.responseCode in 200..299) responseText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
            } catch (e: Exception) { }
        }
        if (responseText != null) {
            val decodedText = try { String(Base64.decode(responseText.trim(), Base64.DEFAULT)) } catch (e: Exception) { responseText }
            decodedText.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) parseServer(trimmed, isBuiltIn = false, category = "custom")?.let { list.add(it) }
            }
        }
        Handler(Looper.getMainLooper()).post { onResult(list) }
    }
}

fun pingServer(s: Server): Int {
    return try {
        val start = System.nanoTime()
        Socket().use { it.connect(InetSocketAddress(s.host, s.port), 3000) }
        ((System.nanoTime() - start) / 1_000_000).toInt()
    } catch (_: Exception) {
        -1
    }
}

fun fetchRemoteServers(category: String, context: Context, onResult: (List<Server>) -> Unit) {
    thread {
        val list = mutableListOf<Server>()
        try {
            val url = java.net.URL("$SUPABASE_URL/rest/v1/servers?category=eq.$category&select=*")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)
            
            if (conn.responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val link = obj.optString("link", "")
                    val name = obj.optString("name", "")
                    parseServer(link, isBuiltIn = true, category = category)?.let { 
                        list.add(it.copy(name = name)) 
                    }
                }
            } else {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context.applicationContext, "Sunucu Hatası: ${conn.responseCode}", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) { 
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context.applicationContext, "Bağlantı Hatası: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
        Handler(Looper.getMainLooper()).post { onResult(list) }
    }
}
private fun protocolName(server: Server): String = when {
    server.link.startsWith("vless://", true) -> "VLESS"
    server.link.startsWith("ss://", true) -> "Shadowsocks"
    else -> "Bilinmiyor"
}

private fun serverStatus(p: Int?, real: Boolean, lang: String): Pair<String, Color> {
    val tm = lang == "tm"
    if (real && VpnState.delayMs >= 0) {
        return (if (tm) "Tunel gijikmesi • ${VpnState.delayMs} ms" else "Tünel gecikmesi • ${VpnState.delayMs} ms") to AccentGreen
    }
    if (real) return (if (tm) "Birikdi" else "Bağlandı") to AccentGreen
    
    return when {
        p == null || p <= 0 -> "Ölçülmedi" to TextMuted
        p == -2 -> "Ölçülüyor..." to TextMuted
        p == -1 -> (if (tm) "Port elýeterli däl" else "Port erişilemiyor") to Color(0xFFFF4658)
        p <= 600 -> "TCP: $p ms" to Color(0xFF20E28B)
        p <= 1200 -> "TCP: $p ms" to Color(0xFFFFC247)
        p <= 3000 -> "TCP: $p ms" to Color(0xFFFF4658)
        else -> "TCP: $p ms" to Color(0xFF9F1227)
    }
}

private fun calculateDaysLeft(endDateStr: String): Int {
    return try {
        val cleanStr = endDateStr.replace("Z", "").substringBefore(".")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        val endDate = sdf.parse(cleanStr)
        if (endDate != null) {
            val diff = endDate.time - System.currentTimeMillis()
            (diff / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(0)
        } else 0
    } catch (e: Exception) { 0 }
}

@Composable
private fun rememberUiFeedback(soundEnabled: Boolean, vibrationEnabled: Boolean): (FeedbackType) -> Unit {
    val haptic = LocalHapticFeedback.current
    val toneGenerator = remember { runCatching { ToneGenerator(AudioManager.STREAM_SYSTEM, 42) }.getOrNull() }
    DisposableEffect(toneGenerator) { onDispose { runCatching { toneGenerator?.release() } } }
    return remember(soundEnabled, vibrationEnabled, toneGenerator, haptic) {
        { type ->
            if (soundEnabled) {
                val tone = when (type) {
                    FeedbackType.TAP -> ToneGenerator.TONE_PROP_BEEP
                    FeedbackType.CONNECT -> ToneGenerator.TONE_PROP_ACK
                    FeedbackType.DISCONNECT -> ToneGenerator.TONE_PROP_NACK
                    FeedbackType.ERROR -> ToneGenerator.TONE_PROP_NACK
                }
                val duration = if (type == FeedbackType.TAP) 38 else 115
                runCatching { toneGenerator?.startTone(tone, duration) }
            }
            if (vibrationEnabled) {
                runCatching {
                    haptic.performHapticFeedback(
                        if (type == FeedbackType.TAP) HapticFeedbackType.TextHandleMove
                        else HapticFeedbackType.LongPress
                    )
                }
            }
        }
    }
}

@Composable
fun rememberVpnConnect(): (Server) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Server?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) startVpnService(context, pending)
    }
    return { server ->
        val intent = VpnService.prepare(context)
        if (intent != null) {
            pending = server
            launcher.launch(intent)
        } else {
            startVpnService(context, server)
        }
    }
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("suffer", Context.MODE_PRIVATE) }
    
    var showVipScreen by remember { mutableStateOf(false) }
    var showVpnAnim by remember { mutableStateOf(false) }
    var isVipUser by remember { mutableStateOf(false) }
    var vipDaysLeft by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val (isVip, endDateStr) = RedeemManager.checkVip(context, prefs.getString("logged_in_phone", "") ?: "")
        if (isVip && endDateStr != null) {
            vipDaysLeft = calculateDaysLeft(endDateStr)
        }
    }

    var lang by remember { mutableStateOf(prefs.getString("lang", "tr") ?: "tr") }
    var soundEnabled by remember { mutableStateOf(prefs.getBoolean("sound_enabled", true)) }
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean("vibration_enabled", true)) }
    val feedback = rememberUiFeedback(soundEnabled, vibrationEnabled)

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch("android.permission.POST_NOTIFICATIONS")
        }
    }
    
    val servers = remember {
        val list = mutableStateListOf<Server>()
        var saved = prefs.getString("links", "") ?: ""
        if (saved.isEmpty()) saved = prefs.getString("link", "") ?: ""
        saved.split("\n").forEach { line -> parseServer(line, isBuiltIn = false)?.let { if (list.none { old -> old.link == it.link }) list.add(it) } }
        list
    }

    val builtInSocial = remember { mutableStateListOf<Server>() }
    val builtInPubg = remember { mutableStateListOf<Server>() }
    val loadRemoteData = {
    fetchRemoteServers("social", context) { fetched ->
        builtInSocial.clear()
        builtInSocial.addAll(fetched)
    }
    fetchRemoteServers("pubg", context) { fetched ->
        builtInPubg.clear()
        builtInPubg.addAll(fetched)
    }
}

LaunchedEffect(Unit) { loadRemoteData() }
val pings = remember { mutableStateMapOf<String, Int>() }
var selected by remember { mutableStateOf(prefs.getInt("sel", 0)) }
var tab by remember { mutableStateOf(0) }
var showServers by remember { mutableStateOf(false) }

LaunchedEffect(NavRequest.seq) {
    if (NavRequest.seq > 0) {
        tab = NavRequest.tab
        showServers = NavRequest.servers
    }
}

LaunchedEffect(Unit) {
    BoosterState.load(prefs)
    if (BoosterState.enabled && !BoosterState.serviceRunning) startBoosterService(context)
}

var input by remember { mutableStateOf("") }
var message by remember { mutableStateOf("") }

val sessionMs = 2 * 60 * 60 * 1000L
var vpnTimeLeft by remember { mutableStateOf(7200) }
var sessionWasConnected by remember { mutableStateOf(false) }
var sessionExpired by remember { mutableStateOf(false) }

LaunchedEffect(VpnState.status) {
    if (prefs.getBoolean("session_expired", false)) {
        prefs.edit().putBoolean("session_expired", false).apply()
        sessionExpired = true
    }
    if (VpnState.status == VpnState.CONNECTED) {
        sessionWasConnected = true
        var end = prefs.getLong("session_end", 0L)
        if (end <= System.currentTimeMillis()) {
            end = System.currentTimeMillis() + sessionMs
            prefs.edit().putLong("session_end", end).apply()
        }
        while (VpnState.status == VpnState.CONNECTED) {
            end = prefs.getLong("session_end", end)
            val left = ((end - System.currentTimeMillis()) / 1000L).toInt()
            vpnTimeLeft = left.coerceAtLeast(0)
            if (left <= 0) {
                prefs.edit().remove("session_end").apply()
                stopVpnService(context)
                sessionExpired = true
                break
            }
            delay(500L)
        }
    } else if (VpnState.status != VpnState.CONNECTING) {
        prefs.edit().remove("session_end").apply()
        vpnTimeLeft = 7200
    }
}

val connect = rememberVpnConnect()
val allServers = servers + builtInSocial + builtInPubg
val toggleVpn = rememberVpnToggle { allServers.getOrNull(selected.coerceIn(0, (allServers.size - 1).coerceAtLeast(0))) }

val save: () -> Unit = {
    prefs.edit()
        .putString("links", servers.joinToString("\n") { it.link })
        .putInt("sel", selected)
        .apply()
}

val measure: (Server) -> Unit = { server ->
    pings[server.link] = -2
    thread {
        val result = pingServer(server)
        Handler(Looper.getMainLooper()).post { pings[server.link] = result }
    }
}

LaunchedEffect(servers) { servers.forEach { measure(it) } }

val selectedIndex = if (allServers.isEmpty()) -1 else selected.coerceIn(0, allServers.size - 1)
val current = allServers.getOrNull(selectedIndex)

LaunchedEffect(current?.link) {
    prefs.edit()
        .putString("active_name", current?.name ?: "")
        .putString("active_host", current?.host ?: "")
        .putInt("active_port", current?.port ?: 0)
        .apply()
}

val gameState = remember { GameToolsState(prefs) }
val gameScope = rememberCoroutineScope()

LaunchedEffect(current?.link) {
    gameState.history.clear()
    gameState.backupDismissedFor = null
    val target = current ?: return@LaunchedEffect
    while (true) {
        val ms = withContext(Dispatchers.IO) { pingServer(target) }
        val now = System.currentTimeMillis()
        gameState.history.add(GamePingSample(now, ms))
        while (gameState.history.isNotEmpty() && gameState.history[0].timeMs < now - 30 * 60_000L) {
            gameState.history.removeAt(0)
        }
        delay(3000L)
    }
}

val failStreak = gameState.history.takeLastWhile { it.ms < 0 }.size
val tunnelAlive = VpnState.status == VpnState.CONNECTED && VpnState.delayMs.toInt() >= 0
val needBackup = gameState.suggestBackup && current != null && failStreak >= 5 && !tunnelAlive && gameState.backupDismissedFor != current.link

LaunchedEffect(needBackup, current?.link) {
    if (needBackup && current != null) {
        val others = allServers.filter { it.link != current.link }.take(20)
        gameState.backup = rankServers(others).firstOrNull { it.result.avg >= 0 && it.result.lossPct < 50 }
    } else {
        gameState.backup = null
    }
}

BackHandler(enabled = showServers) { showServers = false }

val onSelect: (Int) -> Unit = { index ->
    feedback(FeedbackType.TAP)
    
    val isLoggedIn = prefs.getBoolean("is_logged_in", false)
    if (!isLoggedIn) {
        Toast.makeText(context.applicationContext, "Lütfen önce giriş yapın!", Toast.LENGTH_SHORT).show()
        tab = 2 
        showServers = false
        feedback(FeedbackType.ERROR)
    } else if (!isVipUser) {
        feedback(FeedbackType.ERROR)
        showServers = false
        showVipScreen = true
    } else {
        selected = index
        save()
        showServers = false
        val server = allServers.getOrNull(index)
        if (server != null) {
            if (VpnState.status == VpnState.CONNECTED || VpnState.status == VpnState.CONNECTING) {
                stopVpnService(context)
                Handler(Looper.getMainLooper()).postDelayed({ connect(server) }, 900)
            } else {
                connect(server)
            }
        }
    }
}

val onDelete: (Int) -> Unit = { index ->
    feedback(FeedbackType.TAP)
    val server = servers.getOrNull(index)
    if (server != null) {
        if (index == selectedIndex && (VpnState.status == VpnState.CONNECTED || VpnState.status == VpnState.CONNECTING)) {
            stopVpnService(context)
        }
        pings.remove(server.link)
        servers.removeAt(index)
        selected = when {
            servers.isEmpty() -> 0
            index < selected -> selected - 1
            selected >= servers.size -> servers.size - 1
            else -> selected
        }
        save()
    }
}
val onAdd: () -> Unit = {
    feedback(FeedbackType.TAP)
    var added = 0
    input.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        if (line.startsWith("http://") || line.startsWith("https://")) {
            fetchSubscriptionServers(line) { fetchedList ->
                var subAdded = 0
                fetchedList.forEach { srv ->
                    if (servers.none { it.link == srv.link }) {
                        servers.add(srv)
                        measure(srv)
                        subAdded++
                    }
                }
                if (subAdded > 0) {
                    save()
                    message = if (lang == "tm") "$subAdded serwer goşuldy (Abonelik)" else "$subAdded sunucu eklendi (Abonelik)"
                } else {
                    message = if (lang == "tm") "Abonelik boş" else "Abonelik boş veya zaten ekli."
                }
            }
        } else {
            val server = parseServer(line, isBuiltIn = false)
            if (server != null && servers.none { it.link == server.link }) {
                servers.add(server)
                measure(server)
                added++
            }
        }
    }
    if (added > 0) {
        input = ""
        save()
        message = if (lang == "tm") "$added serwer goşuldy" else "$added sunucu eklendi"
    } else if (!input.contains("http")) {
        message = if (lang == "tm") "Goşup bolmady." else "Eklenemedi."
    }
    input = ""
}

val switchToServer: (Server) -> Unit = { target ->
    val idx = allServers.indexOfFirst { it.link == target.link }
    if (idx >= 0) {
        if (VpnState.status == VpnState.CONNECTED || VpnState.status == VpnState.CONNECTING) {
            onSelect(idx)
            gameScope.launch {
                delay(15000L)
                if (VpnState.status != VpnState.CONNECTED) {
                    Toast.makeText(
                        context.applicationContext,
                        if (lang == "tm") "Ätiýaçlyk serwere geçip bolmady. Gaýtadan birikmegi synanyşyň." else "Yedek sunucuya geçilemedi. Tekrar bağlanmayı dene.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            selected = idx
            save()
        }
    }
}

gameState.backup?.let { b ->
    GameBackupDialog(
        lang = lang,
        ranked = b,
        failedName = current?.name ?: "",
        auto = gameState.autoFailover,
        onSwitch = { gameState.backup = null; switchToServer(b.server) },
        onDismiss = { gameState.backupDismissedFor = current?.link; gameState.backup = null }
    )
}

if (sessionExpired) {
    AlertDialog(
        onDismissRequest = { sessionExpired = false },
        containerColor = CardBg,
        titleContentColor = Color.White,
        textContentColor = TextMuted,
        title = { Text(if (lang == "tm") "Wagt gutardy" else "Süre doldu", fontWeight = FontWeight.Bold) },
        text = { Text(if (lang == "tm") "2 sagatlyk sessiýa gutardy we VPN ýapyldy. Gaýtadan birikseňiz täze sessiýa başlanar." else "2 saatlik oturum doldu ve VPN kapatıldı. Yeniden bağlanırsan yeni oturum başlar.") },
        confirmButton = { TextButton(onClick = { sessionExpired = false }) { Text("OK", color = PurpleLight, fontWeight = FontWeight.Bold) } }
    )
}

if (showVipScreen) {
    VipScreen(
        prefs = prefs,
        onVipActivated = {
            isVipUser = true
            val localEnd = prefs.getString("vip_end_date", null)
            if (localEnd != null) vipDaysLeft = calculateDaysLeft(localEnd)
            
            scope.launch {
                kotlinx.coroutines.delay(1000)
                val (_, end) = RedeemManager.checkVip(context, prefs.getString("logged_in_phone", "") ?: "")
                if (end != null) vipDaysLeft = calculateDaysLeft(end)
            }
            showVipScreen = false
        },
        onDismiss = { showVipScreen = false }
    )
    return
}

if (showVpnAnim) {
    val animState = when (VpnState.status) {
        VpnState.CONNECTED -> VpnAnimationState.CONNECTED
        VpnState.CONNECTING -> VpnAnimationState.CONNECTING
        VpnState.ERROR -> VpnAnimationState.FAILED
        else -> VpnAnimationState.IDLE
    }
    VpnConnectionAnimation(
        state = animState,
        serverName = current?.name ?: "Bilinmiyor",
        onCancel = {
            showVpnAnim = false
            stopVpnService(context)
        }
    )
    return
}

Scaffold(
    containerColor = BgDark,
    contentColor = Color.White,
    bottomBar = {
        NavigationBar(
            containerColor = ShadowBgTop,
            contentColor = TextMuted,
            tonalElevation = 0.dp
        ) {
            val navColors = NavigationBarItemDefaults.colors(
                selectedIconColor = ShadowRedNeon,
                selectedTextColor = Color.White,
                indicatorColor = Color(0xFF330000),
                unselectedIconColor = TextMuted,
                unselectedTextColor = TextMuted
            )
            NavigationBarItem(
                selected = tab == 0,
                onClick = { feedback(FeedbackType.TAP); tab = 0; showServers = false },
                icon = { NavGlyph("home", if (tab == 0) ShadowRedNeon else TextMuted, Modifier.size(24.dp)) },
                label = { Text(if (lang == "tm") "Baş sahypa" else "Ana Menü", fontSize = 11.sp) },
                colors = navColors
            )
            NavigationBarItem(
                selected = tab == 1,
                onClick = { feedback(FeedbackType.TAP); tab = 1; showServers = false },
                icon = { NavGlyph("game", if (tab == 1) ShadowRedNeon else TextMuted, Modifier.size(24.dp)) },
                label = { Text(if (lang == "tm") "Oýun" else "Oyun", fontSize = 11.sp) },
                colors = navColors
            )
            NavigationBarItem(
                selected = tab == 2,
                onClick = { feedback(FeedbackType.TAP); tab = 2; showServers = false },
                icon = { NavGlyph("profile", if (tab == 2) ShadowRedNeon else TextMuted, Modifier.size(24.dp)) },
                label = { Text(if (lang == "tm") "Profil" else "Profil", fontSize = 11.sp) },
                colors = navColors
            )
        }
    }
) { padding ->
    Box(
        modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ShadowBgTop, ShadowBgDark, ShadowBgDark)))
    ) {
        when {
            tab == 0 && !showServers -> HomeTab(
                lang = lang,
                current = current,
                ping = current?.let { pings[it.link] },
                timeLeft = vpnTimeLeft,
                everConnected = sessionWasConnected,
                onToggle = {
                    if (VpnState.status == VpnState.CONNECTED || VpnState.status == VpnState.CONNECTING) {
                        feedback(FeedbackType.DISCONNECT)
                        stopVpnService(context)
                    } else {
                        val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                        if (!isLoggedIn) {
                            Toast.makeText(context.applicationContext, "Lütfen önce giriş yapın!", Toast.LENGTH_SHORT).show()
                            tab = 2
                            feedback(FeedbackType.ERROR)
                        } else if (!isVipUser) {
                            feedback(FeedbackType.ERROR)
                            showVipScreen = true
                        } else if (current == null) {
                            Toast.makeText(context.applicationContext, "Lütfen bir sunucu seçin!", Toast.LENGTH_SHORT).show()
                            showServers = true
                        } else {
                            feedback(FeedbackType.CONNECT)
                            showVpnAnim = true
                            toggleVpn()
                        }
                    }
                },
                onOpenServers = { feedback(FeedbackType.TAP); showServers = true }
            )
            
            tab == 0 && showServers -> ServersTab(
                lang = lang,
                customServers = servers,
                builtInSocial = builtInSocial,
                builtInPubg = builtInPubg,
                pings = pings,
                selected = selectedIndex,
                onSelect = onSelect,
                onDelete = onDelete,
                onUpdate = {
                    feedback(FeedbackType.TAP)
                    loadRemoteData()
                },
                onTest = {
                    feedback(FeedbackType.TAP)
                    (servers + builtInSocial + builtInPubg).forEach { measure(it) }
                },
                onBack = { feedback(FeedbackType.TAP); showServers = false },
                onAddSubscription = { subUrl ->
                    feedback(FeedbackType.CONNECT)
                    fetchSubscriptionServers(subUrl) { fetchedList ->
                        if (fetchedList.isNotEmpty()) {
                            fetchedList.forEach { srv ->
                                if (servers.none { it.link == srv.link }) {
                                    servers.add(srv)
                                    measure(srv)
                                }
                            }
                            save()
                            message = if (lang == "tm") "${fetchedList.size} serwer goşuldy" else "${fetchedList.size} sunucu eklendi"
                        } else {
                            message = if (lang == "tm") "Abonelikden serwer tapylmady" else "Abonelikten sunucu okunamadı."
                        }
                    }
                }
            )

            tab == 1 -> GameToolsTab(
                                    lang = lang,
                    state = gameState,
                    current = current,
                    allServers = allServers,
                    scope = gameScope,
                    onUseServer = switchToServer,
                    input = input,
                    message = message,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled,
                    onInput = { input = it },
                    onPaste = {
                        feedback(FeedbackType.TAP)
                        val text = clipboard.getText()?.text ?: ""
                        if (text.isNotEmpty()) input = text
                    },
                    onAdd = onAdd,
                    onLang = { newLang -> feedback(FeedbackType.TAP); lang = newLang; prefs.edit().putString("lang", newLang).apply() },
                    onSound = { enabled -> feedback(FeedbackType.TAP); soundEnabled = enabled; prefs.edit().putBoolean("sound_enabled", enabled).apply() },
                    onVibration = { enabled -> feedback(FeedbackType.TAP); vibrationEnabled = enabled; prefs.edit().putBoolean("vibration_enabled", enabled).apply() },
                    onClearMeasurements = {
                        gameState.history.clear()
                        gameState.abBefore = null
                        gameState.abAfter = null
                        gameState.ranking = emptyList()
                        gameState.backup = null
                        Toast.makeText(context.applicationContext, if (lang == "tm") "Ölçeg taryhy arassalandy" else "Ölçüm geçmişi temizlendi", Toast.LENGTH_SHORT).show()
                    },
                    prefs = prefs,
                    feedback = feedback,
                    onOpenVip = { showVipScreen = true },
                    vipDaysLeft = vipDaysLeft
                )
                
                else -> ProfileTab(prefs = prefs, feedback = feedback)
            }
        }
    }
}

@Composable
private fun HomeTab(
    lang: String,
    current: Server?,
    ping: Int?,
    timeLeft: Int,
    everConnected: Boolean,
    onToggle: () -> Unit,
    onOpenServers: () -> Unit
) {
    val tm = lang == "tm"
    val connected = VpnState.status == VpnState.CONNECTED
    val busy = VpnState.status == VpnState.CONNECTING

    val hours = timeLeft / 3600
    val minutes = (timeLeft % 3600) / 60
    val seconds = timeLeft % 60
    val timeString = String.format("%02d:%02d:%02d", hours, minutes, seconds)
    
    val statusText = when {
        connected -> "$timeString • " + (if (tm) "BIRIKDI" else "BAĞLANILDI")
        busy -> if (tm) "BIRIGÝÄR" else "BAĞLANILIYOR"
        everConnected || VpnState.lastFailed -> if (tm) "BIRIKME KESILDI" else "BAĞLANTI KESİLDİ"
        else -> if (tm) "Birikdirilmedi" else "Bağlı değil"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2A0000), ShadowBgDark, Color.Black),
                    center = Offset(0.5f, 0.3f),
                    radius = 1200f
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF330000), ShadowBgDark)))
                        .border(1.5.dp, ShadowRedNeon, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("S", color = ShadowRedNeon, fontSize = 32.sp, fontWeight = FontWeight.Black, style = TextStyle(shadow = Shadow(ShadowRedNeon, blurRadius = 10f)))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("SUFFER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, lineHeight = 24.sp)
                    Text("SHADOW", color = ShadowRedNeon, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, lineHeight = 24.sp)
                    Text("F A S T   V P N", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(ShadowCardBg).border(1.dp, ShadowRedDeep, CircleShape), contentAlignment = Alignment.Center) {
                    Text("🔔", fontSize = 16.sp)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).background(ShadowCardBg).border(1.dp, ShadowRedDeep, CircleShape), contentAlignment = Alignment.Center) {
                    Text("⚙️", fontSize = 16.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF111216))
                .border(1.dp, ShadowRedDeep, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (connected) AccentGreen else Color.DarkGray))
                Spacer(modifier = Modifier.width(12.dp))
                Text(statusText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text("›", color = ShadowRedNeon, fontSize = 24.sp, fontWeight = FontWeight.Light)
            }
        }

        Spacer(modifier = Modifier.height(35.dp))

        val infinite = rememberInfiniteTransition(label = "home_inf")
        val pulse by infinite.animateFloat(0.4f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
        val sweep by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "sweep")
        val sweepReverse by infinite.animateFloat(360f, 0f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "sweep_rev")
        val btnScale by animateFloatAsState(if (busy) 0.95f else 1f, tween(500), label = "scale")

        Box(
            modifier = Modifier
                .size(260.dp)
                .scale(btnScale)
                .clickable { onToggle() }
                .drawBehind {
                    val center = Offset(size.width / 2, size.height / 2)
                    val radius = size.minDimension / 2
                    
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ShadowRedNeon.copy(alpha = 0.15f * pulse), Color.Transparent),
                            center = center,
                            radius = radius * 1.4f
                        ),
                        radius = radius * 1.4f,
                        center = center
                    )
                    
                    drawCircle(
                        color = ShadowRedNeon.copy(alpha = 0.3f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    
                    drawArc(
                        color = ShadowRedNeon,
                        startAngle = sweep,
                        sweepAngle = 70f,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx())
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.8f),
                        startAngle = sweep + 80f,
                        sweepAngle = 15f,
                        useCenter = false,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx())
                    )
                    
                    drawCircle(
                        color = ShadowRedDeep.copy(alpha = 0.5f),
                        radius = radius * 0.75f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    
                    drawArc(
                        color = ShadowRedNeon.copy(alpha = 0.7f),
                        startAngle = sweepReverse,
                        sweepAngle = 120f,
                        useCenter = false,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset((size.width - (radius * 0.75f * 2)) / 2, (size.height - (radius * 0.75f * 2)) / 2),
                        size = Size(radius * 0.75f * 2, radius * 0.75f * 2)
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(colors = listOf(Color(0xFF1A0000), Color(0xFF050505))))
                    .border(1.dp, ShadowRedNeon.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (busy) {
                        CircularProgressIndicator(color = ShadowRedNeon, modifier = Modifier.size(56.dp), strokeWidth = 4.dp)
                    } else {
                        Canvas(modifier = Modifier.size(64.dp)) {
                            val strokeW = 4.dp.toPx()
                            drawArc(
                                color = ShadowRedNeon,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(strokeW, strokeW),
                                size = Size(size.width - strokeW*2, size.height - strokeW*2),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawLine(
                                color = ShadowRedNeon,
                                start = Offset(size.width/2, 0f),
                                end = Offset(size.width/2, size.height*0.5f),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = when {
                            connected -> if (tm) "ÖÇÜR" else "KAPAT"
                            busy -> if (tm) "BIRIGÝÄR" else "BAĞLANILIYOR"
                            else -> if (tm) "GOŞUL" else "BAĞLAN"
                        },
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ShadowCardBg)
                .border(width = 1.5.dp, brush = Brush.linearGradient(listOf(ShadowRedNeon, Color(0xFF441115), ShadowRedNeon)), shape = RoundedCornerShape(16.dp))
                .clickable { onOpenServers() }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.width(56.dp).height(40.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF222222)), contentAlignment = Alignment.Center) {
                    Text("🌐", fontSize = 20.sp) 
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(current?.name ?: "Sunucu Seçilmedi", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚡", fontSize = 12.sp, color = ShadowRedNeon)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(current?.let { protocolName(it) } ?: "Bilinmiyor", color = ShadowRedNeon, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Text("›", color = ShadowRedNeon, fontSize = 32.sp, fontWeight = FontWeight.Light)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(ShadowCardBg).border(1.dp, Color(0xFF2A0000), RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF2A0000)), contentAlignment = Alignment.Center) {
                        Text("🔗", fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(if (ping != null && ping >= 0) "$ping ms" else "—", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("TCP port yanıtı", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Box(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(ShadowCardBg).border(1.dp, Color(0xFF2A0000), RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF2A0000)), contentAlignment = Alignment.Center) {
                        Text("⏱️", fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(if (connected) "Açık" else "Kapalı", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Bağlantı durumu", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF9C1027), ShadowRedNeon, Color(0xFFFF5360))))
                .border(1.dp, Color(0x88FF7A86), RoundedCornerShape(12.dp))
                .clickable { onOpenServers() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("▤", color = Color.White, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text("Sunucular", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.width(10.dp))
                Text("›", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))
    }
}
@Composable
private fun ServersTab(
    lang: String,
    customServers: List<Server>,
    builtInSocial: List<Server>,
    builtInPubg: List<Server>,
    pings: Map<String, Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onUpdate: () -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
    onAddSubscription: (String) -> Unit
) {
    val tm = lang == "tm"
    val connected = VpnState.status == VpnState.CONNECTED
    
    var mainTab by remember { mutableStateOf(0) }
    var categoryTab by remember { mutableStateOf(0) }
    var subUrlInput by remember { mutableStateOf("") }
    var showSubDialog by remember { mutableStateOf(false) }

    val currentList = when {
        mainTab == 1 -> customServers
        categoryTab == 0 -> builtInSocial
        else -> builtInPubg
    }
    val allServers = remember(customServers, builtInSocial, builtInPubg) { customServers + builtInSocial + builtInPubg }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), 
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ShadowCardBg)
                    .border(1.dp, ShadowRedDeep, RoundedCornerShape(12.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("‹", color = ShadowRedNeon, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Text(
                text = if (tm) "Serwerler" else "Sunucular", 
                color = Color.White, 
                fontWeight = FontWeight.Black, 
                fontSize = 22.sp,
                letterSpacing = 1.sp,
                style = TextStyle(shadow = Shadow(ShadowRedNeon, blurRadius = 15f))
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                            .background(ShadowCardBg)
                            .border(1.dp, ShadowRedDeep, RoundedCornerShape(12.dp))
                            .clickable { onUpdate() },
                        contentAlignment = Alignment.Center
                    ) { Text("⟳", color = ShadowRedNeon, fontSize = 22.sp) }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if(tm) "Täzele" else "Güncelle", color = TextMuted, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                            .background(ShadowCardBg)
                            .border(1.dp, ShadowRedDeep, RoundedCornerShape(12.dp))
                            .clickable { onTest() },
                        contentAlignment = Alignment.Center
                    ) { Text("⚡", color = ShadowRedNeon, fontSize = 22.sp) }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if(tm) "Barla" else "Test Et", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
        
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val isMainTab0 = mainTab == 0
            Box(
                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (isMainTab0) Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon)) else Brush.linearGradient(listOf(ShadowCardBg, ShadowCardBg)))
                    .border(1.dp, if (isMainTab0) Color.White.copy(alpha=0.3f) else Color(0xFF333333), RoundedCornerShape(12.dp))
                    .clickable { mainTab = 0 },
                contentAlignment = Alignment.Center
            ) {
                Text(if(tm) "Awtomatik" else "Otomatik", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
            }
            val isMainTab1 = mainTab == 1
            Box(
                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (isMainTab1) Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon)) else Brush.linearGradient(listOf(ShadowCardBg, ShadowCardBg)))
                    .border(1.dp, if (isMainTab1) Color.White.copy(alpha=0.3f) else Color(0xFF333333), RoundedCornerShape(12.dp))
                    .clickable { mainTab = 1 },
                contentAlignment = Alignment.Center
            ) {
                Text(if(tm) "Ýörite" else "Özel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
            }
        }
        
        if (mainTab == 0) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val isCat0 = categoryTab == 0
                Box(
                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (isCat0) Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon)) else Brush.linearGradient(listOf(ShadowCardBg, ShadowCardBg)))
                        .border(1.dp, if (isCat0) Color.White.copy(alpha=0.3f) else Color(0xFF333333), RoundedCornerShape(12.dp))
                        .clickable { categoryTab = 0 },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if(tm) "Sosial Media" else "Sosyal Medya", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                val isCat1 = categoryTab == 1
                Box(
                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (isCat1) Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon)) else Brush.linearGradient(listOf(ShadowCardBg, ShadowCardBg)))
                        .border(1.dp, if (isCat1) Color.White.copy(alpha=0.3f) else Color(0xFF333333), RoundedCornerShape(12.dp))
                        .clickable { categoryTab = 1 },
                    contentAlignment = Alignment.Center
                ) {
                    Text("PUBG", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(ShadowCardBg).border(1.dp, ShadowRedNeon, RoundedCornerShape(12.dp))
                    .clickable { showSubDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Text(if(tm) "Abunalyk Link Goş" else "Abonelik Linki Ekle", color = ShadowRedNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
        }
                if (currentList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ShadowCardBg).border(1.dp, Color(0xFF2A0000), RoundedCornerShape(16.dp)).padding(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✕", color = ShadowRedNeon, fontSize = 40.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(if (tm) "Serwer ýok" else "Henüz sunucu yok", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        if (mainTab == 0) (if(tm) "Uzakdan kodlar ýüklenýär..." else "Uzaktan sunucular yükleniyor veya henüz eklenmedi.")
                        else (if (tm) "Ýokardan abunalyk goşuň." else "Yukarıdan abonelik linki ekleyin."), 
                        color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                itemsIndexed(currentList) { index, server ->
                    val globalIndex = allServers.indexOfFirst { it.link == server.link }
                    val isSelected = globalIndex == selected
                    val pingValue = pings[server.link]
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) Color(0xFF1A0505) else ShadowCardBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                brush = if (isSelected) Brush.linearGradient(listOf(ShadowRedNeon, Color.White.copy(alpha=0.5f), ShadowRedNeon)) else Brush.linearGradient(listOf(Color(0xFF333333), Color(0xFF111111))),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(globalIndex) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF2A0000), Color(0xFF0A0A0A))))
                                    .border(1.dp, if(isSelected) ShadowRedNeon else Color(0xFF444444), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) { 
                                val flagEmoji = when(server.name) {
                                    "Germany", "Germanya" -> "🇩🇪"
                                    "Türkiye" -> "🇹🇷"
                                    "Azerbaycan" -> "🇦🇿"
                                    "Amerika" -> "🇺🇸"
                                    "Niderland" -> "🇳🇱"
                                    "Uzbekistan" -> "🇺🇿"
                                    "Kazakistan" -> "🇰🇿"
                                    "Kırgızistan" -> "🇰🇬"
                                    "Tacikistan" -> "🇹🇯"
                                    "Rusya" -> "🇷🇺"
                                    else -> "🌐"
                                }
                                Text(flagEmoji, fontSize = 32.sp)
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    server.name, 
                                    color = Color.White, 
                                    fontSize = 18.sp, 
                                    fontWeight = FontWeight.Black, 
                                    maxLines = 1,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        protocolName(server), 
                                        color = ShadowRedNeon, 
                                        fontSize = 12.sp, 
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("  •  ", color = TextMuted, fontSize = 12.sp)
                                    
                                    val status = serverStatus(pingValue, isSelected && connected, lang)
                                    Text(
                                        status.first, 
                                        color = status.second, 
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                if (isSelected) {
                                    Text("👑", fontSize = 24.sp)
                                } else {
                                    Canvas(modifier = Modifier.size(24.dp)) {
                                        val barWidth = 4.dp.toPx()
                                        val gap = 3.dp.toPx()
                                        val maxHeight = size.height
                                        val color = if(pingValue != null && pingValue > 0) AccentGreen else TextMuted
                                        
                                        for (i in 0..3) {
                                            val h = maxHeight * (0.3f + i * 0.23f)
                                            drawRoundRect(
                                                color = color,
                                                topLeft = Offset(i * (barWidth + gap), maxHeight - h),
                                                size = Size(barWidth, h),
                                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                            )
                                        }
                                    }
                                }
                                
                                if (!server.isBuiltIn) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0xFFFF4658).copy(alpha = 0.15f)).clickable { onDelete(customServers.indexOf(server)) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("✕", color = Color(0xFFFF4658), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubDialog) {
        AlertDialog(
            onDismissRequest = { showSubDialog = false },
            containerColor = ShadowCardBg,
            titleContentColor = ShadowRedNeon,
            textContentColor = Color.White,
            title = { Text(if(tm) "Abunalyk Link" else "Abonelik Linki", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = subUrlInput,
                    onValueChange = { subUrlInput = it },
                    placeholder = { Text("https://.../sub/...", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (subUrlInput.isNotBlank()) {
                        onAddSubscription(subUrlInput.trim())
                        subUrlInput = ""
                        showSubDialog = false
                    }
                }) { Text(if(tm) "Goş" else "Ekle", color = ShadowRedNeon, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSubDialog = false }) { Text(if(tm) "Ýok" else "Vazgeç", color = TextMuted) }
            }
        )
    }
}
@Composable
private fun ProfileTab(prefs: android.content.SharedPreferences, feedback: (FeedbackType) -> Unit) {
    var isLoggedIn by remember { mutableStateOf(prefs.getBoolean("is_logged_in", false)) }
    var phoneId by remember { mutableStateOf(prefs.getString("logged_in_phone", "") ?: "") }
    var showAuthDialog by remember { mutableStateOf(false) }
    var isRegisterMode by remember { mutableStateOf(false) }

    if (!isLoggedIn) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("S", color = ShadowRedNeon, fontSize = 80.sp, fontWeight = FontWeight.Black, style = TextStyle(shadow = Shadow(ShadowRedNeon, blurRadius = 25f)))
            Text("SUFFER SHADOW", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(modifier = Modifier.height(40.dp))
            
            Text(
                text = "Devam etmek için giriş yapmalısınız.",
                color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon)))
                    .border(1.dp, Color.White.copy(alpha=0.3f), RoundedCornerShape(12.dp))
                    .clickable { feedback(FeedbackType.TAP); isRegisterMode = false; showAuthDialog = true },
                contentAlignment = Alignment.Center
            ) { Text("Giriş Yap", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp))
                    .background(ShadowCardBg).border(1.dp, ShadowRedNeon, RoundedCornerShape(12.dp))
                    .clickable { feedback(FeedbackType.TAP); isRegisterMode = true; showAuthDialog = true },
                contentAlignment = Alignment.Center
            ) { Text("Yeni Hesap Oluştur", color = ShadowRedNeon, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    } else {
        val uriHandler = LocalUriHandler.current

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("PROFİLİM", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, style = TextStyle(shadow = Shadow(ShadowRedNeon, blurRadius = 15f)))
            Spacer(modifier = Modifier.height(4.dp))
            Text("ID: $phoneId", color = ShadowRedNeon, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ShadowCardBg).border(1.dp, ShadowRedDeep, RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("SOSYAL MEDYA", color = ShadowRedNeon, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    
                    SocialMediaRow(
                        icon = "🎵", title = "TikTok Kanalım", 
                        buttonText = "Abone Ol", buttonColor = Color(0xFF00F2FE),
                        onClick = { feedback(FeedbackType.TAP); runCatching { uriHandler.openUri("https://tiktok.com/@suffer_pubg") } }
                    )
                    SocialMediaRow(
                        icon = "✈️", title = "Suffere Yaz", 
                        buttonText = "Mesaj", buttonColor = Color(0xFF229ED9),
                        onClick = { feedback(FeedbackType.TAP); runCatching { uriHandler.openUri("https://t.me/suffer_pubg") } }
                    )
                    SocialMediaRow(
                        icon = "📢", title = "Telegram Kanalımız", 
                        buttonText = "Abone Ol", buttonColor = Color(0xFF229ED9),
                        onClick = { feedback(FeedbackType.TAP); runCatching { uriHandler.openUri("https://t.me/suffervpn") } }
                    )
                    SocialMediaRow(
                        icon = "💬", title = "Telegram Sohbetimiz", 
                        buttonText = "Katıl", buttonColor = Color(0xFF229ED9),
                        onClick = { feedback(FeedbackType.TAP); runCatching { uriHandler.openUri("https://t.me/suffer_chat") } }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(30.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp))
                    .background(ShadowCardBg).border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                    .clickable { 
                        feedback(FeedbackType.TAP)
                        isLoggedIn = false
                        phoneId = ""
                        prefs.edit().putBoolean("is_logged_in", false).putString("logged_in_phone", "").apply()
                    },
                contentAlignment = Alignment.Center
            ) { Text("Çıkış Yap", color = Color(0xFFFF4658), fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }

    if (showAuthDialog) {
        AuthDialog(
            isRegister = isRegisterMode,
            onDismiss = { showAuthDialog = false },
            onSuccess = { id ->
                phoneId = id
                isLoggedIn = true
                prefs.edit().putBoolean("is_logged_in", true).putString("logged_in_phone", id).apply()
                showAuthDialog = false
            }
        )
    }
}

@Composable
private fun SocialMediaRow(icon: String, title: String, buttonText: String, buttonColor: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ShadowCardBg2).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 24.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(buttonColor.copy(alpha = 0.2f)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = buttonText, color = buttonColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AuthDialog(
    isRegister: Boolean,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var passConfirm by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = ShadowCardBg,
        titleContentColor = Color.White,
        textContentColor = TextMuted,
        title = { Text(if (isRegister) "Yeni Hesap Oluştur" else "Giriş Yap", fontWeight = FontWeight.Bold, color = ShadowRedNeon) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("🇹🇲 +993", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 8) phone = it.filter { char -> char.isDigit() } },
                        placeholder = { Text("61234567", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        enabled = !isLoading
                    )
                }
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Şifre", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
                if (isRegister) {
                    OutlinedTextField(
                        value = passConfirm,
                        onValueChange = { passConfirm = it },
                        label = { Text("Şifreyi Onayla", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading
                    )
                }
                if (errorMsg.isNotEmpty()) {
                    Text(errorMsg, color = Color(0xFFFF4658), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    errorMsg = ""
                    if (phone.length != 8) {
                        errorMsg = "Numara +993 olmadan 8 haneli olmalıdır."
                        return@TextButton
                    }
                    val prefix = phone.take(2)
                    if (prefix !in listOf("61", "62", "63", "64", "65", "71")) {
                        errorMsg = "Geçersiz numara! (61, 62, 63, 64, 65, 71 ile başlamalı)"
                        return@TextButton
                    }
                    if (pass.length < 4) {
                        errorMsg = "Şifre en az 4 karakter olmalıdır."
                        return@TextButton
                    }
                    if (isRegister && pass != passConfirm) {
                        errorMsg = "Şifreler uyuşmuyor!"
                        return@TextButton
                    }

                    isLoading = true
                    val deviceId = RedeemManager.getDeviceId(context)

                    scope.launch {
                        try {
                            if (isRegister) {
                                val exists = UserManager.checkUserExists(phone)
                                if (exists) {
                                    errorMsg = "Bu numara zaten kayıtlı. Lütfen Giriş Yapın."
                                    isLoading = false
                                } else {
                                    val (success, msg) = UserManager.registerUser(phone, pass, deviceId)
                                    if (success) {
                                        onSuccess(phone)
                                    } else {
                                        errorMsg = msg
                                        isLoading = false
                                        Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                val (success, msg) = UserManager.loginUser(phone, pass, deviceId)
                                if (success) {
                                    onSuccess(phone)
                                } else {
                                    errorMsg = msg
                                    isLoading = false
                                    Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        } catch (e: Exception) {
                            errorMsg = "Bağlantı Hatası: ${e.message}"
                            isLoading = false
                            Toast.makeText(context.applicationContext, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ShadowRedNeon, strokeWidth = 2.dp)
                } else {
                    Text(if (isRegister) "Kayıt Ol" else "Giriş Yap", color = ShadowRedNeon, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Vazgeç", color = TextMuted) }
        }
    )
}
@Composable
internal fun SectionHeading(number: String, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 9.dp)) {
        Text(number, color = ShadowRedNeon, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Spacer(Modifier.width(9.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
internal fun PreferenceSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(subtitle, color = TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ShadowRedNeon,
                checkedBorderColor = ShadowRedDeep,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Color(0xFF30364D),
                uncheckedBorderColor = Color(0xFF333333)
            )
        )
    }
}

@Composable
internal fun StatusPill(text: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ShadowCardBg.copy(alpha = 0.82f)).border(1.dp, Color(0xFF2A0000), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(9.dp))
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun InfoPill(modifier: Modifier = Modifier, title: String, subtitle: String) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(ShadowCardBg).border(1.dp, Color(0xFF222222), RoundedCornerShape(12.dp)).padding(horizontal = 13.dp, vertical = 12.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
        Spacer(modifier = Modifier.height(3.dp))
        Text(subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
internal fun NeonButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    secondary: Boolean = false,
    leading: String? = null
) {
    AnimatedSurface(
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        brush = if (secondary) null else Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon, Color(0xFFFF5360))),
        color = if (secondary) ShadowCardBg else ShadowRedNeon,
        onClick = onClick,
        contentAlignment = Alignment.Center
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 11.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                Text(leading, color = if (secondary) ShadowRedNeon else Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(9.dp))
            }
            Text(text, color = if (secondary) ShadowRedNeon else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, letterSpacing = 1.sp)
        }
    }
}

@Composable
internal fun AnimatedSurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    color: Color = ShadowCardBg,
    brush: Brush? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f)
    )
    val clickModifier = if (onClick != null) {
        Modifier.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
    } else Modifier
    
    val borderModifier = if (brush == null && color == ShadowCardBg) Modifier.border(1.dp, Color(0xFF2A0000), shape) else Modifier

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .then(if (brush != null) Modifier.background(brush, shape) else Modifier.background(color, shape))
            .then(borderModifier)
            .then(clickModifier),
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
private fun NavGlyph(kind: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.1.dp.toPx()
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            "home" -> {
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.47f)
                    lineTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.47f)
                    moveTo(w * 0.22f, h * 0.42f)
                    lineTo(w * 0.22f, h * 0.88f)
                    lineTo(w * 0.78f, h * 0.88f)
                    lineTo(w * 0.78f, h * 0.42f)
                    moveTo(w * 0.43f, h * 0.88f)
                    lineTo(w * 0.43f, h * 0.62f)
                    lineTo(w * 0.57f, h * 0.62f)
                    lineTo(w * 0.57f, h * 0.88f)
                }
                drawPath(path, color, style = style)
            }
            "game" -> {
                drawRoundRect(
                    color,
                    topLeft = Offset(w * 0.08f, h * 0.30f),
                    size = Size(w * 0.84f, h * 0.44f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.2f, w * 0.2f),
                    style = style
                )
                drawLine(color, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.42f, h * 0.52f), stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.33f, h * 0.43f), Offset(w * 0.33f, h * 0.61f), stroke, cap = StrokeCap.Round)
                drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.66f, h * 0.47f))
                drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.76f, h * 0.57f))
            }
            else -> {
                drawCircle(color, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.29f), style = style)
                drawArc(color, 180f, 180f, false, Offset(w * 0.19f, h * 0.48f), Size(w * 0.62f, h * 0.48f), style = style)
            }
        }
    }
}

@Composable
fun SufferShadowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = ShadowRedNeon,
            secondary = ShadowRedNeon,
            background = ShadowBgDark,
            surface = ShadowCardBg,
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

object GamePrefs {
    const val BLOCK_BACKGROUND = "gm_block_bg"
    const val PRIORITIZE_GAME = "gm_priority"
    const val SUGGEST_BACKUP = "gm_backup"
    const val AUTO_FAILOVER = "gm_auto_failover"
    const val AB_TARGET = "gm_ab_target"
}

private data class GamePingSample(val timeMs: Long, val ms: Int)
private data class GameProbe(val avg: Int, val min: Int, val jitter: Int, val lossPct: Int)
private data class GameRanked(val server: Server, val result: GameProbe, val load: Int?)

private class GameToolsState(private val prefs: android.content.SharedPreferences) {
    val history = mutableStateListOf<GamePingSample>()
    var blockBackground by mutableStateOf(prefs.getBoolean(GamePrefs.BLOCK_BACKGROUND, false))
    var prioritizeGame by mutableStateOf(prefs.getBoolean(GamePrefs.PRIORITIZE_GAME, false))
    var suggestBackup by mutableStateOf(prefs.getBoolean(GamePrefs.SUGGEST_BACKUP, true))
    var autoFailover by mutableStateOf(prefs.getBoolean(GamePrefs.AUTO_FAILOVER, false))
    var abTarget by mutableStateOf(prefs.getString(GamePrefs.AB_TARGET, "") ?: "")
    var abBefore by mutableStateOf<GameProbe?>(null)
    var abAfter by mutableStateOf<GameProbe?>(null)
    var abRunning by mutableStateOf(false)
    var abError by mutableStateOf("")
    var rankRunning by mutableStateOf(false)
    var ranking by mutableStateOf<List<GameRanked>>(emptyList())
    var backup by mutableStateOf<GameRanked?>(null)
    var backupDismissedFor by mutableStateOf<String?>(null)

    fun setFlag(key: String, value: Boolean) {
        when (key) {
            GamePrefs.BLOCK_BACKGROUND -> blockBackground = value
            GamePrefs.PRIORITIZE_GAME -> prioritizeGame = value
            GamePrefs.SUGGEST_BACKUP -> suggestBackup = value
            GamePrefs.AUTO_FAILOVER -> autoFailover = value
        }
        prefs.edit().putBoolean(key, value).apply()
    }
}

private fun parseGameTarget(raw: String): Pair<String, Int>? = null
private fun probeServer(s: Server, count: Int = 5): GameProbe = GameProbe(0,0,0,0)
private fun probeSamples(count: Int, sample: () -> Int): GameProbe = GameProbe(0,0,0,0)
private fun serverLoad(s: Server): Int? = null
private fun httpFirstByteMs(host: String, port: Int, viaTunnel: Boolean): Int = -1
private fun isStableServer(r: GameProbe): Boolean = false
private fun gameScore(r: GameProbe, load: Int?): Double = 0.0
private suspend fun rankServers(list: List<Server>): List<GameRanked> = emptyList()

@Composable
private fun GameBackupDialog(
    lang: String,
    ranked: GameRanked,
    failedName: String,
    auto: Boolean,
    onSwitch: () -> Unit,
    onDismiss: () -> Unit
) {}

@Composable
internal fun GameCard(content: @Composable ColumnScope.() -> Unit) {
    AnimatedSurface(Modifier.fillMaxWidth(), color = ShadowCardBg, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun GameToolsTab(
    lang: String,
    state: GameToolsState,
    current: Server?,
    allServers: List<Server>,
    scope: CoroutineScope,
    onUseServer: (Server) -> Unit,
    input: String,
    message: String,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onInput: (String) -> Unit,
    onPaste: () -> Unit,
    onAdd: () -> Unit,
    onLang: (String) -> Unit,
    onSound: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit,
    onClearMeasurements: () -> Unit,
    prefs: android.content.SharedPreferences,
    feedback: (FeedbackType) -> Unit,
    onOpenVip: () -> Unit,
    vipDaysLeft: Int
) {
    val tm = lang == "tm"
    var showBoosterScreen by remember { mutableStateOf(false) }

    if (showBoosterScreen) {
        GameBoosterScreen(
            lang = lang,
            prefs = prefs,
            feedback = feedback,
            onClose = { showBoosterScreen = false }
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1A0505), ShadowBgDark, Color.Black))
            )
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(
                    text = if (tm) "OÝUN MERKEZI" else "OYUN MERKEZİ",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    style = TextStyle(shadow = Shadow(ShadowRedNeon, blurRadius = 15f))
                )
                Text(
                    text = if (tm) "Premium aýratynlyklar we kod ulanmak" else "Premium özellikler ve kod kullanımı",
                    color = ShadowRedNeon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (lang == "tr") ShadowRedNeon else ShadowCardBg)
                        .border(1.dp, if (lang == "tr") Color.White.copy(alpha=0.5f) else Color(0xFF333333), RoundedCornerShape(8.dp))
                        .clickable { onLang("tr") },
                    contentAlignment = Alignment.Center
                ) {
                    Text("TR", color = if(lang == "tr") Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (lang == "tm") ShadowRedNeon else ShadowCardBg)
                        .border(1.dp, if (lang == "tm") Color.White.copy(alpha=0.5f) else Color(0xFF333333), RoundedCornerShape(8.dp))
                        .clickable { onLang("tm") },
                    contentAlignment = Alignment.Center
                ) {
                    Text("TM", color = if(lang == "tm") Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        Spacer(Modifier.height(30.dp))

        if (vipDaysLeft > 0) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF2A0000), Color(0xFF110000))))
                    .border(1.5.dp, AccentGreen, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💎", fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = (if (tm) "VIP Galan Wagt" else "VIP Kalan Süre") + ": $vipDaysLeft " + (if (tm) "Gün" else "Gün"), 
                        color = AccentGreen, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 0.5.sp
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ShadowCardBg)
                    .border(1.dp, ShadowRedDeep, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚠️", fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (tm) "Işjeň VIP ýok" else "Aktif VIP Bulunmuyor", 
                        color = ShadowRedNeon, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(ShadowRedDeep, ShadowRedNeon, Color(0xFFFF5360))))
                .border(1.5.dp, Color(0x88FF7A86), RoundedCornerShape(16.dp))
                .clickable { feedback(FeedbackType.TAP); showBoosterScreen = true },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎮", fontSize = 22.sp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (tm) "GAME BOOSTER PANELINI AÇ" else "GAME BOOSTER PANELİNİ AÇ",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(Modifier.height(30.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1A0505), ShadowCardBg)))
                .border(1.dp, ShadowRedDeep, RoundedCornerShape(20.dp))
                .clickable { feedback(FeedbackType.TAP); onOpenVip() }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF2A0000))
                        .border(1.dp, ShadowRedNeon.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🎟️", fontSize = 40.sp)
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = if (tm) "Premium açmak üçin Redeem koduny giriziň" else "Premium açmak için Redeem kodunu girin",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(20.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0A0A))
                        .border(1.5.dp, ShadowRedNeon, RoundedCornerShape(12.dp))
                        .clickable { feedback(FeedbackType.TAP); onOpenVip() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🎟️", fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (tm) "KODY ULAN" else "KODU KULLAN", 
                            color = ShadowRedNeon, 
                            fontWeight = FontWeight.Black, 
                            fontSize = 15.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))
    }
}

// =========================================================================
// BURADAN AŞAĞISI EKSİK OLAN SINIFLARIN ÇÖZÜMÜDÜR (UserManager ve RedeemManager)
// =========================================================================

object UserManager {
    private const val SUPABASE_URL = "http://46.8.225.27:8080"
    private const val SUPABASE_ANON_KEY = "sb_publishable_U8scDtQmhf830Pb5r65jxw_paP_dRRa"
    private const val VPS_AUTH_TOKEN = "suffer_shadow_gizli_anahtar_123"

    fun hashPassword(password: String): String {
        val bytes = password.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }

    suspend fun checkUserExists(phoneId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId&select=id")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)
                return@withContext jsonArray.length() > 0
            } else {
                return@withContext false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }
    
    suspend fun registerUser(phoneId: String, password: String, deviceId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val hashedPass = hashPassword(password)
            val json = JSONObject().apply {
                put("phone_id", phoneId)
                put("password", hashedPass)
                put("device_id", deviceId)
                put("status", "active")
            }

            val url = URL("$SUPABASE_URL/rest/v1/users")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)
            conn.setRequestProperty("Prefer", "return=minimal")

            val os = OutputStreamWriter(conn.outputStream)
            os.write(json.toString())
            os.flush()
            os.close()

            if (conn.responseCode in 200..299) {
                return@withContext Pair(true, "Kayıt başarılı")
            } else {
                val errorBody = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Bilinmeyen Hata"
                return@withContext Pair(false, "Kayıt başarısız: $errorBody")
            }
        } catch (e: Exception) {
            return@withContext Pair(false, "Hata: ${e.message}")
        }
    }

    suspend fun loginUser(phoneId: String, password: String, deviceId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val hashedPass = hashPassword(password)
            val url = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId&password=eq.$hashedPass&select=*")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)

                if (jsonArray.length() == 0) {
                    return@withContext Pair(false, "Numara veya şifre hatalı!")
                }

                val user = jsonArray.getJSONObject(0)
                val status = user.optString("status", "active")
                val currentDeviceId = user.optString("device_id", "")

                if (status == "suspended") {
                    return@withContext Pair(false, "Hesabınız askıya alınmış.")
                }

                if (currentDeviceId.isNotEmpty() && currentDeviceId != deviceId) {
                    val updateUrl = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId")
                    val updateConn = updateUrl.openConnection() as HttpURLConnection
                    updateConn.requestMethod = "PATCH"
                    updateConn.doOutput = true
                    updateConn.connectTimeout = 5000
                    updateConn.readTimeout = 5000
                    updateConn.setRequestProperty("Content-Type", "application/json")
                    updateConn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
                    updateConn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)
                    
                    val updateJson = JSONObject().put("device_id", deviceId)
                    val os = OutputStreamWriter(updateConn.outputStream)
                    os.write(updateJson.toString())
                    os.flush()
                    os.close()
                    
                    return@withContext Pair(true, "Giriş başarılı. (Eski cihazın bağlantısı kesildi)")
                }
                
                return@withContext Pair(true, "Giriş başarılı")
            } else {
                val errorBody = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Bilinmeyen Hata"
                return@withContext Pair(false, "Giriş başarısız: $errorBody")
            }
        } catch (e: Exception) {
            return@withContext Pair(false, "Hata: ${e.message}")
        }
    }
}

object RedeemManager {
    private const val SUPABASE_URL = "http://46.8.225.27:8080"
    private const val SUPABASE_ANON_KEY = "sb_publishable_U8scDtQmhf830Pb5r65jxw_paP_dRRa"
    private const val VPS_AUTH_TOKEN = "suffer_shadow_gizli_anahtar_123"
    
    private const val PREF_NAME = "suffer"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_VIP_END = "vip_end_date"
    private const val KEY_IS_VIP = "is_vip"

    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id == null) {
            id = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    suspend fun checkVip(context: Context, phoneId: String): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
        if (phoneId.isEmpty()) return@withContext Pair(false, null)
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        
        try {
            val url = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId&select=vip_end_date")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)

            if (conn.responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)
                if (jsonArray.length() > 0) {
                    val obj = jsonArray.getJSONObject(0)
                    val endDateStr = obj.optString("vip_end_date", "")
                    
                    if (endDateStr.isNotEmpty() && endDateStr != "null") {
                        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                        sdf.timeZone = TimeZone.getTimeZone("UTC")
                        val endDate = try { sdf.parse(endDateStr.replace("Z", "").substringBefore(".")) } catch (ex: Exception) { null }
                        
                        if (endDate != null && Date().before(endDate)) {
                            prefs.edit().putBoolean(KEY_IS_VIP, true).putString(KEY_VIP_END, endDateStr).apply()
                            return@withContext Pair(true, endDateStr)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            val cachedIsVip = prefs.getBoolean(KEY_IS_VIP, false)
            val cachedEnd = prefs.getString(KEY_VIP_END, null)
            if (cachedIsVip && cachedEnd != null) {
                return@withContext Pair(true, cachedEnd)
            }
        }
        prefs.edit().putBoolean(KEY_IS_VIP, false).apply()
        return@withContext Pair(false, null)
    }

    suspend fun redeemCode(context: Context, code: String, phoneId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanCode = code.trim().toUpperCase()
        
        try {
            val digest = MessageDigest.getInstance("SHA-256").digest(cleanCode.toByteArray())
            val codeHash = digest.fold("") { str, it -> str + "%02x".format(it) }

            val url = URL("$SUPABASE_URL/rest/v1/redeem_codes?code_hash=eq.$codeHash&select=*")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)

            if (conn.responseCode !in 200..299) return@withContext Pair(false, "Sunucu Hatası: ${conn.responseCode}")

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(response)
            
            if (jsonArray.length() == 0) return@withContext Pair(false, "Geçersiz kod.")
            
            val codeData = jsonArray.getJSONObject(0)
            if (codeData.optBoolean("is_used", false)) return@withContext Pair(false, "Bu kod daha önce kullanılmış.")
            
            val id = codeData.getString("id")
            val updateUrl = URL("$SUPABASE_URL/rest/v1/redeem_codes?id=eq.$id")
            val updateConn = updateUrl.openConnection() as HttpURLConnection
            updateConn.requestMethod = "PATCH"
            updateConn.doOutput = true
            updateConn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            updateConn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)
            updateConn.setRequestProperty("Content-Type", "application/json")
            
            val os = OutputStreamWriter(updateConn.outputStream)
            os.write(JSONObject().put("is_used", true).toString())
            os.flush()
            os.close()

            if (updateConn.responseCode !in 200..299) {
                 return@withContext Pair(false, "Kod kullanılamadı, lütfen tekrar deneyin.")
            }
            
            val days = codeData.optInt("duration_days", 30)
            val endDateMs = System.currentTimeMillis() + (days * 24L * 60L * 60L * 1000L)
            
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val endDateStr = sdf.format(Date(endDateMs))

            val vipUpdateUrl = URL("$SUPABASE_URL/rest/v1/users?phone_id=eq.$phoneId")
            val vipConn = vipUpdateUrl.openConnection() as HttpURLConnection
            vipConn.requestMethod = "PATCH"
            vipConn.doOutput = true
            vipConn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            vipConn.setRequestProperty("X-VPS-Auth", VPS_AUTH_TOKEN)
            vipConn.setRequestProperty("Content-Type", "application/json")
            
            val vipJson = JSONObject().put("vip_end_date", endDateStr)
            val vos = OutputStreamWriter(vipConn.outputStream)
            vos.write(vipJson.toString())
            vos.flush()
            vos.close()
                
            return@withContext Pair(true, "$days Günlük VIP Başarıyla Aktif Edildi!")
            
        } catch (e: Exception) {
            return@withContext Pair(false, "Bağlantı hatası: ${e.message}")
        }
    }
}
