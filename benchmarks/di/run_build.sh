#!/usr/bin/env bash
# Build times of two versions with gradle-profiler.
#   run_build.sh <base-ref> <candidate-ref> [--quick] [--scenarios a,b] [--iterations N]
#                [--warmups N] [--out DIR]
# Full run: per scenario four gradle-profiler sessions in ABBA order, each 3 warm-ups and
# 5 measured builds (10 per version), no build cache. --iterations and --warmups are per session.
# --quick: 1 warm-up, 1 measured build a session, only no_op and non_abi_change_login_view_model.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
parse_args "$@"
command -v gradle-profiler > /dev/null || die "gradle-profiler is not installed"

ALL=clean_build,no_op,non_abi_change_login_view_model,abi_change_core,abi_change_application_module,view_model_test
if [ "$QUICK" = 1 ]; then
    SCENARIOS="${SCENARIOS:-no_op,non_abi_change_login_view_model}"
    ITERATIONS="${ITERATIONS:-1}" WARMUPS="${WARMUPS:-1}"
else
    SCENARIOS="${SCENARIOS:-$ALL}"
    ITERATIONS="${ITERATIONS:-5}" WARMUPS="${WARMUPS:-3}"
fi

init_output build
take_lock
trap release_checkout EXIT
trap 'exit 130' INT TERM HUP
use_own_gradle_home
# Unmeasured: fills the benchmark's Gradle home, so that no sample pays for that.
for ref in $(printf '%s\n' "$BASE_REF" "$CANDIDATE_REF" | uniq); do
    echo "== filling the Gradle home ($ref)"
    prepare_checkout "$ref"
    (cd "$CHECKOUT" && ./gradlew --no-build-cache :app:assembleDevelopmentDebug \
        :user:testDevelopmentDebugUnitTest --tests cat.xlagunas.user.core.LoginCoreTest \
        > "$OUT/fill-$ref.log" 2>&1) || die "build failed, see $OUT/fill-$ref.log"
    python3 "$SCRIPT_DIR/checkout.py" stop-daemons
done
CSV="$OUT/build.csv"
echo "group,metric,unit,version,ref,iteration,value,block,session" > "$CSV"

index=0
for scenario in ${SCENARIOS//,/ }; do
    # ABBA cancels slow drift of the machine; alternating with BAAB, neither version always
    # gets the outer sessions. The two sessions of a version show the noise between sessions.
    if [ $((index % 2)) = 0 ]; then
        order="base candidate candidate base"
    else
        order="candidate base base candidate"
    fi
    index=$((index + 1))
    base_sessions=0 candidate_sessions=0
    for version in $order; do
        if [ "$version" = base ]; then
            base_sessions=$((base_sessions + 1))
            session=$base_sessions
        else
            candidate_sessions=$((candidate_sessions + 1))
            session=$candidate_sessions
        fi
        ref="$(ref_of "$version")"
        echo "== $scenario / $version session $session ($ref)"
        # KSP 2.3.15 fails now and then in incremental builds (google/ksp#3334). Such a session is
        # discarded whole and repeated from a clean checkout; any other failure stops the run.
        for attempt in 1 2 3 4 5; do
            run="$OUT/profiler/$scenario-$version-$session-try$attempt"
            mkdir -p "$run"
            prepare_checkout "$ref"
            di_dir="$(python3 "$SCRIPT_DIR/checkout.py" di-dir)"
            sed "s|@DI_DIR@|$di_dir|g" "$SCRIPT_DIR/build.scenarios" > "$run/build.scenarios"
            # gradle-profiler writes profile.log into the current directory.
            if (cd "$run" && gradle-profiler --benchmark \
                --project-dir "$CHECKOUT" \
                --gradle-user-home "$GRADLE_HOME_DIR" \
                --scenario-file "$run/build.scenarios" \
                --output-dir "$run/out" \
                --warmups "$WARMUPS" --iterations "$ITERATIONS" \
                "$scenario" > "$run/console.log" 2>&1); then
                break
            fi
            if [ "$attempt" = 5 ] ||
                ! grep -q "Number of loaded files in snapshots differs" "$run/console.log"; then
                die "gradle-profiler failed, see $run/console.log"
            fi
            echo "$scenario,$version,$session,$attempt" >> "$OUT/ksp-failures.csv"
            echo "   KSP snapshot failure, repeating the session"
        done
        [ -z "$(git -C "$CHECKOUT" status --porcelain --untracked-files=no)" ] ||
            die "$scenario left the sources modified"
        awk -F, -v group="build/$scenario" -v version="$version" -v ref="$ref" \
            -v session="$session" -v before="$(((session - 1) * ITERATIONS))" '
            /^measured build/ {
                n++
                print group ",wall_time,ms," version "," ref "," before + n "," $2 ",," session
            }
        ' "$run/out/benchmark.csv" >> "$CSV"
        count="$(grep -c "^build/$scenario,wall_time,ms,$version," "$CSV" || true)"
        [ "$count" = "$((session * ITERATIONS))" ] ||
            die "expected $((session * ITERATIONS)) samples, got $count"
    done
done

python3 "$SCRIPT_DIR/stats.py" "$CSV" | tee "$OUT/summary.md"
echo "Raw samples: $CSV"
