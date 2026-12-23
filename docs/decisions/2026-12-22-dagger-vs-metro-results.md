# Dagger and Metro compared

Measured on 2026-12-22 and 2026-12-23 for the [move to Metro](2026-12-22-metro-dependency-injection.md)
(#183). The two versions differ only in dependency injection: Dagger 2.61 with KSP 2.3.15
(`f59504c`) and Metro 1.6.1 (`01f8bda`), both on Kotlin 2.5.0, AGP 9.5.3 and Gradle 9.9.4.

## Summary

- **Builds are faster with Metro:** 14 to 18% in the scenarios that compile the app after a
  change or from scratch, 6% when editing a ViewModel and running its test. The app is small, so
  that is about 1 second in a full build and 0.2 to 0.4 seconds in an incremental one.
- **The app is not faster.** No difference in cold start was detected. Creating the graph is
  slower with Metro, by less than half a millisecond.
- **The app is not smaller:** 17 KB more out of 50.8 MB.
- **The main gain is not a number:** the graph can be compiled for iOS, and KSP is gone.

## Build time

Median of 10 builds per version (6 for `core`), in milliseconds, without the build cache.

| Scenario | Dagger | Metro | Difference | 95% interval | Verdict |
|---|---:|---:|---:|---|---|
| Clean build | 7409 | 6375 | -1033 (-14%) | [-1463, -707] | Metro faster |
| Internal change in `LoginViewModel` | 1648 | 1421 | -227 (-14%) | [-381, -99] | Metro faster |
| New public function in `ApplicationModule` | 1847 | 1517 | -330 (-18%) | [-554, -241] | Metro faster |
| New public function in `core` | 2524 | 2099 | -426 (-17%) | [-486, -365] | Metro faster |
| Change `LoginViewModel` and run its test | 2767 | 2593 | -174 (-6%) | [-270, -106] | Metro faster |
| Nothing changed | 955 | 928 | -28 (-3%) | [-105, +33] | Inconclusive |

**`core` was measured in another way.** With Dagger, the third build in a row after changing `core`
failed in all six sessions tried, with KSP's "Number of loaded files in snapshots differs"
([google/ksp#3334](https://github.com/google/ksp/issues/3334)). It is a KSP bug, reported as fixed
in the release after 2.3.15, so it is a problem of that version and not a lasting trait of Dagger.
It was only seen in the benchmark environment. The figures come from six short sessions per version
that measure the second build, where the daemon is less warm; compare them with each other, not
with the other rows. The 5% and session gap rules do not apply to them, only the interval.

**KSP version.** The measured Dagger version uses KSP 2.3.15, the one this work started from. `main`
had moved to 2.3.16 a few hours before the measurements. Dagger was not measured with it, so its
build times and the failure above may differ there.

## Runtime

Median of 30 processes per version in 10 alternating blocks, on an API 37 emulator, with a
minified, non-debuggable build. `speed` is fully compiled code; `verify` is not compiled ahead.

| Metric | ART filter | Dagger | Metro | 95% interval of the difference | Verdict |
|---|---|---:|---:|---|---|
| Cold start | speed | 216.5 ms | 204.5 ms | [-91.5, +1.5] ms | No difference detected |
| Cold start | verify | 207 ms | 219.5 ms | [-11.5, +26.5] ms | No difference detected |
| Create the graph | speed | 0.28 ms | 0.73 ms | [+0.43, +0.50] ms | Metro slower |
| Create the graph | verify | 0.27 ms | 0.64 ms | [+0.37, +0.40] ms | Metro slower |
| First `LoginViewModel` | speed | 8.86 ms | 8.82 ms | [-3.94, +1.36] ms | No difference detected |
| First `LoginViewModel` | verify | 6.66 ms | 6.74 ms | [-2.60, +1.96] ms | No difference detected |
| First push router | speed | 38 µs | 22 µs | [-20, -13] µs | Metro faster |
| First push router | verify | 23 µs | 10 µs | [-14, -11] µs | Metro faster |
| Another `LoginViewModel` | speed | 175 ns | 207 ns | [+14, +47] ns | Metro slower |
| Another `LoginViewModel` | verify | 5.3 µs | 6.7 µs | [+0.2, +2.2] µs | Metro slower |
| Another push router | speed | 166 ns | 12 ns | [-158, -152] ns | Metro faster |
| Another push router | verify | 349 ns | 127 ns | [-227, -213] ns | Metro faster |

None of these differences is noticeable: the largest is 0.45 ms in a start of about 200 ms.

Comparing the Dagger version with itself (`speed` only) gave one false difference in six metrics,
of 8.5 ns in "another push router". Differences of a few nanoseconds mean nothing here.

## Size and generated code

| | Dagger | Metro | Difference |
|---|---:|---:|---:|
| Minified APKs, app and conference | 50,823,674 B | 50,840,722 B | +17,048 B (+0.03%) |
| Method references | 96,884 | 97,165 | +281 |
| Classes in the APKs | 16,120 | 16,184 | +64 |
| Generated dependency injection classes, before minifying | 86 | 163 | +77 |
| Generated source files | 78 | 0 | -78 |
| Generated source lines | 4,793 | 0 | -4,793 |

Part of the Dagger runtime is still on the runtime classpath in both versions, through
`firebase-perf`.

## Qualitative comparison

| | Dagger | Metro |
|---|---|---|
| Shared code for iOS | Not possible | Works: a graph with a scope, a binding, a map and a factory in `commonMain` passed a test on an iOS simulator |
| Missing, duplicated or wrongly scoped binding | Rejected when compiling | Rejected when compiling |
| Error messages | List every place that needs the missing binding, but point at the component; two of the three add an unrelated "Unresolved reference 'DaggerApplicationComponent'" | Point at the exact line, with a hint and a link to the documentation; show one path only |
| Graph and module code | 694 lines | 691 lines |
| Generated code | Source files that can be read and debugged | Only in the compiled classes, so harder to inspect |
| Tools to keep up to date | Dagger and KSP | Metro |
| Kotlin upgrades | Go through KSP | Metro is a compiler plugin: each one waits for a Metro version that supports it |
| Maintenance | Google, 7 releases in the last year | Mostly one person, 41 releases in the last year |

## Where Metro is not better

- App speed and size: equal in practice, and slightly worse in graph creation and bytes.
- Maturity: a younger project that depends mostly on one maintainer.
- Generated code cannot be opened as source.

## Limits

- One computer (Apple M3 Pro) and one emulator. Absolute times will differ elsewhere, and a
  physical phone was not measured.
- The benchmark gives Gradle 4 GB of heap in both versions instead of the project's 1.5 GB. With
  1.5 GB the Dagger version ran out of memory at the seventh clean build in a row; Metro was not tried.
- Several metrics are compared at once, so an isolated small difference may be chance.

## Data and method

Raw samples are in [dagger-vs-metro](dagger-vs-metro). The method, the rules behind each verdict
and the commands are in [benchmarks/di](../../benchmarks/di/README.md). The build sessions that
stopped early (one out of memory, six with the KSP failure) are not in the samples. The finished
scenarios were kept, so the build samples come from several runs of the same night.
