#!/bin/bash
echo "=================================================="
echo "🔍 تست نهایی و اصلاح‌شده: سایفون از JitPack"
echo "=================================================="
FAILED=0

# *** اصلاح: حذف علامت $ اشتباه ***
S_FILE="settings.gradle.kts"
B_FILE="app/build.gradle.kts"

echo -e "\n[۱/۴] بررسی settings.gradle.kts:"
if grep -q "jitpack.io" "$S_FILE"; then 
    echo "✅ مخزن JitPack در settings.gradle.kts وجود دارد."; 
else 
    echo "❌ JitPack در settings.gradle.kts نیست!"; 
    FAILED=1; 
fi

echo -e "\n[۲/۴] بررسی وابستگی سایفون در build.gradle.kts:"
if grep -q "com.github.Psiphon-Labs" "$B_FILE"; then 
    echo "✅ نام پکیج Psiphon (JitPack) درست است."; 
else 
    echo "❌ نام پکیج Psiphon اشتباه است!"; 
    FAILED=1; 
fi

echo -e "\n[۳/۴] بررسی وابستگی libv2ray:"
if grep -q "libv2ray.aar" "$B_FILE"; then 
    echo "✅ libv2ray.aar در Gradle موجود است."; 
else 
    echo "❌ libv2ray.aar گم شده!"; 
    FAILED=1; 
fi

echo -e "\n[۴/۴] بررسی فایل‌های اصلی پروژه:"
for f in "app/libs/libv2ray.aar" "app/src/main/assets/geoip.dat" "app/src/main/assets/geosite.dat"; do
    if [ -f "$f" ]; then 
        echo "✅ $(basename $f)"
    else 
        echo "❌ $f وجود ندارد!"; 
        FAILED=1; 
    fi
done

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Fix: Use JitPack for Psiphon library (Verified)"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
