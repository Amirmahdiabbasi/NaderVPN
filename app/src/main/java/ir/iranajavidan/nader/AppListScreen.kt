package ir.iranajavidan.nader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppListScreen(
    apps: List<Pair<String, String>>, // PackageName to AppName
    selectedApps: Set<String>,
    onAppToggle: (String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F13))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E26)).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = Color(0xFF00E5FF)) }
            Text("انتخاب اپلیکیشن‌ها", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.width(40.dp))
        }
        
        Text(
            text = "اپ‌هایی که انتخاب می‌کنید از VPN عبور نمی‌کنند (Bypass).",
            color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(16.dp)
        )

        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(apps, key = { it.first }) { (packageName, appName) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onAppToggle(packageName) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = selectedApps.contains(packageName),
                        onCheckedChange = { onAppToggle(packageName) },
                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF00E5FF))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(appName, color = Color.White, fontSize = 14.sp)
                        Text(packageName, color = Color.Gray, fontSize = 10.sp)
                    }
                }
                HorizontalDivider(color = Color(0xFF1E1E26))
            }
        }
    }
}
