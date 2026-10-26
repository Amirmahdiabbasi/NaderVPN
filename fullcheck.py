import os,re,zipfile,subprocess

F=["libXray.aar","libXray-sources.jar","inspect-libxray.jar","libxray-api.txt"]

print("="*55,"\n NaderVPN / XRAY FULL CHECK\n","="*55)

# FILES
print("\n[FILES]")
for f in F:
    ok=os.path.isfile(f)
    print(f" [{'OK' if ok else '--'}] {f}",os.path.getsize(f) if ok else "")

# ARCHIVES + ABI
print("\n[ARCHIVES / ABI]")
names=[]
for f in F[:3]:
    if not os.path.isfile(f): continue
    try:
        with zipfile.ZipFile(f) as z:
            n=z.namelist(); names+=n
            print(f" [OK] {f}: {len(n)} entries")
    except Exception as e: print("[ERR]",f,e)

abi=sorted(set(
    m.group(1) for x in names
    if (m:=re.search(r"jni/([^/]+)/",x))
))
print(" ABI:",", ".join(abi) or "NONE")

# API
api=""
if os.path.isfile("libxray-api.txt"):
    api=open("libxray-api.txt",encoding="utf-8",errors="ignore").read()

print("\n[LIBXRAY API]")
for k,p in {
 "LibXray":r"\bLibXray\b",
 "RunXray":r"\bRunXray\b",
 "TestXray":r"\bTestXray\b",
 "Ping":r"\bPing[A-Za-z0-9_]*\b",
 "Geo":r"\b[A-Za-z0-9_]*Geo[A-Za-z0-9_]*\b",
 "Share":r"\b[A-Za-z0-9_]*Share[A-Za-z0-9_]*\b",
 "Age":r"\b[A-Za-z0-9_]*Age[A-Za-z0-9_]*\b",
 "Error":r"\b[A-Za-z0-9_]*[Ee]rror[A-Za-z0-9_]*\b"
}.items():
    print(f" {k:<10}",len(set(re.findall(p,api))))

# SOURCE
print("\n[XRAY INDICATORS]")
combined=api
try:
    with zipfile.ZipFile("libXray-sources.jar") as z:
        for n in z.namelist():
            if n.endswith(".java"):
                combined+="\n"+z.read(n).decode("utf-8",errors="ignore")
except: pass

for k,p in {
 "xray-core":r"xray-core",
 "routing":r"\brouting\b",
 "proxy":r"\bproxy\b",
 "dispatcher":r"\bdispatcher\b",
 "sniffer":r"\bsniffer\b",
 "LibXray":r"\bLibXray\b"
}.items():
    c=len(re.findall(p,combined,re.I))
    print(f" [{'YES' if c else 'NO '}] {k:<12} {c}")

# ANDROID
print("\n[ANDROID]")
src=[]
for b,d,fs in os.walk("."):
    d[:]=[x for x in d if x not in [".git",".gradle","build"]]
    src += [os.path.join(b,x) for x in fs
            if x.endswith((".kt",".java",".xml",".gradle",".kts"))]

hits=set()
for p in src:
    try:
        t=open(p,encoding="utf-8",errors="ignore").read()
        for k in ["LibXray","RunXray","TestXray","VpnService","libgojni","xray"]:
            if re.search(k,t,re.I): hits.add(k)
    except: pass

print(" Source/config:",len(src))
for k in ["LibXray","RunXray","TestXray","VpnService","libgojni","xray"]:
    print(f" [{'YES' if k in hits else 'NO '}] {k}")

# BUILD
print("\n[BUILD]")
try:
    r=subprocess.run(
        ["./gradlew","assembleDebug","--no-daemon","--console=plain"],
        stdout=subprocess.DEVNULL,stderr=subprocess.PIPE,text=True
    )
    print(" [OK] BUILD SUCCESS" if r.returncode==0 else " [FAIL] BUILD FAILED")
    if r.returncode: print("\n".join(r.stderr.splitlines()[-6:]))
except Exception as e: print("[ERR]",e)

# SUMMARY
C={
"AAR":os.path.isfile("libXray.aar"),
"Sources":os.path.isfile("libXray-sources.jar"),
"Inspector":os.path.isfile("inspect-libxray.jar"),
"API":bool(api),
"ABI":bool(abi),
"LibXray":"LibXray" in hits,
"VPN":"VpnService" in hits,
"Xray":"xray" in hits
}

print("\n"+"="*55,"\nSUMMARY\n"+"="*55)
for k,v in C.items(): print(f" [{'OK' if v else '--'}] {k}")
print(f"\nDetected: {sum(C.values())}/{len(C)}")
print("توجه: این عدد درصد کارکرد VPN نیست.")
