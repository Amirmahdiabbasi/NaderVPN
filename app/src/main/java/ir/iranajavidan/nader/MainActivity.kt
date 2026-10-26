package ir.iranajavidan.nader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.vpn.NaderVpnService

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
    private var statusText = mutableStateOf("برای اتصال لمس کنید")
    private var configName = mutableStateOf("هیچ کانفیگی وارد نشده")

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) connect()
        else statusText.value = "مجوز VPN صادر نشد"
    }

    private val configPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importConfig(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ConfigStore(this)
        configName.value = store.name()

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    MainScreen(
                        isConnected = isConnected.value,
                        statusText = statusText.value,
                        configName = configName.value,
                        onToggleConnection = {
                            if (isConnected.value) disconnect() else requestConnect()
                        },
                        onPickConfig = {
                            configPicker.launch(arrayOf("*/*", "text/plain", "application/json"))
                        },
                        onOpenChannel = {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iranajavidan")))
                        }
                    )
                }
            }
        }
    }

    private fun requestConnect() {
        if (store.config().isNullOrBlank()) {
            statusText.value = "ابتدا یک کانفیگ وارد کنید"
            return
        }
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else connect()
    }

    private fun connect() {
        if (store.config().isNullOrBlank()) {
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
        statusText.value = "متصل"
    }

    private fun disconnect() {
        statusText.value = "در حال قطع..."
        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_DISCONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startService(intent) else startService(intent)
        isConnected.value = false
        statusText.value = "برای اتصال لمس کنید"
    }

    private fun importConfig(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader().use { it?.readText() }
            if (text.isNullOrBlank()) {
                statusText.value = "فایل خالی است"
                return
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "کانفیگ"
            store.save(name, text)
            configName.value = name
            statusText.value = "کانفیگ وارد شد"
        } catch (_: Exception) {
            statusText.value = "خواندن فایل ناموفق بود"
        }
    }
}

@Composable
fun MainScreen(
    isConnected: Boolean,
    statusText: String,
    configName: String,
    onToggleConnection: () -> Unit,
    onPickConfig: () -> Unit,
    onOpenChannel: () -> Unit
) {
    val bgColor = Color(0xFF0F0F13)
    val cardBg = Color(0xFF1E1E24)
    val accentTeal = Color(0xFF03DAC6)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            
            Text(
                text = "نادِر",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = "برای آزادی",
                fontSize = 16.sp,
                color = Color(0xFFFFBCC0),
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(40.dp))

            // دکمه دایره‌ای مرکزی
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(200.dp)
                    .clip(CircleShape)
                    .border(2.dp, if (isConnected) accentTeal else Color.Gray, CircleShape)
                    .background(if (isConnected) accentTeal.copy(alpha = 0.1f) else Color.Transparent)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Lock,
                        contentDescription = "Lock",
                        tint = if (isConnected) accentTeal else Color.Gray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusText,
                        color = if (isConnected) accentTeal else Color.LightGray,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onToggleConnection,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConnected) Color(0xFFCF6679) else accentTeal
                )
            ) {
                Text(
                    text = if (isConnected) "قطع اتصال" else "اتصال",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            // کارت‌های آمار
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard(title = "دانلود", value = "0 B", color = accentTeal, modifier = Modifier.weight(1f))
                StatCard(title = "آپلود", value = "0 B", color = Color(0xFF9C27B0), modifier = Modifier.weight(1f))
                StatCard(title = "سرعت", value = "0 B/s", color = Color(0xFFFFD700), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // نمایش کانفیگ فعلی
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBg),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("کانفیگ فعلی:", color = Color.LightGray, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(configName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // دکمه‌های ورود کانفیگ و کانال
            OutlinedButton(
                onClick = onPickConfig,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text("ورود کانفیگ / لینک ساب")
            }

            Spacer(modifier = Modifier.height(10.dp))
            
            TextButton(onClick = onOpenChannel) {
                Text("ورود به کانال ایران جاویدان", color = Color(0xFF64B5F6))
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Text("نسخه جامع و آزاد - حماسی نادر", fontSize = 11.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun StatCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(80.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 12.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}
