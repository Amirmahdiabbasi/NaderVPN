#!/data/data/com.termux/files/usr/bin/bash

set +e

ROOT="$(pwd)"
OUT="$ROOT/diagnose-result.txt"
TMP="$ROOT/.diagnose-tmp"

rm -rf "$TMP"
mkdir -p "$TMP"

exec > >(tee "$OUT") 2>&1

echo "============================================================"
echo "        NaderVPN / XRAY TERMUX FULL DIAGNOSTIC"
echo "============================================================"
echo "Date: $(date)"
echo "Root: $ROOT"
echo

# ------------------------------------------------------------
# Helpers
# ------------------------------------------------------------

section() {
    echo
    echo "============================================================"
    echo "$1"
    echo "============================================================"
}

ok()   { echo "  [OK]   $*"; }
warn() { echo "  [WARN] $*"; }
fail() { echo "  [FAIL] $*"; }
info() { echo "  [INFO] $*"; }

have() {
    command -v "$1" >/dev/null 2>&1
}

# ------------------------------------------------------------
# 1. TERMUX ENVIRONMENT
# ------------------------------------------------------------

section "[1] TERMUX ENVIRONMENT"

info "uname: $(uname -a)"
info "Termux prefix: ${PREFIX:-unknown}"
info "HOME: ${HOME:-unknown}"

if have termux-info; then
    termux-info 2>/dev/null
else
    warn "termux-info not installed"
fi

echo

for cmd in bash java javac gradle git unzip zip grep sed awk find file strings sha256sum; do
    if have "$cmd"; then
        ok "$cmd -> $(command -v "$cmd")"
    else
        warn "$cmd -> NOT FOUND"
    fi
done

echo

if have java; then
    java -version 2>&1 | head -3
fi

if have javac; then
    javac -version 2>&1
fi

if have gradle; then
    gradle --version 2>&1 | head -12
fi

# ------------------------------------------------------------
# 2. ANDROID SDK
# ------------------------------------------------------------

section "[2] ANDROID SDK"

echo "ANDROID_HOME=${ANDROID_HOME:-}"
echo "ANDROID_SDK_ROOT=${ANDROID_SDK_ROOT:-}"

SDK_CANDIDATES=""

[ -n "$ANDROID_HOME" ] && SDK_CANDIDATES="$SDK_CANDIDATES $ANDROID_HOME"
[ -n "$ANDROID_SDK_ROOT" ] && SDK_CANDIDATES="$SDK_CANDIDATES $ANDROID_SDK_ROOT"

SDK_CANDIDATES="$SDK_CANDIDATES \
$HOME/android-sdk \
$HOME/Android/Sdk \
$PREFIX/opt/android-sdk \
$PREFIX/share/android-sdk"

SDK_FOUND=""

for d in $SDK_CANDIDATES; do
    if [ -d "$d" ]; then
        SDK_FOUND="$d"
        ok "SDK directory: $d"
        break
    fi
done

if [ -z "$SDK_FOUND" ]; then
    fail "Android SDK directory NOT FOUND"
else
    info "Using SDK candidate: $SDK_FOUND"

    if [ -d "$SDK_FOUND/platform-tools" ]; then
        ok "platform-tools"
    else
        warn "platform-tools missing"
    fi

    if [ -d "$SDK_FOUND/platforms" ]; then
        ok "platforms directory"
        find "$SDK_FOUND/platforms" -maxdepth 1 -mindepth 1 -type d \
            -printf '    %f\n' 2>/dev/null
    else
        warn "platforms directory missing"
    fi

    if [ -d "$SDK_FOUND/build-tools" ]; then
        ok "build-tools directory"
        find "$SDK_FOUND/build-tools" -maxdepth 1 -mindepth 1 -type d \
            -printf '    %f\n' 2>/dev/null
    else
        warn "build-tools directory missing"
    fi

    if [ -x "$SDK_FOUND/cmdline-tools/latest/bin/sdkmanager" ]; then
        ok "sdkmanager found"
    elif [ -x "$SDK_FOUND/cmdline-tools/bin/sdkmanager" ]; then
        ok "sdkmanager found"
    elif have sdkmanager; then
        ok "sdkmanager in PATH: $(command -v sdkmanager)"
    else
        warn "sdkmanager not found"
    fi
