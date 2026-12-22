#!/usr/bin/env python3
"""The one detached worktree every measurement builds in.

Both versions are checked out in turn at the same path, each time without any build output,
so that path length and on-disk state are the same. The path is $BENCH_WORK/checkout
(default /private/tmp/viv-di-bench/checkout). Nothing is written to the user's checkout.

    checkout.py prepare REF    check REF out, clean; prints the path
    checkout.py remove         delete the worktree
    checkout.py di-dir         directory of VivApplication.kt, relative to the checkout
    checkout.py di-package     its package
"""
import os
import re
import subprocess
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))


def work_dir():
    return os.path.abspath(os.environ.get("BENCH_WORK", "/private/tmp/viv-di-bench"))


def checkout_dir():
    return os.path.join(work_dir(), "checkout")


def git(directory, *args):
    return subprocess.run(
        ["git", "-C", directory, *args], check=True, capture_output=True, text=True
    ).stdout.strip()


def resolve(ref):
    """Commit SHA of a ref as seen from the repository holding these scripts."""
    return git(SCRIPT_DIR, "rev-parse", "--verify", ref + "^{commit}")


def common_git_dir(directory):
    return os.path.realpath(os.path.join(directory, git(directory, "rev-parse", "--git-common-dir")))


def assert_ours(path):
    """Refuses to clean or delete anything this tool did not create."""
    if not os.path.exists(os.path.join(work_dir(), ".viv-di-bench")):
        raise SystemExit(f"{work_dir()} exists without the benchmark marker file; not touching it")
    if os.path.realpath(git(path, "rev-parse", "--show-toplevel")) != os.path.realpath(path):
        raise SystemExit(f"{path} is not a worktree root; not touching it")
    if common_git_dir(path) != common_git_dir(SCRIPT_DIR):
        raise SystemExit(f"{path} belongs to another repository; not touching it")


def prepare(ref):
    sha = resolve(ref)
    path = checkout_dir()
    marker = os.path.join(work_dir(), ".viv-di-bench")
    if os.path.exists(path):
        assert_ours(path)
        git(path, "checkout", "--quiet", "--force", "--detach", sha)
        git(path, "clean", "-xfdq")
    else:
        os.makedirs(work_dir(), exist_ok=True)
        open(marker, "w").close()
        git(SCRIPT_DIR, "worktree", "add", "--quiet", "--detach", path, sha)
    return path


def remove():
    path = checkout_dir()
    if os.path.exists(path):
        assert_ours(path)
        git(SCRIPT_DIR, "worktree", "remove", "--force", path)


def di_dir(root=None):
    """Where VivApplication.kt lives: the package differs between the two versions."""
    root = root or checkout_dir()
    base = os.path.join(root, "app", "src", "main", "java")
    found = [d for d, _, files in os.walk(base) if "VivApplication.kt" in files]
    if len(found) != 1 or not os.path.exists(os.path.join(found[0], "ApplicationModule.kt")):
        raise SystemExit(f"expected VivApplication.kt and ApplicationModule.kt together under {base}")
    return os.path.relpath(found[0], root)


def di_package(root=None):
    root = root or checkout_dir()
    with open(os.path.join(root, di_dir(root), "VivApplication.kt")) as f:
        return re.search(r"^package\s+([\w.]+)", f.read(), re.MULTILINE).group(1)


def main(argv):
    commands = {"prepare": prepare, "remove": remove, "di-dir": di_dir, "di-package": di_package}
    if not argv or argv[0] not in commands:
        print(__doc__, file=sys.stderr)
        return 2
    result = commands[argv[0]](*argv[1:])
    if result:
        print(result)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
