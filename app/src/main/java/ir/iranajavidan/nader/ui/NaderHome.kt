package ir.iranajavidan.nader.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun NaderHome(
    connected: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("نادر", style = MaterialTheme.typography.displayLarge)
            Text("حریم خصوصی‌محور VPN", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Text("تبلیغات و اطلاع‌رسانی: کانال ایران جاویدان")
            TextButton(onClick = {
                // Navigation handled by host Activity
            }) { Text("@iranajavidan") }

            Spacer(Modifier.height(24.dp))
            Text(if (connected) "متصل" else "متصل نیست")
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = if (connected) onDisconnect else onConnect,
                modifier = Modifier.size(150.dp),
                shape = CircleShape
            ) {
                Text(if (connected) "قطع اتصال" else "اتصال")
            }

            Spacer(Modifier.height(24.dp))
            Text("پروفایل: خودکار")
            Text("سرور: انتخاب نشده")
            Text("Ping: --")
            Text("حجم: --")
            Text("مدت اتصال: --")
        }
    }
}
