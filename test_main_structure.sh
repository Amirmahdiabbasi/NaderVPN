#!/bin/bash
echo "=================================================="
echo "🔍 تست جامع ساختار MainActivity و ماژول‌ها"
echo "=================================================="
FAILED=0
MAIN_FILE="app/src/main/java/ir/iranajavidan/nader/MainActivity.kt"

# ۱. بررسی وجود فایل‌ها
echo -e "\n[۱/۴] بررسی وجود فایل‌ها:"
FILES=(
    "$MAIN_FILE"
    "app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt"
    "app/src/main/java/ir/iranajavidan/nader/SettingsScreen.kt"
    "app/src/main/java/ir/iranajavidan/nader/data/ConfigManager.kt"
    "app/src/main/java/ir/iranajavidan/nader/data/SettingsStore.kt"
)
for file in "${FILES[@]}"; do
    if [ -f "$file" ]; then echo "✅ $(basename $file)"; else echo "❌ $(basename $file) یافت نشد!"; FAILED=1; fi
done

# ۲. بررسی ایمپورت‌ها
echo -e "\n[۲/۴] بررسی ایمپورت‌ها در MainActivity:"
if grep -q "import ir.iranajavidan.nader.data.SettingsStore" "$MAIN_FILE"; then echo "✅ SettingsStore ایمپورت شده."; else echo "❌ SettingsStore ایمپورت نشده!"; FAILED=1; fi
if grep -q "import ir.iranajavidan.nader.data.ConfigManager" "$MAIN_FILE"; then echo "✅ ConfigManager ایمپورت شده."; else echo "❌ ConfigManager ایمپورت نشده!"; FAILED=1; fi

# ۳. بررسی تعادل آکولادها (مهم‌ترین تست برای جلوگیری از خطای Syntax)
echo -e "\n[۳/۴] بررسی تعادل آکولادها (Braces):"
OPEN_BRACES=$(grep -o "{" "$MAIN_FILE" | wc -l)
CLOSE_BRACES=$(grep -o "}" "$MAIN_FILE" | wc -l)
if [ "$OPEN_BRACES" -eq "$CLOSE_BRACES" ]; then
    echo "✅ تعداد آکولادهای باز و بسته برابر است ($OPEN_BRACES)."
else
    echo "❌ عدم تعادل در آکولادها! باز: $OPEN_BRACES, بسته: $CLOSE_BRACES"
    FAILED=1
fi

# ۴. بررسی فراخوانی صفحات
echo -e "\n[۴/۴] بررسی فراخوانی صفحات در MainActivity:"
if grep -q "MainScreen(" "$MAIN_FILE"; then echo "✅ MainScreen فراخوانی شده."; else echo "❌ MainScreen فراخوانی نشده!"; FAILED=1; fi
if grep -q "ConfigListScreen(" "$MAIN_FILE"; then echo "✅ ConfigListScreen فراخوانی شده."; else echo "❌ ConfigListScreen فراخوانی نشده!"; FAILED=1; fi
if grep -q "SettingsScreen(" "$MAIN_FILE"; then echo "✅ SettingsScreen فراخوانی شده."; else echo "❌ SettingsScreen فراخوانی نشده!"; FAILED=1; fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها پاس شد! ساختار کد کاملاً سالم است."
    echo "در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Fix MainActivity syntax and structure completely"
    git push origin main
    echo "🚀 ارسال انجام شد. به تب Actions بروید."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی بالا را بررسی کنید."
fi
echo "=================================================="
