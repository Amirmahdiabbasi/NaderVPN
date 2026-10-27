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

    return {
        "log": {"loglevel": "warning"},
        "outbounds": [{
            "protocol": "vless",
            "settings": {"vnext": [vnext]},
            "streamSettings": stream
        }]
    }

if __name__ == "__main__":
    link = sys.argv[1].strip()
    config = parse_vless(link)
    
    # شبیه‌سازی دقیق کاری که NaderVpnService در کاتلین انجام می‌دهد
    fd = 99
    config["inbounds"] = [{"protocol": "tun", "settings": {"mtu": 1500, "fd": fd}}]
    config["env"] = {"xray.tun.fd": fd}

    with open("test_android.json", "w") as f:
        json.dump(config, f, indent=2)
    print("✅ فایل test_android.json دقیقاً مثل خروجی کاتلین ساخته شد.")
