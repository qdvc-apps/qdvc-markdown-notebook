#!/usr/bin/env bash
#
# Builds Markdown Notebook and, with --install, puts it on your phone over Wi-Fi
# using Android's wireless debugging (Android 11 or later).
#
# Usage:
#   scripts/build-app.sh                 Build the APK only.
#   scripts/build-app.sh --install       Build, install on your phone, and open it.
#
# What it builds: by default the "personal" build type, which is the release
# code, not debuggable, signed with this computer's automatic debug key. On
# GrapheneOS a debuggable build runs interpreted (it gets no ahead-of-time code
# and there is no JIT), so the everyday build must not be debuggable. It
# installs over a debug build and keeps the app's data. Use --debug for the
# debuggable build when you need the debugger or Layout Inspector.
#
# Options:
#   -i, --install       Install on a phone connected by wireless debugging.
#   -d, --debug         Build the debuggable debug build instead of "personal".
#   -s, --serial ID     Install on this device instead (an adb serial, or the
#                       phone's IP:port from the Wireless debugging screen).
#                       Use this for a USB phone or an emulator.
#   -j, --java-home DIR Build with the JDK in DIR (17 or later, with javac), for
#                       example Android Studio's bundled one:
#                         --java-home ~/android-studio/jbr
#                       Takes priority over the JAVA_HOME environment variable.
#       --pair          Pair this computer with a phone first (implies --install).
#       --no-launch     Don't open the app after installing.
#       --clean         Clean before building.
#   -h, --help          Show this help.
#
# The first time, the script walks you through pairing: on the phone, open
# Settings > Developer options > Wireless debugging > "Pair device with pairing
# code". After that, the phone is found on the network automatically whenever
# wireless debugging is on and both are on the same Wi-Fi.
#
# Installing replaces the app and keeps its data. The script finds the Android
# SDK (ANDROID_HOME, ANDROID_SDK_ROOT, local.properties, or the usual install
# folders) and a JDK 17 or later: the one given with --java-home, else
# JAVA_HOME if that is one, else Android Studio's bundled JDK, else the newest
# other JDK installed.

# Written for bash 3.2 (macOS's /bin/bash) as well as Linux: no associative
# arrays, no mapfile, no ${var,,}, and no "${empty_array[@]}" under set -u.
set -euo pipefail

APP_ID="qdvc.markdownnotebook.android.app"
ACTIVITY=".MainActivity"
# How long after opening the app to check that it's still running.
CRASH_CHECK_SECONDS=4

# Resolve this script's own path before changing directory, so --help can still
# read it however the script was invoked (e.g. "bash build-app.sh" from scripts/).
SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"
ROOT="$(cd "$(dirname "$SELF")/.." && pwd)"
cd "$ROOT"

# --- output helpers -------------------------------------------------------- #

say() { printf '==> %s\n' "$*"; }
warn() { printf 'Warning: %s\n' "$*" >&2; }
die() { printf 'Error: %s\n' "$*" >&2; exit 1; }

usage() {
    # Print the comment block at the top of this file, without the leading "# ".
    awk 'NR > 2 { if ($0 !~ /^#/) exit; sub(/^# ?/, ""); print }' "$SELF"
}

# --- options --------------------------------------------------------------- #

INSTALL=0
SERIAL=""
FORCE_PAIR=0
LAUNCH=1
CLEAN=0
JAVA_HOME_ARG=""
VARIANT="personal"

while [ $# -gt 0 ]; do
    case "$1" in
        -i|--install) INSTALL=1 ;;
        -d|--debug) VARIANT="debug" ;;
        -s|--serial)
            [ $# -ge 2 ] || die "$1 needs a device id or IP:port."
            SERIAL="$2"; INSTALL=1; shift ;;
        -j|--java-home)
            [ $# -ge 2 ] || die "$1 needs a folder: the JDK's home, which contains bin/javac."
            JAVA_HOME_ARG="$2"; shift ;;
        --java-home=*) JAVA_HOME_ARG="${1#--java-home=}" ;;
        --pair) FORCE_PAIR=1; INSTALL=1 ;;
        --no-launch) LAUNCH=0 ;;
        --clean) CLEAN=1 ;;
        -h|--help) usage; exit 0 ;;
        *) die "Unknown option: $1 (see --help)" ;;
    esac
    shift
