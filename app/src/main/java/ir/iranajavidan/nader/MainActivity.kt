package ir.iranajavidan.nader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.iranajavidan.nader.vpn.NaderVpnService

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("vpn_config_prefs", Context.MODE_PRIVATE)

    fun name(): String = prefs.getString("config_name", "هیچ کانفیگی وارد نشده") ?: "هیچ کانفیگی وارد نشده"
    fun config(): String? = prefs.getString("config_text", null)

    fun save(name: String, text: String) {
        prefs.edit()
            .putString("config_name", name)
            .putString("config_text", text)
            .apply()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var store: ConfigStore

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) connect()
    }

    private val configPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) importConfig(uri)
    }

    private var connected = mutableStateOf(false)
    private var status = mutableStateOf("متصل نیست")
    private var configName = mutableStateOf("هیچ کانفیگی وارد نشده")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ConfigStore(this)
        configName.value = store.name()

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(30.dp))
                            Text(
                                "نادر",
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text("کانال ایران جاویدان @iranajavidan")
                            Spacer(Modifier.height(8.dp))
                            Text("سازنده: امیرمهدی عباسی")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "برای آزادی",
                                style = MaterialTheme.typography.titleLarge
                            )

                            Spacer(Modifier.height(35.dp))
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        status.value,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text("کانفیگ: ${configName.value}")
                                    Spacer(Modifier.height(18.dp))
                                    Button(
                                        onClick = {
                                            if (connected.value) disconnect()
                                            else requestConnect()
                                        },
                                        modifier = Modifier.size(width = 180.dp, height = 50.dp)
                                    ) {
                                        Text(if (connected.value) "قطع اتصال" else "اتصال")
                                    }
                                }
                            }

                            Spacer(Modifier.height(20.dp))
                            OutlinedButton(onClick = {
                                configPicker.launch(arrayOf("text/*", "application/octet-stream"))
                            }) {
                                Text("وارد کردن کانفیگ WireGuard")
                            }

                            TextButton(onClick = {
                                startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://t.me/iranajavidan")
                                    )
                                )
                            }) {
                                Text("ورود به کانال ایران جاویدان")
                            }

                            Spacer(Modifier.weight(1f))
                            Text("WireGuard - نسخه آزمایشی")
                            Text("این برنامه تاریخچه و لوگوی را ذخیره نمی‌کند")
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }

    private fun requestConnect() {
        val config = store.config()
        if (config.isNullOrBlank()) {
            status.value = "ابتدا یک کانفیگ وارد کنید"
            return
        }

        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent)
        else connect()
    }

    private fun connect() {
        val config = store.config()
        if (config.isNullOrBlank()) return
        status.value = "در حال اتصال..."

        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_CONNECT
            putExtra(NaderVpnService.EXTRA_CONFIG, config)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        connected.value = true
        status.value = "متصل"
    }

    private fun disconnect() {
        status.value = "در حال قطع..."
        val intent = Intent(this, NaderVpnService::class.java).apply {
            action = NaderVpnService.ACTION_DISCONNECT
        }
        startService(intent)
        connected.value = false
        status.value = "متصل نیست"
    }

    private fun importConfig(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text.isNullOrBlank()) {
                status.value = "فایل خالی است"
                return
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "WireGuard"
            store.save(name, text)
            configName.value = name
            status.value = "کانفیگ وارد شد"
        } catch (_: Exception) {
            status.value = "خواندن فایل ناموفق بود"
        }
    }
}
