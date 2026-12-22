#!/usr/bin/env python3
"""Compare two versions from raw benchmark samples (standard library only).

Reads long-format CSV files with the columns group,metric,unit,version,ref,iteration,value
and optionally block and session, where version is "base" or "candidate", and prints median,
MAD and a bootstrap 95% interval of the difference of medians (candidate - base).

Samples of one block (one install on the device) are not independent. When both versions have
the same blocks, whole blocks are resampled, the same ones for both versions, so that drift
shared by neighbouring blocks cancels and drift between blocks widens the interval.

Build samples come in gradle-profiler sessions, two per version, and a whole session can be
faster or slower. A difference then counts only if the interval excludes zero, it is at least 5%
of the base median, and it is larger than the session gap: the larger of the two differences
between the medians of the two sessions of one version.
"""
import csv
import random
import statistics
import sys

FIELDS = ["group", "metric", "unit", "version", "ref", "iteration", "value", "block", "session"]
SEED = 183
RESAMPLES = 10000
MIN_SAMPLES = 5  # or blocks, when the samples come in blocks
MIN_SESSION_EFFECT = 0.05  # share of the base median; two sessions cannot prove less


def median(values):
    return statistics.median(values)


def mad(values):
    """Median absolute deviation from the median (not scaled)."""
    centre = median(values)
    return median([abs(v - centre) for v in values])


def by_block(values, blocks):
    grouped = {}
    for value, block in zip(values, blocks):
        grouped.setdefault(block, []).append(value)
    return grouped


def paired_blocks(base_blocks, candidate_blocks):
    """Block ids shared by both versions, or None if the samples are not paired blocks."""
    if not base_blocks or not candidate_blocks or "" in base_blocks + candidate_blocks:
        return None
    ids = set(base_blocks)
    return sorted(ids) if ids == set(candidate_blocks) else None


def bootstrap_interval(
    base, candidate, base_blocks=(), candidate_blocks=(), resamples=RESAMPLES, seed=SEED
):
    """Percentile 95% interval of median(candidate) - median(base)."""
    rng = random.Random(seed)
    blocks = paired_blocks(list(base_blocks), list(candidate_blocks))
    if blocks:
        base_by_block = by_block(base, base_blocks)
        candidate_by_block = by_block(candidate, candidate_blocks)

        def draw():
            chosen = rng.choices(blocks, k=len(blocks))
            return (
                [v for block in chosen for v in base_by_block[block]],
                [v for block in chosen for v in candidate_by_block[block]],
            )
    else:

        def draw():
            return rng.choices(base, k=len(base)), rng.choices(candidate, k=len(candidate))

    differences = []
    for _ in range(resamples):
        base_sample, candidate_sample = draw()
        differences.append(median(candidate_sample) - median(base_sample))
    differences.sort()
    return differences[int(0.025 * (resamples - 1))], differences[int(round(0.975 * (resamples - 1)))]


def session_gap(base, candidate, base_sessions, candidate_sessions):
    """Largest difference between the session medians of one version.

    None without sessions; infinite if a version has one session only, as nothing is then
    known about the noise between sessions.
    """
    if not any(base_sessions) and not any(candidate_sessions):
        return None
    gaps = []
    for values, sessions in ((base, base_sessions), (candidate, candidate_sessions)):
        medians = [median(samples) for samples in by_block(values, sessions).values()]
        gaps.append(max(medians) - min(medians) if len(medians) > 1 else float("inf"))
    return max(gaps)


def verdict(base, candidate, interval, base_blocks=(), candidate_blocks=(), gap=None):
    blocks = paired_blocks(list(base_blocks), list(candidate_blocks))
    if blocks and len(blocks) < MIN_SAMPLES:
        return "too few blocks"
    if min(len(base), len(candidate)) < MIN_SAMPLES:
        return "too few samples"
    low, high = interval
    difference = median(candidate) - median(base)
    needed = None if gap is None else max(gap, MIN_SESSION_EFFECT * abs(median(base)))
    if needed is not None and not ((low > 0 or high < 0) and abs(difference) > needed):
        return "inconclusive"
    if low > 0:
        return "candidate higher"
    if high < 0:
        return "candidate lower"
    return "no difference detected"


def read_samples(paths):
    """{(group, metric, unit): {version: (values, block ids, session ids)}} in file order."""
    samples = {}
    for path in paths:
        with open(path, newline="") as f:
            for row in csv.DictReader(f):
                key = (row["group"], row["metric"], row["unit"])
                versions = samples.setdefault(
                    key, {"base": ([], [], []), "candidate": ([], [], [])}
                )
                values, blocks, sessions = versions[row["version"]]
                values.append(float(row["value"]))
                blocks.append(row.get("block") or "")
                sessions.append(row.get("session") or "")
    return samples


def summarise(samples, deterministic=False):
    """Markdown table. Deterministic values (sizes, counts) have no sampling error."""
    lines = [
        "| group | metric | unit | n | base median | base MAD | candidate median | candidate MAD "
        "| difference | 95% interval | session gap | verdict |",
        "|---|---|---|---:|---:|---:|---:|---:|---:|---|---:|---|",
    ]
    for (group, metric, unit), versions in samples.items():
        base, base_blocks, base_sessions = versions["base"]
        candidate, candidate_blocks, candidate_sessions = versions["candidate"]
        if not base or not candidate:
            lines.append(f"| {group} | {metric} | {unit} | 0 | | | | | | | | missing a version |")
            continue
        difference = median(candidate) - median(base)
        interval = bootstrap_interval(base, candidate, base_blocks, candidate_blocks)
        gap = session_gap(base, candidate, base_sessions, candidate_sessions)
        if deterministic:
            result = "equal" if difference == 0 else verdict_of_exact(difference)
        else:
            result = verdict(base, candidate, interval, base_blocks, candidate_blocks, gap)
        lines.append(
            f"| {group} | {metric} | {unit} | {len(base)}/{len(candidate)} "
            f"| {median(base):.6g} | {mad(base):.6g} | {median(candidate):.6g} | {mad(candidate):.6g} "
            f"| {difference:+.6g} | [{interval[0]:+.6g}, {interval[1]:+.6g}] | {'' if gap is None else format(gap, '.6g')} | {result} |"
        )
    return "\n".join(lines) + "\n"


def verdict_of_exact(difference):
    return "candidate higher" if difference > 0 else "candidate lower"


def main(argv):
    deterministic = "--deterministic" in argv
    paths = [a for a in argv if a != "--deterministic"]
    if not paths:
        print("usage: stats.py [--deterministic] samples.csv...", file=sys.stderr)
        return 2
    print(summarise(read_samples(paths), deterministic), end="")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