done

# --- toolchain ------------------------------------------------------------- #

sdk_from_local_properties() {
    [ -f local.properties ] || return 0
    # local.properties escapes ":" and "\" (Windows paths), so undo that.
    sed -n 's/^sdk\.dir=//p' local.properties | head -n 1 | sed 's/\\:/:/g; s/\\\\/\\/g'
}

find_sdk() {
    local candidate
    for candidate in \
        "${ANDROID_HOME:-}" \
        "${ANDROID_SDK_ROOT:-}" \
        "$(sdk_from_local_properties)" \
        "$HOME/Library/Android/sdk" \
        "$HOME/Android/Sdk" \
        "${LOCALAPPDATA:-/nonexistent}/Android/Sdk"; do
        if [ -n "$candidate" ] && [ -d "$candidate" ]; then
            printf '%s\n' "$candidate"
            return 0
        fi
    done
    return 1
}

# --- Java ------------------------------------------------------------------- #
#
# Gradle compiles with the JVM it runs on, so that must be a full JDK (with
# javac), version 17 or later. A Java *runtime* is not enough: Debian/Ubuntu's
# openjdk-NN-jre packages install java without javac, and Gradle then fails with
# "Toolchain installation '…' does not provide the required capabilities:
# [JAVA_COMPILER]".

is_jdk() { [ -n "$1" ] && [ -x "$1/bin/java" ] && [ -x "$1/bin/javac" ]; }

java_major() {
    local v
    v="$("$1/bin/java" -version 2>&1 | awk -F'"' '/version/ { print $2; exit }')"
    v="${v%%.*}"
    [ "$v" = "1" ] && v=8   # "1.8.0_x" is Java 8
    case "$v" in ''|*[!0-9]*) v=0 ;; esac
    printf '%s\n' "$v"
}

usable_jdk() { is_jdk "$1" && [ "$(java_major "$1")" -ge 17 ]; }

# Follows symlinks without readlink -f, which macOS lacked before 12.3.
resolve_path() {
    local p="$1" target
    while [ -L "$p" ]; do
        target="$(readlink "$p")"
        case "$target" in
            /*) p="$target" ;;
            *) p="$(dirname "$p")/$target" ;;
        esac
    done
    printf '%s\n' "$p"
}

# Android Studio's bundled JDK ("jbr"), wherever Studio was installed: the
# official archive, Snap, Flatpak or JetBrains Toolbox.
studio_jdk_candidates() {
    local d
    for d in \
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
        "$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
        /opt/android-studio/jbr \
        "$HOME/android-studio/jbr" \
        /usr/local/android-studio/jbr \
        /snap/android-studio/current/jbr \
        "$HOME/.local/share/flatpak/app/com.google.AndroidStudio/current/active/files/extra/android-studio/jbr" \
        /var/lib/flatpak/app/com.google.AndroidStudio/current/active/files/extra/android-studio/jbr \
        "$HOME/.local/share/JetBrains/Toolbox/apps"/android-studio*/jbr \
        "$HOME/.local/share/JetBrains/Toolbox/apps"/AndroidStudio/*/*/jbr; do
        printf '%s\n' "$d"
    done
}