fi

# local.properties

if [ -f "$ROOT/local.properties" ]; then
    ok "local.properties exists"
    echo "  --- local.properties ---"
    cat "$ROOT/local.properties"
    echo "  ------------------------"
else
    warn "local.properties missing"
fi

# ------------------------------------------------------------
# 3. PROJECT STRUCTURE
# ------------------------------------------------------------

section "[3] PROJECT STRUCTURE"

for p in \
    settings.gradle \
    settings.gradle.kts \
    build.gradle \
    build.gradle.kts \
    gradle.properties \
    gradlew \
    app \
    app/src \
    app/src/main \
    app/src/main/AndroidManifest.xml
do
    if [ -e "$ROOT/$p" ]; then
        ok "$p"
    else
        info "$p not found"
    fi
done

echo
echo "Important project files:"

find "$ROOT" \
    -path "$ROOT/.git" -prune -o \
    -path "$ROOT/.gradle" -prune -o \
    -path "$ROOT/build" -prune -o \
    -type f \
    \( -name "*.kt" -o -name "*.java" -o -name "*.xml" \
       -o -name "*.gradle" -o -name "*.gradle.kts" \
       -o -name "*.kts" \) \
    -print 2>/dev/null | sort | head -200

# ------------------------------------------------------------
# 4. LIBXRAY FILES
# ------------------------------------------------------------

section "[4] LIBXRAY FILES"

for f in \
    libXray.aar \
    libXray-sources.jar \
    inspect-libxray.jar \
    libxray-api.txt
do
    if [ -f "$ROOT/$f" ]; then
        size=$(wc -c < "$ROOT/$f")
        ok "$f : $size bytes"
    else
        warn "$f : missing"
    fi
done

# ------------------------------------------------------------
# 5. AAR CONTENT
# ------------------------------------------------------------

section "[5] LIBXRAY AAR CONTENT"

if [ -f "$ROOT/libXray.aar" ]; then

    if unzip -t "$ROOT/libXray.aar" >/dev/null 2>&1; then
        ok "libXray.aar ZIP integrity"

        unzip -l "$ROOT/libXray.aar" | head -100

        echo
        echo "--- Native libraries ---"

        unzip -l "$ROOT/libXray.aar" 2>/dev/null |
            grep -Ei 'jni/.+\.so|libgojni|\.so$'

        echo
        echo "--- Classes/JAR ---"

        unzip -l "$ROOT/libXray.aar" 2>/dev/null |
            grep -Ei 'classes\.jar|proguard|consumer-rules|pom|manifest'
    else
        fail "libXray.aar is not a valid ZIP"
    fi

else
    warn "libXray.aar missing"
fi

# ------------------------------------------------------------
# 6. ABI
# ------------------------------------------------------------

section "[6] NATIVE ABI"

if [ -f "$ROOT/libXray.aar" ]; then

    unzip -l "$ROOT/libXray.aar" 2>/dev/null |
        grep -Eo 'jni/[^/]+/' |
        sort -u

    echo
    for abi in arm64-v8a armeabi-v7a x86 x86_64; do
        if unzip -l "$ROOT/libXray.aar" 2>/dev/null |
            grep -q "jni/$abi/"; then
            ok "$abi"
        else
            warn "$abi missing"
        fi
    done

fi

# ------------------------------------------------------------
# 7. SOURCE / API INSPECTION
# ------------------------------------------------------------

section "[7] LIBXRAY API / SOURCE"

if [ -f "$ROOT/libxray-api.txt" ]; then

    echo "--- API size ---"
    wc -c "$ROOT/libxray-api.txt"

    echo
    echo "--- Important API names ---"

    grep -Ein \
        'LibXray|RunXray|TestXray|Ping|Geo|Share|Age|Dialer|Process|State|Port|Error' \
        "$ROOT/libxray-api.txt" 2>/dev/null |
        head -150

