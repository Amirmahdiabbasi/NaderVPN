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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.data.SettingsStore

@Composable
fun SettingsScreen(settings: SettingsStore, onBack: () -> Unit, onSave: () -> Unit, onOpenAppList: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F13)).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E26)).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = Color(0xFF00E5FF)) }
            Text("تنظیمات پیشرفته", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onSave) { Text("ذخیره", color = Color(0xFF00E5FF)) }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            
            // Per-App Proxy
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تفکیک اپلیکیشن‌ها (Per-App Proxy)", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("فعال‌سازی حالت انتخابی", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.enablePerApp, onCheckedChange = { settings.enablePerApp = it })
                    }
                    if (settings.enablePerApp) {
                        Button(onClick = onOpenAppList, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A35))) {
                            Text("انتخاب اپلیکیشن‌ها (${settings.bypassAppsList.size} اپ)", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }

            // مسیریابی هوشمند
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("مسیریابی هوشمند (Routing)", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("عبور ندادن شبکه محلی (LAN)", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.bypassLan, onCheckedChange = { settings.bypassLan = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("عبور ندادن سایت‌های ایرانی", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.bypassIran, onCheckedChange = { settings.bypassIran = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("عبور ندادن تبلیغات", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.bypassAds, onCheckedChange = { settings.bypassAds = it })
                    }
                }
            }

            // شبکه و DNS
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("شبکه و DNS", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = settings.dnsServers, onValueChange = { settings.dnsServers = it }, label = { Text("DNS") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                }
            }
        }
    }
}
