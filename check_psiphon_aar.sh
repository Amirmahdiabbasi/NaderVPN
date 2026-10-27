#!/bin/bash
echo "=================================================="
echo "🔍 تست نهایی: سایفون با فایل AAR مستقیم"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی فایل AAR سایفون:"
if [ -f "app/libs/ca.psiphon.aar" ] && [ $(stat -c%s "app/libs/ca.psiphon.aar") -gt 10000000 ]; then
    echo "✅ فایل ca.psiphon.aar موجود و حجم آن مناسب است ($(du -h app/libs/ca.psiphon.aar | cut -f1))."
else
    echo "❌ فایل ca.psiphon.aar وجود ندارد یا حجمش کم است!"
    FAILED=1
fi

echo -e "\n[۲/۳] بررسی وابستگی در Gradle:"
if grep -q "ca.psiphon.aar" app/build.gradle.kts; then
    echo "✅ فایل ca.psiphon.aar به Gradle اضافه شده است."
else
    echo "❌ فایل ca.psiphon.aar در Gradle نیست!"
    FAILED=1
fi

echo -e "\n[۳/۳] بررسی فایل‌های اصلی:"
for f in "app/libs/libv2ray.aar" "app/src/main/res/drawable/bg_image.jpg" "app/src/main/res/drawable/logo_image.png"; do
    if [ -f "$f" ]; then echo "✅ $(basename $f)"; else echo "❌ $(basename $f) وجود ندارد!"; FAILED=1; fi
done

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Add Psiphon via official AAR file (stable method)"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد."
fi
echo "=================================================="