fi

if [ -f "$ROOT/libXray-sources.jar" ]; then

    echo
    echo "--- Java source files ---"

    unzip -l "$ROOT/libXray-sources.jar" 2>/dev/null |
        grep '\.java$'

    echo
    echo "--- LibXray.java ---"

    unzip -p "$ROOT/libXray-sources.jar" \
        'libXray/LibXray.java' 2>/dev/null |
        sed -n '1,260p'

fi

# ------------------------------------------------------------
# 8. CLASS FILES
# ------------------------------------------------------------

section "[8] COMPILED CLASSES"

if [ -f "$ROOT/inspect-libxray.jar" ]; then

    if unzip -t "$ROOT/inspect-libxray.jar" >/dev/null 2>&1; then
        ok "inspect-libxray.jar integrity"

        echo
        unzip -l "$ROOT/inspect-libxray.jar" 2>/dev/null |
            grep '\.class$' |
            grep -Ei \
            'LibXray|RunXray|TestXray|Ping|Dialer|Process|Geo|State|Port'

    else
        fail "inspect-libxray.jar invalid"
    fi

fi

# ------------------------------------------------------------
# 9. ANDROID MANIFEST
# ------------------------------------------------------------

section "[9] ANDROID MANIFEST"

MANIFEST="$ROOT/app/src/main/AndroidManifest.xml"

if [ -f "$MANIFEST" ]; then

    ok "AndroidManifest.xml found"

    echo "--- VPN / service related lines ---"

    grep -Ein \
        'VpnService|service|permission|android:exported|foreground|network|internet' \
        "$MANIFEST" 2>/dev/null |
        head -150

else
    fail "AndroidManifest.xml missing"
fi

# ------------------------------------------------------------
# 10. GRADLE CONFIG
# ------------------------------------------------------------

section "[10] GRADLE CONFIG"

for f in \
    "$ROOT/settings.gradle" \
    "$ROOT/settings.gradle.kts" \
    "$ROOT/build.gradle" \
    "$ROOT/build.gradle.kts" \
    "$ROOT/app/build.gradle" \
    "$ROOT/app/build.gradle.kts" \
    "$ROOT/gradle.properties"
do
    if [ -f "$f" ]; then

        echo
        echo "--- $(realpath --relative-to="$ROOT" "$f" 2>/dev/null || echo "$f") ---"

        grep -Ein \
            'compileSdk|minSdk|targetSdk|buildToolsVersion|implementation|api |aar|xray|libXray|jniLibs|ndk|namespace|applicationId|version' \
            "$f" 2>/dev/null |
            head -200
    fi
done

# ------------------------------------------------------------
# 11. SOURCE REFERENCES
# ------------------------------------------------------------

section "[11] XRAY / VPN CODE REFERENCES"

echo "--- Kotlin / Java references ---"

grep -RInE \
    'LibXray|RunXray|TestXray|VpnService|libgojni|xray|DialerController|ProcessFinder|PingBatch' \
    "$ROOT/app/src" \
    --include='*.kt' \
    --include='*.java' \
    --include='*.xml' \
    2>/dev/null |
    head -300

# ------------------------------------------------------------
# 12. FIND ACTUAL CALLS
# ------------------------------------------------------------

section "[12] XRAY CALL SITES"

for key in \
    'RunXray' \
    'TestXray' \
    'LibXray' \
    'startXray' \
    'stopXray' \
    'VpnService' \
    'protect(' \
    'Builder('
do
    echo
    echo "--- $key ---"

    grep -RInF "$key" "$ROOT/app/src" \
        --include='*.kt' \
        --include='*.java' \
        2>/dev/null |
        head -80
done

# ------------------------------------------------------------
# 13. CONFIG FILES
# ------------------------------------------------------------

section "[13] CONFIG REFERENCES"

