import json
import urllib.parse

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

    # این ساختار دقیقا همان چیزی است که startLoop در libv2ray انتظار دارد
    return {
        "log": {"loglevel": "warning"},
        "outbounds": [{"protocol": "vless", "settings": {"vnext": [vnext]}, "streamSettings": stream}]
    }

if __name__ == "__main__":
    link = "vless://1506f2e0-ae12-4718-b5ab-c5609161300e@5.253.28.84:8443?security=reality&encryption=none&pbk=EltWI8AOqkN8lMjRycweRRoFRah5hu6xiKtgBmQOdE8&headerType=none&fp=firefox&type=tcp&sni=as15.cdn77.icu"
    
    # ۱. ساخت JSON (بدون tun، چون startLoop خودش مدیریت می‌کند)
    xray_json = parse_vless(link)
    
    # ذخیره برای تست
    with open("start_loop_config.json", "w") as f:
        f.write(json.dumps(xray_json))
        
    # ۲. ساخت یک نسخه برای تست با هسته Xray (با socks اینباند)
    cli_test = parse_vless(link)
    cli_test["inbounds"] = [{"port": 10808, "listen": "127.0.0.1", "protocol": "socks"}]
    with open("cli_test_socks.json", "w") as f:
        f.write(json.dumps(cli_test))
        
    print("✅ فایل‌های تست ساخته شدند.")
    print("این دقیقا همان JSONی است که به startLoop داده می‌شود (بدون tun).")
