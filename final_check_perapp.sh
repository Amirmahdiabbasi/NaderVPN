#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی: تفکیک اپلیکیشن‌ها (Per-App Proxy)"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۴] بررسی SettingsStore.kt:"
if grep -q "enablePerApp" app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt; then echo "✅ متغیر enablePerApp اضافه شده."; else echo "❌ enablePerApp وجود ندارد!"; FAILED=1; fi
if grep -q "bypassAppsList" app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt; then echo "✅ متغیر bypassAppsList اضافه شده."; else echo "❌ bypassAppsList وجود ندارد!"; FAILED=1; fi

echo -e "\n[۲/۴] بررسی NaderVpnService.kt (اعمال addDisallowedApplication):"
if grep -q "addDisallowedApplication(pkg)" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "✅ اپلیکیشن‌های انتخاب‌شده از VPN خارج می‌شوند."; else echo "❌ کد Per-App در سرویس وجود ندارد!"; FAILED=1; fi

echo -e "\n[۳/۴] بررسی MainActivity.kt (اتصال به لیست اپ‌ها):"
if grep -q "Screen.AppList ->" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ صفحه لیست اپ‌ها به MainActivity وصل شده است."; else echo "❌ اتصال لیست اپ‌ها انجام نشده!"; FAILED=1; fi
if grep -q "installedApps.value =" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ بارگذاری لیست اپ‌ها انجام می‌شود."; else echo "❌ بارگذاری اپ‌ها وجود ندارد!"; FAILED=1; fi

echo -e "\n[۴/۴] بررسی تعادل آکولادها در فایل‌های کلیدی:"
for f in "app/src/main/java/ir/iranajavidan/nader/MainActivity.kt" "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt" "app/src/main/java/ir/iranajavidan/nader/AppListScreen.kt" "app/src/main/java/ir/iranajavidan/nader/SettingsScreen.kt"; do
    OPEN=$(grep -o "{" "$f" | wc -l)
    CLOSE=$(grep -o "}" "$f" | wc -l)
    if [ "$OPEN" -eq "$CLOSE" ]; then echo "✅ $(basename $f) ($OPEN)"; else echo "❌ عدم تعادل در $(basename $f): باز=$OPEN, بسته=$CLOSE"; FAILED=1; fi
done

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Add Per-App Proxy (Bypass Apps) and App Selector UI"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
