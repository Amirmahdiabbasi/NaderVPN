#!/bin/bash
echo "=================================================="
echo "🔍 تست وابستگی سایفون (نسخه 2.0.42)"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی مخزن در settings.gradle.kts:"
if grep -q "Psiphon-Labs" settings.gradle.kts; then
    echo "✅ مخزن Maven سایفون اضافه شده است."
else
    echo "❌ مخزن Maven سایفون اضافه نشده است!"
    FAILED=1
fi

echo -e "\n[۲/۳] بررسی نسخه در app/build.gradle.kts:"
if grep -q "psiphontunnel:2.0.42" app/build.gradle.kts; then
    echo "✅ نسخه 2.0.42 درست است."
else
    echo "❌ نسخه سایفون درست نیست!"
    FAILED=1
fi

echo -e "\n[۳/۳] بررسی فایل‌های تست (باید پاک شده باشند):"
if [ -f "test_config.py" ]; then
    echo "❌ فایل‌های تست هنوز وجود دارند!"
    FAILED=1
else
    echo "✅ فایل‌های تست پاک شده‌اند."
fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها پاس شدند. در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Fix Psiphon Maven repository and version, cleanup test files"
    git push origin main
    echo "🚀 ارسال انجام شد. به تب Actions بروید."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی را بررسی کنید."
fi
echo "=================================================="
