package ir.iranajavidan.nader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.data.VpnConfig

@Composable
fun ConfigListScreen(
    configs: List<VpnConfig>, onConfigSelect: (VpnConfig) -> Unit, onConfigDelete: (VpnConfig) -> Unit,
    onPingTest: (VpnConfig) -> Unit, onConfigExport: (VpnConfig) -> Unit, onConfigEdit: (VpnConfig) -> Unit,
    onBack: () -> Unit, onAddFromClipboard: () -> Unit, onAddFromSubscription: () -> Unit, onAddFromQR: () -> Unit,
    onPingAll: () -> Unit, onOpenLogs: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // هدر
        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = MaterialTheme.colorScheme.primary) }
            Text("لیست کانفیگ‌ها (${configs.size})", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onOpenLogs) { Text("📃 لاگ‌ها", color = Color(0xFFFFCA28), fontSize = 12.sp) }
        }

        // دکمه‌های اضافه کردن کانفیگ (با رنگ‌های واضح و متن سفید/مشکی برای خوانایی در تاریکی)
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAddFromQR, modifier = Modifier.weight(1f).height(45.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))) {
                Text("📷 QR", fontSize = 12.sp, color = Color.Black, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onAddFromSubscription, modifier = Modifier.weight(1f).height(45.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE040FB))) {
                Text("🔗 ساب", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onAddFromClipboard, modifier = Modifier.weight(1f).height(45.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))) {
                Text("📋 کلیپ‌بورد", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        
        Button(onClick = onPingAll, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(40.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)), shape = RoundedCornerShape(8.dp)) {
            Text("⚡ پینگ گروهی (Ping All)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        if (configs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("هیچ کانفیگی وجود ندارد", color = Color.Gray) }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(configs, key = { it.id }) { config ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column { Text(config.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(config.address, color = Color.Gray, fontSize = 11.sp) }
                                Text(text = if (config.ping > 0) "${config.ping} ms" else "---", color = if (config.ping > 0) Color(0xFF00E5FF) else Color.Gray, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(config.protocol, color = Color(0xFFFFCA28), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                    TextButton(onClick = { onPingTest(config) }) { Text("پینگ", color = Color(0xFF64B5F6), fontSize = 10.sp) }
                                    TextButton(onClick = { onConfigEdit(config) }) { Text("ویرایش", color = Color(0xFFFFD700), fontSize = 10.sp) }
                                    TextButton(onClick = { onConfigExport(config) }) { Text("کپی", color = Color(0xFF81C784), fontSize = 10.sp) }
                                    TextButton(onClick = { onConfigDelete(config) }) { Text("حذف", color = Color(0xFFCF6679), fontSize = 10.sp) }
                                    TextButton(onClick = { onConfigSelect(config) }) { Text("اتصال", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
