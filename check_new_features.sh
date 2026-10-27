#!/bin/bash
echo "=================================================="
echo "🔍 تست جامع ویژگی‌های جدید (آمار و پروتکل‌ها) 🔍"
echo "=================================================="
cd ~/NaderVPN
FAILED=0

# ۱. بررسی فایل‌های اصلی و هسته
echo -e "\n[۱/۵] بررسی فایل‌های اصلی:"
if [ -s "app/libs/libv2ray.aar" ] && [ -s "app/src/main/assets/geoip.dat" ]; then
    echo "✅ فایل هسته (AAR) و فایل‌های assets سالم هستند."
else
    echo "❌ فایل‌های اصلی (AAR یا assets) مشکل دارند!"
    FAILED=1
fi

# ۲. بررسی پارسر (پشتیبانی از پروتکل‌های جدید)
echo -e "\n[۲/۵] بررسی پارسر (ConfigParser.kt):"
PARSER="app/src/main/java/ir/iranajavidan/nader/utils/ConfigParser.kt"
if grep -q "httpupgradeSettings" "$PARSER"; then echo "✅ پشتیبانی از httpupgrade اضافه شده است."; else echo "❌ httpupgrade در پارسر وجود ندارد!"; FAILED=1; fi
if grep -q "parseTrojan" "$PARSER"; then echo "✅ پشتیبانی از Trojan اضافه شده است."; else echo "❌ Trojan در پارسر وجود ندارد!"; FAILED=1; fi

# ۳. بررسی سرویس (ارسال آمار و دریافت پینگ)
echo -e "\n[۳/۵] بررسی سرویس (NaderVpnService.kt):"
SERVICE="app/src/main/java/ir/iranajavidan/nader/vpn/NaderVpnService.kt"
if grep -q "ACTION_STATS" "$SERVICE"; then echo "✅ اکشن ارسال آمار (ACTION_STATS) تعریف شده است."; else echo "❌ ACTION_STATS وجود ندارد!"; FAILED=1; fi
if grep -q "queryAllOutboundTrafficStats" "$SERVICE"; then echo "✅ متد دریافت آمار (queryAllOutboundTrafficStats) استفاده شده است."; else echo "❌ متد دریافت آمار وجود ندارد!"; FAILED=1; fi
if grep -q "startStatsLoop" "$SERVICE"; then echo "✅ حلقه ارسال آمار پیاده‌سازی شده است."; else echo "❌ حلقه آمار وجود ندارد!"; FAILED=1; fi
if grep -q "sendBroadcast" "$SERVICE"; then echo "✅ ارسال آمار با Broadcast انجام می‌شود."; else echo "❌ sendBroadcast وجود ندارد!"; FAILED=1; fi

# ۴. بررسی رابط کاربری (دریافت آمار و دکمه پینگ)
echo -e "\n[۴/۵] بررسی رابط کاربری (MainActivity.kt):"
MAIN="app/src/main/java/ir/iranajavidan/nader/MainActivity.kt"
if grep -q "registerReceiver" "$MAIN"; then echo "✅ دریافت‌کننده آمار (registerReceiver) در UI تنظیم شده است."; else echo "❌ registerReceiver وجود ندارد!"; FAILED=1; fi
if grep -q "measureOutboundDelay" "$MAIN"; then echo "✅ متد تست پینگ (measureOutboundDelay) فراخوانی شده است."; else echo "❌ متد تست پینگ وجود ندارد!"; FAILED=1; fi
if grep -q "downloadSpeed" "$MAIN"; then echo "✅ متغیرهای نمایش سرعت تعریف شده‌اند."; else echo "❌ متغیرهای سرعت وجود ندارند!"; FAILED=1; fi

# ۵. تست لینک جدید (HTTPUpgrade) با هسته Xray
echo -e "\n[۵/۵] تست لینک HTTPUpgrade با هسته Xray:"
LINK="vless://4718b360-7f15-42d3-9b82-ebc20c427c93@216.24.57.1:2095?path=%2F&security=none&encryption=none&host=psh11bcy-rk7ldpzn.bf5ugst.heae38wqndkls-.mztrepa.ywke62vfrwxqjdn-hptlyc-skwzfd.maniyadg7shard.ir&type=httpupgrade"

cat << 'PYEOF' > test_upgrade.py
import json, urllib.parse, sys
link = sys.argv[1]
parsed = urllib.parse.urlparse(link)
query = urllib.parse.parse_qs(parsed.query)
def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
stream = {"network": get_p("type"), "security": get_p("security")}
if get_p("type") == "httpupgrade":
    stream["httpupgradeSettings"] = {"path": get_p("path", "/"), "host": get_p("host")}
config = {
    "log": {"loglevel": "warning"},
    "outbounds": [{"protocol": "vless", "settings": {"vnext": [{"address": parsed.hostname, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]}, "streamSettings": stream}]
}
with open("test_up.json", "w") as f: f.write(json.dumps(config))
PYEOF

python3 test_upgrade.py "$LINK"

if jq . test_up.json > /dev/null 2>&1; then
    echo "✅ ساختار JSON برای httpupgrade سالم است."
else
    echo "❌ ساختار JSON برای httpupgrade مشکل دارد!"
    FAILED=1
fi

jq '.inbounds = [{"port": 10808, "listen": "127.0.0.1", "protocol": "socks"}]' test_up.json > test_up_cli.json
XRAY_OUT=$(xray run -test -c test_up_cli.json 2>&1)
if echo "$XRAY_OUT" | grep -q "Configuration OK"; then
    echo "✅ هسته Xray کانفیگ httpupgrade را تایید کرد."
else
    echo "❌ هسته Xray کانفیگ httpupgrade را رد کرد!"
    echo "$XRAY_OUT"
    FAILED=1
fi

echo -e "\n=================================================="
if [ $FAILED -eq 0 ]; then
    echo "🎉 تبریک! تمامی تست‌های مربوط به ویژگی‌های جدید پاس شدند (۱۰۰٪)."
    echo "آماده برای بیلد نهایی هستید."
else
    echo "⚠️ هشدار: برخی از موارد بالا ❌ دارند. لطفاً قبل از بیلد آن‌ها را برطرف کنید."
fi
echo "=================================================="
