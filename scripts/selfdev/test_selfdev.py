#!/usr/bin/env python3
"""The loop's own tests: the three protections, each proven rather than described.

  1. the guard  - a change to the loop's own files is refused on a general yes, and the refusal
                  names the restore point.
  2. the restore point - the name is derived from the branch and the moment, and a real git repo
                  is used to prove the undo the loop would run.
  3. the self-check - a red gate on the merged main means revert, not silence.

Run: python3 scripts/selfdev/test_selfdev.py
"""

import os
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import selfdev  # noqa: E402


class TheGuard(unittest.TestCase):

    def test_a_change_to_the_loop_is_seen(self):
        hits = selfdev.protected_hits([
            "scripts/selfdev/selfdev.py",
            "chat-app/app/src/main/java/com/manzouma/app/data/ToolSmith.kt",
            ".github/workflows/compile-chat.yml",
        ])
        self.assertEqual(3, len(hits))

    def test_an_ordinary_change_is_not_the_loop(self):
        self.assertEqual([], selfdev.protected_hits([
            "chat-app/app/src/main/java/com/manzouma/app/data/DepsTools.kt",
            "docs/SELFBUILD.md",
            "scripts/selfdev-notes.md",  # a file that only looks like the loop's folder
        ]))

    def test_a_general_yes_does_not_merge_a_change_to_the_loop(self):
        files = ["scripts/selfdev/selfdev.py"]
        allowed, why = selfdev.guard(files, "yes", "restore/x-20261230-021500", "abc123def456")
        self.assertFalse(allowed)
        self.assertIn("REFUSED", why)
        self.assertIn("scripts/selfdev/selfdev.py", why)
        self.assertIn("restore/x-20261230-021500", why)
        self.assertIn("abc123de", why)

    def test_his_word_about_the_loop_does_merge_it(self):
        files = ["chat-app/app/src/main/java/com/manzouma/app/data/ToolSmith.kt"]
        allowed, why = selfdev.guard(files, "yes-loop\n", "restore/x", "abc123")
        self.assertTrue(allowed, why)

    def test_an_ordinary_change_still_needs_a_yes(self):
        self.assertFalse(selfdev.guard(["docs/STATE.md"], "no", "restore/x", "abc")[0])
        self.assertFalse(selfdev.guard(["docs/STATE.md"], "", "restore/x", "abc")[0])
        self.assertTrue(selfdev.guard(["docs/STATE.md"], "أيوه", "restore/x", "abc")[0])

    def test_the_loop_word_is_read_in_the_users_own_words(self):
        self.assertTrue(selfdev.approval_ok("أيوه-loop", True))
        self.assertFalse(selfdev.approval_ok("أيوه", True))
        self.assertTrue(selfdev.approval_ok("أيوه", False))


class TheRestorePoint(unittest.TestCase):

    def test_the_tag_names_the_branch_and_the_moment(self):
        tag = selfdev.restore_tag("selfdev/toolsmith")
        self.assertTrue(tag.startswith("restore/selfdev-toolsmith-"))
        self.assertRegex(tag, r"-\d{8}-\d{6}$")

    def test_the_undo_the_loop_runs_puts_the_file_back(self):
        """A real repository, a real change, a real revert: the command the loop would run."""
        folder = tempfile.mkdtemp(prefix="selfdev-revert-")
        try:
            run = lambda *a: subprocess.run(a, cwd=folder, capture_output=True, text=True, check=True)
            run("git", "init", "-q")
            run("git", "-c", "user.name=t", "-c", "user.email=t@t", "config", "user.name", "t")
            run("git", "config", "user.email", "t@t")
            with open(os.path.join(folder, "ToolSmith.kt"), "w", encoding="utf-8") as handle:
                handle.write("// the loop, working\n")
            run("git", "add", "-A")
            run("git", "commit", "-q", "-m", "the loop")
            good = subprocess.run(["git", "rev-parse", "HEAD"], cwd=folder, capture_output=True, text=True).stdout.strip()

            # A self-change that breaks the loop, merged as one commit.
            with open(os.path.join(folder, "ToolSmith.kt"), "w", encoding="utf-8") as handle:
                handle.write("// the loop, broken\n")
            run("git", "add", "-A")
            run("git", "commit", "-q", "-m", "a self-change")
            bad = subprocess.run(["git", "rev-parse", "HEAD"], cwd=folder, capture_output=True, text=True).stdout.strip()
            self.assertNotEqual(good, bad)

            # The self-check went red: the loop undoes it.
            run("git", "revert", "--no-edit", bad)
            with open(os.path.join(folder, "ToolSmith.kt"), encoding="utf-8") as handle:
                self.assertEqual("// the loop, working\n", handle.read())
            back = subprocess.run(["git", "rev-parse", "HEAD"], cwd=folder, capture_output=True, text=True).stdout.strip()
            self.assertNotEqual(back, bad)
            tree = subprocess.run(["git", "diff", "--stat", good, back], cwd=folder, capture_output=True, text=True).stdout
            self.assertEqual("", tree.strip(), "the revert did not put the tree back: " + tree)
        finally:
            shutil.rmtree(folder, ignore_errors=True)


class TheSelfCheck(unittest.TestCase):

    def test_a_green_gate_keeps_the_merge_and_a_red_one_undoes_it(self):
        # The rule the merge step applies to the gate on the merged main.
        self.assertEqual("keep", selfdev.after_merge("success"))
        self.assertEqual("revert", selfdev.after_merge("failure"))
        self.assertEqual("revert", selfdev.after_merge("cancelled"))
        self.assertEqual("revert", selfdev.after_merge(None))


if __name__ == "__main__":
    unittest.main(verbosity=2)
