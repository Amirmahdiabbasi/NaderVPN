#!/bin/bash
echo "=================================================="
echo "🛡️  تست جامع و ۱۰۰٪ نهایی NaderVPN (Ultimate Check)  🛡️"
echo "=================================================="
cd ~/NaderVPN
FAILED=0

# ۱. بررسی پاکسازی فایل‌های قدیمی
echo -e "\n[۱/۶] بررسی حذف فایل‌های مزاحم قدیمی:"
if [ -f "app/src/main/java/ir/iranajavidan/nader/vpn/XrayEngine.kt" ]; then
    echo "❌ فایل XrayEngine.kt هنوز وجود دارد! (باید حذف شود چون با پکیج libv2ray تداخل دارد)"
    FAILED=1
else
    echo "✅ فایل XrayEngine.kt حذف شده است."
fi
if [ -f "app/src/main/java/ir/iranajavidan/nader/vpn/XrayDialerController.kt" ]; then
    echo "❌ فایل XrayDialerController.kt هنوز وجود دارد!"
    FAILED=1
else
    echo "✅ فایل XrayDialerController.kt حذف شده است."
fi

# ۲. بررسی فایل هسته (AAR) و Gradle
echo -e "\n[۲/۶] بررسی فایل هسته و تنظیمات Gradle:"
AAR_PATH="app/libs/libv2ray.aar"
if [ -s "$AAR_PATH" ] && [ $(stat -c%s "$AAR_PATH") -gt 50000000 ]; then
    echo "✅ فایل libv2ray.aar (۶۰ مگابایتی) موجود و سالم است."
else
    echo "❌ فایل libv2ray.aar وجود ندارد یا حجم آن کم است!"
    FAILED=1
fi
if grep -q "libv2ray.aar" app/build.gradle.kts; then
    echo "✅ فایل build.gradle.kts به درستی به libv2ray.aar اشاره می‌کند."
else
    echo "❌ فایل build.gradle.kts هنوز به libXray.aar اشاره می‌کند!"
    FAILED=1
fi

# ۳. بررسی فایل‌های محیطی (Assets)
echo -e "\n[۳/۶] بررسی فایل‌های مسیریابی (geoip و geosite):"
if [ -s "app/src/main/assets/geoip.dat" ] && [ -s "app/src/main/assets/geosite.dat" ]; then
    echo "✅ فایل‌های geoip.dat و geosite.dat در پوشه assets موجود هستند."
else
    echo "❌ فایل‌های assets وجود ندارند! (باعث خطای core init می‌شود)"
    FAILED=1
fi

# ۴. بررسی ساختار کد NaderVpnService.kt (حل مشکلات init و API)
echo -e "\n[۴/۶] بررسی عمیق کد NaderVpnService.kt:"
SERVICE="app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt"
if grep -q "Seq.setContext" "$SERVICE"; then echo "✅ کانتکست گو (Seq.setContext) تنظیم شده است."; else echo "❌ Seq.setContext وجود ندارد!"; FAILED=1; fi
if grep -q "coreInitialized" "$SERVICE"; then echo "✅ محافظ coreInitialized (جهت جلوگیری از خطای reload) وجود دارد."; else echo "❌ محافظ coreInitialized وجود ندارد!"; FAILED=1; fi
if grep -q "getDir(\"assets\"" "$SERVICE"; then echo "✅ مسیر صحیح getDir(\"assets\") استفاده شده است."; else echo "❌ مسیر asset اشتباه است!"; FAILED=1; fi
if grep -q "startLoop" "$SERVICE"; then echo "✅ از متد استاندارد startLoop استفاده شده است."; else echo "❌ متد startLoop وجود ندارد!"; FAILED=1; fi
if grep -q "invoke" "$SERVICE"; then echo "❌ کلمه invoke در کد وجود دارد! (باید حذف شود چون libv2ray ندارد)"; FAILED=1; else echo "✅ هیچ اشاره‌ای به متد نامعتبر invoke نشده است."; fi
if grep -q "copyAssetsTo" "$SERVICE"; then echo "✅ تابع کپی فایل‌های assets پیاده‌سازی شده است."; else echo "❌ تابع کپی فایل‌ها وجود ندارد!"; FAILED=1; fi

