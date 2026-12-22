#!/usr/bin/env python3
"""APK size, DEX counts and generated dependency injection code of two versions.

    measure_size.py <base-ref> <candidate-ref> [--quick] [--out DIR]

Builds the non-debuggable, minified e2eDebug APKs (app and conference feature) of each version
from a clean checkout, without the probe. The values are deterministic, so there is one sample
per version and --quick changes nothing.
"""
import argparse
import csv
import datetime
import glob
import os
import re
import struct
import subprocess
import sys
import zipfile

import checkout
import stats

# Class names (simple binary names, nested parts included) that only a DI compiler creates.
DAGGER_CLASS = re.compile(
    r"(^Dagger\w*Component|_Factory(\$|$)|_MembersInjector(\$|$)|_(Provide|Bind)\w*Factory(\$|$)"
    r"|_BindsMirror(\$|$))"
)
METRO_CLASS = re.compile(r"(Metro[A-Z]\w*|BindsMirror)(\$|$)|\$\$\$|\$Impl(\$|$)")
APK_GLOBS = {
    "app": "app/build/outputs/apk/e2e/debug/*.apk",
    "conference": "conference/build/outputs/apk/e2e/debug/*.apk",
}


def dex_counts(header):
    """(field references, method references, class definitions) from a DEX header."""
    if len(header) < 0x70 or header[:4] != b"dex\n":
        raise ValueError("not a DEX header")
    return tuple(struct.unpack_from("<I", header, offset)[0] for offset in (0x50, 0x58, 0x60))


def apk_dex_counts(apk_path):
    totals = [0, 0, 0]
    with zipfile.ZipFile(apk_path) as apk:
        for name in apk.namelist():
            if re.fullmatch(r"classes\d*\.dex", name):
                with apk.open(name) as dex:
                    totals = [a + b for a, b in zip(totals, dex_counts(dex.read(0x70)))]
    return tuple(totals)


def is_di_class(file_name):
    name = file_name[: -len(".class")]
    return bool(DAGGER_CLASS.search(name) or METRO_CLASS.search(name))


def compiled_classes(root):
    """Unique class files compiled from each module's sources, before R8."""
    patterns = [
        "*/build/intermediates/built_in_kotlinc/*/*/classes",
        "*/build/intermediates/javac/*/*/classes",
        "*/build/tmp/kotlin-classes/*",
        "*/build/classes/kotlin/*/main",
        "*/build/classes/kotlin/main",
        "*/build/classes/java/main",
    ]
    classes = set()
    for pattern in patterns:
        for directory in glob.glob(os.path.join(root, pattern)):
            module = os.path.relpath(directory, root).split(os.sep)[0]
            for current, _, files in os.walk(directory):
                for file_name in files:
                    if file_name.endswith(".class"):
                        relative = os.path.relpath(os.path.join(current, file_name), directory)
                        classes.add((module, relative))
    return classes


def generated_sources(root):
    """(files, lines) of the sources written by annotation processors (KSP or kapt)."""
    files = lines = 0
    for pattern in ("*/build/generated/ksp/**/*", "*/build/generated/source/kapt/**/*"):
        for path in glob.glob(os.path.join(root, pattern), recursive=True):
            if path.endswith((".java", ".kt")) and os.path.isfile(path):
                files += 1
                with open(path, "rb") as f:
                    lines += sum(1 for _ in f)
    return files, lines


def java_home():
    """The home of the java on PATH, as lib.sh resolves it."""
    settings = subprocess.run(
        ["java", "-XshowSettings:properties", "-version"],
        check=True,
        capture_output=True,
        text=True,
    ).stderr
    return re.search(r"^ *java\.home = (.+)$", settings, re.MULTILINE).group(1)


