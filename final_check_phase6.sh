#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی فاز ۶: پینگ گروهی و لاگ‌ها"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۳] بررسی فایل‌های جدید:"
[ -f "app/src/main/java/ir/iranajavidan/nader/LogScreen.kt" ] && echo "✅ LogScreen.kt" || { echo "❌ LogScreen.kt وجود ندارد!"; FAILED=1; }
[ -f "app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt" ] && echo "✅ XrayCore.kt" || { echo "❌ XrayCore.kt وجود ندارد!"; FAILED=1; }

echo -e "\n[۲/۳] بررسی کدهای کلیدی:"
grep -q "onPingAll" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ منطق Ping All اضافه شده." || { echo "❌ منطق Ping All وجود ندارد!"; FAILED=1; }
grep -q "Screen.Logs ->" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt && echo "✅ صفحه لاگ به MainActivity وصل شده." || { echo "❌ اتصال لاگ انجام نشده!"; FAILED=1; }

echo -e "\n[۳/۳] تست دقیق تعادل آکولادها (با پایتون):"
cat << 'PYEOF' > check_braces.py
import sys

def check_braces(filename):
    with open(filename, 'r') as f:
        lines = f.readlines()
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

python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/MainActivity.kt app/src/main/java/ir/iranajavidan/nader/LogScreen.kt app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال به گیت‌هاب..."
    git add .
    git commit -m "Phase 6: Add Ping All, Live Xray Logs, and Core Logging (Verified)"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. ارسال نشد."
fi
echo "=================================================="
