#!/data/data/com.termux/files/usr/bin/bash

set +e

echo
echo "=============================================================="
echo "              NaderVPN DEEP BUILD STATUS"
echo "=============================================================="

ROOT="$PWD"

section() {
    echo
    echo "--------------------------------------------------------------"
    echo "$1"
    echo "--------------------------------------------------------------"
}

ok()   { echo "  [OK]   $1"; }
bad()  { echo "  [FAIL] $1"; }
info() { echo "  [INFO] $1"; }

# ==============================================================
section "1. PROJECT"

info "ROOT=$ROOT"

[ -f settings.gradle ] || [ -f settings.gradle.kts ] \
    && ok "Gradle settings" || bad "Gradle settings"

[ -x ./gradlew ] \
    && ok "gradlew executable" || bad "gradlew executable"

[ -f gradle/wrapper/gradle-wrapper.properties ] \
    && ok "Gradle wrapper properties" || bad "Gradle wrapper properties"

[ -d app ] \
    && ok "app directory" || bad "app directory"

# ==============================================================
section "2. JAVA"

if command -v java >/dev/null 2>&1; then
    ok "java: $(command -v java)"
    java -version 2>&1 | head -3
else
    bad "java not found"
fi

if command -v javac >/dev/null 2>&1; then
    ok "javac: $(command -v javac)"
    javac -version 2>&1
else
    bad "javac not found"
fi

echo
info "JAVA_HOME=${JAVA_HOME:-<empty>}"

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    ok "JAVA_HOME valid"
else
    info "JAVA_HOME is not configured or invalid"
fi

# ==============================================================
section "3. GRADLE"

if command -v gradle >/dev/null 2>&1; then
    ok "system Gradle"
    gradle --version 2>&1 | grep -E \
        'Gradle |Launcher JVM|Daemon JVM|OS:' | head -10
else
    bad "system Gradle"
fi

if [ -x ./gradlew ]; then
    echo
    info "wrapper:"
    ./gradlew --version 2>&1 | grep -E \
        'Gradle |Launcher JVM|Daemon JVM|OS:' | head -10
fi

# ==============================================================
section "4. ANDROID SDK VARIABLES"

echo "  ANDROID_HOME=${ANDROID_HOME:-<empty>}"
echo "  ANDROID_SDK_ROOT=${ANDROID_SDK_ROOT:-<empty>}"

SDK=""

if [ -n "$ANDROID_HOME" ] && [ -d "$ANDROID_HOME" ]; then
    SDK="$ANDROID_HOME"
fi

if [ -z "$SDK" ] &&
   [ -n "$ANDROID_SDK_ROOT" ] &&
   [ -d "$ANDROID_SDK_ROOT" ]; then
    SDK="$ANDROID_SDK_ROOT"
fi

if [ -z "$SDK" ] && [ -f local.properties ]; then
    SDK=$(sed -n 's/^sdk.dir=//p' local.properties | head -1)
fi

echo "  DETECTED_SDK=${SDK:-<none>}"

if [ -n "$SDK" ] && [ -d "$SDK" ]; then
    ok "Android SDK directory exists"
else
    bad "Android SDK directory does not exist"
fi

# ==============================================================
section "5. SDK DIRECTORY"

if [ -n "$SDK" ] && [ -d "$SDK" ]; then

    echo "  SDK=$SDK"
    echo

    for d in \
        platforms \
        build-tools \
        platform-tools \
        cmdline-tools
    do
        if [ -d "$SDK/$d" ]; then
            ok "$d/"
        else
            bad "$d/"
        fi
    done

else
    bad "Cannot inspect SDK because SDK directory is missing"
fi

# ==============================================================
section "6. REQUIRED ANDROID COMPONENTS"

if [ -n "$SDK" ] && [ -d "$SDK" ]; then

    if [ -d "$SDK/platforms/android-34" ]; then
        ok "platforms/android-34"
    else
        bad "platforms/android-34"
    fi

    if [ -d "$SDK/build-tools/34.0.0" ]; then
        ok "build-tools/34.0.0"
    else
        bad "build-tools/34.0.0"
    fi

    if [ -x "$SDK/platform-tools/adb" ]; then
        ok "platform-tools/adb"
    else
        info "platform-tools/adb missing"
    fi

else
    bad "SDK unavailable"
fi

# ==============================================================
section "7. INSTALLED PLATFORMS"

if [ -d "$SDK/platforms" ]; then
    find "$SDK/platforms" \
        -mindepth 1 -maxdepth 1 \
        -type d 2>/dev/null |
        sort |
        while read -r x; do
            echo "  $x"
        done
else
    info "No platforms directory"
fi

# ==============================================================
section "8. INSTALLED BUILD TOOLS"

if [ -d "$SDK/build-tools" ]; then
    find "$SDK/build-tools" \
        -mindepth 1 -maxdepth 1 \
        -type d 2>/dev/null |
        sort |
        while read -r x; do
            echo "  $x"
        done
else
    info "No build-tools directory"
fi

# ==============================================================
section "9. SDK MANAGER"

SDKMANAGER=""

for x in \
    "$SDK/cmdline-tools/latest/bin/sdkmanager" \
    "$SDK/cmdline-tools/bin/sdkmanager" \
    "$SDK/tools/bin/sdkmanager"
do
    if [ -x "$x" ]; then
        SDKMANAGER="$x"
        break
    fi
done

if [ -n "$SDKMANAGER" ]; then
    ok "sdkmanager found"
    echo "  $SDKMANAGER"

    echo
    info "sdkmanager version:"
    "$SDKMANAGER" --version 2>&1 | head -5

