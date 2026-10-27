import json, urllib.parse, sys
link = sys.argv[1]
parsed = urllib.parse.urlparse(link)
query = urllib.parse.parse_qs(parsed.query)
def get_p(k, default=""): return query.get(k, [default])[0].replace("\n", "").strip()
config = {
    "log": {"loglevel": "warning"},
    "outbounds": [{"protocol": "vless", "settings": {"vnext": [{"address": parsed.hostname, "port": parsed.port, "users": [{"id": parsed.username, "encryption": "none"}]}]}, "streamSettings": {"network": get_p("type"), "security": get_p("security"), "realitySettings": {"serverName": get_p("sni"), "fingerprint": get_p("fp"), "publicKey": get_p("pbk"), "shortId": get_p("sid")}}}]
}
with open("check_me.json", "w") as f: f.write(json.dumps(config))
