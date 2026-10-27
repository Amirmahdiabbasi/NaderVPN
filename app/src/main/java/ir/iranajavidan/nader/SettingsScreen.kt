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
fun SettingsScreen(
    settings: SettingsStore,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F0F13))
            .verticalScroll(rememberScrollState())
    ) {
        // هدر
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E26)).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = Color(0xFF00E5FF)) }
            Text("تنظیمات پیشرفته", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onSave) { Text("ذخیره", color = Color(0xFF00E5FF)) }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            
            // Mux Settings
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تنظیمات Mux", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("فعال‌سازی Mux (کاهش تاخیر)", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.enableMux, onCheckedChange = { settings.enableMux = it })
                    }
                    if (settings.enableMux) {
                        Text("Concurrency: ${settings.muxConcurrency}", color = Color.Gray, fontSize = 12.sp)
                        Slider(
                            value = settings.muxConcurrency.toFloat(),
                            onValueChange = { settings.muxConcurrency = it.toInt() },
                            valueRange = 1f..64f
                        )
                    }
                }
            }

            // Fragment Settings
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تنظیمات Fragment (دور زدن فیلترینگ شدید)", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("فعال‌سازی Fragment", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.enableFragment, onCheckedChange = { settings.enableFragment = it })
                    }
                    if (settings.enableFragment) {
                        OutlinedTextField(
                            value = settings.fragmentLength,
                            onValueChange = { settings.fragmentLength = it },
                            label = { Text("طول Fragment (مثلاً 100-200)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                        )
                    }
                }
            }

            // Routing Settings
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تنظیمات مسیریابی (Routing)", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("عبور ندادن ترافیک شبکه محلی (LAN)", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.bypassLan, onCheckedChange = { settings.bypassLan = it })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("شناسایی دامنه (Sniffing)", color = Color.LightGray, fontSize = 14.sp)
                        Switch(checked = settings.enableSniffing, onCheckedChange = { settings.enableSniffing = it })
                    }
                }
            }
        }
    }
}
