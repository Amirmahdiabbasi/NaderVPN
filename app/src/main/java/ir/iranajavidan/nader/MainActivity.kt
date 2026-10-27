package ir.iranajavidan.nader

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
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
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import ir.iranajavidan.nader.data.ConfigManager
import ir.iranajavidan.nader.data.SettingsStore
import ir.iranajavidan.nader.data.VpnConfig
import ir.iranajavidan.nader.utils.ConfigParser
import ir.iranajavidan.nader.vpn.NaderVpnService
import ir.iranajavidan.nader.vpn.XrayCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class Screen { Main, List, Settings, AppList }

class MainActivity : ComponentActivity() {
    private lateinit var configManager: ConfigManager
    private lateinit var settingsStore: SettingsStore
    
    private var currentScreen = mutableStateOf(Screen.Main)
    private var configs = mutableStateOf<List<VpnConfig>>(emptyList())
    private var selectedConfig = mutableStateOf<VpnConfig?>(null)
    
    private var isConnected = mutableStateOf(false)
    private var isConnecting = mutableStateOf(false)
    private var statusText = mutableStateOf("برای اتصال لمس کنید")
    
    private var downloadSpeed = mutableStateOf("0.0")
    private var uploadSpeed = mutableStateOf("0.0")

    private var lastDownlink = 0L
    private var lastUplink = 0L
    private var lastTime = 0L
    private var showSubDialog = mutableStateOf(false)
    private var installedApps = mutableStateOf<List<Pair<String, String>>>(emptyList())

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) connect() else { isConnecting.value = false; statusText.value = "مجوز VPN صادر نشد" }
    }

    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) processNewConfig(result.contents)
    }

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                NaderVpnService.ACTION_STATS -> {
                    val statsJson = intent.getStringExtra("data") ?: return
                    try {
                        val json = JSONObject(statsJson)
                        val currentDown = json.optLong("downlinkTotal", 0L)
                        val currentUp = json.optLong("uplinkTotal", 0L)
                        val currentTime = System.currentTimeMillis()
                        if (lastTime > 0) {
                            val timeDiff = (currentTime - lastTime) / 1000.0
                            if (timeDiff > 0) {
                                downloadSpeed.value = formatSpeed((currentDown - lastDownlink) / timeDiff)
                                uploadSpeed.value = formatSpeed((currentUp - lastUplink) / timeDiff)
                            }
                        }
                        lastDownlink = currentDown; lastUplink = currentUp; lastTime = currentTime
                    } catch (e: Exception) {}
                }
                NaderVpnService.ACTION_STATE -> {
                    val state = intent.getStringExtra("state")
                    if (state == "CONNECTED") { isConnected.value = true; isConnecting.value = false; statusText.value = "متصل" }
                    else if (state == "DISCONNECTED") { isConnected.value = false; isConnecting.value = false; statusText.value = "برای اتصال لمس کنید" }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configManager = ConfigManager(this)
        settingsStore = SettingsStore(this)
        XrayCore.init(this)
        loadConfigs()
        installedApps.value = loadInstalledApps(this)

        val filter = IntentFilter().apply { addAction(NaderVpnService.ACTION_STATS); addAction(NaderVpnService.ACTION_STATE) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(statsReceiver, filter, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(statsReceiver, filter)

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }, containerColor = Color(0xFF0A0A0E)) { padding ->
                        
                        if (showSubDialog.value) {
                            var subUrl by remember { mutableStateOf("") }
                            AlertDialog(
                                onDismissRequest = { showSubDialog.value = false },
                                title = { Text("لینک ساب (Subscription)", color = Color.White) },
                                text = { OutlinedTextField(value = subUrl, onValueChange = { subUrl = it }, label = { Text("https://...") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)) },
                                confirmButton = {
                                    TextButton(onClick = {
                                        showSubDialog.value = false
                                        scope.launch {
                                            val success = fetchSubscription(subUrl)
                                            if (success) snackbarHostState.showSnackbar("کانفیگ‌ها اضافه شدند") else snackbarHostState.showSnackbar("خطا در دریافت لینک")
                                        }
                                    }) { Text("دریافت", color = Color(0xFF00E5FF)) }
                                },
                                containerColor = Color(0xFF1E1E26)
                            )
                        }

                        when (currentScreen.value) {
                            Screen.Main -> {
                                MainScreen(
                                    modifier = Modifier.padding(padding),
                                    isConnected = isConnected.value,
                                    isConnecting = isConnecting.value,
                                    statusText = statusText.value,
                                    configName = selectedConfig.value?.name ?: "هیچ کانفیگی انتخاب نشده",
                                    downloadSpeed = downloadSpeed.value,
                                    uploadSpeed = uploadSpeed.value,
                                    onToggleConnection = { if (isConnected.value) disconnect() else requestConnect() },
                                    onOpenList = { currentScreen.value = Screen.List },
                                    onOpenSettings = { currentScreen.value = Screen.Settings },
                                    onOpenChannel = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iranajavidan"))) }
                                )
                            }
                            Screen.List -> {
                                ConfigListScreen(
                                    configs = configs.value,
                                    onConfigSelect = { config ->
                                        selectedConfig.value = config
                                        currentScreen.value = Screen.Main
                                        scope.launch { snackbarHostState.showSnackbar("کانفیگ ${config.name} انتخاب شد") }
                                    },
                                    onConfigDelete = { config -> configManager.deleteConfig(config.id); loadConfigs() },
                                    onPingTest = { config -> scope.launch { val ping = XrayCore.measurePing(config.jsonConfig); configManager.updatePing(config.id, ping); loadConfigs() } },
                                    onConfigExport = { config -> 
                                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Config", config.jsonConfig))
                                        scope.launch { snackbarHostState.showSnackbar("کانفیگ در کلیپ‌بورد کپی شد") }
                                    },
                                    onBack = { currentScreen.value = Screen.Main },
                                    onAddFromClipboard = {
                                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = clipboard.primaryClip
                                        if (clip != null && clip.itemCount > 0) processNewConfig(clip.getItemAt(0).text.toString().trim())
                                    },
                                    onAddFromSubscription = { showSubDialog.value = true },
                                    onAddFromQR = {
                                        val options = ScanOptions().apply {
                                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                            setPrompt("کد QR را در کادر قرار دهید")
                                            setBeepEnabled(false)
                                            setOrientationLocked(false)
                                        }
                                        qrScannerLauncher.launch(options)
                                    }
                                )
                            }
                            
                            Screen.AppList -> {
                                AppListScreen(
                                    apps = installedApps.value,
                                    selectedApps = settingsStore.bypassAppsList,
                                    onAppToggle = { pkg ->
                                        val newSet = settingsStore.bypassAppsList.toMutableSet()
                                        if (newSet.contains(pkg)) newSet.remove(pkg) else newSet.add(pkg)
                                        settingsStore.bypassAppsList = newSet
                                        settingsStore.save()
                                    },
                                    onBack = { currentScreen.value = Screen.Settings }
                                )
                            }
Screen.Settings -> {
                                SettingsScreen(
                                    settings = settingsStore,
                                    onBack = { currentScreen.value = Screen.Main },
                                    onSave = { settingsStore.save(); currentScreen.value = Screen.Main; scope.launch { snackbarHostState.showSnackbar("تنظیمات ذخیره شد") } },
                                    onOpenAppList = { currentScreen.value = Screen.AppList }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun processNewConfig(rawText: String) {
        val json = ConfigParser.parseLinkToJson(rawText)
        if (json != null) {
            val protocol = if (rawText.startsWith("vless")) "VLESS" else if (rawText.startsWith("vmess")) "VMess" else "Custom"
            val name = "کانفیگ " + (configs.value.size + 1)
            val newConfig = VpnConfig(UUID.randomUUID().toString(), name, protocol, "آدرس سرور", -1L, json)
            configManager.saveConfig(newConfig)
            loadConfigs()
        installedApps.value = loadInstalledApps(this)
        }
    }

    private suspend fun fetchSubscription(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            val response = connection.inputStream.bufferedReader().readText()
            val decoded = android.util.Base64.decode(response, android.util.Base64.DEFAULT).toString(Charsets.UTF_8)
            val newConfigs = mutableListOf<VpnConfig>()
            decoded.lines().forEach { line ->
                if (line.trim().isNotEmpty()) {
                    val json = ConfigParser.parseLinkToJson(line.trim())
                    if (json != null) {
                        val protocol = if (line.startsWith("vless")) "VLESS" else "VMess"
                        newConfigs.add(VpnConfig(UUID.randomUUID().toString(), "ساب", protocol, "آدرس سرور", -1L, json))
                    }
                }
            }
            if (newConfigs.isNotEmpty()) {
                configManager.saveMultipleConfigs(newConfigs)
                withContext(Dispatchers.Main) { loadConfigs() }
                true
            } else false
        } catch (e: Exception) { false }
    }

    private fun loadConfigs() {
        configs.value = configManager.getAllConfigs()
        if (selectedConfig.value == null && configs.value.isNotEmpty()) selectedConfig.value = configs.value.first()
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        return when {
            bytesPerSec > 1024 * 1024 -> String.format(Locale.US, "%.2f", bytesPerSec / (1024 * 1024))
            bytesPerSec > 1024 -> String.format(Locale.US, "%.2f", bytesPerSec / 1024)
            else -> String.format(Locale.US, "%.0f", bytesPerSec)
        }
    }

    private fun requestConnect() {
        if (selectedConfig.value == null) { statusText.value = "ابتدا یک کانفیگ انتخاب کنید"; return }
        isConnecting.value = true
        statusText.value = "در حال اتصال..."
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else connect()
    }

    private fun connect() {
        statusText.value = "در حال اتصال..."
        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_CONNECT
            putExtra(NaderVpnService.EXTRA_CONFIG, selectedConfig.value?.jsonConfig ?: "{}")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun disconnect() {
        statusText.value = "در حال قطع..."
        val intent = Intent(this, NaderVpnService::class.java).apply { action = NaderVpnService.ACTION_DISCONNECT }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startService(intent) else startService(intent)
        downloadSpeed.value = "0.0"; uploadSpeed.value = "0.0"
        lastDownlink = 0L; lastUplink = 0L; lastTime = 0L
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(statsReceiver) } catch (e: Exception) {}
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier, isConnected: Boolean, isConnecting: Boolean, statusText: String,
    configName: String, downloadSpeed: String, uploadSpeed: String,
    onToggleConnection: () -> Unit, onOpenList: () -> Unit, onOpenSettings: () -> Unit, onOpenChannel: () -> Unit
) {
    val accentTeal = Color(0xFF00E5FF)
    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(1f, if (isConnecting) 1.1f else 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse))

    Box(modifier = modifier.fillMaxSize()) {
        Image(painter = painterResource(id = R.drawable.bg_image), contentDescription = "Background", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f))) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(30.dp))
                Text("نادِر", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("برای آزادی", fontSize = 15.sp, color = Color(0xFFFFBCC0), fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
                Spacer(modifier = Modifier.height(40.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp).scale(scale)) {
                    if (isConnecting || isConnected) Box(modifier = Modifier.size(200.dp).clip(CircleShape).background(Brush.radialGradient(colors = listOf(accentTeal.copy(alpha = 0.3f), Color.Transparent))))
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp).clip(CircleShape).background(Color(0xFF1C1C24)).border(3.dp, Brush.linearGradient(colors = if (isConnected) listOf(accentTeal, Color(0xFF00B4D8)) else listOf(Color(0xFF333333), Color(0xFF555555))), CircleShape)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painter = painterResource(id = R.drawable.logo_image), contentDescription = "Logo", modifier = Modifier.size(60.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(statusText, color = if (isConnected) accentTeal else Color.LightGray, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(30.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onToggleConnection, modifier = Modifier.weight(1f).height(55.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = if (isConnected) Color(0xFFCF6679) else accentTeal)) {
                        Text(if (isConnecting) "صبر..." else if (isConnected) "قطع" else "اتصال", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                    OutlinedButton(onClick = onOpenList, modifier = Modifier.height(55.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color.DarkGray)) { Text("لیست", fontSize = 14.sp) }
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.height(55.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color.DarkGray)) { Text("⚙️", fontSize = 16.sp) }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("دانلود", downloadSpeed, "MB/s", accentTeal, Modifier.weight(1f))
                    StatCard("آپلود", uploadSpeed, "MB/s", Color(0xFFE040FB), Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(20.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xE61E1E26)), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("کانفیگ:", color = Color.Gray, fontSize = 13.sp); Spacer(modifier = Modifier.width(8.dp))
                        Text(configName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenChannel) { Text("ورود به کانال ایران جاویدان", color = Color(0xFF64B5F6), fontSize = 13.sp) }
                Text("نسخه جامع و آزاد - حماسی نادر", fontSize = 10.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(15.dp))
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, unit: String, color: Color, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xE61E1E26)), shape = RoundedCornerShape(16.dp), modifier = modifier.height(85.dp)) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 11.sp, color = Color.Gray); Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color); Spacer(modifier = Modifier.width(2.dp))
                Text(unit, fontSize = 10.sp, color = color, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

fun loadInstalledApps(context: Context): List<Pair<String, String>> {
    val pm = context.packageManager
    val apps = pm.getInstalledPackages(0)
    return apps.map { it.packageName to (pm.getApplicationLabel(it.applicationInfo).toString()) }
        .sortedBy { it.second.lowercase() }
}
