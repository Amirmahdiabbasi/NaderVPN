import sys
import json
import urllib.parse

def parse_vless(link):
    parsed = urllib.parse.urlparse(link)
    uuid = parsed.username or ""
    host = parsed.hostname or ""
    port = parsed.port or 443
    query = urllib.parse.parse_qs(parsed.query)

    def get_param(key, default=""):
        return query.get(key, [default])[0]

    user = {"id": uuid, "encryption": "none"}
    if get_param("flow"):
        user["flow"] = get_param("flow")

    vnext = {"address": host, "port": port, "users": [user]}
    stream = {
        "network": get_param("type", "tcp"),
        "security": get_param("security", "none")
    }

    if stream["security"] == "reality":
        stream["realitySettings"] = {
            "serverName": get_param("sni"),
            "fingerprint": get_param("fp", "chrome"),
            "publicKey": get_param("pbk"),
            "shortId": get_param("sid")
        }
    elif stream["security"] == "tls":
        stream["tlsSettings"] = {"serverName": get_param("sni")}

    if stream["network"] == "ws":
        stream["wsSettings"] = {
            "path": get_param("path", "/"),
            "headers": {"Host": get_param("host")}
        }

    return {
        "log": {"loglevel": "warning"},
        "outbounds": [{
            "protocol": "vless",
            "settings": {"vnext": [vnext]},
            "streamSettings": stream
        }]
    }

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: python check_config.py <vless_link>")
        sys.exit(1)
    
    link = sys.argv[1].strip()
    
    # ۱. شبیه‌سازی پارسر کاتلین
    config = parse_vless(link)
    
    # ۲. شبیه‌سازی کد NaderVpnService (اضافه کردن TUN)
    fd = 99 # عدد تستی
    config["inbounds"] = [{
        "protocol": "tun",
        "settings": {
            "mtu": 1500,
            "fd": fd
        }
    }]
    
    # ۳. اضافه کردن env (همانطور که در کاتلین داریم)
    config["env"] = {"xray.tun.fd": fd}

    # ۴. تبدیل به رشته (دقیقاً مثل کاتلین)
    json_str = json.dumps(config, ensure_ascii=False)
    
    with open("test_final.json", "w") as f:
        f.write(json_str)
        
    print("✅ فایل test_final.json ساخته شد.")
    print(f"طول رشته JSON: {len(json_str)} کاراکتر")
