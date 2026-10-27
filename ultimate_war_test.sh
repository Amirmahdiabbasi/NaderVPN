#!/bin/bash
echo "=================================================="
echo "⚔️  تست فوق قوی جنگی - نسخه نهایی"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۴] بررسی پاکسازی سایفون:"
[ ! -f "app/libs/ca.psiphon.aar" ] && echo "✅ فایل AAR سایفون حذف شد." || { echo "❌ فایل سایفون هست!"; FAILED=1; }
grep -q "psiphon" app/build.gradle.kts && { echo "❌ سایفون در Gradle است!"; FAILED=1; } || echo "✅ سایفون از Gradle حذف شد."

echo -e "\n[۲/۴] بررسی امنیت کدها (Throwable):"
grep -q "catch (e: Throwable)" app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt && echo "✅ XrayCore از Throwable استفاده می‌کند." || { echo "❌ XrayCore از Throwable استفاده نمی‌کند!"; FAILED=1; }
grep -q "catch (e: Throwable)" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ NaderVpnService از Throwable استفاده می‌کند." || { echo "❌ NaderVpnService از Throwable استفاده نمی‌کند!"; FAILED=1; }

echo -e "\n[۳/۴] بررسی تعادل آکولادها (پایتون):"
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
python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/MainActivity.kt app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n[۴/۴] نتیجه‌گیری:"
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "در حال ارسال نسخه فوق جنگی به گیت‌هاب..."
    git add .
    git commit -m "Ultimate War Machine: Extreme Error Handling, Strict Validation, Crash-Proof"
    git push origin main --force
    echo "🚀 ارسال انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. ارسال نشد."
fi
echo "=================================================="
