#!/usr/bin/env bash
# Cold start and dependency graph timings of two versions on an emulator.
#   run_runtime.sh <base-ref> <candidate-ref> [--quick] [--iterations N] [--blocks N]
#                  [--filters verify,speed] [--serial SERIAL] [--out DIR]
# Full run: 30 cold starts and 30 probe processes per version and ART compiler filter,
# in 10 alternating blocks. --quick: 1 of each, verify only.
# Without --serial it starts AVD $BENCH_AVD headless on port 5580 and stops it at the end.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
parse_args "$@"
# It installs and uninstalls the e2e app: never on a physical device.
[[ -z "$SERIAL" || "$SERIAL" == emulator-* ]] || die "--serial must be an emulator (emulator-*)"

if [ "$QUICK" = 1 ]; then
    ITERATIONS="${ITERATIONS:-1}" BLOCKS="${BLOCKS:-1}" FILTERS="${FILTERS:-verify}"
else
    ITERATIONS="${ITERATIONS:-30}" BLOCKS="${BLOCKS:-10}" FILTERS="${FILTERS:-verify,speed}"
fi
[ $((ITERATIONS % BLOCKS)) = 0 ] || die "--iterations must be a multiple of --blocks ($BLOCKS)"
PER_BLOCK=$((ITERATIONS / BLOCKS))

ADB_BIN="$ANDROID_HOME/platform-tools/adb"
AVD="${BENCH_AVD:-Medium_Phone_API_37.0}"
PACKAGE=cat.xlagunas.viv.e2e.dev
LAUNCHER="$PACKAGE/cat.xlagunas.viv.home.MainActivity"
PROBE="$PACKAGE/cat.xlagunas.viv.benchmark.ProbeActivity"
STARTED_EMULATOR=0

adb_() { "$ADB_BIN" -s "$SERIAL" "$@"; }

cleanup() {
    if [ "$STARTED_EMULATOR" = 1 ]; then
        adb_ emu kill > /dev/null 2>&1 || kill "$EMULATOR_PID" 2>/dev/null || true
        wait "$EMULATOR_PID" 2>/dev/null || true
    fi
    release_checkout
}

