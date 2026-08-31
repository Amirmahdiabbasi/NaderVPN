package ir.iranajavidan.nader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.vpn.NaderVpnService

class ConfigStore(private val context: Context) {

    private val prefs =
        context.getSharedPreferences(
            "vpn_config_prefs",
            Context.MODE_PRIVATE
        )

    fun name(): String =
        prefs.getString(
            "config_name",
            "هیچ کانفیگی وارد نشده"
        ) ?: "هیچ کانفیگی وارد نشده"

    fun config(): String? =
        prefs.getString("config_text", null)

    fun save(name: String, text: String) {
        prefs.edit()
            .putString("config_name", name)
            .putString("config_text", text)
            .apply()
    }
}

class MainActivity : ComponentActivity() {

    private lateinit var store: ConfigStore

    private var connected = mutableStateOf(false)
    private var status = mutableStateOf("متصل نیست")
    private var configName =
        mutableStateOf("هیچ کانفیگی وارد نشده")

    /*
     * فقط دو حالت مشخص داریم:
     *
     * STANDARD
     * TURKMEN
     */
    private var turkmenMode = mutableStateOf(false)

    private val vpnPermission =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {
                connect()
            } else {
                status.value = "مجوز VPN صادر نشد"
            }
        }

    private val configPicker =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->

            uri?.let {
                importConfig(it)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        store = ConfigStore(this)
        configName.value = store.name()

        setContent {

            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {

                MaterialTheme(
                    colorScheme = darkColorScheme()
                ) {

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF0F0F13)
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment =
                                Alignment.CenterHorizontally
                        ) {

                            Spacer(
                                modifier =
                                    Modifier.height(20.dp)
                            )

                            Text(
                                text = "نادِر",
                                style =
                                    MaterialTheme.typography
                                        .displayLarge,
                                fontWeight =
                                    FontWeight.Bold,
                                color = Color.White
                            )

                            Text(
                                text =
                                    "@iranajavidan ، کانال ایران جاویدان",
                                fontSize = 13.sp,
                                color = Color.LightGray
                            )

                            Text(
                                text = "ساخته: امیرمهدی عباسی",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )

                            Text(
                                text = "برای آزادی",
                                style =
                                    MaterialTheme.typography
                                        .titleLarge,
                                color = Color(0xFFFFBCC0)
                            )

                            Spacer(
                                modifier =
                                    Modifier.height(25.dp)
                            )

                            Card(
                                shape =
                                    RoundedCornerShape(20.dp),
                                colors =
                                    CardDefaults.cardColors(
                                        containerColor =
                                            Color(0xFF1F1F2B)
                                    ),
                                modifier =
                                    Modifier.fillMaxWidth()
                            ) {

                                Column(
                                    modifier =
                                        Modifier.padding(20.dp),
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally
                                ) {

                                    Text(
                                        text = status.value,
                                        style =
                                            MaterialTheme
                                                .typography
                                                .headlineSmall,
                                        fontWeight =
                                            FontWeight.Bold,
                                        color = Color.White
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.height(8.dp)
                                    )

                                    Text(
                                        text =
                                            "کانفیگ: ${configName.value}",
                                        fontSize = 13.sp,
                                        color =
                                            Color.LightGray
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.height(4.dp)
                                    )

                                    /*
                                     * اینجا دیگر عبارت‌های ترکیبی
                                     * نمایش داده نمی‌شود.
                                     */
                                    Text(
                                        text =
                                            if (turkmenMode.value) {
                                                "حالت: ترکمن"
                                            } else {
                                                "حالت: استاندارد"
                                            },
                                        fontSize = 12.sp,
                                        fontWeight =
                                            FontWeight.Bold,
                                        color =
                                            if (turkmenMode.value) {
                                                Color(0xFFFFBCC0)
                                            } else {
                                                Color(0xFFFFD700)
                                            }
                                    )

                                    Spacer(
                                        modifier =
                                            Modifier.height(16.dp)
                                    )

                                    Button(
                                        onClick = {
                                            if (connected.value) {
                                                disconnect()
                                            } else {
                                                requestConnect()
                                            }
                                        },
                                        modifier =
                                            Modifier.size(
                                                width = 180.dp,
                                                height = 50.dp
                                            ),
                                        colors =
                                            ButtonDefaults.buttonColors(
                                                containerColor =
                                                    if (connected.value) {
                                                        Color(0xFFCF6679)
                                                    } else {
                                                        Color(0xFF03DAC6)
                                                    }
                                            )
                                    ) {

                                        Text(
                                            text =
                                                if (connected.value) {
                                                    "قطع اتصال"
                                                } else {
                                                    "اتصال"
                                                },
                                            fontSize = 16.sp,
                                            fontWeight =
                                                FontWeight.Bold,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(15.dp)
                            )

                            /*
                             * ورود فایل کانفیگ
                             */
                            OutlinedButton(
                                onClick = {
                                    configPicker.launch(
                                        arrayOf(
                                            "*/*",
                                            "text/plain",
                                            "application/json"
                                        )
                                    )
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                shape =
                                    RoundedCornerShape(12.dp)
                            ) {

                                Text(
                                    text =
                                        "ورود کانفیگ / لینک ساب",
                                    color = Color.White
                                )
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(8.dp)
                            )

                            /*
                             * حالت ترکمن
                             *
                             * اگر خاموش باشد:
                             * فعال‌سازی حالت ترکمن
                             *
                             * اگر روشن باشد:
                             * غیرفعال‌سازی حالت ترکمن
                             */
                            OutlinedButton(
                                onClick = {
                                    turkmenMode.value =
                                        !turkmenMode.value
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                shape =
                                    RoundedCornerShape(12.dp),
                                colors =
                                    ButtonDefaults
                                        .outlinedButtonColors(
                                            contentColor =
                                                Color(0xFFFFBCC0)
                                        )
                            ) {

                                Text(
                                    text =
                                        if (turkmenMode.value) {
                                            "غیرفعال‌سازی حالت ترکمن"
                                        } else {
                                            "فعال‌سازی حالت ترکمن"
                                        }
                                )
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(4.dp)
                            )

                            Text(
                                text =
                                    if (turkmenMode.value) {
                                        "حالت ترکمن فعال است"
                                    } else {
                                        "حالت استاندارد فعال است"
                                    },
                                fontSize = 11.sp,
                                color = Color.Gray
                            )

                            TextButton(
                                onClick = {
                                    startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(
                                                "https://t.me/iranajavidan"
                                            )
                                        )
                                    )
                                }
                            ) {

                                Text(
                                    text =
                                        "ورود به کانال ایران جاویدان",
                                    color =
                                        Color(0xFF64B5F6)
                                )
                            }

                            Spacer(
                                modifier =
                                    Modifier.weight(1f)
                            )

                            Text(
                                text =
                                    "نسخه جامع و آزاد - حماسی نادر",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )

                            Spacer(
                                modifier =
                                    Modifier.height(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestConnect() {

        val config = store.config()

        if (config.isNullOrBlank()) {
            status.value =
                "ابتدا یک کانفیگ وارد کنید"
            return
        }

        val intent =
            VpnService.prepare(this)

        if (intent != null) {
            vpnPermission.launch(intent)
        } else {
            connect()
        }
    }

    private fun connect() {

        val config = store.config()

        if (config.isNullOrBlank()) {
            status.value =
                "ابتدا یک کانفیگ وارد کنید"
            return
        }

        status.value =
            "در حال اتصال..."

        val intent =
            Intent(
                this,
                NaderVpnService::class.java
            ).apply {

                action =
                    NaderVpnService.ACTION_CONNECT

                putExtra(
                    NaderVpnService.EXTRA_CONFIG,
                    config
                )
            }

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            startForegroundService(intent)

        } else {

            startService(intent)
        }

        /*
         * فعلاً اینجا متصل شد اعلام نمی‌کنیم.
         * سرویس باید واقعاً تونل را برقرار کند.
         */
        status.value =
            "در حال اتصال..."
    }

    private fun disconnect() {

        status.value =
            "در حال قطع..."

        val intent =
            Intent(
                this,
                NaderVpnService::class.java
            ).apply {

                action =
                    NaderVpnService.ACTION_DISCONNECT
            }

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            startService(intent)

        } else {

            startService(intent)
        }

        connected.value = false
        status.value = "متصل نیست"
    }

    private fun importConfig(uri: Uri) {

        try {

            val text =
                contentResolver
                    .openInputStream(uri)
                    ?.bufferedReader()
                    .use {
                        it?.readText()
                    }

            if (text.isNullOrBlank()) {

                status.value =
                    "فایل خالی است"

                return
            }

            val name =
                uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?: "کانفیگ"

            store.save(
                name,
                text
            )

            configName.value = name

            status.value =
                "کانفیگ وارد شد"

        } catch (_: Exception) {

            status.value =
                "خواندن فایل ناموفق بود"
        }
    }
}
