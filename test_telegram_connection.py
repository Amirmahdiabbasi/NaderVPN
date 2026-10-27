import json
import urllib.parse
import subprocess
import time
import os

# ۱. لینک کانفیگ خودتان را اینجا قرار دهید
VLESS_LINK = "vless://1506f2e0-ae12-4718-b5ab-c5609161300e@5.253.28.84:8443?security=reality&encryption=none&pbk=EltWI8AOqkN8lMjRycweRRoFRah5hu6xiKtgBmQOdE8&headerType=none&fp=firefox&type=tcp&sni=as15.cdn77.icu"

def parse_vless(link):
    parsed = urllib.parse.urlparse(link)
    query = urllib.parse.parse_qs(parsed.query)
    def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
    
    stream = {"network": get_p("type", "tcp"), "security": get_p("security", "none")}
    if get_p("security") == "reality":
        stream["realitySettings"] = {
            "serverName": get_p("sni"), 
            "fingerprint": get_p("fp", "chrome"),
            "publicKey": get_p("pbk"), 
            "shortId": get_p("sid")
        }
    elif get_p("security") == "tls":
        stream["tlsSettings"] = {"serverName": get_p("sni")}
        
    if get_p("type") == "ws":
        stream["wsSettings"] = {"path": get_p("path", "/"), "headers": {"Host": get_p("host")}}
        
    return {
        "log": {"loglevel": "warning"},
        "inbounds": [{
            "port": 10808,
            "listen": "127.0.0.1",
            "protocol": "socks"
        }],
        "outbounds": [{
            "protocol": "vless",
            "settings": {"vnext": [{"address": parsed.hostname, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]},
            "streamSettings": stream
        }]
    }

print("⏳ در حال ساخت کانفیگ...")
config = parse_vless(VLESS_LINK)
with open("xray_test_tg.json", "w") as f:
    json.dump(config, f, indent=2)

print("🚀 در حال اجرای هسته Xray روی پورت 10808...")
process = subprocess.Popen(["xray", "run", "-c", "xray_test_tg.json"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
time.sleep(3) # کمی صبر می‌کنیم تا Xray بالا بیاید

print("\n--- تست اتصال به سرورهای تلگرام ---")

# ۲. تست اتصال به سایت تلگرام
res1 = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://api.telegram.org"], capture_output=True, text=True)
if res1.stdout.strip() == "200":
    print("✅ اتصال به api.telegram.org موفق بود.")
else:
    print(f"❌ اتصال به api.telegram.org ناموفق بود (کد: {res1.stdout.strip()}).")

# ۳. تست اتصال به دیتاسنتر اصلی تلگرام (IP)
res2 = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://149.154.167.51"], capture_output=True, text=True)
if res2.stdout.strip() in ["200", "404", "302", "400"]:
    print("✅ اتصال به سرور DC تلگرام موفق بود (IP: 149.154.167.51).")
else:
    print(f"❌ اتصال به سرور DC تلگرام ناموفق بود (کد: {res2.stdout.strip()}).")

print("\n🛑 توقف Xray...")
process.terminate()
os.remove("xray_test_tg.json")
