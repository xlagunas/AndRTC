# Dependency injection benchmarks

Compare two commits (the last Dagger one and the finished Metro one) on build time, runtime and
size. The scripts stay outside the commits being measured: they check each one out, in turn, in
one detached worktree at a fixed path (`$BENCH_WORK/checkout`, default
`/private/tmp/viv-di-bench/checkout`), cleaned on every switch and removed at the end. Nothing
in the app's build files or in your checkout changes.

```bash
benchmarks/di/run_build.sh   <dagger-ref> <metro-ref>
benchmarks/di/run_runtime.sh <dagger-ref> <metro-ref>
benchmarks/di/measure_size.py <dagger-ref> <metro-ref>
python3 -m unittest discover -s benchmarks/di -p 'test_*.py'
```

The first ref is reported as `base`, the second as `candidate`. `--quick` is a smoke run whose
numbers mean nothing. Results go to `build/di-benchmark/<time>-<kind>/` (gitignored) or
`--out DIR`: raw samples as CSV, `summary.md`, `environment.txt` and logs.

Run one script at a time (a lock enforces it), with the machine idle and on power.

## Requirements

- `gradle-profiler` (tested with 0.26.0) on `PATH`.
- The Android SDK (`ANDROID_HOME`, default `~/Library/Android/sdk`) and, for runtime, an AVD
  (`BENCH_AVD`, default `Medium_Phone_API_37.0`).
- `viv.googleServicesJson` set in `~/.gradle/gradle.properties` (see `CLAUDE.md`).
- The same `JAVA_HOME` is used for both versions; if unset, that of the `java` on `PATH`.

## Statistics

Median, MAD (not scaled) and a percentile bootstrap 95% interval (10,000 resamples, fixed seed)
of `median(candidate) - median(base)`. A timing difference is reported only with at least five
samples (and, for runtime, five blocks) per version and an interval that excludes zero. With some 20 metrics, expect about one
false "difference" by chance even when nothing changed, so read small ones with care.

Runtime samples of one block share an install and a moment of the device, so whole blocks are
resampled, the same for both versions. With independent samples, comparing a build with itself
in 2 blocks reported two differences. Build samples are resampled one by one, which understates
the noise between sessions.

## Build (`run_build.sh`, `build.scenarios`)

Per scenario and version: 4 warm-up builds, then 10 measured ones, no build cache. Both
versions run back to back for each scenario, alternating which goes first. The configuration
cache is whatever the project sets. `--scenarios`, `--iterations` and `--warmups` override.

| Scenario | What is measured |
|---|---|
| `clean_build` | `assembleDevelopmentDebug` after `clean` |
| `no_op` | the same with nothing changed |
| `non_abi_change_login_view_model` | implementation change in `LoginViewModel` |
| `abi_change_core` | API change in `core` (`CoroutineDispatchers.kt`) |
| `abi_change_application_module` | API change in `ApplicationModule.kt` |
| `view_model_test` | change `LoginViewModel`, run `LoginCoreTest` |

## Runtime (`run_runtime.sh`)

The measured APKs are `e2eDebug` made non-debuggable and minified with R8 by
`benchmark.init.gradle`, without LeakCanary, plus the probe activity in `probe/`. They differ
from a production release: e2e-only code and the debug variant of Chucker are included (the
same in both versions). No release signing is involved. No backend is needed (logged out).

Per ART compiler filter (`verify`: nothing compiled ahead of time, as a fresh install;
`speed`: everything compiled) and version: 30 cold starts and 30 probe processes, in 10 blocks
that alternate the versions. Each block reinstalls, compiles and discards one launch. Before
measuring, the script waits for the device load to drop (at most 10 minutes). Without
`--serial` the script starts its own read-only headless emulator and stops it afterwards.
`--iterations`, `--blocks` and `--filters` override.

- `cold_start`: `TotalTime` of `am start -S -W` on `MainActivity`. The whole start-up, of which
  dependency injection is a small part.
- `probe`: `System.nanoTime()` inside a fresh process, after `Application.onCreate`.

| Probe metric | Includes |
|---|---|
| `graph` | the first `appComponent`: creating the graph, and loading its classes |
| `first_view_model` | `viewModelProvider()` and the first `LoginViewModel`. Also everything real it pulls in for the first time: OkHttp and Ktor clients (with Chucker and logging), SharedPreferences read from disk and whatever else its repositories need. Mostly not DI |
| `first_push_router` | the first `pushMessageRouter()`, after the above, so shared dependencies (including the database) already created are not counted again |
| `repeated_view_model` | average of 1000 further `LoginViewModel` creations |
| `repeated_push_router` | average of 1000 further `pushMessageRouter()` calls |

The repeated values are averages over one loop in a cold process, partly interpreted under
`verify`. Emulator timings are noisy and say nothing about a particular phone.

## Size (`measure_size.py`)

The same `e2eDebug` build as above but **without the probe**, so nothing extra is kept by R8.
One build per version: the values are deterministic, and any difference is reported as is.

- `apk/app`, `apk/conference`, `apk/total`: APK bytes, and from the DEX headers the field
  references, method references (not definitions) and class definitions.
- `compiled`: class files compiled from the modules before R8, and how many of them a DI
  compiler generated, recognised by name (`di-classes-<version>.txt` lists them). Metro also
  adds members inside existing classes, which only the DEX counts and bytes show.
- `generated_sources`: files and lines written by KSP. Metro writes no sources.

The name patterns for Metro have not been checked against a Metro build yet: compare the
listing with the change in the total class count.

## Duration of a full run

Estimated from smoke runs on a 12-core Apple M3 Pro, not measured end to end.

| Script | Full run |
|---|---|
| `run_build.sh` | 20 to 25 minutes |
| `run_runtime.sh` | 20 to 30 minutes (includes up to 10 waiting for the emulator to settle) |
| `measure_size.py` | 2 minutes |