# build_apks <version>: builds in the shared checkout and keeps the APKs under $OUT.
build_apks() {
    local version="$1" ref probe
    ref="$(ref_of "$version")"
    echo "== building $version ($ref)"
    prepare_checkout "$ref"
    probe="$OUT/probe-$version"
    mkdir -p "$probe/kotlin" "$OUT/apks/$version"
    # A variant manifest: it is merged with the e2e flavor one, not a replacement of it.
    cp "$SCRIPT_DIR/probe/AndroidManifest.xml" "$probe/"
    sed "s|@DI_PACKAGE@|$(python3 "$SCRIPT_DIR/checkout.py" di-package)|" \
        "$SCRIPT_DIR/probe/ProbeActivity.kt.template" > "$probe/kotlin/ProbeActivity.kt"
    (cd "$CHECKOUT" && ./gradlew -I "$SCRIPT_DIR/benchmark.init.gradle" \
        "-Pbenchmark.probeDir=$probe" --no-build-cache --no-configuration-cache \
        :app:assembleE2eDebug :conference:assembleE2eDebug > "$OUT/build-$version.log" 2>&1) ||
        die "build failed, see $OUT/build-$version.log"
    cp "$CHECKOUT"/app/build/outputs/apk/e2e/debug/*.apk \
        "$CHECKOUT"/conference/build/outputs/apk/e2e/debug/*.apk "$OUT/apks/$version/"
    local badging
    badging="$("$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1)/aapt2" dump badging \
        "$OUT"/apks/"$version"/app-*.apk)"
    if grep -q application-debuggable <<< "$badging"; then die "the APK is debuggable"; fi
    ls "$CHECKOUT"/app/build/outputs/mapping/e2eDebug/mapping.txt > /dev/null || die "R8 did not run"
}

start_emulator() {
    if [ -n "$SERIAL" ]; then
        wait_until_settled
        return
    fi
    SERIAL=emulator-5580
    if "$ADB_BIN" devices | grep -q "^$SERIAL"; then die "$SERIAL is already in use; pass --serial"; fi
    "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port 5580 -read-only -no-window -no-audio \
        -no-boot-anim -no-snapshot > "$OUT/emulator.log" 2>&1 &
    EMULATOR_PID=$!
    STARTED_EMULATOR=1
    local waited=0
    until [ "$(adb_ shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
        kill -0 "$EMULATOR_PID" 2>/dev/null || die "the emulator stopped, see $OUT/emulator.log"
        [ "$waited" -lt 300 ] || die "the emulator did not boot in 300 s"
        sleep 2
        waited=$((waited + 2))
    done
    wait_until_settled
}

# A freshly booted device keeps working for minutes, which shows up as drift in the timings.
wait_until_settled() {
    if [ "$QUICK" = 1 ]; then
        sleep 20
        return
    fi
    sleep 60
    local waited=60 load
    while load="$(adb_ shell cat /proc/loadavg | cut -d. -f1)" && [ "$load" -ge 2 ]; do
        [ "$waited" -lt 600 ] || break
        sleep 10
        waited=$((waited + 10))
    done
    echo "settled_after_s=$waited load=$load" >> "$OUT/environment.txt"
}

install_version() {
    local version="$1" filter="$2"
    adb_ uninstall "$PACKAGE" > /dev/null 2>&1 || true
    adb_ install-multiple "$OUT"/apks/"$version"/*.apk > /dev/null
    adb_ shell cmd package compile -m "$filter" -f "$PACKAGE" > /dev/null
    local dexopt
    dexopt="$(adb_ shell dumpsys package "$PACKAGE")"
    grep -q "\[status=$filter\]" <<< "$dexopt" || die "the package is not compiled with $filter"
}

cold_start_ms() {
    local result
    result="$(adb_ shell am start -S -W -n "$LAUNCHER" | tr -d '\r')"
    grep -q "LaunchState: COLD" <<< "$result" || die "not a cold start: $result"
    sed -n 's/^TotalTime: //p' <<< "$result"
}

probe_line() {
    local line="" tries=0
    adb_ logcat -c
    adb_ shell am start -S -n "$PROBE" > /dev/null
    while [ -z "$line" ]; do
        [ "$tries" -lt 50 ] || die "the probe logged nothing"
        sleep 0.2
        tries=$((tries + 1))
        line="$(adb_ logcat -d -s VivBench:I | grep ' probe ' || true)"
    done
    tr -d '\r' <<< "${line#* probe }"
}

init_output runtime
take_lock
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
use_own_gradle_home
build_apks base
build_apks candidate
python3 "$SCRIPT_DIR/checkout.py" stop-daemons # nothing else running while measuring
start_emulator
{
    echo "device=$(adb_ shell getprop ro.product.model | tr -d '\r')"
    echo "fingerprint=$(adb_ shell getprop ro.build.fingerprint | tr -d '\r')"
    echo "per_block=$PER_BLOCK blocks=$BLOCKS"
} >> "$OUT/environment.txt"

CSV="$OUT/runtime.csv"
echo "group,metric,unit,version,ref,iteration,value,block" > "$CSV"
for filter in ${FILTERS//,/ }; do
    for block in $(seq 0 $((BLOCKS - 1))); do
        if [ $((block % 2)) = 0 ]; then order="base candidate"; else order="candidate base"; fi
        for version in $order; do
            ref="$(ref_of "$version")"
            echo "== $filter block $((block + 1))/$BLOCKS $version"
            install_version "$version" "$filter"
            # The first launch after an install does one-off work: discard it.
            cold_start_ms > /dev/null
            probe_line > /dev/null
            for i in $(seq 1 "$PER_BLOCK"); do
                n=$((block * PER_BLOCK + i))
                ms="$(cold_start_ms)"
                echo "cold_start/$filter,total_time,ms,$version,$ref,$n,$ms,$block" >> "$CSV"
            done
            for i in $(seq 1 "$PER_BLOCK"); do
                n=$((block * PER_BLOCK + i))
                values="$(probe_line)"
                for pair in $values; do
                    case "$pair" in
                        *_ns=*)
                            name="${pair%%=*}"
                            echo "probe/$filter,${name%_ns},ns,$version,$ref,$n,${pair#*=},$block" >> "$CSV"
                            ;;
                    esac
                done
            done
        done
    done
done
adb_ uninstall "$PACKAGE" > /dev/null

python3 "$SCRIPT_DIR/stats.py" "$CSV" | tee "$OUT/summary.md"
echo "Raw samples: $CSV"
