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

    # *** استفاده از SOCKS به جای TUN برای تست در ترمینال ***
    return {
        "log": {"loglevel": "warning"},
        "inbounds": [{
            "port": 10808,
            "listen": "127.0.0.1",
            "protocol": "socks",
            "settings": {"udp": True}
        }],
        "outbounds": [{
            "protocol": "vless",
            "settings": {"vnext": [vnext]},
            "streamSettings": stream
        }]
    }

if __name__ == "__main__":
    link = sys.argv[1].strip()
    config = parse_vless(link)
    with open("test_core.json", "w") as f:
        json.dump(config, f, indent=2)
    print("✅ فایل test_core.json ساخته شد. (با پروتکل SOCKS برای تست)")
