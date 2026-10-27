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
    configs: List<VpnConfig>,
    onConfigSelect: (VpnConfig) -> Unit,
    onConfigDelete: (VpnConfig) -> Unit,
    onPingTest: (VpnConfig) -> Unit,
    onBack: () -> Unit,
    onAddFromClipboard: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F13))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E26)).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = Color(0xFF00E5FF)) }
            Text("لیست کانفیگ‌ها (${configs.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = onAddFromClipboard) { Text("+ افزودن", color = Color(0xFF00E5FF)) }
        }

        if (configs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("هیچ کانفیگی وجود ندارد", color = Color.Gray)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(configs, key = { it.id }) { config ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E26)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(config.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(config.address, color = Color.Gray, fontSize = 11.sp)
                                }
                                Text(
                                    text = if (config.ping > 0) "${config.ping} ms" else "---",
                                    color = if (config.ping > 0) Color(0xFF00E5FF) else Color.Gray,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(config.protocol, color = Color(0xFFFFCA28), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { onPingTest(config) }) { Text("پینگ", color = Color(0xFF64B5F6), fontSize = 11.sp) }
                                    TextButton(onClick = { onConfigDelete(config) }) { Text("حذف", color = Color(0xFFCF6679), fontSize = 11.sp) }
                                    TextButton(onClick = { onConfigSelect(config) }) { Text("اتصال", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
