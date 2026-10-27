#!/bin/bash
echo "=================================================="
echo "🛡️  تست جامع نهایی: عکس، سایفون، و رفع TUN"
echo "=================================================="
FAILED=0

# ۱. بررسی فایل‌ها و تصاویر
echo -e "\n[۱/۶] بررسی فایل‌ها و تصاویر:"
[ -f "app/src/main/res/drawable/bg_image.jpg" ] && echo "✅ bg_image.jpg" || { echo "❌ bg_image.jpg"; FAILED=1; }
[ -f "app/src/main/res/drawable/logo_image.png" ] && echo "✅ logo_image.png" || { echo "❌ logo_image.png"; FAILED=1; }
[ -f "app/src/main/java/ir/iranajavidan/nader/vpn/PsiphonManager.kt" ] && echo "✅ PsiphonManager.kt" || { echo "❌ PsiphonManager.kt"; FAILED=1; }

# ۲. بررسی عدم تداخل TUN
echo -e "\n[۲/۶] بررسی عدم تزریق دستی TUN:"
if grep -q 'xrayJson.put("inbounds"' app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then
    echo "❌ تزریق دستی inbounds وجود دارد!"; FAILED=1
else
    echo "✅ تزریق دستی TUN حذف شده است."
fi

# ۳. بررسی Gradle (سایفون)
echo -e "\n[۳/۶] بررسی وابستگی سایفون:"
grep -q "psiphontunnel" app/build.gradle.kts && echo "✅ سایفون در Gradle است." || { echo "❌ سایفون در Gradle نیست!"; FAILED=1; }

# ۴. بررسی SettingsStore (حالت‌ها)
echo -e "\n[۴/۶] بررسی حالت‌ها در SettingsStore:"
grep -q "var mode" app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt && echo "✅ Mode تعریف شده." || { echo "❌ Mode نیست!"; FAILED=1; }
grep -q "psiphonHost" app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt && echo "✅ پروکسی دستی تعریف شده." || { echo "❌ پروکسی دستی نیست!"; FAILED=1; }

# ۵. بررسی MainActivity (استفاده از عکس)
echo -e "\n[۵/۶] بررسی عکس‌ها در UI:"
grep -q "painterResource(id = R.drawable.bg_image)" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ عکس پس‌زمینه استفاده شده." || { echo "❌ عکس پس‌زمینه نیست!"; FAILED=1; }
grep -q "painterResource(id = R.drawable.logo_image)" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ عکس لوگو استفاده شده." || { echo "❌ عکس لوگو نیست!"; FAILED=1; }

# ۶. بررسی تعادل آکولادها
echo -e "\n[۶/۶] بررسی تعادل آکولادها:"
for f in "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt" "app/src/main/java/ir/iranajavidan/nader/MainActivity.kt" "app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt"; do
    OPEN=$(grep -o "{" "$f" | wc -l)
    CLOSE=$(grep -o "}" "$f" | wc -l)
    if [ "$OPEN" -eq "$CLOSE" ]; then echo "✅ $(basename $f) ($OPEN)"; else echo "❌ عدم تعادل در $(basename $f)"; FAILED=1; fi
done

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Ultimate Build: Add Images, Psiphon integration, and TUN fix"
    git push origin main
    echo "🚀 ارسال انجام شد. به تب Actions بروید."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی را بررسی کنید."
fi
echo "=================================================="
