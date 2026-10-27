import json
import urllib.parse
import subprocess
import time
import os
import socket

VLESS_LINK = "vless://6af3f2a8-6b20-4b01-95c6-43c5ce1d2c3f@jk8igrtutt.sivnaro.ir:5593?path=%2F&security=tls&encryption=none&host=gb.sanprime.ir&fp=chrome&type=ws&sni=gb.sanprime.ir"

parsed = urllib.parse.urlparse(VLESS_LINK)
domain = parsed.hostname

print(f"⏳ در حال پیدا کردن IP برای {domain}...")
ip_address = None

# ۱. تلاش برای گرفتن IP با DNS سیستم
try:
    ip_address = socket.gethostbyname(domain)
    print(f"✅ IP پیدا شد: {ip_address}")
except Exception as e:
    print(f"❌ DNS سیستم خطا داد: {e}")
    print("⏳ تلاش مجدد با DNS کلاودفلر...")
    try:
        # ۲. تلاش با DNS کلاودفلر (برای دور زدن مشکل DNS اندروید)
        req = subprocess.run(["curl", "-s", "-H", "accept: application/dns-json", f"https://1.1.1.1/dns-query?name={domain}&type=A"], capture_output=True, text=True, timeout=10)
        data = json.loads(req.stdout)
        ip_address = data["Answer"][0]["data"]
        print(f"✅ IP پیدا شد (Cloudflare): {ip_address}")
    except Exception as e2:
        print(f"❌ حتی کلاودفلر هم نتوانست IP را پیدا کند: {e2}")

if not ip_address:
    print("🛑 خطای جدی: دامنه پیدا نشد. احتمالاً فیلتر است.")
    exit(1)

if ip_address.startswith("10.10.34."):
    print("⚠️ هشدار: این IP نشان می‌دهد دامنه توسط ایران فیلتر شده است (Blackhole)!")
    print("⚠️ اما باز هم تست می‌کنیم شاید پورت باز باشد.")

# جایگزینی دامنه با IP در کانفیگ برای دور زدن مشکل DNS
def parse_vless(link, ip):
    parsed = urllib.parse.urlparse(link)
    query = urllib.parse.parse_qs(parsed.query)
    def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
    
    stream = {"network": get_p("type", "tcp"), "security": get_p("security", "none")}
    
    if get_p("security") == "tls":
        stream["tlsSettings"] = {
            "serverName": get_p("sni"),
            "allowInsecure": False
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
            # اینجا به جای دامنه، IP را قرار می‌دهیم
            "settings": {"vnext": [{"address": ip, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]},
            "streamSettings": stream
        }]
    }

config = parse_vless(VLESS_LINK, ip_address)
with open("xray_test_ip.json", "w") as f:
    json.dump(config, f, indent=2)

print("\n🚀 در حال اجرای هسته Xray با IP...")
log_file = open("xray_ip_log.txt", "w")
process = subprocess.Popen(["xray", "run", "-c", "xray_test_ip.json"], stdout=log_file, stderr=subprocess.STDOUT)
time.sleep(3)

print("\n--- تست اتصال ---")
res1 = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://www.google.com"], capture_output=True, text=True)
if res1.stdout.strip() == "200":
    print("✅ پروکسی محلی به گوگل وصل شد.")
    
    res_tg = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-x", "socks5h://127.0.0.1:10808", "--max-time", "10", "https://api.telegram.org"], capture_output=True, text=True)
    if res_tg.stdout.strip() == "200":
        print("✅✅ اتصال به تلگرام موفق بود!")
    else:
        print(f"❌ اتصال به تلگرام ناموفق بود (کد: {res_tg.stdout.strip()}).")
else:
    print(f"❌ پروکسی محلی حتی به گوگل هم وصل نشد (کد: {res1.stdout.strip()}).")
    print("⚠️ لاگ‌های Xray در فایل xray_ip_log.txt ذخیره شد.")

print("\n🛑 توقف Xray...")
process.terminate()
log_file.close()

print("\n--- ۵ خط آخر لاگ Xray ---")
os.system("tail -n 5 xray_ip_log.txt")
os.remove("xray_test_ip.json")
