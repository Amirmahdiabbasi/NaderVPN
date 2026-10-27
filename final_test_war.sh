#!/bin/bash
echo "=================================================="
echo "⚔️  تست فوق قوی نهایی (قبل از پوش)"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۴] بررسی فایل‌ها:"
FILES=(
    "app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt"
    "app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt"
    "app/src/main/java/ir/iranajavidan/nader/LogScreen.kt"
    "app/src/main/java/ir/iranajavidan/nader/MainActivity.kt"
)
for f in "${FILES[@]}"; do
    [ -f "$f" ] && echo "✅ $(basename $f)" || { echo "❌ $(basename $f) وجود ندارد!"; FAILED=1; }
done

echo -e "\n[۲/۴] بررسی ایمپورت‌های حیاتی در LogScreen:"
grep -q "import androidx.compose.runtime.getValue" app/src/main/java/ir/iranajavidan/nader/LogScreen.kt && echo "✅ getValue ایمپورت شده." || { echo "❌ getValue نیست!"; FAILED=1; }
grep -q "val logs by XrayCore.logs.collectAsState()" app/src/main/java/ir/iranajavidan/nader/LogScreen.kt && echo "✅ collectAsState استفاده شده." || { echo "❌ collectAsState استفاده نشده!"; FAILED=1; }

echo -e "\n[۳/۴] بررسی امنیت کد (Throwable):"
grep -q "catch (e: Throwable)" app/src/main/java/ir/iranajavidan/nader/vpn/XrayCore.kt && echo "✅ XrayCore از Throwable استفاده می‌کند." || { echo "❌ XrayCore از Throwable استفاده نمی‌کند!"; FAILED=1; }
grep -q "catch (e: Throwable)" app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt && echo "✅ NaderVpnService از Throwable استفاده می‌کند." || { echo "❌ NaderVpnService از Throwable استفاده نمی‌کند!"; FAILED=1; }

echo -e "\n[۴/۴] تست تعادل آکولادها (پایتون):"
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
python3 check_braces.py "${FILES[@]}"
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    git add .
    git commit -m "Ultimate War Machine: Fix LogScreen, Restore Logs, Crash-Proof"
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
else
    echo "⚠️ خطاهایی وجود دارد. ارسال نشد."
fi
echo "=================================================="
