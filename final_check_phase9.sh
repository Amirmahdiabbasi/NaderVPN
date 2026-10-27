#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی فاز ۹: رنگ دکمه‌ها و آیکون برنامه"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی رنگ دکمه‌ها در ConfigListScreen:"
grep -q "0xFF00E5FF" app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt && echo "✅ رنگ QR تنظیم شد." || { echo "❌ رنگ QR مشکل دارد!"; FAILED=1; }
grep -q "0xFFE040FB" app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt && echo "✅ رنگ ساب تنظیم شد." || { echo "❌ رنگ ساب مشکل دارد!"; FAILED=1; }
grep -q "0xFFFF5252" app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt && echo "✅ رنگ کلیپ‌بورد تنظیم شد." || { echo "❌ رنگ کلیپ‌بورد مشکل دارد!"; FAILED=1; }

echo -e "\n[۲/۳] بررسی آیکون برنامه:"
if [ -f "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" ]; then echo "✅ آیکون برنامه تنظیم شده است."; else echo "❌ آیکون برنامه تنظیم نشده!"; FAILED=1; fi

echo -e "\n[۳/۳] تست دقیق تعادل آکولادها (پایتون):"
cat << 'PYEOF' > check_braces.py
import sys

def check_braces(filename):
    with open(filename, 'r') as f: lines = f.readlines()
    depth = 0; in_string = False; in_single_comment = False; in_multiline_comment = False
    for line in lines:
        i = 0
        while i < len(line):
            char = line[i]; next_char = line[i+1] if i+1 < len(line) else ''
            if in_multiline_comment:
                if char == '*' and next_char == '/': in_multiline_comment = False; i += 1
            elif in_single_comment: pass
            elif in_string:
                if char == '\\': i += 1
                elif char == '"': in_string = False
            elif char == '/' and next_char == '/': in_single_comment = True; i += 1
            elif char == '/' and next_char == '*': in_multiline_comment = True; i += 1
            elif char == '"': in_string = True
            elif char == '{': depth += 1
            elif char == '}': depth -= 1
            i += 1
        in_single_comment = False
    return depth

if __name__ == "__main__":
    files = sys.argv[1:]; failed = False
    for f in files:
        depth = check_braces(f)
        if depth != 0: print(f"❌ {f}: عدم تعادل (اختلاف: {depth})"); failed = True
        else: print(f"✅ {f}: تعادل برقرار است")
    if failed: sys.exit(1)
PYEOF

python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt app/src/main/java/ir/iranajavidan/nader/MainActivity.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Phase 9: Fix Button Colors (Readability in Dark Mode) and Set App Launcher Icon"
    git push origin main
    echo "🚀 ارسال انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. ارسال نشد."
fi
echo "=================================================="
