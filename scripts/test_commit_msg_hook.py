#!/usr/bin/env python3
"""Tests for .githooks/commit-msg: each case writes a commit message file, runs the hook on it and expects the verdict."""

import os
import subprocess
import tempfile
import unittest

HOOK = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), ".githooks", "commit-msg")


class CommitMsgHookTest(unittest.TestCase):

    def run_hook(self, message):
        """The hook's exit code, its output and the message file as the hook left it."""
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "COMMIT_EDITMSG")
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(message)
            done = subprocess.run(["bash", HOOK, path], capture_output=True, text=True)
            with open(path, encoding="utf-8") as fh:
                return done.returncode, done.stdout + done.stderr, fh.read()

    def test_a_plain_message_passes_unchanged(self):
        code, _, left = self.run_hook("feat: draw the class map\n\nA body line.\n")
        self.assertEqual(0, code)
        self.assertEqual("feat: draw the class map\n\nA body line.\n", left)

    def test_attribution_trailers_are_stripped_and_the_commit_passes(self):
        message = ("fix: keep the ranking stable\n\nA body line.\n\n"
                   "Generated with [Claude Code](https://claude.com/claude-code)\n"
                   "Claude-Session: abc123\n"
                   "Co-Authored-By: Claude <noreply@anthropic.com>\n")
        code, _, left = self.run_hook(message)
        self.assertEqual(0, code)
        self.assertEqual("fix: keep the ranking stable\n\nA body line.\n", left)

    def test_a_mention_in_the_subject_is_rejected_with_the_line(self):
        code, out, _ = self.run_hook("docs: fix CLAUDE.md wording\n")
        self.assertEqual(1, code)
        self.assertIn("[commit-msg]", out)
        self.assertIn("docs: fix CLAUDE.md wording", out)

    def test_a_mention_in_the_body_is_rejected_whatever_the_case(self):
        for word in ("claude", "Claude", "CLAUDE", "Anthropic", "anthropic"):
            code, out, _ = self.run_hook(f"feat: add the check\n\nWritten by {word}.\n")
            self.assertEqual(1, code, word)
            self.assertIn(f"Written by {word}.", out)

    def test_a_mention_beside_a_stripped_trailer_is_still_rejected(self):
        code, _, _ = self.run_hook("feat: add the check\n\nby claude\n\nCo-Authored-By: Claude <noreply@anthropic.com>\n")
        self.assertEqual(1, code)

    def test_a_git_comment_line_is_ignored(self):
        code, _, _ = self.run_hook("feat: add the check\n\n# Co-authored by Claude would be refused.\n# Anthropic\n")
        self.assertEqual(0, code)

    def test_the_verbose_diff_below_the_scissors_line_is_ignored(self):
        scissors = "# ------------------------ >8 ------------------------\n"
        code, _, _ = self.run_hook("feat: add the check\n" + scissors + "diff --git a/CLAUDE.md b/CLAUDE.md\n+claude\n")
        self.assertEqual(0, code)


if __name__ == "__main__":
    unittest.main()
