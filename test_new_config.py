import json
import urllib.parse
import subprocess
import time
import os
import socket

# لینک جدید شما
VLESS_LINK = "vless://6af3f2a8-6b20-4b01-95c6-43c5ce1d2c3f@jk8igrtutt.sivnaro.ir:5593?path=%2F&security=tls&encryption=none&host=gb.sanprime.ir&fp=chrome&type=ws&sni=gb.sanprime.ir"

def parse_vless(link):
    parsed = urllib.parse.urlparse(link)
    query = urllib.parse.parse_qs(parsed.query)
    def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
    
    stream = {"network": get_p("type", "tcp"), "security": get_p("security", "none")}
    
    if get_p("security") == "tls":
        stream["tlsSettings"] = {
            "serverName": get_p("sni"),
            "allowInsecure": False
        }
    elif get_p("security") == "reality":
        stream["realitySettings"] = {
            "serverName": get_p("sni"), 
            "fingerprint": get_p("fp", "chrome"),
            "publicKey": get_p("pbk"), 
            "shortId": get_p("sid")
        }
        
    if get_p("type") == "ws":
        stream["wsSettings"] = {
            "path": get_p("path", "/"), 
            "headers": {"Host": get_p("host")}
        }
        
    return {
        "log": {"loglevel": "info"},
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

print("⏳ در حال ساخت کانفیگ از لینک جدید...")
config = parse_vless(VLESS_LINK)
with open("xray_test_new.json", "w") as f:
    json.dump(config, f, indent=2)

# بررسی اینکه پورت 10808 آزاد است
try:
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.bind(("127.0.0.1", 10808))
    s.close()
except socket.error:
    print("❌ پورت 10808 اشغال است! لطفاً اپ VPN یا ترموکس‌های دیگر را ببندید.")
    exit(1)

print("🚀 در حال اجرای هسته Xray...")
log_file = open("xray_log_new.txt", "w")
process = subprocess.Popen(["xray", "run", "-c", "xray_test_new.json"], stdout=log_file, stderr=subprocess.STDOUT)
time.sleep(3) # ۳ ثانیه صبر می‌کنیم تا Xray بالا بیاید

print("\n--- تست اتصال ---")
# ۱. تست اتصال به گوگل
res1 = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://www.google.com"], capture_output=True, text=True)
if res1.stdout.strip() == "200":
    print("✅ پروکسی محلی به گوگل وصل شد.")
    
    # ۲. تست اتصال به تلگرام
    res_tg = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://api.telegram.org"], capture_output=True, text=True)
    if res_tg.stdout.strip() == "200":
        print("✅✅ اتصال به تلگرام موفق بود! (این کانفیگ کاملاً سالم است)")
    else:
        print(f"❌ اتصال به تلگرام ناموفق بود (کد: {res_tg.stdout.strip()}). احتمالاً تلگرام توسط سرور بلاک شده است.")
else:
    print(f"❌ پروکسی محلی حتی به گوگل هم وصل نشد (کد: {res1.stdout.strip()}).")
    print("⚠️ لطفاً لاگ‌های Xray را بررسی کنید (فایل xray_log_new.txt).")

print("\n🛑 توقف Xray...")
process.terminate()
log_file.close()

print("\n--- ۱۰ خط آخر لاگ Xray (برای بررسی خطا) ---")
os.system("tail -n 10 xray_log_new.txt")
os.remove("xray_test_new.json")
