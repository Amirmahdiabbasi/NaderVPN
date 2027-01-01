#!/usr/bin/env bash
set -uo pipefail

cd "$HOME/NaderVPN" || exit 2

echo "=================================================="
echo "🛡️  تست هماهنگ: اندروید (Pure Xray) + هسته Xray"
echo "=================================================="
FAILED=0
CORE_SMOKE="$HOME/nader-core/smoke_xray.sh"
LOG_DIR="$HOME/nader-core/logs"
mkdir -p "$LOG_DIR"

echo -e "\n[۱/۴] بررسی حذف سایفون:"
[ ! -f "app/libs/ca.psiphon.aar" ] && echo "✅ فایل سایفون حذف شد." || { echo "❌ فایل سایفون هنوز وجود دارد!"; FAILED=1; }
grep -q "psiphon" app/build.gradle.kts 2>/dev/null && { echo "❌ سایفون هنوز در Gradle است!"; FAILED=1; } || echo "✅ سایفون از Gradle حذف شد."

echo -e "\n[۲/۴] بررسی MainActivity:"
grep -q "import androidx.compose.foundation.BorderStroke" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt 2>/dev/null && echo "✅ ایمپورت BorderStroke وجود دارد." || { echo "❌ ایمپورت BorderStroke نیست!"; FAILED=1; }
grep -q "private fun cancelConnect()" app/src/main/java/ir/iranajavidan/nader/MainActivity.kt 2>/dev/null && echo "✅ تابع لغو اتصال موجود است." || { echo "❌ تابع لغو نیست!"; FAILED=1; }

echo -e "\n[۳/۴] تست تعادل آکولادها (پایتون):"
BRACES_HELPER="$LOG_DIR/check_braces.py"
cat << 'PYEOF' > "$BRACES_HELPER"
import sys
def check_braces(filename):
    with open(filename, 'r', encoding='utf-8', errors='replace') as f: lines = f.readlines()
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
        try:
            depth = check_braces(f)
        except FileNotFoundError:
            print(f"❌ {f}: فایل یافت نشد"); failed = True; continue
        if depth != 0: print(f"❌ {f}: عدم تعادل (اختلاف: {depth})"); failed = True
        else: print(f"✅ {f}: تعادل برقرار است")
    if failed: sys.exit(1)
PYEOF
python3 "$BRACES_HELPER" \
  app/src/main/java/ir/iranajavidan/nader/MainActivity.kt \
  app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt || FAILED=1

echo -e "\n[۴/۴] تست هسته Xray (smoke_xray.sh):"
SMOKE_RC=0
if [ "${SKIP_XRAY_SMOKE:-0}" = "1" ]; then
  echo "⏭️ رد شد (SKIP_XRAY_SMOKE=1)"
elif [ -x "$CORE_SMOKE" ]; then
  "$CORE_SMOKE" >"$LOG_DIR/smoke_from_final.log" 2>&1
  SMOKE_RC=$?
  cat "$LOG_DIR/smoke_from_final.log"
  if [ "$SMOKE_RC" -ne 0 ]; then
    echo "RESULT: FAIL_XRAY_SMOKE (rc=$SMOKE_RC)"
    FAILED=1
  else
    echo "RESULT: PASS_XRAY_SMOKE (rc=0)"
  fi
else
  echo "⚠️ $CORE_SMOKE یافت نشد یا قابل‌اجرا نیست."
  SMOKE_RC=2
  FAILED=1
fi

echo "=================================================="
if [ "$FAILED" -eq 0 ]; then
  echo "🎉 تمام تست‌ها ۱۰۰٪ پاس شدند (بدون push خودکار)."
  if [ "${AUTO_PUSH:-0}" = "1" ]; then
    git add .
    git commit -m "Pure Xray Final: Remove Psiphon, Fix UI Cancel & Icon, Ensure Compilation" || true
    git push origin main
    echo "🚀 ارسال به گیت‌هاب انجام شد."
  fi
  exit 0
else
  echo "⚠️ خطاهایی وجود دارد. ارسال انجام نشد."
  [ "$SMOKE_RC" -ne 0 ] && exit "$SMOKE_RC"
  exit 1
fi