find "$ROOT/app/src" \
    -type f \
    \( -name "*.json" -o -name "*.conf" -o -name "*.txt" \) \
    -print 2>/dev/null |
    sort |
    head -100

echo
echo "--- config-related source lines ---"

grep -RInE \
    'config|configuration|json|vmess|vless|trojan|shadowsocks|socks|http|grpc|reality|wireguard|tun|dns|route' \
    "$ROOT/app/src" \
    --include='*.kt' \
    --include='*.java' \
    --include='*.json' \
    2>/dev/null |
    head -300

# ------------------------------------------------------------
# 14. APK DISCOVERY
# ------------------------------------------------------------

section "[14] APK DISCOVERY"

APK_LIST="$TMP/apks.txt"

find "$ROOT" \
    -type f \
    -name "*.apk" \
    -not -path "$ROOT/.gradle/*" \
    -not -path "$ROOT/build/intermediates/*" \
    -print 2>/dev/null |
    sort > "$APK_LIST"

if [ -s "$APK_LIST" ]; then

    ok "APK files found"

    while IFS= read -r apk; do

        echo
        echo "------------------------------------------------------------"
        echo "APK: $apk"
        echo "------------------------------------------------------------"

        ls -lh "$apk"

        if unzip -t "$apk" >/dev/null 2>&1; then
            ok "APK ZIP integrity"
        else
            fail "APK ZIP integrity"
            continue
        fi

        echo
        echo "--- Native libraries ---"

        unzip -l "$apk" 2>/dev/null |
            grep -Ei \
            'lib/.+\.so|libgojni|xray'

        echo
        echo "--- DEX ---"

        unzip -l "$apk" 2>/dev/null |
            grep -Ei '\.dex$'

        echo
        echo "--- Manifest ---"

        unzip -l "$apk" 2>/dev/null |
            grep -i 'AndroidManifest.xml'

        echo
        echo "--- ABI detected in APK ---"

        for abi in arm64-v8a armeabi-v7a x86 x86_64; do
            if unzip -l "$apk" 2>/dev/null |
                grep -q "lib/$abi/"; then
                ok "$abi"
            else
                warn "$abi not present"
            fi
        done

        echo
        echo "--- SHA256 ---"

        sha256sum "$apk"

    done < "$APK_LIST"

else
    warn "No APK found inside project"
fi

# ------------------------------------------------------------
# 15. APKTOOL / AAPT / JADX OPTIONAL
# ------------------------------------------------------------

section "[15] APK ANALYSIS TOOLS"

for cmd in aapt aapt2 apktool jadx apksigner zipalign; do
    if have "$cmd"; then
        ok "$cmd -> $(command -v "$cmd")"
    else
        info "$cmd -> not installed"
    fi
done

# ------------------------------------------------------------
# 16. APK PACKAGE INFORMATION
# ------------------------------------------------------------

section "[16] APK PACKAGE INFO"

if have aapt && [ -s "$APK_LIST" ]; then

    while IFS= read -r apk; do

        echo
        echo "--- $(basename "$apk") ---"

        aapt dump badging "$apk" 2>/dev/null |
            grep -E \
            'package:|sdkVersion|targetSdkVersion|uses-permission|uses-feature' |
            head -100

    done < "$APK_LIST"

else
    info "aapt unavailable or APK missing"
fi

# ------------------------------------------------------------
# 17. APK XRAY STRINGS
# ------------------------------------------------------------

section "[17] APK NATIVE STRINGS"

if [ -s "$APK_LIST" ]; then

    while IFS= read -r apk; do

        echo
        echo "--- $(basename "$apk") ---"

        mkdir -p "$TMP/apk"

        unzip -oq "$apk" 'lib/*' -d "$TMP/apk" 2>/dev/null

        find "$TMP/apk" -type f -name "*.so" -print 2>/dev/null |
        while IFS= read -r so; do

            echo
            echo "SO: $so"

            echo "Size:"
            ls -lh "$so"

            echo "Interesting strings:"

            strings "$so" 2>/dev/null |
                grep -Ei \
                'xray|libxray|proxy|routing|dispatcher|sniffer|vmess|vless|trojan|shadowsocks|socks|tun|grpc|reality' |
                head -100

        done

        rm -rf "$TMP/apk"

    done < "$APK_LIST"

