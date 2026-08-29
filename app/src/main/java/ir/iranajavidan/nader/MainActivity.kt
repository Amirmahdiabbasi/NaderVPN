package ir.iranajavidan.nader

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.net.Uri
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.iranajavidan.nader.vpn.WireGuardEngine
import ir.iranajavidan.nader.storage.ConfigStore

class MainActivity : ComponentActivity() {
    private lateinit var engine: WireGuardEngine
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
        engine = WireGuardEngine(this)
        store = ConfigStore(this)
        configName.value = store.name()

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.fillMaxSize().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(30.dp))
                            Text("نادر", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                            Text("کانال ایران جاویدان • @iranajavidan")
                            Spacer(Modifier.height(8.dp))
                            Text("سازنده: امیرمهدی عباسی")
                            Spacer(Modifier.height(6.dp))
                            Text("برای آزادی", style = MaterialTheme.typography.titleLarge)

                            Spacer(Modifier.height(35.dp))
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(status.value, style = MaterialTheme.typography.headlineSmall)
                                    Spacer(Modifier.height(8.dp))
                                    Text("کانفیگ: ${configName.value}")
                                    Spacer(Modifier.height(18.dp))
                                    Button(
                                        onClick = {
                                            if (connected.value) disconnect()
                                            else requestConnect()
                                        },
                                        modifier = Modifier.size(width = 180.dp, height = 56.dp)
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
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/iranajavidan")))
                            }) {
                                Text("ورود به کانال ایران جاویدان")
                            }

                            Spacer(Modifier.weight(1f))
                            Text("نسخه آزمایشی • WireGuard")
                            Text("این برنامه تاریخچه وب‌گردی را ذخیره نمی‌کند.")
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
        status.value = "در حال اتصال…"
        Thread {
            val result = engine.connect(config)
            runOnUiThread {
                if (result.isSuccess) {
                    connected.value = true
                    status.value = "متصل"
                } else {
                    connected.value = false
                    status.value = "اتصال ناموفق"
                }
            }
        }.start()
    }

    private fun disconnect() {
        status.value = "در حال قطع…"
        Thread {
            engine.disconnect()
            runOnUiThread {
                connected.value = false
                status.value = "متصل نیست"
            }
        }.start()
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
