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

No script uses your `~/.gradle`: gradle-profiler stops every daemon registered in the Gradle
user home it is given, which would kill your other builds. They use `$BENCH_WORK/gradle-home`,
with a copy of your `gradle.properties` (mode 600, deleted afterwards) and of the wrapper
distributions, read dependencies from `~/.gradle/caches` (`GRADLE_RO_DEP_CACHE`), and give their
Kotlin daemons their own run files directory. `run_build.sh` first fills that home with an
unmeasured build. `$BENCH_WORK/gradle-home` stays for the next run; delete it by hand when done.

Gradle gets 4 GB of heap there, for both versions, instead of the project's 1.5 GB: with that,
the daemon runs out of memory after a few clean builds in a row, whatever the DI framework.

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
samples (and, for runtime, five blocks) per version and an interval that excludes zero.

A build difference counts only if the 95% interval excludes zero, its size is at least 5% of the
base median, **and** it exceeds the larger of the two same-version session gaps
(`|median A1 - median A2|`, `|median B1 - median B2|`, shown as `session gap`). Otherwise the
verdict is `inconclusive`. In a simulation whose sessions vary by 2% (standard deviation, 1%
between builds), this reports a difference between identical versions in about 1% of the
comparisons (32% with the interval alone), and finds a real 10% difference in 98% of them. A real
difference of 5% or less is usually inconclusive: that means "too small to tell", not "equal".

Runtime samples of one block share an install and a moment of the device, so whole blocks are
resampled, the same for both versions. With independent samples, comparing a build with itself
in 2 blocks reported two differences. Build samples are resampled one by one; the session gap
stands for the noise between sessions.

## Build (`run_build.sh`, `build.scenarios`)

Per scenario, four gradle-profiler sessions in ABBA order (base, candidate, candidate, base),
BAAB for every other scenario. Each session has 3 warm-up builds and 5 measured ones, so 10
measured builds per version, no build cache. The CSV records the session. The configuration
cache is whatever the project sets. `--scenarios` overrides; `--iterations` and `--warmups` are
per session.

KSP 2.3.15, which the Dagger version uses, can fail in incremental builds with "Number of loaded
files in snapshots differs" ([google/ksp#3334](https://github.com/google/ksp/issues/3334), fixed
after that release). Such a session is discarded and repeated from a clean checkout, at most five
times, and noted in `ksp-failures.csv`. In `abi_change_core` the Dagger version failed at the third
build of every session, so that scenario needs several runs with `--warmups 1 --iterations 1`.
Any other failure stops the run.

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
`--serial` accepts emulators only; the script uninstalls `cat.xlagunas.viv.e2e.dev` from it.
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

Metro's `$Companion` classes of the two graphs are not counted. When Metro is upgraded, compare
the listing with the change in the total class count: its generated names may change.

## Duration of a full run

Estimated from smoke runs on a 12-core Apple M3 Pro, not measured end to end.

| Script | Full run |
|---|---|
| `run_build.sh` | about 35 minutes, including the unmeasured first build |
| `run_runtime.sh` | 20 to 30 minutes (includes up to 10 waiting for the emulator to settle) |
| `measure_size.py` | 2 minutes |
