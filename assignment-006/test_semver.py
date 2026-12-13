"""Verify the SemVer CLI against commits and tags in temporary Git repositories."""

from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest


SCRIPT = Path(__file__).resolve().with_name("semver.py")


class SemVerTest(unittest.TestCase):
    def setUp(self):
        temporary = TemporaryDirectory(prefix="coffee-flow-semver-")
        self.addCleanup(temporary.cleanup)
        self.repository = temporary.name
        self.git("init", "--quiet", "--initial-branch=main")
        self.git("config", "user.name", "Coffee-Flow CI")
        self.git("config", "user.email", "ci@example.invalid")
        self.git("commit", "--quiet", "--allow-empty", "-m", "chore: initial commit")
        self.base = self.git("rev-parse", "HEAD")
        self.tree = self.git("rev-parse", "HEAD^{tree}")

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.repository, text=True).strip()

    def commit(self, message, *parents):
        parent_args = []
        for parent in parents:
            parent_args.extend(("-p", parent))
        return self.git("commit-tree", self.tree, *parent_args, "-m", message)

    def version(self, commit, base=None):
        return subprocess.check_output(
            [sys.executable, str(SCRIPT), "--base", base or self.base, "--commit", commit],
            cwd=self.repository, text=True,
        ).strip()

    def test_required_bumps_and_unchanged_version(self):
        self.git("tag", "v1.0.0")
        scenarios = (
            ("fix(api): preserve order status", "1.0.1"),
            ("fix(security): tighten credential checks", "1.0.1"),
            ("feat: add order history", "1.1.0"),
            ("deprecate(api): mark version one as deprecated", "1.1.0"),
            ("feat(db)!: rename status column", "2.0.0"),
            ("fix: migrate stored orders\n\nBREAKING CHANGE: remove the old column", "2.0.0"),
            ("docs: update the order contract documentation", "1.0.0"),
        )
        for message, expected in scenarios:
            with self.subTest(message=message):
                self.assertEqual(self.version(self.commit(message, self.base)), expected)

    def test_no_stable_tag_uses_default_base(self):
        source = self.commit("fix: preserve order status", self.base)
        self.assertEqual(self.version(source), "1.0.1")

    def test_main_history_and_pr_source_commit(self):
        self.git("tag", "v1.0.0")
        release = self.commit("feat: release from main", self.base)
        self.git("tag", "-a", "v1.4.2", "-m", "Stable release", release)
        main_tip = self.commit("chore: prepare next release", release)
        self.git("tag", "v1.5.0-rc.1", main_tip)
        source = self.commit("feat: update orders", self.base)
        self.git("tag", "v99.0.0", source)
        merge = self.commit("fix: synthetic merge", main_tip, source)
        self.git("update-ref", "HEAD", merge)
        self.assertEqual(self.version(source, main_tip), "1.5.0")


if __name__ == "__main__":
    unittest.main(verbosity=2)
