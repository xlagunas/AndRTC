import contextlib
import io
import os
import random
import tempfile
import unittest

import stats


class StatsTest(unittest.TestCase):
    def test_median_and_mad(self):
        self.assertEqual(stats.median([1, 9, 3, 4]), 3.5)
        self.assertEqual(stats.mad([1, 2, 3, 4, 100]), 1)

    def test_bootstrap_interval_is_reproducible(self):
        base = [10, 12, 11, 13, 9, 14]
        candidate = [15, 11, 16, 12, 17, 13]
        self.assertEqual(
            stats.bootstrap_interval(base, candidate), stats.bootstrap_interval(base, candidate)
        )

    def test_bootstrap_interval_of_constant_samples_is_the_difference(self):
        self.assertEqual(stats.bootstrap_interval([5] * 6, [8] * 6), (3, 3))

    def test_same_samples_report_no_difference(self):
        samples = [100, 103, 98, 101, 99, 102, 97, 104]
        interval = stats.bootstrap_interval(samples, samples)
        self.assertEqual(stats.verdict(samples, samples, interval), "no difference detected")

    def test_separated_samples_report_the_direction(self):
        low, high = [1, 2, 3, 2, 1], [11, 12, 13, 12, 11]
        self.assertEqual(
            stats.verdict(low, high, stats.bootstrap_interval(low, high)), "candidate higher"
        )
        self.assertEqual(
            stats.verdict(high, low, stats.bootstrap_interval(high, low)), "candidate lower"
        )

    def test_few_samples_never_claim_a_difference(self):
        self.assertEqual(stats.verdict([1], [100], (99, 99)), "too few samples")

    def test_a_shift_in_one_block_is_not_reported_as_a_difference(self):
        blocks = [str(b) for b in range(5) for _ in range(3)]
        base = [100, 101, 102] * 5
        # Candidate runs much slower in two of the five blocks only.
        candidate = [100, 101, 102] * 3 + [200, 201, 202] * 2
        interval = stats.bootstrap_interval(base, candidate, blocks, blocks)
        self.assertEqual(
            stats.verdict(base, candidate, interval, blocks, blocks), "no difference detected"
        )

    def test_drift_shared_by_both_versions_cancels_within_blocks(self):
        blocks = [str(b) for b in range(5) for _ in range(3)]
        base = [100 * (b + 1) + i for b in range(5) for i in range(3)]
        candidate = [value + 10 for value in base]
        interval = stats.bootstrap_interval(base, candidate, blocks, blocks)
        self.assertEqual(interval, (10, 10))

    def test_few_blocks_never_claim_a_difference(self):
        blocks = ["0"] * 10 + ["1"] * 10
        self.assertEqual(
            stats.verdict([1] * 20, [9] * 20, (8, 8), blocks, blocks), "too few blocks"
        )

    def test_session_gap_is_the_largest_within_one_version(self):
        gap = stats.session_gap([10, 10, 14, 14], [20, 20, 21, 21], list("1122"), list("1122"))
        self.assertEqual(gap, 4)
        self.assertIsNone(stats.session_gap([1], [2], [""], [""]))
        self.assertEqual(stats.session_gap([1], [2], ["1"], ["1"]), float("inf"))

    def test_a_difference_within_the_session_gap_is_inconclusive(self):
        base, candidate = [1, 2, 3, 2, 1], [11, 12, 13, 12, 11]
        self.assertEqual(stats.verdict(base, candidate, (9, 11), gap=10), "inconclusive")
        self.assertEqual(stats.verdict(base, candidate, (9, 11), gap=9), "candidate higher")
        self.assertEqual(stats.verdict(base, base, (-1, 1), gap=0), "inconclusive")

    def test_main_reads_csv_and_prints_a_row_per_metric(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "samples.csv")
            with open(path, "w") as f:
                f.write(",".join(stats.FIELDS[:-2]) + "\n")
                f.write("apk,bytes,B,base,a,1,10\n")
                f.write("apk,bytes,B,candidate,b,1,12\n")
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(stats.main(["--deterministic", path]), 0)
        self.assertIn("| apk | bytes | B | 1/1 | 10 | 0 | 12 | 0 | +2 |", out.getvalue())
        self.assertIn("candidate higher", out.getvalue())

    def test_missing_version_is_reported(self):
        table = stats.summarise({("g", "m", "ms"): {"base": ([1.0], [""], [""]), "candidate": ([], [], [])}})
        self.assertIn("missing a version", table)


def rate_of_differences(true_ratio, trials=300):
    """Share of simulated comparisons reporting a difference, with sessions as run_build.sh.

    Each of the four ABBA sessions is off by a random 2% (standard deviation), each of its five
    builds by 1% more. The candidate takes true_ratio times as long as the base.
    """
    rng = random.Random(stats.SEED)
    reported = 0
    for _ in range(trials):
        versions = {"base": ([], []), "candidate": ([], [])}
        for version, session in (("base", 1), ("candidate", 1), ("candidate", 2), ("base", 2)):
            true = 100 * (true_ratio if version == "candidate" else 1)
            shift = 1 + rng.gauss(0, 0.02)
            values, sessions = versions[version]
            values += [true * shift * (1 + rng.gauss(0, 0.01)) for _ in range(5)]
            sessions += [session] * 5
        (base, base_sessions), (candidate, candidate_sessions) = versions.values()
        interval = stats.bootstrap_interval(base, candidate, resamples=400)
        gap = stats.session_gap(base, candidate, base_sessions, candidate_sessions)
        result = stats.verdict(base, candidate, interval, gap=gap)
        reported += result.startswith("candidate")
    return reported / trials


class SessionNoiseSimulationTest(unittest.TestCase):
    def test_identical_versions_are_reported_different_at_most_one_time_in_ten(self):
        self.assertLessEqual(rate_of_differences(1.0), 0.10)

    def test_a_difference_under_5_percent_is_inconclusive(self):
        base, candidate = [100, 101, 99, 100, 100], [104, 105, 103, 104, 104]
        self.assertEqual(stats.verdict(base, candidate, (3, 5), gap=0), "inconclusive")

    def test_a_20_percent_difference_is_detected(self):
        self.assertGreaterEqual(rate_of_differences(1.2), 0.99)


if __name__ == "__main__":
    unittest.main()
