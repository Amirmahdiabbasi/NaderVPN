import re
import os

files = [
    "libxray-api.txt",
    "libXray-sources.jar",
    "inspect-libxray.jar",
    "libXray.aar",
]

print("=== NaderVPN Xray Analyzer ===")

for path in files:
    if not os.path.exists(path):
        continue

    print(f"\n📦 FILE: {path}")
    print(f"SIZE: {os.path.getsize(path):,} bytes")

    if path.endswith(".txt"):
        try:
            text = open(path, encoding="utf-8", errors="ignore").read()
        except Exception:
            continue

        checks = {
            "Xray": r'github\.com/xtls/xray-core/[^\s<]+',
            "Dispatch": r'(?:DispatchLink|routedDispatch|shouldOverride|sniffer)',
            "Error": r'(?:errors\.[A-Za-z0-9_]+|Error[A-Za-z0-9_]*|error)',
            "Runtime": r'runtime\.[A-Za-z0-9_]+',
            "Return": r'\bret\b',
        }

        for name, pattern in checks.items():
            found = sorted(set(re.findall(pattern, text, re.I)))
            print(f"{name}: {len(found)}")

            for x in found[:20]:
                print("  ", x)

print("\n=== JAR/AAR CONTENTS ===")

import zipfile

for path in files:
    if not os.path.exists(path):
        continue

    try:
        with zipfile.ZipFile(path) as z:
            names = z.namelist()

            print(f"\n{path}: {len(names)} entries")

            hits = []

            for n in names:
                if re.search(
                    r'(xray|libxray|dispatcher|routing|native|jni|go)',
                    n,
                    re.I
                ):
                    hits.append(n)

            for x in hits[:80]:
                print(" ", x)

    except Exception as e:
        print(f"{path}: binary/not zip ({e})")

print("\n=== DONE ===")
