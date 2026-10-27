#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی فاز ۵ (Final Pre-flight Check)"
echo "=================================================="
FAILED=0

# ۱. بررسی فایل‌های اصلی
echo -e "\n[۱/۴] بررسی فایل‌های اصلی:"
for f in "app/src/main/java/ir/iranajavidan/nader/SplashScreen.kt" "app/src/main/java/ir/iranajavidan/nader/ConfigEditScreen.kt" "app/src/main/java/ir/iranajavidan/nader/AppListScreen.kt"; do
    [ -f "$f" ] && echo "✅ $(basename $f)" || { echo "❌ $(basename $f) وجود ندارد!"; FAILED=1; }
done

# ۲. بررسی کتابخانه‌ها
echo -e "\n[۲/۴] بررسی Gradle:"
grep -q "zxing-android-embedded" app/build.gradle.kts && echo "✅ ZXing" || { echo "❌ ZXing"; FAILED=1; }
grep -q "libv2ray.aar" app/build.gradle.kts && echo "✅ libv2ray.aar" || { echo "❌ libv2ray.aar"; FAILED=1; }

# ۳. بررسی کدهای کلیدی
echo -e "\n[۳/۴] بررسی کدهای کلیدی:"
grep -q "Screen.EditConfig ->" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ صفحه ویرایشگر به MainActivity وصل است." || { echo "❌ اتصال ویرایشگر انجام نشده!"; FAILED=1; }
grep -q "Screen.Splash ->" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ اسپلش اسکرین به MainActivity وصل است." || { echo "❌ اتصال اسپلش انجام نشده!"; FAILED=1; }
grep -q "addAction" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ دکمه قطع در نوتیفیکیشن وجود دارد." || { echo "❌ دکمه قطع وجود ندارد!"; FAILED=1; }

# ۴. تست دقیق آکولادها با پایتون
echo -e "\n[۴/۴] تست دقیق تعادل آکولادها (با پایتون):"
cat << 'PYEOF' > check_braces.py
import sys

def check_braces(filename):
    with open(filename, 'r') as f:
        lines = f.readlines()

    depth = 0
    in_string = False
    in_single_comment = False
    in_multiline_comment = False

    for line in lines:
        i = 0
        while i < len(line):
            char = line[i]
            next_char = line[i+1] if i+1 < len(line) else ''

            if in_multiline_comment:
                if char == '*' and next_char == '/':
                    in_multiline_comment = False
                    i += 1
            elif in_single_comment:
                pass
            elif in_string:
                if char == '\\':
                    i += 1
                elif char == '"':
                    in_string = False
            elif char == '/' and next_char == '/':
                in_single_comment = True
                i += 1
            elif char == '/' and next_char == '*':
                in_multiline_comment = True
                i += 1
            elif char == '"':
                in_string = True
            elif char == '{':
                depth += 1
            elif char == '}':
                depth -= 1

            i += 1
        in_single_comment = False

    return depth

if __name__ == "__main__":
    files = sys.argv[1:]
    failed = False
    for f in files:
        depth = check_braces(f)
        if depth != 0:
            print(f"❌ {f}: عدم تعادل (اختلاف: {depth})")
            failed = True
        else:
            print(f"✅ {f}: تعادل برقرار است")
    if failed:
        sys.exit(1)
PYEOF

python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/MainActivity.kt app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt app/src/main/java/ir/iranajavidan/nader/SettingsScreen.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال نسخه نهایی به گیت‌هاب..."
    git add .
    git commit -m "Phase 5 (Final): Add Splash Screen, Config Editor, and Final UI Polish"
    git push origin main
    echo "🚀 ارسال انجام شد. این نسخه نهایی (Final) است."
else
    echo "⚠️ خطاهایی وجود دارد. به گیت‌هاب ارسال نشد."
fi
echo "=================================================="
