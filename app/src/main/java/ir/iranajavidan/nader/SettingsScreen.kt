package ir.iranajavidan.nader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.data.SettingsStore

@Composable
fun SettingsScreen(
    settings: SettingsStore, onBack: () -> Unit, onSave: () -> Unit, onOpenAppList: () -> Unit,
    onBackup: () -> Unit, onRestore: () -> Unit, onOpenAbout: () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val bgColor = MaterialTheme.colorScheme.background

    Column(modifier = Modifier.fillMaxSize().background(bgColor).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().background(surfaceColor).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = MaterialTheme.colorScheme.primary) }
            Text("تنظیمات پیشرفته", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onSave) { Text("ذخیره", color = MaterialTheme.colorScheme.primary) }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            
            // Routing & DNS
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("مسیریابی و DNS (Routing)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = settings.dnsServers, onValueChange = { settings.dnsServers = it }, label = { Text("VPN DNS (مثلاً 1.1.1.1)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow("عبور ندادن شبکه محلی (Bypass LAN)", settings.bypassLan) { settings.bypassLan = it }
                    SwitchRow("عبور ندادن سایت‌های ایرانی", settings.bypassIran) { settings.bypassIran = it }
                    SwitchRow("عبور ندادن تبلیغات", settings.bypassAds) { settings.bypassAds = it }
                    SwitchRow("شناسایی دامنه (Sniffing)", settings.enableSniffing) { settings.enableSniffing = it }
                }
            }

            // Per-App
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تفکیک اپلیکیشن‌ها (Per-App Proxy)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow("فعال‌سازی حالت انتخابی", settings.enablePerApp) { settings.enablePerApp = it }
                    if (settings.enablePerApp) {
                        Button(onClick = onOpenAppList, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("انتخاب اپلیکیشن‌ها (${settings.bypassAppsList.size} اپ)", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Mux
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تنظیمات Mux", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow("فعال‌سازی Mux", settings.enableMux) { settings.enableMux = it }
                    if (settings.enableMux) {
                        Text("Concurrency: ${settings.muxConcurrency}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 12.sp)
                        Slider(value = settings.muxConcurrency.toFloat(), onValueChange = { settings.muxConcurrency = it.toInt() }, valueRange = 1f..64f)
                    }
                }
            }

            // Fragment
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تنظیمات Fragment (دور زدن فیلترینگ)", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow("فعال‌سازی Fragment", settings.enableFragment) { settings.enableFragment = it }
                    if (settings.enableFragment) {
                        OutlinedTextField(value = settings.fragmentLength, onValueChange = { settings.fragmentLength = it }, label = { Text("Fragment Length (مثلاً 100-200)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = settings.fragmentInterval, onValueChange = { settings.fragmentInterval = it }, label = { Text("Fragment Interval (مثلاً 10)") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Advanced & Backup
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("پیشرفته", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow("ترجیح IPv6", settings.preferIpv6) { settings.preferIpv6 = it }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBackup, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) { Text("بکاپ", fontSize = 12.sp) }
                        Button(onClick = onRestore, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) { Text("بازیابی", fontSize = 12.sp) }
                    }
                }
            }

            // About
            Card(colors = CardDefaults.cardColors(containerColor = surfaceColor), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth().padding(8.dp), colors = ButtonDefaults.buttonColors(containerColor = surfaceColor)) {
                    Text("ℹ️ درباره برنامه", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
