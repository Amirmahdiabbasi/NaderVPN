package ir.iranajavidan.nader
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.getValue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.vpn.XrayCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val logs by XrayCore.logs.collectAsState()
    val listState = rememberLazyListState()

    // با باز شدن صفحه، خطوط جدید فایل لاگ هسته خوانده شود (روی IO تا UI thread بلوکه نشود)
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { XrayCore.refreshCoreLogs() }
    }

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.size - 1)
    }

    fun fullLogText(): String = buildString {
        appendLine("=== NaderVPN Logs ===")
        appendLine("Core log file: ${XrayCore.coreLogPath()}")
        logs.forEach { appendLine(it) }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = MaterialTheme.colorScheme.primary) }
            Text("لاگ‌های هسته (Logs)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.width(40.dp))
        }

        // کپی و اشتراک‌گذاری متن کامل لاگ برای ارسال به پشتیبانی
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NaderVPN logs", fullLogText()))
                    Toast.makeText(context, "لاگ کپی شد", Toast.LENGTH_SHORT).show()
                },
                enabled = logs.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("کپی لاگ", fontSize = 13.sp) }

            OutlinedButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "NaderVPN logs")
                        putExtra(Intent.EXTRA_TEXT, fullLogText())
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری لاگ")) }
                        .onFailure { Toast.makeText(context, "برنامه‌ای برای اشتراک‌گذاری پیدا نشد", Toast.LENGTH_SHORT).show() }
                },
                enabled = logs.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("اشتراک‌گذاری لاگ", fontSize = 13.sp) }
        }

        if (logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("هنوز لاگی ثبت نشده است.", color = Color.Gray)
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(16.dp)) {
                items(logs) { log ->
                    Text(text = log, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }
    }
}
