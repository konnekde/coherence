#!/usr/bin/env python3
"""Tests for check-docs-links.py: each case builds a throwaway repo with README.md, CLAUDE.md, agents/*.md and wiki/plans
pages and expects the verdict."""

import os
import shutil
import subprocess
import sys
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "check-docs-links.py")


class CheckDocsLinksTest(unittest.TestCase):

    def setUp(self):
        self.root = tempfile.mkdtemp()
        os.makedirs(os.path.join(self.root, "scripts"))
        shutil.copy(SCRIPT, os.path.join(self.root, "scripts", "check-docs-links.py"))

    def tearDown(self):
        shutil.rmtree(self.root)

    def write(self, relative, text):
        path = os.path.join(self.root, relative)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(text)

    def run_check(self):
        done = subprocess.run([sys.executable, os.path.join(self.root, "scripts", "check-docs-links.py")],
                              capture_output=True, text=True)
        return done.returncode, done.stdout

    def test_a_clean_tree_passes(self):
        self.write("README.md", "# coherence\n\nNo links.\n")
        code, out = self.run_check()
        self.assertEqual(0, code, out)
        self.assertIn("PASS", out)

    def test_a_link_to_an_existing_file_passes(self):
        self.write("README.md", "# coherence\n\nSee [CI](ci.md).\n")
        self.write("ci.md", "# CI\n")
        self.assertEqual(0, self.run_check()[0])

    def test_a_link_to_a_missing_file_fails_with_its_line(self):
        self.write("README.md", "# coherence\n\nSee [CI](ci.md).\n")
        code, out = self.run_check()
        self.assertEqual(1, code)
        self.assertIn("README.md:3 ci.md", out)

    def test_an_anchor_with_its_heading_passes(self):
        self.write("README.md", "# coherence\n\n## Why coherence\n\nSee [why](#why-coherence).\n")
        self.assertEqual(0, self.run_check()[0])

    def test_an_anchor_without_a_heading_fails_with_file_line_and_anchor(self):
        self.write("README.md", "# coherence\n\n## Why coherence\n\nSee [why](#nope).\n")
        code, out = self.run_check()
        self.assertEqual(1, code)
        self.assertIn("README.md:5 #nope", out)

    def test_the_anchor_follows_githubs_rule(self):
        self.write("README.md", "# coherence\n\n"
                   "## What is a competing way?\n\n"
                   "### Java, Kotlin and Scala in a Maven build\n\n"
                   "### The `--profile` flag\n\n"
                   "## Snake_case stays\n\n"
                   "## Same\n\n## Same\n\n"
                   "[a](#what-is-a-competing-way) [b](#java-kotlin-and-scala-in-a-maven-build) "
                   "[c](#the---profile-flag) [d](#snake_case-stays) [e](#same) [f](#same-1)\n")
        code, out = self.run_check()
        self.assertEqual(0, code, out)

    def test_the_second_duplicate_heading_is_not_the_first(self):
        self.write("README.md", "# coherence\n\n## Same\n\n## Same\n\n[g](#same-2)\n")
        self.assertIn("README.md:7 #same-2", self.run_check()[1])

    def test_a_hash_line_in_a_fence_is_no_heading(self):
        self.write("README.md", "# coherence\n\n```text\n# Linux\n```\n\nSee [linux](#linux).\n")
        self.assertIn("README.md:7 #linux", self.run_check()[1])

    def test_a_hash_line_in_an_indented_fence_is_no_heading(self):
        self.write("README.md", "# coherence\n\n- the JSON:\n\n  ```json\n  # Linux\n  ```\n\n[linux](#linux)\n")
        self.assertIn("README.md:9 #linux", self.run_check()[1])

    def test_a_link_in_a_fence_is_not_checked(self):
        self.write("README.md", "# coherence\n\n```text\n[a](missing.md)\n```\n\n- x\n\n  ```text\n  [b](gone.md)\n  ```\n")
        self.assertEqual(0, self.run_check()[0])

    def test_a_link_whose_text_wraps_is_reported_at_the_line_holding_its_target(self):
        self.write("README.md", "# coherence\n\nSee [the text\nthat wraps](missing.md).\n")
        self.assertIn("README.md:4 missing.md", self.run_check()[1])

    def test_claude_md_agents_and_wiki_plans_are_checked_and_links_resolve_from_the_linking_page(self):
        self.write("README.md", "# coherence\n")
        self.write("CLAUDE.md", "# Rules\n\n[a](agents/M.md) [b](agents/GONE.md)\n")
        self.write("agents/M.md", "# M\n\n[up](../CLAUDE.md#rules) [bad](../CLAUDE.md#nope) [flat](CLAUDE.md)\n")
        self.write("wiki/plans/p/1-slice.md", "# Slice\n\n[m](../../../agents/M.md#m) [bad](../../../agents/M.md#x)\n")
        out = self.run_check()[1]
        self.assertIn("CLAUDE.md:3 agents/GONE.md (no such file)", out)
        self.assertIn("agents/M.md:3 ../CLAUDE.md#nope (no such anchor)", out)
        self.assertIn("agents/M.md:3 CLAUDE.md (no such file)", out)
        self.assertIn("wiki/plans/p/1-slice.md:3 ../../../agents/M.md#x (no such anchor)", out)
        self.assertEqual(4, out.count(" (no such "))

    def test_an_anchor_into_another_page_is_looked_up_on_that_page(self):
        self.write("README.md", "# coherence\n")
        self.write("agents/A.md", "# A\n\n## Path globs\n")
        self.write("agents/B.md", "# B\n\n## Other\n\n[a](A.md#path-globs) [b](A.md#other)\n")
        out = self.run_check()[1]
        self.assertNotIn("A.md#path-globs", out)
        self.assertIn("agents/B.md:5 A.md#other", out)

    def test_a_link_to_a_directory_passes_and_mailto_is_skipped(self):
        self.write("README.md", "# coherence\n\n[agents](agents/) [mail](mailto:info@konnek.de)\n")
        self.write("agents/M.md", "# M\n")
        self.assertEqual(0, self.run_check()[0])

    def test_any_link_leaving_the_repo_fails(self):
        self.write("README.md", "# coherence\n\n[up](../) [issues](../../issues)\n")
        self.write("agents/x.md", "# X\n\n[up](../../)\n")
        out = self.run_check()[1]
        self.assertIn("README.md:3 ../ (leaves the repo)", out)
        self.assertIn("README.md:3 ../../issues (leaves the repo)", out)
        self.assertIn("agents/x.md:3 ../../ (leaves the repo)", out)

    def test_two_broken_links_give_two_lines(self):
        self.write("README.md", "# coherence\n\n[a](one.md)\n")
        self.write("agents/x.md", "# X\n\n[b](two.md)\n")
        code, out = self.run_check()
        self.assertEqual(1, code)
        self.assertEqual(["README.md:3 one.md (no such file)", "agents/x.md:3 two.md (no such file)"],
                         [l.strip(" -") for l in out.splitlines() if ".md:" in l])

    def test_an_anchor_on_a_directory_fails(self):
        self.write("README.md", "# coherence\n\n[a](agents/#m)\n")
        self.write("agents/M.md", "# M\n")
        self.assertIn("README.md:3 agents/#m (no such anchor)", self.run_check()[1])

    def test_an_https_link_is_not_checked(self):
        self.write("README.md", "# coherence\n\nSee [Central](https://central.sonatype.com/x#y).\n")
        self.assertEqual(0, self.run_check()[0])


if __name__ == "__main__":
    unittest.main()
