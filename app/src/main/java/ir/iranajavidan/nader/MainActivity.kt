package ir.iranajavidan.nader

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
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
import kotlinx.coroutines.launch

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

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) connect()
        else {
            isConnecting.value = false
            statusText.value = "مجوز VPN صادر نشد"
        }
    }

    private val configPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importConfigFromUri(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ConfigStore(this)
        configName.value = store.name()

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
                            onToggleConnection = {
                                if (isConnected.value) disconnect() else requestConnect()
                            },
                            onPickConfig = {
                                configPicker.launch(arrayOf("*/*", "text/plain", "application/json"))
                            },
                            onPasteConfig = {
                                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = clipboard.primaryClip
                                if (clip != null && clip.itemCount > 0) {
                                    val rawText = clip.getItemAt(0).text.toString().trim()
                                    if (rawText.isNotBlank()) {
                                        // استفاده از پارسر
                                        val jsonConfig = ConfigParser.parseLinkToJson(rawText)
                                        if (jsonConfig != null) {
                                            store.save("لینک کلیپ‌بورد", jsonConfig)
                                            configName.value = "لینک کلیپ‌بورد"
                                            scope.launch { snackbarHostState.showSnackbar("کانفیگ با موفقیت پردازش شد") }
                                        } else {
                                            // اگر فرمت ناشناخته بود، همان متن خام را ذخیره کن
                                            store.save("کانفیگ کلیپ‌بورد", rawText)
                                            configName.value = "کانفیگ کلیپ‌بورد"
                                            scope.launch { snackbarHostState.showSnackbar("متن خام به عنوان کانفیگ ذخیره شد") }
                                        }
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("کلیپ‌بورد خالی است") }
                                    }
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("چیزی در کلیپ‌بورد یافت نشد") }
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
    }

    private fun importConfigFromUri(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader().use { it?.readText() }
            if (text.isNullOrBlank()) {
                statusText.value = "فایل خالی است"
                return
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "کانفیگ"
            // در صورت نیاز، فایل را هم میتوان با پارسر پردازش کرد
            val jsonConfig = ConfigParser.parseLinkToJson(text.trim()) ?: text
            
            store.save(name, jsonConfig)
            configName.value = name
            statusText.value = "کانفیگ وارد شد"
        } catch (_: Exception) {
            statusText.value = "خواندن فایل ناموفق بود"
        }
    }
}

// (بقیه کدهای UI شامل MainScreen و StatCard بدون تغییر باقی می‌مانند)