else
    bad "sdkmanager not found"
fi

# ==============================================================
section "10. LOCAL.PROPERTIES"

if [ -f local.properties ]; then
    ok "local.properties exists"
    cat local.properties

    LSDK=$(sed -n 's/^sdk.dir=//p' local.properties | head -1)

    if [ -n "$LSDK" ] && [ -d "$LSDK" ]; then
        ok "local.properties SDK path exists"
    else
        bad "local.properties points to missing SDK"
    fi
else
    bad "local.properties missing"
fi

# ==============================================================
section "11. LIBXRAY FILES"

for f in \
    libXray.aar \
    libXray-sources.jar \
    inspect-libxray.jar \
    libxray-api.txt
do
    if [ -f "$f" ]; then
        S=$(stat -c%s "$f" 2>/dev/null)
        ok "$f (${S:-unknown} bytes)"
    else
        bad "$f"
    fi
done

# ==============================================================
section "12. LIBXRAY AAR"

if [ -f libXray.aar ]; then

    python - <<'PY'
import zipfile
import re

f="libXray.aar"

try:
    with zipfile.ZipFile(f) as z:
        names=z.namelist()

    print("  entries:",len(names))

    abis=sorted({
        m.group(1)
        for n in names
        if (m:=re.search(r'^jni/([^/]+)/',n))
    })

    print("  ABIs:",", ".join(abis) if abis else "NONE")

    for abi in abis:
        target=f"jni/{abi}/libgojni.so"
        if target in names:
            print("  [OK] ",target)
        else:
            print("  [FAIL]",target)

except Exception as e:
    print("  [ERROR]",e)
PY

else
    bad "libXray.aar missing"
fi

# ==============================================================
section "13. LIBXRAY JAVA API"

if [ -f libxray-api.txt ]; then

    echo "  API size: $(wc -c < libxray-api.txt) bytes"

    for x in \
        LibXray \
        RunXrayRequest \
        TestXrayRequest \
        DialerController \
        ProcessFinder \
        PingBatchRequest \
        GetXrayStateResponse \
        XrayVersionResponse
    do
        if grep -q "$x" libxray-api.txt; then
            ok "$x"
        else
            bad "$x"
        fi
    done

else
    bad "libxray-api.txt missing"
fi

# ==============================================================
section "14. ANDROID MANIFEST"

MAN="app/src/main/AndroidManifest.xml"

if [ -f "$MAN" ]; then

    ok "AndroidManifest.xml"

    echo
    info "VPN service:"
    grep -nEi \
        'VpnService|BIND_VPN_SERVICE|FOREGROUND_SERVICE' \
        "$MAN" 2>/dev/null | head -30

else
    bad "AndroidManifest.xml"
fi

# ==============================================================
section "15. GRADLE ANDROID CONFIG"

for f in \
    app/build.gradle \
    app/build.gradle.kts
do
    if [ -f "$f" ]; then
        ok "$f"

        echo
        grep -nEi \
            'compileSdk|targetSdk|minSdk|buildToolsVersion|ndkVersion|namespace' \
            "$f" 2>/dev/null | head -40
    fi
done

# ==============================================================
section "16. XRAY SOURCE REFERENCES"

grep -RInE \
    --exclude-dir=.git \
    --exclude-dir=.gradle \
    --exclude-dir=build \
    'LibXray|RunXray|TestXray|XrayEngine|VpnService|libgojni' \
    app/src 2>/dev/null | head -100

# ==============================================================
section "17. GRADLE HELP"

if [ -x ./gradlew ]; then

    echo "  Running Gradle help..."

    ./gradlew help \
        --no-daemon \
        --console=plain \
        2>&1 |
        tee /tmp/nadervpn-gradle-help.log |
        tail -40

else
    bad "gradlew unavailable"
fi

# ==============================================================
section "18. BUILD TOOLS DIRECT TEST"

if [ -n "$SDK" ] && [ -d "$SDK/build-tools/34.0.0" ]; then

    BT="$SDK/build-tools/34.0.0"

    ok "Build Tools directory exists"

    for x in \
        aapt \
        aapt2 \
        d8 \
        zipalign
    do
        if [ -x "$BT/$x" ]; then
            ok "$x"
        else
            bad "$x"
        fi
    done

else
    bad "Cannot test Build Tools 34.0.0"
fi

# ==============================================================
section "19. FINAL DIAGNOSIS"

echo

if [ -z "$SDK" ] || [ ! -d "$SDK" ]; then

    echo "  >>> MAIN PROBLEM:"
    echo "  Android SDK is NOT installed/detected."
    echo

elif [ ! -d "$SDK/build-tools/34.0.0" ]; then

    echo "  >>> MAIN PROBLEM:"
    echo "  Build Tools 34.0.0 is MISSING."
    echo

elif [ ! -d "$SDK/platforms/android-34" ]; then

    echo "  >>> MAIN PROBLEM:"
    echo "  Android Platform 34 is MISSING."
    echo

elif [ ! -x "$SDK/build-tools/34.0.0/aapt2" ]; then

    echo "  >>> MAIN PROBLEM:"
    echo "  Build Tools exists but aapt2 is missing/not executable."
    echo

else

    echo "  >>> SDK BASIC CHECK:"
    echo "  PASS"
    echo
    echo "  The next problem is likely inside the Gradle/Android project."

fi

echo
echo "=============================================================="
echo "                    END OF DIAGNOSTIC"
echo "=============================================================="
