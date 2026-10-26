#!/data/data/com.termux/files/usr/bin/bash

set +e

echo "============================================================"
echo "              NaderVPN PROJECT STATUS CHECK"
echo "============================================================"

ROOT="$PWD"

ok()   { echo "  [OK]  $1"; }
bad()  { echo "  [--]  $1"; }
info() { echo "  [INFO] $1"; }

# ------------------------------------------------------------
# 1. PROJECT
# ------------------------------------------------------------
echo
echo "[1] PROJECT"

info "Path: $ROOT"

if [ -f settings.gradle ] || [ -f settings.gradle.kts ]; then
    ok "Gradle settings"
else
    bad "Gradle settings"
fi

if [ -f gradlew ]; then
    ok "gradlew"
else
    bad "gradlew"
fi

if [ -f gradle/wrapper/gradle-wrapper.properties ]; then
    ok "Gradle wrapper properties"
else
    bad "Gradle wrapper properties"
fi

if [ -d app ]; then
    ok "app/"
else
    bad "app/"
fi

# ------------------------------------------------------------
# 2. JAVA / GRADLE
# ------------------------------------------------------------
echo
echo "[2] JAVA / GRADLE"

if command -v java >/dev/null 2>&1; then
    ok "Java: $(command -v java)"
    java -version 2>&1 | head -3
else
    bad "Java not found"
fi

if command -v javac >/dev/null 2>&1; then
    ok "Javac: $(command -v javac)"
    javac -version 2>&1
else
    bad "Javac not found"
fi

if command -v gradle >/dev/null 2>&1; then
    ok "System Gradle: $(command -v gradle)"
    gradle --version 2>&1 | grep -E 'Gradle|JVM|OS' | head -5
else
    info "System Gradle not found"
fi

if [ -x ./gradlew ]; then
    info "Wrapper version:"
    ./gradlew --version 2>&1 | grep -E 'Gradle|JVM|OS' | head -5
fi

# ------------------------------------------------------------
# 3. ANDROID SDK
# ------------------------------------------------------------
echo
echo "[3] ANDROID SDK"

echo "  ANDROID_HOME=${ANDROID_HOME:-<empty>}"
echo "  ANDROID_SDK_ROOT=${ANDROID_SDK_ROOT:-<empty>}"

SDK=""

if [ -n "$ANDROID_HOME" ] && [ -d "$ANDROID_HOME" ]; then
    SDK="$ANDROID_HOME"
elif [ -n "$ANDROID_SDK_ROOT" ] && [ -d "$ANDROID_SDK_ROOT" ]; then
    SDK="$ANDROID_SDK_ROOT"
elif [ -f local.properties ]; then
    SDK=$(grep '^sdk.dir=' local.properties 2>/dev/null \
        | head -1 \
        | cut -d= -f2-)
fi

if [ -n "$SDK" ] && [ -d "$SDK" ]; then
    ok "SDK found: $SDK"
else
    bad "Android SDK not found"
fi

if [ -f local.properties ]; then
    info "local.properties:"
    cat local.properties
else
    bad "local.properties missing"
fi

# ------------------------------------------------------------
# 4. SDK COMPONENTS
# ------------------------------------------------------------
echo
echo "[4] SDK COMPONENTS"

if [ -n "$SDK" ] && [ -d "$SDK" ]; then

    for d in \
        "platforms/android-34" \
        "build-tools/34.0.0" \
        "platform-tools" \
        "cmdline-tools"
    do
        if [ -e "$SDK/$d" ]; then
            ok "$d"
        else
            bad "$d"
        fi
    done

    echo
    info "Installed platforms:"
    find "$SDK/platforms" -maxdepth 1 -mindepth 1 -type d 2>/dev/null \
        | sort | sed 's#^.*/#    #'

    info "Installed build-tools:"
    find "$SDK/build-tools" -maxdepth 1 -mindepth 1 -type d 2>/dev/null \
        | sort | sed 's#^.*/#    #'

else
    bad "Cannot inspect SDK components"
fi

# ------------------------------------------------------------
# 5. LIBXRAY FILES
# ------------------------------------------------------------
echo
echo "[5] LIBXRAY"

for f in \
    libXray.aar \
    libXray-sources.jar \
    inspect-libxray.jar \
    libxray-api.txt
do
    if [ -f "$f" ]; then
        ok "$f ($(stat -c%s "$f" 2>/dev/null || wc -c < "$f") bytes)"
    else
        bad "$f"
    fi
done

# ------------------------------------------------------------
# 6. AAR / JAR CONTENT
# ------------------------------------------------------------
echo
echo "[6] LIBXRAY ARCHIVES"

python - <<'PY'
import os
import zipfile
import re

files = [
    "libXray.aar",
    "libXray-sources.jar",
    "inspect-libxray.jar"
]