fi

# ------------------------------------------------------------
# 18. GRADLE SDK TEST
# ------------------------------------------------------------

section "[18] GRADLE SDK TEST"

if [ -x "$ROOT/gradlew" ]; then

    ok "gradlew exists"

    echo
    echo "--- Gradle projects ---"

    "$ROOT/gradlew" projects \
        --no-daemon \
        --console=plain \
        2>&1 |
        tee "$TMP/gradle-projects.txt" |
        tail -100

    echo
    echo "--- SDK-related Gradle diagnostics ---"

    "$ROOT/gradlew" \
        :app:assembleDebug \
        --dry-run \
        --no-daemon \
        --console=plain \
        2>&1 |
        grep -Ei \
        'sdk|android|build tools|compileSdk|platform' |
        head -100

else
    warn "gradlew not executable/present"
fi

# ------------------------------------------------------------
# 19. ACTUAL BUILD
# ------------------------------------------------------------

section "[19] BUILD CHECK"

if [ -x "$ROOT/gradlew" ]; then

    echo "Running assembleDebug..."
    echo

    "$ROOT/gradlew" \
        assembleDebug \
        --no-daemon \
        --console=plain \
        2>&1 |
        tee "$TMP/build.log"

    BUILD_RC=${PIPESTATUS[0]}

    echo
    echo "Build exit code: $BUILD_RC"

    if [ "$BUILD_RC" -eq 0 ]; then
        ok "BUILD SUCCESS"
    else
        fail "BUILD FAILED"

        echo
        echo "--- IMPORTANT BUILD ERRORS ---"

        grep -Ein \
            'FAILURE:|What went wrong:|Execution failed|Could not|error:|AAPT|Manifest|Duplicate|SDK|Build Tools|Caused by:' \
            "$TMP/build.log" |
            tail -100
    fi

else
    warn "gradlew unavailable"
fi

# ------------------------------------------------------------
# 20. GENERATED APK AFTER BUILD
# ------------------------------------------------------------

section "[20] GENERATED APK"

find "$ROOT/app/build" \
    -type f \
    -name "*.apk" \
    -print 2>/dev/null |
    sort

# ------------------------------------------------------------
# 21. LOGCAT
# ------------------------------------------------------------

section "[21] LOGCAT CHECK"

if have adb; then
    ok "adb found"

    echo
    echo "--- adb devices ---"
    adb devices 2>&1

    echo
    echo "--- recent Xray/VPN/JNI logs ---"

    adb logcat -d -v time 2>/dev/null |
        grep -Ei \
        'xray|libxray|gojni|jni|VpnService|VPN|NaderVpn|NaderVPN|Tunnel|Dialer|routing|proxy|panic|fatal|exception|crash' |
        tail -300

else
    info "adb not available in Termux"
    info "If Android debugging is unavailable, this section cannot inspect device logcat."
fi

# ------------------------------------------------------------
# 22. PROJECT ERROR SEARCH
# ------------------------------------------------------------

section "[22] PROJECT ERROR SEARCH"

grep -RInE \
    'TODO|FIXME|UnsupportedOperationException|NotImplemented|throw Exception|return null|return false' \
    "$ROOT/app/src" \
    --include='*.kt' \
    --include='*.java' \
    2>/dev/null |
    head -300

# ------------------------------------------------------------
# 23. GIT STATUS
# ------------------------------------------------------------

section "[23] GIT STATUS"

if [ -d "$ROOT/.git" ]; then

    git status --short 2>/dev/null

    echo
    git branch --show-current 2>/dev/null

else
    info "Not a git repository"
fi

# ------------------------------------------------------------
# 24. FILE HASHES
# ------------------------------------------------------------

section "[24] IMPORTANT FILE HASHES"

for f in \
    libXray.aar \
    libXray-sources.jar \
    inspect-libxray.jar \
    libxray-api.txt