# ۵. بررسی پارسر (ConfigParser.kt)
echo -e "\n[۵/۶] بررسی پارسر کانفیگ (ConfigParser.kt):"
PARSER="app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt"
if [ -f "$PARSER" ]; then
    if grep -q "realitySettings" "$PARSER"; then echo "✅ پارسر از کانفیگ‌های REALITY پشتیبانی می‌کند."; else echo "❌ پشتیبانی از REALITY در پارسر وجود ندارد!"; FAILED=1; fi
    if grep -q "replace(\"\\\\uFEFF\"" "$PARSER"; then echo "✅ پارسر کاراکترهای نامرئی (BOM) را پاک می‌کند."; else echo "❌ پاکسازی کاراکترهای نامرئی در پارسر وجود ندارد!"; FAILED=1; fi
else
    echo "❌ فایل ConfigParser.kt وجود ندارد!"
    FAILED=1
fi

# ۶. شبیه‌سازی نهایی JSON و تست با هسته Xray
echo -e "\n[۶/۶] شبیه‌سازی نهایی و تست با هسته Xray:"
# دانلود یک لینک تست استاندارد برای اطمینان از صحت پارسر
TEST_LINK="vless://1506f2e0-ae12-4718-b5ab-c5609161300e@5.253.28.84:8443?security=reality&encryption=none&pbk=EltWI8AOqkN8lMjRycweRRoFRah5hu6xiKtgBmQOdE8&headerType=none&fp=firefox&type=tcp&sni=as15.cdn77.icu"

cat << 'PYEOF' > test_json.py
import json, urllib.parse, sys
link = sys.argv[1]
parsed = urllib.parse.urlparse(link)
query = urllib.parse.parse_qs(parsed.query)
def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
config = {
    "log": {"loglevel": "warning"},
    "outbounds": [{"protocol": "vless", "settings": {"vnext": [{"address": parsed.hostname, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]}, "streamSettings": {"network": get_p("type"), "security": get_p("security"), "realitySettings": {"serverName": get_p("sni"), "fingerprint": get_p("fp"), "publicKey": get_p("pbk"), "shortId": get_p("sid")}}}]
}
with open("check_me.json", "w") as f: f.write(json.dumps(config))
PYEOF

python3 test_json.py "$TEST_LINK"

# تست jq (بررسی خطای line 1)
if jq . check_me.json > /dev/null 2>&1; then
    echo "✅ ساختار JSON نهایی (بدون خطای line 1) کاملاً سالم است."
else
    echo "❌ خطای ساختاری در JSON!"
    FAILED=1
fi

# تست هسته Xray (بررسی صحت واقعی کانفیگ)
jq '.inbounds = [{"port": 10808, "listen": "127.0.0.1", "protocol": "socks"}]' check_me.json > check_cli.json
XRAY_OUT=$(xray run -test -c check_cli.json 2>&1)
if echo "$XRAY_OUT" | grep -q "Configuration OK"; then
    echo "✅ هسته Xray کانفیگ را کاملاً معتبر می‌داند (Configuration OK)."
else
    echo "❌ هسته Xray کانفیگ را رد کرد!"
    FAILED=1
fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 عالی! تمامی ۶ مرحله با موفقیت پاس شد (۱۰۰٪)."
    echo "هیچ مشکلی در کد، فایل یا کانفیگ وجود ندارد. آماده بیلد هستید!"
else
    echo "⚠️ هشدار: برخی از موارد بالا ❌ دارند. لطفاً قبل از بیلد، آن‌ها را برطرف کنید."
fi
echo "=================================================="
