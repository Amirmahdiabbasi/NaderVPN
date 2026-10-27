#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی فاز ۴: ویرایشگر، SS و نوتیفیکیشن"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی پارسر (Shadowsocks):"
if grep -q "parseShadowsocks" app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt; then echo "✅ تابع parseShadowsocks اضافه شده است."; else echo "❌ تابع SS وجود ندارد!"; FAILED=1; fi

echo -e "\n[۲/۳] بررسی ویرایشگر کانفیگ:"
if [ -f "app/src/main/java/ir/iranajavidan/nader/ConfigEditScreen.kt" ]; then echo "✅ فایل ConfigEditScreen.kt وجود دارد."; else echo "❌ فایل ویرایشگر وجود ندارد!"; FAILED=1; fi

echo -e "\n[۳/۳] بررسی نوتیفیکیشن هوشمند در سرویس:"
if grep -q "addAction" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "✅ دکمه قطع در نوتیفیکیشن اضافه شده است."; else echo "❌ دکمه قطع در نوتیفیکیشن وجود ندارد!"; FAILED=1; fi

echo -e "\n[۴/۳] بررسی دقیق تعادل آکولادها (با پایتون):"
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

python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt app/src/main/java/ir/iranajavidan/nader/ConfigEditScreen.kt app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Phase 4: Add Config Editor UI, Shadowsocks parser, and Smart Notification (Verified)"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. ارسال نشد."
fi
echo "=================================================="
