package ir.iranajavidan.nader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.iranajavidan.nader.data.VpnConfig

@Composable
fun ConfigEditScreen(
    config: VpnConfig,
    onSave: (String) -> Unit,
    onBack: () -> Unit
) {
    var jsonText by remember { mutableStateOf(config.jsonConfig) }
    
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0F0F13))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E26)).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت", color = Color(0xFF00E5FF)) }
            Text("ویرایش کانفیگ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            TextButton(onClick = { onSave(jsonText) }) { Text("ذخیره", color = Color(0xFF00E5FF)) }
        }

        Column(modifier = Modifier.padding(16.dp).weight(1f)) {
            Text("کد JSON کانفیگ را می‌توانید دستی ویرایش کنید:", color = Color.Gray, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF1E1E26),
                    unfocusedContainerColor = Color(0xFF1E1E26),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp)
            )
        }
    }
}
