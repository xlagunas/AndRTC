# Shared by run_build.sh and run_runtime.sh (bash). Not executable on its own.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_DIR="$(git -C "$SCRIPT_DIR" rev-parse --show-toplevel)"
export BENCH_WORK="${BENCH_WORK:-/private/tmp/viv-di-bench}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
# One JDK for both versions.
if [ -z "${JAVA_HOME:-}" ]; then
    JAVA_HOME="$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p')"
fi
export JAVA_HOME
CHECKOUT="$BENCH_WORK/checkout"

die() {
    echo "error: $*" >&2
    exit 1
}

# parse_args "$@": sets BASE_REF, CANDIDATE_REF, QUICK, OUT, ITERATIONS and the script's own options.
parse_args() {
    QUICK=0 OUT="" ITERATIONS="" WARMUPS="" SCENARIOS="" SERIAL="" FILTERS="" BLOCKS=""
    local refs=()
    while [ $# -gt 0 ]; do
        case "$1" in
            --quick) QUICK=1 ;;
            --out) OUT="$2"; shift ;;
            --iterations) ITERATIONS="$2"; shift ;;
            --warmups) WARMUPS="$2"; shift ;;
            --scenarios) SCENARIOS="$2"; shift ;;
            --serial) SERIAL="$2"; shift ;;
            --filters) FILTERS="$2"; shift ;;
            --blocks) BLOCKS="$2"; shift ;;
            -*) die "unknown option $1" ;;
            *) refs+=("$1") ;;
        esac
        shift
    done
    [ ${#refs[@]} -eq 2 ] || die "expected two git refs: <base> <candidate>"
    BASE_REF="$(git -C "$REPO_DIR" rev-parse --verify "${refs[0]}^{commit}")"
    CANDIDATE_REF="$(git -C "$REPO_DIR" rev-parse --verify "${refs[1]}^{commit}")"
}

ref_of() {
    if [ "$1" = base ]; then echo "$BASE_REF"; else echo "$CANDIDATE_REF"; fi
}

init_output() {
    OUT="${OUT:-$REPO_DIR/build/di-benchmark/$(date +%Y%m%d-%H%M%S)-$1}"
    mkdir -p "$OUT"
    OUT="$(cd "$OUT" && pwd)"
    {
        echo "base=$BASE_REF"
        echo "candidate=$CANDIDATE_REF"
        echo "quick=$QUICK"
        echo "started=$(date '+%Y-%m-%dT%H:%M:%S%z')"
        echo "host=$(sysctl -n machdep.cpu.brand_string 2>/dev/null || uname -m)"
        "$JAVA_HOME/bin/java" -version 2>&1 | head -1
    } > "$OUT/environment.txt"
}

# Only one measurement at a time: they share the checkout and must not disturb each other.
take_lock() {
    mkdir -p "$BENCH_WORK"
    mkdir "$BENCH_WORK/lock" 2>/dev/null ||
        die "another benchmark is running (remove $BENCH_WORK/lock if it is not)"
}

# Never the user's Gradle home: see checkout.py. Call after take_lock.
use_own_gradle_home() {
    local user_home="${GRADLE_USER_HOME:-$HOME/.gradle}"
    GRADLE_HOME_DIR="$(python3 "$SCRIPT_DIR/checkout.py" gradle-home)"
    export GRADLE_USER_HOME="$GRADLE_HOME_DIR"
    export GRADLE_RO_DEP_CACHE="$user_home/caches"
}

release_checkout() {
    python3 "$SCRIPT_DIR/checkout.py" remove
    rmdir "$BENCH_WORK/lock"
}

prepare_checkout() {
    python3 "$SCRIPT_DIR/checkout.py" prepare "$1" > /dev/null
}
