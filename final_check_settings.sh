#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی: رفع خطا و آماده‌سازی نسخه Final"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۴] بررسی وجود قابلیت‌ها در MainActivity.kt:"
if grep -q "onConfigExport" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ دکمه Export کانفیگ وجود دارد."; else echo "❌ دکمه Export وجود ندارد!"; FAILED=1; fi
if grep -q "ClipData.newPlainText" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ کد کپی کانفیگ وجود دارد."; else echo "❌ کد کپی وجود ندارد!"; FAILED=1; fi

echo -e "\n[۲/۴] بررسی تعادل آکولادها در MainActivity.kt:"
OPEN=$(grep -o "{" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt | wc -l)
CLOSE=$(grep -o "}" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt | wc -l)
if [ "$OPEN" -eq "$CLOSE" ]; then echo "✅ تعادل آکولادها برقرار است ($OPEN)."; else echo "❌ عدم تعادل: باز=$OPEN, بسته=$CLOSE"; FAILED=1; fi

echo -e "\n[۳/۴] بررسی سایر فایل‌های حیاتی:"
for f in "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt" "app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt" "app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt"; do
    [ -f "$f" ] && echo "✅ $(basename $f)" || { echo "❌ $(basename $f) وجود ندارد!"; FAILED=1; }
done

echo -e "\n[۴/۴] بررسی Gradle (ZXing):"
grep -q "zxing-android-embedded" app/build.gradle.kts && echo "✅ کتابخانه ZXing موجود است." || { echo "❌ ZXing وجود ندارد!"; FAILED=1; }

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال نسخه نهایی به گیت‌هاب..."
    git add .
    git commit -m "Final Version: Complete UI, Smart Routing, QR, Sub, Export"
    git push origin main
    echo "🚀 ارسال انجام شد. منتظر بیلد نهایی باشید."
else
    echo "⚠️ خطاهایی وجود دارد. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
