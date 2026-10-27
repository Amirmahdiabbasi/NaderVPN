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
