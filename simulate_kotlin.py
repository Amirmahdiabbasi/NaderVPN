import json
import urllib.parse

# ۱. شبیه‌سازی ConfigParser.kt
def parse_vless(link):
    parsed = urllib.parse.urlparse(link)
    uuid = parsed.username or ""
    host = parsed.hostname or ""
    port = parsed.port or 443
    query = urllib.parse.parse_qs(parsed.query)
    
    def get_p(k, default=""):
        return query.get(k, [default])[0].replace("\n", "").replace("\r", "").strip()

    user = {"id": uuid, "encryption": "none"}
    if get_p("flow"): user["flow"] = get_p("flow")
    
    vnext = {"address": host, "port": port, "users": [user]}
    stream = {"network": get_p("type", "tcp"), "security": get_p("security", "none")}
    
    if stream["security"] == "reality":
        stream["realitySettings"] = {
            "serverName": get_p("sni"), "fingerprint": get_p("fp", "chrome"),
            "publicKey": get_p("pbk"), "shortId": get_p("sid")
        }
    elif stream["security"] == "tls":
        stream["tlsSettings"] = {"serverName": get_p("sni")}
        
    if stream["network"] == "ws":
        stream["wsSettings"] = {"path": get_p("path", "/"), "headers": {"Host": get_p("host")}}

    return {
        "log": {"loglevel": "warning"},
        "outbounds": [{"protocol": "vless", "settings": {"vnext": [vnext]}, "streamSettings": stream}]
    }

# ۲. شبیه‌سازی NaderVpnService.kt
if __name__ == "__main__":
    link = "vless://1506f2e0-ae12-4718-b5ab-c5609161300e@5.253.28.84:8443?security=reality&encryption=none&pbk=EltWI8AOqkN8lMjRycweRRoFRah5hu6xiKtgBmQOdE8&headerType=none&fp=firefox&type=tcp&sni=as15.cdn77.icu"
    
    # مرحله ۱: خواندن کانفیگ
    xray_json = parse_vless(link)
    
    # مرحله ۲: تزریق TUN FD (شبیه‌سازی)
    xray_json["inbounds"] = [{"protocol": "tun", "settings": {"mtu": 1500, "fd": 123}}]
    xray_json["env"] = {"xray.tun.fd": 123}
    
    # مرحله ۳: ساخت Payload (به صورت رشته)
    payload = {
        "xrayJson": json.dumps(xray_json),
        "datDir": "/data/user/0/ir.iranajavidan.nader/files"
    }
    
    # مرحله ۴: ساخت Request نهایی
    request = {
        "apiVersion": 1,
        "method": "runXray",
        "payload": json.dumps(payload)
    }
    
    final_string = json.dumps(request)
    with open("final_kotlin_string.json", "w") as f:
        f.write(final_string)
        
    print("✅ فایل final_kotlin_string.json ساخته شد (دقیقاً همان رشته‌ای که کاتلین می‌فرستد).")
    print("\n--- بررسی صحت ساختار توسط jq ---")
