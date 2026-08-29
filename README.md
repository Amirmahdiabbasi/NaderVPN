# نادر — Nader VPN Android

پروژه پایه Android/Kotlin/Jetpack Compose با رابط فارسی RTL و Android VpnService.

## تبلیغ اول صفحه
کانال رسمی:
https://t.me/iranajavidan

## نکته مهم
این نسخه یک اسکلت قابل Build و یک VPN interface واقعی Android ایجاد می‌کند، اما موتورهای V2Ray/VMess، Psiphon و CDN+SNI داخل آن تعبیه نشده‌اند. برای استفاده واقعی، باید Protocol Adapterهای مجاز و وابستگی‌های رسمی/قابل توزیع آن‌ها به پروژه اضافه شوند.

### معماری پیشنهادی
- `NaderVpnService`: مدیریت TUN interface
- `ProtocolAdapter`: رابط مشترک موتورهای پروتکل
- `ProtocolManager`: انتخاب/Failover
- UI: Jetpack Compose
- State: ViewModel + StateFlow

## Build
1. پروژه را در Android Studio باز کنید.
2. Gradle Sync را انجام دهید.
3. از Build > Build APK(s) خروجی بگیرید.

## اضافه‌کردن Adapter
یک interface مانند زیر در لایه domain بسازید:

```kotlin
interface ProtocolAdapter {
    val name: String
    suspend fun connect(config: String): Result<Unit>
    suspend fun disconnect()
    fun isConnected(): Boolean
}
```

سپس Adapterهای V2Ray و Psiphon را فقط با SDK/کتابخانه‌های رسمی و مجاز اضافه کنید.

## امنیت
- داده‌های حساس را در لاگ ثبت نکنید.
- کانفیگ‌های حساس را رمزنگاری‌شده ذخیره کنید.
- TLS را در موتورهای انتقال فعال کنید.
- برای Kill Switch از قابلیت‌های رسمی Android و تنظیمات VpnService استفاده کنید.


## مرحله دوم
در این مرحله:
- `ProtocolAdapter` و `ProtocolManager` اضافه شده‌اند.
- مدل سرور و نوع پروتکل اضافه شده است.
- Failover محدود و قابل کنترل در سطح Manager آماده است.
- ذخیره‌سازی پایه سرورها اضافه شده است.
- Adapterهای واقعی عمداً placeholder هستند تا موتورهای شخص ثالث بدون بررسی مجوز، امنیت و سازگاری وارد APK نشوند.

### گام بعدی
برای موتور واقعی، باید برای هر Adapter یک پیاده‌سازی مستقل و قابل ممیزی اضافه شود و سپس TUN file descriptor به موتور انتقال متصل گردد. همچنین قبل از انتشار عمومی باید تست نشت DNS/IPv6، قطع شبکه، sleep/wake، تغییر Wi‑Fi به mobile data و kill-switch انجام شود.


## گام هسته تونل — v3 foundation

در این مرحله:
- `NaderVpnService` به foreground service تبدیل شد.
- TUN interface با MTU و DNS پایه ایجاد می‌شود.
- چرخه connect/disconnect/revoke مدیریت می‌شود.
- TUN packet loop آماده است.
- `TunnelEngine` به‌عنوان مرز اتصال موتور واقعی اضافه شده است.
- از echo کردن بسته‌های خام جلوگیری شده است.

### اتصال موتور واقعی
برای عبور واقعی اینترنت، یک `TunnelEngine` معتبر باید:
1. socket/transport موتور را ایجاد کند.
2. قبل از شروع تونل، socket را با `VpnService.protect()` از VPN route خارج کند.
3. بسته‌های IP دریافتی از TUN را طبق پروتکل موتور منتقل کند.
4. پاسخ‌های معتبر IP را به TUN بازگرداند.
5. lifecycle، timeout و reconnect را مدیریت کند.

این پروژه عمداً موتور شخص ثالث ناشناس یا کد کپی‌شده را داخل APK قرار نمی‌دهد.


## گام بعدی — موتور واقعی WireGuard

هسته به `com.wireguard.android:tunnel:1.0.20260102` متصل شد. این کتابخانه یک tunnel library قابل‌Embedding برای Android است و نسخه فعلی آن در Maven Central منتشر شده و مجوز Apache-2.0 دارد.

نادر اکنون می‌تواند یک **کانفیگ استاندارد WireGuard** را به موتور userspace بدهد؛ کلید خصوصی و endpoint باید توسط کاربر/اپراتور سرور تأمین شوند و داخل برنامه hard-code نشده‌اند.

نمونه ساختار کانفیگ مورد انتظار:

```ini
[Interface]
PrivateKey = <USER_PRIVATE_KEY>
Address = 10.0.0.2/32
DNS = 1.1.1.1

[Peer]
PublicKey = <SERVER_PUBLIC_KEY>
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = <SERVER_HOST>:51820
PersistentKeepalive = 25
```

**این نمونه صرفاً قالب است؛ کلید و endpoint واقعی باید از سرور مجاز تهیه شود.**

نکته: کتابخانه WireGuard خودش backend userspace و VPN service مربوط به تونل را مدیریت می‌کند؛ بنابراین سرویس کنترل «نادر» دیگر TUN موازی ایجاد نمی‌کند.


## نسخه آزمایشی قابل استفاده — v5

این نسخه UI را به موتور WireGuard متصل می‌کند:
1. روی «وارد کردن کانفیگ WireGuard» بزنید.
2. فایل `.conf` استاندارد خودتان را انتخاب کنید.
3. مجوز VPN را تأیید کنید.
4. روی «اتصال» بزنید.

کتابخانه WireGuard طبق مستندات رسمی قابلیت embedding با
`com.wireguard.android:tunnel` را دارد و Backend آن از `VpnService` و
`protect()` برای جلوگیری از loop تونل استفاده می‌کند.

این نسخه فقط با **کانفیگ WireGuard واقعی که کاربر/اپراتور سرور در اختیار دارد**
کار می‌کند. هیچ سرور، کلید خصوصی یا حساب کاربری داخل APK تعبیه نشده است.

### توجه برای Build
کتابخانه WireGuard از desugaring استفاده می‌کند؛ پروژه آن را فعال کرده است.
مرجع رسمی WireGuard نیز برای embedding همین نیاز را ذکر می‌کند.

## رفع خطای `./gradlew: No such file or directory`
این بسته شامل launcher سازگار با AndroidIDE است. اگر IDE هنوز Gradle را پیدا نکرد، در Terminal خود AndroidIDE دستور `gradle --version` را اجرا کنید و در صورت نبودن Gradle، setup ابزارهای AndroidIDE را کامل کنید.
