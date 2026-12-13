"""Calculate a release version from main's tag history and a source commit."""

import argparse
import re
import subprocess


VERSION = re.compile(r"v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)")
HEADER = re.compile(r"([a-z]+)(?:\([^()]+\))?(!)?:", re.IGNORECASE)
BREAKING = re.compile(r"^BREAKING[ -]CHANGE(?::|[ \t]*$)", re.MULTILINE)


def git(*args):
    return subprocess.check_output(["git", *args], text=True, encoding="utf-8")


def latest_version(base):
    stable_tags = [tag for tag in git("tag", "--list", "v*").splitlines() if VERSION.fullmatch(tag)]
    if not stable_tags:
        return (1, 0, 0)
    tag = git(
        "describe", "--tags", "--first-parent", "--abbrev=0", "--always",
        *(f"--match={tag}" for tag in stable_tags), base,
    ).strip()
    match = VERSION.fullmatch(tag)
    return tuple(map(int, match.groups())) if match else (1, 0, 0)


def release_version(base, message):
    major, minor, patch = base
    subject = message.partition("\n")[0]
    header = HEADER.match(subject)
    kind, breaking = header.groups() if header else ("", None)
    kind = kind.lower()
    if breaking or BREAKING.search(message):
        return major + 1, 0, 0
    if kind in ("feat", "deprecate"):
        return major, minor + 1, 0
    if kind == "fix":
        return major, minor, patch + 1
    return base


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="HEAD", help="main commit to search for a stable tag")
    parser.add_argument("--commit", default="HEAD", help="source commit whose message determines the bump")
    args = parser.parse_args()
    base = git("rev-parse", "--verify", "--end-of-options", f"{args.base}^{{commit}}").strip()
    commit = git("rev-parse", "--verify", "--end-of-options", f"{args.commit}^{{commit}}").strip()
    message = git("show", "-s", "--format=%B", commit)
    print(".".join(map(str, release_version(latest_version(base), message))))


if __name__ == "__main__":
    main()