# Other JDKs: system packages, macOS installs, SDKMAN, IntelliJ downloads, PATH.
system_jdk_candidates() {
    local d j
    for d in /usr/lib/jvm/* /usr/java/* \
        /Library/Java/JavaVirtualMachines/*/Contents/Home \
        "$HOME/Library/Java/JavaVirtualMachines"/*/Contents/Home \
        "$HOME/.sdkman/candidates/java"/* \
        "$HOME/.jdks"/*; do
        if [ -d "$d" ]; then printf '%s\n' "$d"; fi
    done
    if [ -x /usr/libexec/java_home ]; then /usr/libexec/java_home 2>/dev/null || true; fi
    if j="$(command -v javac 2>/dev/null)"; then
        d="$(dirname "$(dirname "$(resolve_path "$j")")")"
        # macOS's /usr/bin/javac is a launcher stub, not a JDK; java_home covers it.
        if [ "$d" != "/usr" ]; then printf '%s\n' "$d"; fi
    fi
    return 0
}

pick_jdk() {
    local c v best="" best_v=0
    if usable_jdk "${JAVA_HOME:-}"; then
        printf '%s\n' "$JAVA_HOME"
        return 0
    fi
    # Prefer Android Studio's own JDK, so command-line builds match Studio's.
    while IFS= read -r c; do
        if usable_jdk "$c"; then printf '%s\n' "$c"; return 0; fi
    done <<CANDIDATES
$(studio_jdk_candidates)
CANDIDATES
    # Otherwise the newest JDK 17+ installed.
    while IFS= read -r c; do
        is_jdk "$c" || continue
        v="$(java_major "$c")"
        if [ "$v" -ge 17 ] && [ "$v" -gt "$best_v" ]; then best="$c"; best_v="$v"; fi
    done <<CANDIDATES
$(system_jdk_candidates)
CANDIDATES
    [ -n "$best" ] || return 1
    printf '%s\n' "$best"
}

# Explains why the java on PATH can't be used, if that's the problem.
describe_path_java() {
    local j home
    j="$(command -v java 2>/dev/null)" || return 0
    home="$(dirname "$(dirname "$(resolve_path "$j")")")"
    if ! [ -x "$home/bin/javac" ]; then
        printf 'The java on your PATH (%s) is a Java runtime only, without javac.\n' "$home"
    elif [ "$(java_major "$home")" -lt 17 ]; then
        printf 'The java on your PATH (%s) is Java %s; 17 or later is needed.\n' \
            "$home" "$(java_major "$home")"
    fi
}

if SDK="$(find_sdk)"; then
    export ANDROID_HOME="$SDK"
else
    die "Couldn't find the Android SDK. Open the project once in Android Studio (it
writes local.properties), or set ANDROID_HOME to the SDK folder."
fi

# Turns what was given to --java-home into a JDK home folder. Besides the home
# itself it accepts its bin folder, its bin/java, and a macOS .jdk bundle.
normalise_java_home() {
    local d="$1"
    # The shell doesn't expand "~" in --java-home=~/jbr or inside quotes, so do it
    # here. (The patterns deliberately match a literal tilde.)
    # shellcheck disable=SC2088
    case "$d" in
        "~") d="$HOME" ;;
        "~/"*) d="$HOME/${d#"~/"}" ;;
    esac
    while [ "${#d}" -gt 1 ] && [ "${d%/}" != "$d" ]; do d="${d%/}"; done
    case "$d" in
        */bin/java) d="$(dirname "$(dirname "$d")")" ;;
        */bin) d="$(dirname "$d")" ;;
    esac
    if [ ! -x "$d/bin/java" ] && [ -x "$d/Contents/Home/bin/java" ]; then
        d="$d/Contents/Home"
    fi
    printf '%s\n' "$d"
}

if [ -n "$JAVA_HOME_ARG" ]; then
    # An explicit choice is used as given, or refused with the reason: never
    # silently swapped for some other JDK.
    JDK="$(normalise_java_home "$JAVA_HOME_ARG")"
    if [ ! -d "$JDK" ]; then
        die "--java-home: $JDK doesn't exist."
    elif [ ! -x "$JDK/bin/java" ]; then
        die "--java-home: $JDK has no bin/java, so it isn't a Java installation."
    elif [ ! -x "$JDK/bin/javac" ]; then
        die "--java-home: $JDK is a Java runtime only, without javac. Gradle needs a
full JDK. On Debian/Ubuntu, the matching openjdk-NN-jdk-headless package adds
javac to that same folder."
    elif [ "$(java_major "$JDK")" -lt 17 ]; then
        die "--java-home: $JDK is Java $(java_major "$JDK"); 17 or later is needed."
    fi
    export JAVA_HOME="$JDK"
    say "Using Java $(java_major "$JDK") from $JDK (--java-home)"
else
    if [ -n "${JAVA_HOME:-}" ] && ! usable_jdk "$JAVA_HOME"; then
        warn "JAVA_HOME ($JAVA_HOME) isn't a JDK 17 or later with javac; looking for one."
    fi
    if JDK="$(pick_jdk)"; then
        export JAVA_HOME="$JDK"
        say "Using Java $(java_major "$JDK") from $JDK"
    else
        die "No JDK 17 or later was found. Gradle needs a full JDK (with the javac
