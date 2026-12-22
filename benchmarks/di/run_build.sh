#!/usr/bin/env bash
# Build times of two versions with gradle-profiler.
#   run_build.sh <base-ref> <candidate-ref> [--quick] [--scenarios a,b] [--iterations N]
#                [--warmups N] [--out DIR]
# Full run: 4 warm-ups and 10 measured builds per scenario and version, no build cache.
# --quick: 1 warm-up, 1 measured build, only no_op and non_abi_change_login_view_model.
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
    ITERATIONS="${ITERATIONS:-10}" WARMUPS="${WARMUPS:-4}"
fi

init_output build
take_lock
trap release_checkout EXIT
trap 'exit 130' INT TERM HUP
CSV="$OUT/build.csv"
echo "group,metric,unit,version,ref,iteration,value" > "$CSV"

index=0
for scenario in ${SCENARIOS//,/ }; do
    # The versions run back to back per scenario, and which goes first alternates, so that
    # slow drift of the machine does not always favour the same one.
    if [ $((index % 2)) = 0 ]; then order="base candidate"; else order="candidate base"; fi
    index=$((index + 1))
    for version in $order; do
        ref="$(ref_of "$version")"
        run="$OUT/profiler/$scenario-$version"
        mkdir -p "$run"
        echo "== $scenario / $version ($ref)"
        prepare_checkout "$ref"
        di_dir="$(python3 "$SCRIPT_DIR/checkout.py" di-dir)"
        sed "s|@DI_DIR@|$di_dir|g" "$SCRIPT_DIR/build.scenarios" > "$run/build.scenarios"
        # gradle-profiler writes profile.log into the current directory.
        (cd "$run" && gradle-profiler --benchmark \
            --project-dir "$CHECKOUT" \
            --gradle-user-home "$GRADLE_HOME_DIR" \
            --scenario-file "$run/build.scenarios" \
            --output-dir "$run/out" \
            --warmups "$WARMUPS" --iterations "$ITERATIONS" \
            "$scenario" > "$run/console.log" 2>&1) ||
            die "gradle-profiler failed, see $run/console.log"
        [ -z "$(git -C "$CHECKOUT" status --porcelain --untracked-files=no)" ] ||
            die "$scenario left the sources modified"
        awk -F, -v group="build/$scenario" -v version="$version" -v ref="$ref" '
            /^measured build/ { n++; print group ",wall_time,ms," version "," ref "," n "," $2 }
        ' "$run/out/benchmark.csv" >> "$CSV"
        count="$(grep -c "^build/$scenario,wall_time,ms,$version," "$CSV" || true)"
        [ "$count" = "$ITERATIONS" ] || die "expected $ITERATIONS samples, got $count"
    done
done

python3 "$SCRIPT_DIR/stats.py" "$CSV" | tee "$OUT/summary.md"
echo "Raw samples: $CSV"
