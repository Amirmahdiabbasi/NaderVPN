#!/bin/bash
echo "=================================================="
echo "🔍 شروع تست جامع و ۱۰۰٪ (Pre-flight Check)"
echo "=================================================="

cd ~/NaderVPN
FAILED=0

# ۱. بررسی فایل AAR
echo -e "\n[۱/۶] بررسی فایل هسته (libv2ray.aar):"
AAR_PATH="app/libs/libv2ray.aar"
if [ -f "$AAR_PATH" ]; then
    SIZE=$(stat -c%s "$AAR_PATH")
    if [ "$SIZE" -gt 50000000 ]; then
        echo "✅ فایل AAR موجود و حجم آن مناسب است ($(du -h "$AAR_PATH" | cut -f1))."
    else
        echo "❌ فایل AAR حجمش کم است ($(du -h "$AAR_PATH" | cut -f1))! لطفاً دوباره دانلود کنید."
        FAILED=1
    fi
else
    echo "❌ فایل libv2ray.aar در app/libs/ وجود ندارد!"
    FAILED=1
fi

# ۲. بررسی فایل‌های geoip و geosite
echo -e "\n[۲/۶] بررسی فایل‌های مسیریابی (Assets):"
ASSET_GEOIP="app/src/main/assets/geoip.dat"
ASSET_GEOSITE="app/src/main/assets/geosite.dat"
if [ -s "$ASSET_GEOIP" ] && [ -s "$ASSET_GEOSITE" ]; then
    echo "✅ فایل‌های geoip.dat و geosite.dat موجود هستند."
else
    echo "❌ فایل‌های assets وجود ندارند یا خالی هستند!"
    FAILED=1
fi

# ۳. بررسی کدهای کاتلین
echo -e "\n[۳/۶] بررسی کدهای سرویس (NaderVpnService.kt):"
FILE_KT="app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt"
if grep -q "Seq.setContext" "$FILE_KT"; then echo "✅ کانتکست گو (Seq.setContext) تنظیم شده است."; else echo "❌ Seq.setContext وجود ندارد!"; FAILED=1; fi
if grep -q "copyAssetsIfNeeded" "$FILE_KT"; then echo "✅ کپی فایل‌های asset (copyAssetsIfNeeded) پیاده‌سازی شده است."; else echo "❌ copyAssetsIfNeeded وجود ندارد!"; FAILED=1; fi
if grep -q "initCoreEnv" "$FILE_KT"; then echo "✅ مقداردهی محیط (initCoreEnv) انجام شده است."; else echo "❌ initCoreEnv وجود ندارد!"; FAILED=1; fi
if grep -q "startLoop" "$FILE_KT"; then echo "✅ متد استاندارد startLoop استفاده شده است."; else echo "❌ startLoop وجود ندارد!"; FAILED=1; fi

# ۴. بررسی پکیج در build.gradle
echo -e "\n[۴/۶] بررسی فایل Gradle (build.gradle.kts):"
if grep -q "libv2ray.aar" app/build.gradle.kts; then
    echo "✅ فایل gradle به درستی به libv2ray.aar اشاره می‌کند."
else
    echo "❌ فایل gradle هنوز به libXray.aar اشاره می‌کند (یا هیچ کدام)!"
    FAILED=1
fi

# ۵. شبیه‌سازی JSON و بررسی خطای نگارشی
echo -e "\n[۵/۶] شبیه‌سازی JSON نهایی:"
cat << 'PYEOF' > check_json.py
import json, urllib.parse
link = "vless://1506f2e0-ae12-4718-b5ab-c5609161300e@5.253.28.84:8443?security=reality&encryption=none&pbk=EltWI8AOqkN8lMjRycweRRoFRah5hu6xiKtgBmQOdE8&headerType=none&fp=firefox&type=tcp&sni=as15.cdn77.icu"
parsed = urllib.parse.urlparse(link)
query = urllib.parse.parse_qs(parsed.query)
def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
config = {
    "log": {"loglevel": "warning"},
    "outbounds": [{"protocol": "vless", "settings": {"vnext": [{"address": parsed.hostname, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]}, "streamSettings": {"network": get_p("type"), "security": get_p("security"), "realitySettings": {"serverName": get_p("sni"), "fingerprint": get_p("fp"), "publicKey": get_p("pbk"), "shortId": get_p("sid")}}}]
}
with open("test_final.json", "w") as f: f.write(json.dumps(config))
PYEOF
python3 check_json.py
if jq . test_final.json > /dev/null 2>&1; then
    echo "✅ ساختار JSON کاملاً سالم است (بدون خطای line 1)."
else
    echo "❌ ساختار JSON مشکل دارد!"
    FAILED=1
fi

# ۶. تست کانفیگ با هسته Xray
echo -e "\n[۶/۶] تست کانفیگ با هسته Xray:"
jq '.inbounds = [{"port": 10808, "listen": "127.0.0.1", "protocol": "socks"}]' test_final.json > test_cli.json
OUTPUT=$(xray run -test -c test_cli.json 2>&1)
if echo "$OUTPUT" | grep -q "Configuration OK"; then
    echo "✅ کانفیگ برای هسته Xray کاملاً معتبر است (Configuration OK)."
else
    echo "❌ خطا در کانفیگ هسته Xray!"
    echo "$OUTPUT"
    FAILED=1
fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تبریک! تمامی تست‌ها با موفقیت پاس شدند (۱۰۰٪)."
    echo "کدها، فایل‌ها و کانفیگ شما آماده‌ی بیلد نهایی هستند."
else
    echo "⚠️ توجه: برخی از تست‌ها با خطا مواجه شدند (موارد بالا با ❌ مشخص شده‌اند)."
    echo "لطفاً قبل از بیلد، این موارد را برطرف کنید."
fi
echo "=================================================="