for f in files:
    if not os.path.isfile(f):
        continue

    try:
        with zipfile.ZipFile(f) as z:
            names = z.namelist()

        print(f"  [OK] {f}: {len(names)} entries")

        for n in names:
            if re.search(
                r'jni/|libgojni|LibXray|RunXray|TestXray|Dialer|ProcessFinder',
                n,
                re.I
            ):
                print("       ", n)

    except Exception as e:
        print(f"  [ERR] {f}: {e}")
PY

# ------------------------------------------------------------
# 7. NATIVE ABI
# ------------------------------------------------------------
echo
echo "[7] NATIVE ABI"

python - <<'PY'
import zipfile
import re
import os

f = "libXray.aar"

if not os.path.isfile(f):
    print("  [--] libXray.aar missing")
    raise SystemExit

try:
    with zipfile.ZipFile(f) as z:
        abis = sorted({
            m.group(1)
            for n in z.namelist()
            if (m := re.search(r'^jni/([^/]+)/', n))
        })

    for a in abis:
        print("  [OK]", a)

    if not abis:
        print("  [--] No ABI found")

except Exception as e:
    print("  [ERR]", e)
PY

# ------------------------------------------------------------
# 8. ANDROID PROJECT SOURCES
# ------------------------------------------------------------
echo
echo "[8] ANDROID SOURCE"

SRC_COUNT=0

while IFS= read -r f; do
    SRC_COUNT=$((SRC_COUNT+1))
done < <(
    find . \
        -path './.git' -prune -o \
        -path './.gradle' -prune -o \
        -path './build' -prune -o \
        -type f \
        \( -name '*.kt' -o -name '*.java' -o -name '*.xml' \
           -o -name '*.gradle' -o -name '*.kts' \) \
        -print
)

echo "  Source/config files: $SRC_COUNT"

for k in LibXray RunXray TestXray VpnService Xray libgojni; do
    COUNT=$(
        grep -Ril \
            --exclude-dir=.git \
            --exclude-dir=.gradle \
            --exclude-dir=build \
            -E "$k" . 2>/dev/null | wc -l
    )

    if [ "$COUNT" -gt 0 ]; then
        ok "$k -> $COUNT files"
    else
        bad "$k"
    fi
done

# ------------------------------------------------------------
# 9. MANIFEST / GRADLE CONFIG
# ------------------------------------------------------------
echo
echo "[9] ANDROID CONFIG"

for f in \
    app/src/main/AndroidManifest.xml \
    app/build.gradle \
    app/build.gradle.kts
do
    if [ -f "$f" ]; then
        ok "$f"
    fi
done

if [ -f app/src/main/AndroidManifest.xml ]; then
    echo
    info "Manifest VPN entries:"
    grep -nEi 'VpnService|BIND_VPN_SERVICE|android.permission' \
        app/src/main/AndroidManifest.xml 2>/dev/null \
        | head -30
fi

# ------------------------------------------------------------
# 10. LIBXRAY REFERENCES
# ------------------------------------------------------------
echo
echo "[10] XRAY REFERENCES"

grep -RInE \
    --exclude-dir=.git \
    --exclude-dir=.gradle \
    --exclude-dir=build \
    'LibXray|RunXray|TestXray|XrayEngine|XrayDialerController|libgojni' \
    . 2>/dev/null | head -80

# ------------------------------------------------------------
# 11. LOCAL PROPERTIES
# ------------------------------------------------------------
echo
echo "[11] LOCAL PROPERTIES"

if [ -f local.properties ]; then
    cat local.properties
else
    bad "local.properties does not exist"
fi

# ------------------------------------------------------------
# 12. GRADLE DRY CHECK
# ------------------------------------------------------------
echo
echo "[12] GRADLE CHECK"

if [ -x ./gradlew ]; then
    echo "  Running Gradle help..."
    ./gradlew help \
        --no-daemon \
        --console=plain \
        2>&1 | tail -25
else
    bad "gradlew unavailable"
fi

# ------------------------------------------------------------
# 13. GIT
# ------------------------------------------------------------
echo
echo "[13] GIT"

if [ -d .git ]; then
    git status --short 2>/dev/null | head -50
else
    info "Not a Git repository"
fi

# ------------------------------------------------------------
# FINAL
# ------------------------------------------------------------
echo
echo "============================================================"
echo "                     FINAL STATUS"
echo "============================================================"

if [ -n "$SDK" ] && [ -d "$SDK" ]; then
    ok "SDK PATH"
else
    bad "SDK PATH"
fi

if [ -n "$SDK" ] && [ -d "$SDK/build-tools/34.0.0" ]; then
    ok "Build Tools 34.0.0"
else
    bad "Build Tools 34.0.0"
fi

if [ -n "$SDK" ] && [ -d "$SDK/platforms/android-34" ]; then
    ok "Android Platform 34"
else
    bad "Android Platform 34"
fi

if [ -f libXray.aar ]; then
    ok "LibXray AAR"
else
    bad "LibXray AAR"
fi

echo
echo "NOTE:"
echo "این اسکریپت فقط وضعیت را بررسی می‌کند."
echo "هیچ package، SDK یا فایل پروژه‌ای را نصب/حذف نمی‌کند."
echo "============================================================"
