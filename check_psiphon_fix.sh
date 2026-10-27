#!/bin/bash
echo "=================================================="
echo "🔍 تست نهایی: نسخه سایفون و مخزن Maven"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی نسخه در build.gradle.kts:"
if grep -q "psiphontunnel:2.0.41" app/build.gradle.kts; then
    echo "✅ نسخه 2.0.41 درست است."
else
    echo "❌ نسخه سایفون درست نیست!"
    FAILED=1
fi

echo -e "\n[۲/۳] بررسی مخزن در settings.gradle.kts:"
if grep -q "psiphon-tunnel-core-Android-library" settings.gradle.kts; then
    echo "✅ مخزن سایفون اضافه شده است."
else
    echo "❌ مخزن سایفون اضافه نشده است!"
    FAILED=1
fi

echo -e "\n[۳/۳] بررسی سینتکس settings.gradle.kts:"
# چک کردن اینکه خط maven داخل بلوک repositories باشد
if grep -A 5 "dependencyResolutionManagement" settings.gradle.kts | grep -q "maven { url"; then
    echo "✅ سینتکس مخزن صحیح است."
else
    echo "❌ سینتکس مخزن اشتباه است!"
    FAILED=1
fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها پاس شدند. در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Fix Psiphon version to 2.0.41 and correct Maven repository syntax"
    git push origin main
    echo "🚀 ارسال انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی را بررسی کنید."
fi
echo "=================================================="
