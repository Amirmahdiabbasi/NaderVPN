#!/bin/bash
echo "=================================================="
echo "🔍 تست نهایی: تنظیمات پیشرفته، لیست، و سرویس"
echo "=================================================="
FAILED=0

# ۱. بررسی فایل‌ها
echo -e "\n[۱/۴] بررسی فایل‌ها:"
[ -f "app/src/main/java/ir/iranajavidan/nader/data/ConfigManager.kt" ] && echo "✅ ConfigManager.kt" || { echo "❌ ConfigManager.kt"; FAILED=1; }
[ -f "app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt" ] && echo "✅ SettingsStore.kt" || { echo "❌ SettingsStore.kt"; FAILED=1; }
[ -f "app/src/main/java/ir/iranajavidan/nader/SettingsScreen.kt" ] && echo "✅ SettingsScreen.kt" || { echo "❌ SettingsScreen.kt"; FAILED=1; }

# ۲. بررسی سرویس (اعمال تنظیمات)
echo -e "\n[۲/۴] بررسی سرویس (اعمال Mux، Fragment، Routing):"
grep -q "settingsStore.enableMux" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ Mux به سرویس اضافه شد." || { echo "❌ Mux وجود ندارد!"; FAILED=1; }
grep -q "settingsStore.enableFragment" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ Fragment به سرویس اضافه شد." || { echo "❌ Fragment وجود ندارد!"; FAILED=1; }
grep -q "settingsStore.domainStrategy" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ DomainStrategy به سرویس اضافه شد." || { echo "❌ DomainStrategy وجود ندارد!"; FAILED=1; }
grep -q "settingsStore.enableSniffing" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ Sniffing به سرویس اضافه شد." || { echo "❌ Sniffing وجود ندارد!"; FAILED=1; }

# ۳. بررسی MainActivity (اتصال به تنظیمات)
echo -e "\n[۳/۴] بررسی MainActivity.kt:"
grep -q "SettingsScreen(" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ صفحه تنظیمات به MainActivity وصل شد." || { echo "❌ اتصال تنظیمات انجام نشده!"; FAILED=1; }
grep -q "Screen.Settings" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ وضعیت Settings تعریف شده است." || { echo "❌ وضعیت Settings وجود ندارد!"; FAILED=1; }

# ۴. تست پارسر
echo -e "\n[۴/۴] تست پارسر:"
[ -f "app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt" ] && echo "✅ پارسر موجود است." || { echo "❌ پارسر وجود ندارد!"; FAILED=1; }

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها پاس شد! آماده ارسال به گیت‌هاب."
    git add .
    git commit -m "Add Settings UI (Mux, Fragment, Routing, Sniffing) and Fix ConfigManager"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ برخی تست‌ها خطا دادند. لطفاً به خروجی بالا نگاه کنید."
fi
echo "=================================================="