def build(ref, out, version):
    root = checkout.prepare(ref)
    checkout.gradle_home()
    environment = {**os.environ, **checkout.gradle_env()}
    environment.setdefault("ANDROID_HOME", os.path.expanduser("~/Library/Android/sdk"))
    environment.setdefault("JAVA_HOME", java_home())
    log_path = os.path.join(out, f"build-{version}.log")
    command = [
        "./gradlew",
        "-I",
        os.path.join(checkout.SCRIPT_DIR, "benchmark.init.gradle"),
        "--no-build-cache",
        "--no-configuration-cache",
        ":app:assembleE2eDebug",
        ":conference:assembleE2eDebug",
    ]
    with open(log_path, "w") as log:
        result = subprocess.run(command, cwd=root, env=environment, stdout=log, stderr=log)
    if result.returncode != 0:
        raise SystemExit(f"build failed, see {log_path}")
    return root


def measure(root):
    """[(group, metric, unit, value)] of a built checkout."""
    rows = []
    totals = [0, 0, 0, 0]
    for part, pattern in APK_GLOBS.items():
        apks = glob.glob(os.path.join(root, pattern))
        if len(apks) != 1:
            raise SystemExit(f"expected one APK matching {pattern}, found {len(apks)}")
        size = os.path.getsize(apks[0])
        fields, methods, class_defs = apk_dex_counts(apks[0])
        values = (size, fields, methods, class_defs)
        totals = [a + b for a, b in zip(totals, values)]
        rows += apk_rows(part, values)
    rows += apk_rows("total", totals)
    classes = compiled_classes(root)
    di = [c for c in classes if is_di_class(os.path.basename(c[1]))]
    if not classes:
        raise SystemExit("no compiled classes found: the build layout changed")
    files, lines = generated_sources(root)
    rows += [
        ("compiled", "classes", "count", len(classes)),
        ("compiled", "di_generated_classes", "count", len(di)),
        ("generated_sources", "files", "count", files),
        ("generated_sources", "lines", "count", lines),
    ]
    return rows, sorted(f"{module}/{path}" for module, path in di)


def apk_rows(part, values):
    size, fields, methods, class_defs = values
    return [
        (f"apk/{part}", "bytes", "B", size),
        (f"apk/{part}", "dex_field_refs", "count", fields),
        (f"apk/{part}", "dex_method_refs", "count", methods),
        (f"apk/{part}", "dex_class_defs", "count", class_defs),
    ]


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("base")
    parser.add_argument("candidate")
    parser.add_argument("--quick", action="store_true", help="accepted; there is nothing to skip")
    parser.add_argument("--out")
    args = parser.parse_args(argv)
    refs = {"base": checkout.resolve(args.base), "candidate": checkout.resolve(args.candidate)}
    repository = checkout.git(checkout.SCRIPT_DIR, "rev-parse", "--show-toplevel")
    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    out = os.path.abspath(args.out or os.path.join(repository, "build/di-benchmark", stamp + "-size"))
    os.makedirs(out, exist_ok=True)

    csv_path = os.path.join(out, "size.csv")
    lock = os.path.join(checkout.work_dir(), "lock")
    os.makedirs(checkout.work_dir(), exist_ok=True)
    try:
        os.mkdir(lock)
    except FileExistsError:
        raise SystemExit(f"another benchmark is running (remove {lock} if it is not)")
    try:
        with open(csv_path, "w", newline="") as f:
            writer = csv.writer(f)
            writer.writerow(stats.FIELDS)
            for version, sha in refs.items():
                print(f"== building {version} ({sha})", flush=True)
                rows, di = measure(build(sha, out, version))
                for group, metric, unit, value in rows:
                    writer.writerow([group, metric, unit, version, sha, 1, value])
                with open(os.path.join(out, f"di-classes-{version}.txt"), "w") as listing:
                    listing.write("".join(line + "\n" for line in di))
    finally:
        checkout.remove()
        os.rmdir(lock)

    summary = stats.summarise(stats.read_samples([csv_path]), deterministic=True)
    with open(os.path.join(out, "summary.md"), "w") as f:
        f.write(summary)
    print(summary, end="")
    print(f"Raw samples: {csv_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
