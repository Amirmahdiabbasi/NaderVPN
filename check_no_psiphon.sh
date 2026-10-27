#!/bin/bash
echo "=================================================="
echo "🛡️  تست: فقط Xray + رفع تلگرام (بدون سایفون)"
echo "=================================================="
FAILED=0

# ۱. بررسی عدم وجود سایفون
echo -e "\n[۱/۴] بررسی عدم وجود سایفون:"
if grep -q "psiphontunnel" app/build.gradle.kts; then echo "❌ سایفون هنوز در Gradle است!"; FAILED=1; else echo "✅ سایفون در Gradle نیست."; fi
if grep -q "PSIPHON" app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt; then echo "❌ حالت PSIPHON هنوز در SettingsStore است!"; FAILED=1; else echo "✅ حالت PSIPHON حذف شده است."; fi
if grep -q "startPsiphon" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "❌ تابع سایفون هنوز در سرویس است!"; FAILED=1; else echo "✅ کد سایفون از سرویس حذف شده است."; fi

# ۲. بررسی رفع مشکل تلگرام (Sniffing)
echo -e "\n[۲/۴] بررسی Sniffing برای تلگرام:"
if grep -q 'put("sniffing"' app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "✅ تزریق Sniffing انجام می‌شود."; else echo "❌ Sniffing تزریق نمی‌شود!"; FAILED=1; fi
if grep -q 'put("quic")' app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "✅ پروتکل QUIC (تلگرام) در Sniffing فعال است."; else echo "❌ QUIC در Sniffing نیست!"; FAILED=1; fi

# ۳. بررسی تعادل آکولادها
echo -e "\n[۳/۴] بررسی تعادل آکولادها:"
for f in "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt" "app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt" "app/src/main/java/ir/iranajavidan/nader/SettingsScreen.kt"; do
    OPEN=$(grep -o "{" "$f" | wc -l)
    CLOSE=$(grep -o "}" "$f" | wc -l)
    if [ "$OPEN" -eq "$CLOSE" ]; then echo "✅ $(basename $f) ($OPEN)"; else echo "❌ عدم تعادل در $(basename $f)"; FAILED=1; fi
done

# ۴. بررسی فایل‌ها
echo -e "\n[۴/۴] بررسی وجود فایل‌ها:"
[ -f "app/src/main/java/ir/iranajavidan/nader/vpn/XrayEngine.kt" ] && echo "✅ XrayEngine.kt" || { echo "❌ XrayEngine.kt"; FAILED=1; }

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند. در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Fix Telegram (Sniffing/QUIC) and temporarily remove Psiphon for testing"
    git push origin main
    echo "🚀 ارسال انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد."
fi
echo "=================================================="
