package ir.iranajavidan.nader.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.iranajavidan.nader.R

@Composable
fun NaderHome(
    connected: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {

        Box(modifier = Modifier.fillMaxSize()) {

            // بک‌گراند نادرشاه
            Image(
                painter = painterResource(id = R.drawable.nader_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // لایه‌ی تیره برای خواناتر شدن نوشته‌ها
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {

                // لوگوی گرد NADER VPN
                Image(
                    painter = painterResource(id = R.drawable.nader_logo),
                    contentDescription = "NADER VPN",
                    modifier = Modifier
                        .size(150.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "NADER VPN",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "حریم خصوصی‌محور VPN",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "تبلیغات و اطلاع‌رسانی: کانال ایران جاویدان",
                    color = Color.White
                )

                TextButton(onClick = {}) {
                    Text(
                        text = "@iranajavidan",
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = if (connected) "متصل" else "متصل نیست",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = if (connected) onDisconnect else onConnect,
                    modifier = Modifier.size(150.dp),
                    shape = CircleShape
                ) {
                    Text(
                        text = if (connected) "قطع اتصال" else "اتصال"
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text("پروفایل: خودکار", color = Color.White)
                Text("سرور: انتخاب نشده", color = Color.White)
                Text("Ping: --", color = Color.White)
                Text("حجم: --", color = Color.White)
                Text("مدت اتصال: --", color = Color.White)
            }
        }
    }
}
