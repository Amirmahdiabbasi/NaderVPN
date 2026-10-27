package ir.iranajavidan.nader

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.utils.ConfigParser
import ir.iranajavidan.nader.vpn.NaderVpnService
import libv2ray.Libv2ray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

class ConfigStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("vpn_config_prefs", Context.MODE_PRIVATE)
    fun name(): String = prefs.getString("config_name", "هیچ کانفیگی وارد نشده") ?: "هیچ کانفیگی وارد نشده"
    fun config(): String? = prefs.getString("config_text", null)
    fun save(name: String, text: String) {
        prefs.edit().putString("config_name", name).putString("config_text", text).apply()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var store: ConfigStore
    private var isConnected = mutableStateOf(false)
    private var isConnecting = mutableStateOf(false)
    private var statusText = mutableStateOf("برای اتصال لمس کنید")
    private var configName = mutableStateOf("هیچ کانفیگی وارد نشده")
    
    // متغیرهای آمار
    private var downloadSpeed = mutableStateOf("0.0")
    private var uploadSpeed = mutableStateOf("0.0")
    private var pingValue = mutableStateOf("0")

    private var lastDownlink = 0L
    private var lastUplink = 0L
    private var lastTime = 0L

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) connect()
        else {
            isConnecting.value = false
            statusText.value = "مجوز VPN صادر نشد"
        }
    }

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NaderVpnService.ACTION_STATS) {
                val statsJson = intent.getStringExtra("data") ?: return
                try {
                    val json = JSONObject(statsJson)
                    val currentDown = json.optLong("downlinkTotal", 0L)
                    val currentUp = json.optLong("uplinkTotal", 0L)
                    val currentTime = System.currentTimeMillis()

                    if (lastTime > 0) {
                        val timeDiff = (currentTime - lastTime) / 1000.0
                        if (timeDiff > 0) {
                            val downDiff = currentDown - lastDownlink
                            val upDiff = currentUp - lastUplink
                            
                            val downSpeed = downDiff / timeDiff
                            val upSpeed = upDiff / timeDiff
                            
                            downloadSpeed.value = formatSpeed(downSpeed)
                            uploadSpeed.value = formatSpeed(upSpeed)
                        }
                    }
                    lastDownlink = currentDown
                    lastUplink = currentUp
                    lastTime = currentTime
                } catch (e: Exception) {}
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ConfigStore(this)
        configName.value = store.name()

        // ثبت شنونده آمار
        val filter = IntentFilter(NaderVpnService.ACTION_STATS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(statsReceiver, filter)
        }

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = Color(0xFF0A0A0E)
                    ) { paddingValues ->
                        MainScreen(
                            modifier = Modifier.padding(paddingValues),
                            isConnected = isConnected.value,
                            isConnecting = isConnecting.value,
                            statusText = statusText.value,
                            configName = configName.value,
                            downloadSpeed = downloadSpeed.value,
                            uploadSpeed = uploadSpeed.value,
                            pingValue = pingValue.value,
                            onToggleConnection = {
                                if (isConnected.value) disconnect() else requestConnect()
                            },
                            onPasteConfig = {
                                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = clipboard.primaryClip
                                if (clip != null && clip.itemCount > 0) {
                                    val rawText = clip.getItemAt(0).text.toString().trim()
                                    if (rawText.isNotBlank()) {
                                        val jsonConfig = ConfigParser.parseLinkToJson(rawText)
                                        if (jsonConfig != null) {
                                            store.save("کانفیگ کلیپ‌بورد", jsonConfig)
                                            configName.value = "کانفیگ کلیپ‌بورد"
                                            scope.launch { snackbarHostState.showSnackbar("کانفیگ با موفقیت پردازش شد") }
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar("فرمت لینک نامعتبر است!") }
                                        }
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("کلیپ‌بورد خالی است") }
                                    }
                                }
                            },
                            onTestPing = {
                                val config = store.config()
                                if (config != null) {
                                    scope.launch {
                                        pingValue.value = "..."
                                        val ping = testPing(config)
                                        pingValue.value = if (ping > 0) ping.toString() else "خطا"
                                    }
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("ابتدا یک کانفیگ وارد کنید") }
                                }
                            },
                            onOpenChannel = {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iranajavidan")))
                            }
                        )
                    }
                }
            }
        }
    }

    private suspend fun testPing(configJson: String): Long {
        return withContext(Dispatchers.IO) {
            try {
                Libv2ray.measureOutboundDelay(configJson, "https://www.google.com")
            } catch (e: Exception) {
                -1L
            }
        }
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        return when {
            bytesPerSec > 1024 * 1024 -> String.format(Locale.US, "%.2f", bytesPerSec / (1024 * 1024))
            bytesPerSec > 1024 -> String.format(Locale.US, "%.2f", bytesPerSec / 1024)
            else -> String.format(Locale.US, "%.0f", bytesPerSec)
        }
    }

    private fun getSpeedUnit(bytesPerSec: Double): String {
        return when {
            bytesPerSec > 1024 * 1024 -> "MB/s"
            bytesPerSec > 1024 -> "KB/s"
            else -> "B/s"
        }
    }

    private fun requestConnect() {
        if (store.config().isNullOrBlank()) {
            statusText.value = "ابتدا یک کانفیگ وارد کنید"
            return
        }
        isConnecting.value = true
        statusText.value = "در حال اتصال..."

        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else connect()
    }

    private fun connect() {
        if (store.config().isNullOrBlank()) {
            isConnecting.value = false
            statusText.value = "ابتدا یک کانفیگ وارد کنید"
            return
        }
        statusText.value = "در حال اتصال..."
        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_CONNECT
            putExtra(NaderVpnService.EXTRA_CONFIG, store.config())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)

        isConnected.value = true
        isConnecting.value = false
        statusText.value = "متصل"
    }

    private fun disconnect() {
        statusText.value = "در حال قطع..."
        isConnected.value = false
        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_DISCONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startService(intent) else startService(intent)
        statusText.value = "برای اتصال لمس کنید"
        downloadSpeed.value = "0.0"
        uploadSpeed.value = "0.0"
        lastDownlink = 0L
        lastUplink = 0L
        lastTime = 0L
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(statsReceiver)
        } catch (e: Exception) {}
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    isConnected: Boolean,
    isConnecting: Boolean,
    statusText: String,
    configName: String,
    downloadSpeed: String,
    uploadSpeed: String,
    pingValue: String,
    onToggleConnection: () -> Unit,
    onPasteConfig: () -> Unit,
    onTestPing: () -> Unit,
    onOpenChannel: () -> Unit
) {
    val bgColorStart = Color(0xFF14141A)
    val bgColorEnd = Color(0xFF0A0A0E)
    val cardBg = Color(0xFF1E1E26)
    val accentTeal = Color(0xFF00E5FF)

    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isConnecting) 1.1f else 1f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse)
    )

    Box(modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bgColorStart, bgColorEnd)))) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(30.dp))
            Text(text = "نادِر", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(text = "برای آزادی", fontSize = 15.sp, color = Color(0xFFFFBCC0), fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
            Spacer(modifier = Modifier.height(40.dp))

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp).scale(scale)) {
                if (isConnecting || isConnected) {
                    Box(modifier = Modifier.size(200.dp).clip(CircleShape).background(Brush.radialGradient(colors = listOf(accentTeal.copy(alpha = 0.3f), Color.Transparent))))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(150.dp).clip(CircleShape).background(Color(0xFF1C1C24))
                        .border(3.dp, Brush.linearGradient(colors = if (isConnected) listOf(accentTeal, Color(0xFF00B4D8)) else listOf(Color(0xFF333333), Color(0xFF555555))), CircleShape)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = if (isConnected) "🔓" else "🔒", fontSize = 45.sp, modifier = Modifier.alpha(if (isConnecting) 0.5f else 1f))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = statusText, color = if (isConnected) accentTeal else Color.LightGray, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
            
            // دکمه‌ها
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onToggleConnection,
                    modifier = Modifier.weight(1f).height(55.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isConnected) Color(0xFFCF6679) else accentTeal)
                ) {
                    Text(text = if (isConnecting) "صبر..." else if (isConnected) "قطع" else "اتصال", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
                OutlinedButton(
                    onClick = onTestPing,
                    modifier = Modifier.height(55.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.DarkGray)
                ) {
                    Text("پینگ")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // کارت‌های آمار
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(title = "دانلود", value = downloadSpeed, unit = "MB/s", color = accentTeal, modifier = Modifier.weight(1f))
                StatCard(title = "آپلود", value = uploadSpeed, unit = "MB/s", color = Color(0xFFE040FB), modifier = Modifier.weight(1f))
                StatCard(title = "پینگ", value = pingValue, unit = "ms", color = Color(0xFFFFCA28), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(20.dp))
            Card(colors = CardDefaults.cardColors(containerColor = cardBg), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("کانفیگ:", color = Color.Gray, fontSize = 13.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = configName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(15.dp))
            Button(
                onClick = onPasteConfig,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A35))
            ) {
                Text("ورود کانفیگ از کلیپ‌بورد", color = Color.White, fontSize = 14.sp)
            }

            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenChannel) { Text("ورود به کانال ایران جاویدان", color = Color(0xFF64B5F6), fontSize = 13.sp) }
            Text("نسخه جامع و آزاد - حماسی نادر", fontSize = 10.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(15.dp))
        }
    }
}

@Composable
fun StatCard(title: String, value: String, unit: String, color: Color, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(16.dp), modifier = modifier.height(85.dp)) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 11.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
                Spacer(modifier = Modifier.width(2.dp))
                Text(unit, fontSize = 10.sp, color = color, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}
