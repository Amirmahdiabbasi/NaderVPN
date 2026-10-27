#!/bin/bash
echo "=================================================="
echo "🛡️  تست نهایی: رفع باگ‌های UI و آیکون"
echo "=================================================="
FAILED=0

echo -e "\n[۱/۴] بررسی MainActivity.kt (دکمه لغو و وضعیت):"
if grep -q "private fun cancelConnect()" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ تابع cancelConnect اضافه شده."; else echo "❌ تابع cancelConnect وجود ندارد!"; FAILED=1; fi
if grep -q "لغو اتصال" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ متن دکمه لغو اضافه شده."; else echo "❌ متن دکمه لغو نیست!"; FAILED=1; fi
if grep -q "isConnecting.value = true" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt; then echo "✅ سینک وضعیت اتصال انجام می‌شود."; else echo "❌ سینک وضعیت وجود ندارد!"; FAILED=1; fi

echo -e "\n[۲/۴] بررسی AndroidManifest.xml (آیکون):"
if grep -q 'android:icon="@drawable/logo_image"' app/src/main/AndroidManifest.xml; then echo "✅ آیکون برنامه به لوگو تغییر کرده."; else echo "❌ آیکون برنامه تغییر نکرده!"; FAILED=1; fi

echo -e "\n[۳/۴] بررسی سرویس (ارسال خطا):"
if grep -q 'sendStateBroadcast("FAILED")' app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt; then echo "✅ ارسال وضعیت FAILED در سرویس وجود دارد."; else echo "❌ ارسال وضعیت FAILED وجود ندارد!"; FAILED=1; fi

echo -e "\n[۴/۴] تست دقیق تعادل آکولادها (پایتون):"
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

python3 check_braces.py app/src/main/java/ir/iranajavidan/nader/MainActivity.kt app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt app/src/main/java/ir/iranajavidan/nader/ConfigListScreen.kt
if [ $? -ne 0 ]; then FAILED=1; fi
rm check_braces.py

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند."
    echo "کدها آماده پوش هستند."
else
    echo "⚠️ خطاهایی وجود دارد. لطفاً خروجی را بررسی کنید."
fi
echo "=================================================="
