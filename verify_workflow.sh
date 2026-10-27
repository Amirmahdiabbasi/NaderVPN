#!/bin/bash
echo "=================================================="
echo "🔍 تست جامع فایل Workflow (قبل از ارسال به گیت‌هاب)"
echo "=================================================="
FAILED=0
FILE=".github/workflows/build.yml"

# ۱. بررسی وجود فایل
if [ ! -f "$FILE" ]; then
    echo "❌ فایل build.yml وجود ندارد!"
    exit 1
fi

# ۲. بررسی حذف اکشن خراب
echo -e "\n[۱/۴] بررسی حذف اکشن problem-causing:"
if grep -q "android-actions/setup-android" "$FILE"; then
    echo "❌ اکشن android-actions هنوز وجود دارد! (باید حذف شود)"
    FAILED=1
else
    echo "✅ اکشن android-actions با موفقیت حذف شد."
fi

# ۳. بررسی وجود مراحل ضروری
echo -e "\n[۲/۴] بررسی مراحل ضروری:"
grep -q "Accept Android SDK Licenses" "$FILE" && echo "✅ مرحله تایید لایسنس‌ها موجود است." || { echo "❌ مرحله تایید لایسنس‌ها نیست!"; FAILED=1; }
grep -q "assembleDebug" "$FILE" && echo "✅ دستور ساخت APK موجود است." || { echo "❌ دستور ساخت APK نیست!"; FAILED=1; }
grep -q "softprops/action-gh-release" "$FILE" && echo "✅ مرحله آپلود در Releases موجود است." || { echo "❌ مرحله آپلود نیست!"; FAILED=1; }

# ۴. بررسی ساختار YAML (بررسی فاصله‌ها و خطوط)
echo -e "\n[۳/۴] بررسی ساختار فایل (Indentation):"
if grep -q "^[[:space:]]*steps:" "$FILE" && grep -q "^[[:space:]]*- name:" "$FILE"; then
    echo "✅ ساختار YAML معتبر به نظر می‌رسد."
else
    echo "❌ ساختار YAML مشکل دارد!"
    FAILED=1
fi

# ۵. بررسی پاک بودن وابستگی‌ها
echo -e "\n[۴/۴] بررسی وابستگی‌های پروژه:"
grep -q "psiphontunnel" app/build.gradle.kts && echo "✅ کتابخانه سایفون در Gradle موجود است." || { echo "❌ سایفون در Gradle نیست!"; FAILED=1; }
grep -q "libv2ray.aar" app/build.gradle.kts && echo "✅ فایل libv2ray در Gradle موجود است." || { echo "❌ libv2ray در Gradle نیست!"; FAILED=1; }

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال به گیت‌هاب..."
    git add .github/workflows/build.yml
    git commit -m "Fix: Remove buggy android-actions, use pre-installed SDK"
    git push origin main
    echo "🚀 ارسال انجام شد. به تب Actions بروید."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی را بررسی کنید. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