compiler), not just a Java runtime.
$(describe_path_java)
Either:
  - pass Android Studio's bundled JDK, the \"jbr\" folder inside its install
    folder: scripts/build-app.sh --java-home ~/android-studio/jbr
  - or install a JDK, for example:
      Debian/Ubuntu:  sudo apt install openjdk-21-jdk-headless
      Fedora:         sudo dnf install java-21-openjdk-devel
      macOS:          brew install openjdk@21"
    fi
fi

# --- build ----------------------------------------------------------------- #

[ -x ./gradlew ] || chmod +x ./gradlew 2>/dev/null || true

# The default build needs a "personal" build type in the app's build file.
# Without one, Gradle would fail with the unhelpful "Task 'assemblePersonal' not
# found", so say what to add instead.
has_personal_build_type() {
    local f
    for f in app/build.gradle.kts app/build.gradle; do
        if [ -f "$f" ] && grep -Eq 'create\("personal"\)|^[[:space:]]*personal[[:space:]]*\{' "$f"; then
            return 0
        fi
    done
    return 1
}

if [ "$VARIANT" = "personal" ] && ! has_personal_build_type; then
    die "This app has no \"personal\" build type, which this script builds by default.
It's the release code, not debuggable, signed with this computer's debug key:
on GrapheneOS a debuggable build runs interpreted. Add this inside
android { buildTypes { … } } in app/build.gradle.kts:

        create(\"personal\") {
            initWith(getByName(\"release\"))
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName(\"debug\")
            matchingFallbacks += listOf(\"release\")
        }

Or build the debuggable debug build for now with --debug."
fi

if [ "$VARIANT" = "personal" ]; then
    TASK=":app:assemblePersonal"
    say "Building the personal APK (release code, not debuggable, signed with this computer's debug key)…"
else
    TASK=":app:assembleDebug"
    say "Building the debug APK (debuggable)…"
fi
if [ "$CLEAN" -eq 1 ]; then
    ./gradlew clean "$TASK"
else
    ./gradlew "$TASK"
fi

# The newest APK the build wrote (normally app-personal.apk or app-debug.apk).
APK_DIR="app/build/outputs/apk/$VARIANT"
APK=""
for f in "$APK_DIR"/*.apk; do
    if [ -f "$f" ] && { [ -z "$APK" ] || [ "$f" -nt "$APK" ]; }; then APK="$f"; fi
done
[ -n "$APK" ] || die "The build finished but no APK was found in $APK_DIR."
say "Built $APK"

[ "$INSTALL" -eq 1 ] || exit 0

# --- adb ------------------------------------------------------------------- #

if [ -x "$SDK/platform-tools/adb" ]; then
    ADB="$SDK/platform-tools/adb"
elif command -v adb >/dev/null 2>&1; then
    ADB="$(command -v adb)"
else
    die "adb wasn't found. In Android Studio, open the SDK Manager > SDK Tools and
install \"Android SDK Platform-Tools\"."
fi

"$ADB" start-server >/dev/null 2>&1 || true

# Serials of devices that are connected and authorised.
ready_devices() {
    "$ADB" devices | awk 'NR > 1 && $2 == "device" { print $1 }'
}

# Wireless devices appear as IP:port, or by their mDNS name.
is_wireless() {
    case "$1" in
        *:[0-9]*|*_adb-tls-connect*) return 0 ;;
        *) return 1 ;;
    esac
}

ready_wireless_devices() {
    local d
    for d in $(ready_devices); do
        if is_wireless "$d"; then printf '%s\n' "$d"; fi
    done
}

# Addresses (IP:port) of phones advertising an adb service on this network.
# $1 is "_adb-tls-connect" (paired phones) or "_adb-tls-pairing" (a phone
# showing its pairing dialog).
mdns_addresses() {
    local out
    out="$("$ADB" mdns services 2>/dev/null || true)"
    printf '%s\n' "$out" | awk -v t="$1" 'index($0, t) { print $NF }' |
        grep -E '^[0-9A-Fa-f.:]+:[0-9]+$' || true
}

# Captures adb's output rather than piping it into grep -q: with pipefail, grep
# exiting early can SIGPIPE adb and turn a success into a failure.
adb_connect() {
    local out
    out="$("$ADB" connect "$1" 2>&1 || true)"
    case "$out" in
        *"connected to"*) return 0 ;;   # also matches "already connected to"
        *) printf '%s\n' "$out" >&2; return 1 ;;
    esac
}

connect_discovered() {
    local addr ok=1
    for addr in $(mdns_addresses _adb-tls-connect); do
        say "Connecting to the phone at $addr…"
        if adb_connect "$addr"; then ok=0; fi
    done
    return $ok
}

# Waits up to $1 seconds for a wireless device to be ready.
wait_for_wireless() {
    local i=0
    while [ "$i" -lt "$1" ]; do
        if [ -n "$(ready_wireless_devices)" ]; then return 0; fi
        connect_discovered >/dev/null 2>&1 || true
        sleep 1
        i=$((i + 1))
    done
    [ -n "$(ready_wireless_devices)" ]
}

require_terminal() {
    [ -t 0 ] || die "$1 Run this script in a terminal to be walked through it, or
pass --serial IP:port."
}

pair_phone() {
    require_terminal "This computer needs to be paired with your phone."
    cat <<'EOF'

To pair this computer with your phone (needed once per computer):
  1. Put the phone on the same Wi-Fi network as this computer.
  2. On the phone: Settings > Developer options > Wireless debugging. Turn it on
     and allow it for this network if asked.
  3. Tap "Pair device with pairing code", and keep that dialog open.

EOF
    printf 'Press Enter when the pairing code is showing on the phone… '
    read -r _

    local addr code out
    addr="$(mdns_addresses _adb-tls-pairing | head -n 1)"
    if [ -n "$addr" ]; then
        say "Found the phone's pairing service at $addr."
    else
        printf 'Type the "IP address & Port" shown in the pairing dialog (like 192.168.1.23:37099): '
        read -r addr
    fi
    printf 'Type the six-digit Wi-Fi pairing code: '
    read -r code

    out="$("$ADB" pair "$addr" "$code" 2>&1 || true)"
    printf '%s\n' "$out"
    case "$out" in
        *"Successfully paired"*) ;;
        *) die "Pairing didn't work. Check the code and that both devices are on the same
Wi-Fi, then run this again with --pair." ;;
    esac
}

connect_after_pairing() {
    say "Looking for the phone on the network…"
    if wait_for_wireless 10; then return 0; fi
    # Some networks block mDNS discovery; fall back to typing the address.
    require_terminal "The phone couldn't be found on the network."
    local addr
    cat <<'EOF'

The phone wasn't found automatically (some Wi-Fi networks block discovery).
On the Wireless debugging screen, under "IP address & Port", there is an
address like 192.168.1.23:41235. It is not the pairing dialog's address.
EOF
    printf 'Type that address: '
    read -r addr
    adb_connect "$addr" || die "Couldn't connect to $addr."
    wait_for_wireless 5 || die "Connected to $addr, but the phone isn't ready. Unlock it and
check for an \"Allow debugging\" prompt."
}

choose_device() {
    # $@ = candidate serials (more than one).
    require_terminal "More than one phone is connected."
    local i=1 d choice
    say "More than one phone is connected:"
    for d in "$@"; do
        printf '  %d) %s (%s)\n' "$i" "$d" \
            "$("$ADB" -s "$d" shell getprop ro.product.model 2>/dev/null | tr -d '\r' || true)"
        i=$((i + 1))
    done
    printf 'Install on which one? [1-%d] ' "$#"
    read -r choice
    case "$choice" in
        ''|*[!0-9]*) die "Not a number: $choice" ;;
    esac
    [ "$choice" -ge 1 ] && [ "$choice" -le "$#" ] || die "Not in the list: $choice"
    i=1
    for d in "$@"; do
        if [ "$i" -eq "$choice" ]; then SERIAL="$d"; return 0; fi
        i=$((i + 1))
    done
}

pick_device() {
    if [ -n "$SERIAL" ]; then
        if [ "$("$ADB" -s "$SERIAL" get-state 2>/dev/null || true)" != "device" ]; then
            case "$SERIAL" in
                *:[0-9]*) say "Connecting to $SERIAL…"; adb_connect "$SERIAL" || true ;;
            esac
        fi
        [ "$("$ADB" -s "$SERIAL" get-state 2>/dev/null || true)" = "device" ] ||
            die "Device $SERIAL isn't connected and ready."
        return 0
    fi

    if [ "$FORCE_PAIR" -eq 1 ]; then
        pair_phone
        connect_after_pairing
    fi

    local wireless
    wireless="$(ready_wireless_devices)"
    if [ -z "$wireless" ]; then
        connect_discovered || true
        wait_for_wireless 3 || true
        wireless="$(ready_wireless_devices)"
    fi
    if [ -z "$wireless" ]; then
        say "No phone is connected by wireless debugging."
        pair_phone
        connect_after_pairing
        wireless="$(ready_wireless_devices)"
    fi

    # Word-splitting the list into arguments is intended: serials have no spaces.
    # shellcheck disable=SC2086
    set -- $wireless
    if [ $# -eq 1 ]; then
        SERIAL="$1"
    else
        choose_device "$@"
    fi
}

# --- install --------------------------------------------------------------- #

pick_device
MODEL="$("$ADB" -s "$SERIAL" shell getprop ro.product.model 2>/dev/null | tr -d '\r' || true)"

# A phone with the JIT turned off (GrapheneOS) runs a debuggable build interpreted.
if [ "$VARIANT" = "debug" ] &&
    [ "$("$ADB" -s "$SERIAL" shell getprop dalvik.vm.usejit 2>/dev/null | tr -d '\r' || true)" = "false" ]; then
    warn "This phone has the Android runtime's JIT turned off (as GrapheneOS does), so
the debug build will run interpreted there and feel slow. That's expected; judge
speed from the default (personal) build, without --debug."
fi

say "Installing on ${MODEL:-$SERIAL} ($SERIAL)…"

INSTALL_OUT="$("$ADB" -s "$SERIAL" install -r "$APK" 2>&1 || true)"
printf '%s\n' "$INSTALL_OUT"
case "$INSTALL_OUT" in
    *Success*) ;;
    *INSTALL_FAILED_UPDATE_INCOMPATIBLE*)
        die "The phone already has this app signed with a different key (for example,
built on another computer). Uninstalling it doesn't touch your notes, which
live in your workspace folders, but the app forgets which folders it had open,
your open notes, its appearance settings and any custom fonts you added, so you
add the folders (and fonts) again afterwards. Run:
  \"$ADB\" -s $SERIAL uninstall $APP_ID
and run this script again." ;;
    *INSTALL_FAILED_USER_RESTRICTED*|*"Install canceled by user"*)
        die "The phone refused the install. Some phones (Xiaomi, OPPO, vivo) need
\"Install via USB\" turned on in Developer options, and may ask on the phone." ;;
    *) die "Install failed (see adb's message above)." ;;
esac

if [ "$LAUNCH" -eq 1 ]; then
    # An app that crashes while starting just closes, with nothing on the phone to
    # say why. So clear the phone's crash log, open the app, and if it isn't still
    # running a few seconds later, show what the crash log caught.
    "$ADB" -s "$SERIAL" logcat -b crash -c >/dev/null 2>&1 || true
    START_OUT="$("$ADB" -s "$SERIAL" shell am start -n "$APP_ID/$ACTIVITY" 2>&1 || true)"
    case "$START_OUT" in
        *Error*|*Exception*)
            printf '%s\n' "$START_OUT" >&2
            warn "Installed, but couldn't open the app." ;;
        *)
            sleep "$CRASH_CHECK_SECONDS"
            PID="$("$ADB" -s "$SERIAL" shell pidof "$APP_ID" 2>/dev/null | tr -d '\r' || true)"
            if [ -z "$PID" ]; then
                CRASH_LOG="$("$ADB" -s "$SERIAL" logcat -b crash -d 2>/dev/null | tr -d '\r' || true)"
                if [ -n "$(printf '%s' "$CRASH_LOG" | grep -v '^--------- beginning of' || true)" ]; then
                    printf '%s\n' "$CRASH_LOG" >&2
                    die "The app closed within ${CRASH_CHECK_SECONDS} seconds of opening. The phone's crash log is above."
                fi
                die "The app closed within ${CRASH_CHECK_SECONDS} seconds of opening, but the phone's crash log
is empty, so it wasn't a Java/Kotlin crash. If you closed it yourself, ignore
this. Otherwise see: \"$ADB\" -s $SERIAL logcat -d"
            fi ;;
    esac
fi
say "Done: the $VARIANT build is on ${MODEL:-$SERIAL}."
