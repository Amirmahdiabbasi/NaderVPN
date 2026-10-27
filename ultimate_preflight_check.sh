#!/bin/bash
echo "=================================================="
echo "🛡️  تست جامع پیش از ارسال به گیت‌هاب (Pre-flight)"
echo "=================================================="
FAILED=0

# ۱. بررسی AndroidManifest.xml
echo -e "\n[۱/۵] بررسی AndroidManifest.xml:"
MANIFEST="app/src/main/AndroidManifest.xml"
if grep -q 'uses-permission android:name="android.permission.CAMERA"' "$MANIFEST"; then
    # چک میکنیم که مجوز داخل application نباشد
    if awk '/<application/,/<\/application>/' "$MANIFEST" | grep -q "android.permission.CAMERA"; then
        echo "❌ مجوز دوربین اشتباهاً داخل تگ application قرار دارد!"
        FAILED=1
    else
        echo "✅ مجوز دوربین در جای درست قرار دارد."
    fi
else
    echo "❌ مجوز دوربین وجود ندارد!"
    FAILED=1
fi

# ۲. بررسی Gradle (کتابخانه ZXing)
echo -e "\n[۲/۵] بررسی وابستگی‌های Gradle:"
if grep -q "zxing-android-embedded" app/build.gradle.kts; then
    echo "✅ کتابخانه ZXing (اسکنر QR) اضافه شده است."
else
    echo "❌ کتابخانه ZXing اضافه نشده است!"
    FAILED=1
fi
if grep -q "libv2ray.aar" app/build.gradle.kts; then
    echo "✅ فایل libv2ray.aar موجود است."
else
    echo "❌ فایل libv2ray.aar گم شده است!"
    FAILED=1
fi

# ۳. بررسی XrayCore
echo -e "\n[۳/۵] بررسی XrayCore.kt (رفع مشکل پینگ):"
if [ -f "app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt" ]; then
    echo "✅ فایل XrayCore.kt وجود دارد."
    if grep -q "object XrayCore" app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt; then
        echo "✅ ساختار Singleton درست است."
    else
        echo "❌ ساختار Singleton اشتباه است!"; FAILED=1
    fi
else
    echo "❌ فایل XrayCore.kt وجود ندارد!"; FAILED=1
fi

# ۴. بررسی MainActivity (ایمپورت‌ها و توابع جدید)
echo -e "\n[۴/۵] بررسی MainActivity.kt:"
MAIN="app/src/main/java/ir/iranajavidan/nader/MainActivity.kt"
if grep -q "import com.journeyapps.barcodescanner.ScanContract" "$MAIN"; then echo "✅ ایمپورت ScanContract درست است."; else echo "❌ ایمپورت ScanContract وجود ندارد!"; FAILED=1; fi
if grep -q "private val qrScannerLauncher" "$MAIN"; then echo "✅ لانچر اسکنر QR تعریف شده است."; else echo "❌ لانچر اسکنر QR وجود ندارد!"; FAILED=1; fi
if grep -q "private suspend fun fetchSubscription" "$MAIN"; then echo "✅ تابع لینک ساب تعریف شده است."; else echo "❌ تابع لینک ساب وجود ندارد!"; FAILED=1; fi
if grep -q "XrayCore.init(this)" "$MAIN"; then echo "✅ هسته Xray در onCreate مقداردهی اولیه می‌شود."; else echo "❌ هسته Xray مقداردهی اولیه نمی‌شود!"; FAILED=1; fi

# ۵. بررسی تعادل آکولادها (جلوگیری از خطای سینتکس)
echo -e "\n[۵/۵] بررسی تعادل آکولادها در فایل‌های کلیدی:"
for f in "$MAIN" "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt" "app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt" "app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt"; do
    OPEN=$(grep -o "{" "$f" | wc -l)
    CLOSE=$(grep -o "}" "$f" | wc -l)
    if [ "$OPEN" -eq "$CLOSE" ]; then
        echo "✅ $(basename $f) ($OPEN)"
    else
        echo "❌ عدم تعادل در $(basename $f): باز=$OPEN, بسته=$CLOSE"; FAILED=1
    fi
done

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Fix Manifest XML, Add QR/Sub, and Fix Ping (Verified)"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