do
    if [ -f "$ROOT/$f" ]; then
        sha256sum "$ROOT/$f"
    fi
done

# ------------------------------------------------------------
# 25. FINAL DIAGNOSIS
# ------------------------------------------------------------

section "[25] FINAL DIAGNOSIS"

echo

SDK_OK=0
AAR_OK=0
ABI_OK=0
SOURCE_OK=0
VPN_OK=0
XRAY_OK=0
APK_OK=0
BUILD_OK=0

[ -n "$SDK_FOUND" ] && SDK_OK=1
[ -f "$ROOT/libXray.aar" ] && AAR_OK=1
[ -n "$(find "$ROOT" -type f -name '*.so' 2>/dev/null | head -1)" ] && ABI_OK=1
[ -f "$ROOT/libXray-sources.jar" ] && SOURCE_OK=1

if grep -RqiE \
    'VpnService' \
    "$ROOT/app/src" \
    --include='*.kt' \
    --include='*.java' \
    --include='*.xml' \
    2>/dev/null; then
    VPN_OK=1
fi

if grep -RqiE \
    'LibXray|RunXray|TestXray' \
    "$ROOT/app/src" \
    --include='*.kt' \
    --include='*.java' \
    2>/dev/null; then
    XRAY_OK=1
fi

if [ -s "$APK_LIST" ]; then
    APK_OK=1
fi

if [ -f "$TMP/build.log" ]; then
    if grep -qE \
        'BUILD SUCCESSFUL' \
        "$TMP/build.log"; then
        BUILD_OK=1
    fi
fi

printf "%-25s : %s\n" "Android SDK" \
    "$([ "$SDK_OK" -eq 1 ] && echo OK || echo MISSING)"

printf "%-25s : %s\n" "libXray.aar" \
    "$([ "$AAR_OK" -eq 1 ] && echo OK || echo MISSING)"

printf "%-25s : %s\n" "Native ABI files" \
    "$([ "$ABI_OK" -eq 1 ] && echo FOUND || echo MISSING)"

printf "%-25s : %s\n" "Source JAR" \
    "$([ "$SOURCE_OK" -eq 1 ] && echo FOUND || echo MISSING)"

printf "%-25s : %s\n" "Android VpnService" \
    "$([ "$VPN_OK" -eq 1 ] && echo FOUND || echo MISSING)"

printf "%-25s : %s\n" "LibXray/Xray calls" \
    "$([ "$XRAY_OK" -eq 1 ] && echo FOUND || echo MISSING)"

printf "%-25s : %s\n" "APK" \
    "$([ "$APK_OK" -eq 1 ] && echo FOUND || echo MISSING)"

printf "%-25s : %s\n" "Gradle build" \
    "$([ "$BUILD_OK" -eq 1 ] && echo SUCCESS || echo FAILED/UNKNOWN)"

echo
echo "------------------------------------------------------------"

if [ "$SDK_OK" -eq 0 ]; then
    fail "PRIMARY PROBLEM: Android SDK is missing or not detected."
elif [ "$BUILD_OK" -eq 0 ]; then
    warn "PRIMARY PROBLEM: Gradle build is not successful."
    echo
    echo "Look above for the FIRST Gradle error."
else
    ok "Gradle build appears successful."

    if [ "$APK_OK" -eq 1 ]; then
        ok "APK exists."

        if [ "$XRAY_OK" -eq 1 ] && [ "$VPN_OK" -eq 1 ]; then
            info "Project contains both Xray/LibXray and VpnService integration."
            info "If VPN still does not connect, the next target is RUNTIME DIAGNOSTICS."
            info "That means config/startup/TUN/DNS/routing/runtime logs."
        fi
    fi
fi

echo
echo "============================================================"
echo "Diagnostic complete."
echo "============================================================"
echo
echo "Full report:"
echo "$OUT"
echo
echo "Temporary diagnostics:"
echo "$TMP"
echo

rm -rf "$TMP"

exit 0
