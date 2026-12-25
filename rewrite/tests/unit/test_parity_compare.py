#!/usr/bin/env python3
"""Unit tests for the parity comparison & normalization engine."""

from __future__ import annotations

import json
import sys
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
SCRIPTS_DIR = REPO_ROOT / "rewrite" / "tests" / "scripts"
sys.path.insert(0, str(SCRIPTS_DIR))

from parity_compare import compare_snapshots, validate_manifest  # noqa: E402


class ParityCompareTest(unittest.TestCase):
    def test_id_map_and_fixed_clock_and_exact_decimal(self) -> None:
        expected = {
            "status": 200,
            "body": {
                "id": "1001",
                "quantity": "10.500",
                "updatedAt": "2026-01-15T09:00:05Z",
            },
        }
        actual = {
            "status": 200,
            "body": {
                "id": "9009",
                "quantity": "10.5",
                "updatedAt": "2026-01-15T09:00:05+00:00",
            },
        }
        res = compare_snapshots(
            expected,
            actual,
            id_map_expected={"1001": "<ENTITY_1>"},
            id_map_actual={"9009": "<ENTITY_1>"},
            fixed_clock="2026-01-15T09:00:00Z",
        )
        self.assertTrue(res["match"], res["diffs"])
        self.assertEqual(res["classification"], "NONE")
        self.assertEqual(res["normalizedExpected"]["body"]["updatedAt"], "<CLOCK+5s>")

    def test_decimal_difference_not_rounded(self) -> None:
        expected = {"body": {"quantity": "10.0001"}}
        actual = {"body": {"quantity": "10.0002"}}
        res = compare_snapshots(expected, actual)
        self.assertFalse(res["match"])
        self.assertEqual(res["classification"], "REGRESSION")
        self.assertEqual(res["diffs"][0]["path"], "$.body.quantity")

    def test_ordered_vs_unordered_lists(self) -> None:
        expected = {"events": [{"type": "a"}, {"type": "b"}]}
        actual = {"events": [{"type": "b"}, {"type": "a"}]}

        ordered_res = compare_snapshots(expected, actual)
        self.assertFalse(ordered_res["match"])

        unordered_res = compare_snapshots(expected, actual, unordered_paths={"$.events"})
        self.assertTrue(unordered_res["match"])

    def test_missing_and_extra_keys_detected(self) -> None:
        expected = {"body": {"a": 1, "b": 2}}
        actual = {"body": {"a": 1, "c": 3}}
        res = compare_snapshots(expected, actual)
        self.assertFalse(res["match"])
        kinds = {d["kind"] for d in res["diffs"]}
        self.assertEqual(kinds, {"missing_key", "extra_key"})

    def test_template_bundle_matches_and_has_valid_manifest(self) -> None:
        tpl_dir = REPO_ROOT / "rewrite" / "tests" / "parity" / "_template"
        manifest = json.loads((tpl_dir / "manifest.json").read_text(encoding="utf-8"))
        expected = json.loads((tpl_dir / "expected.json").read_text(encoding="utf-8"))
        actual = json.loads((tpl_dir / "actual.json").read_text(encoding="utf-8"))

        self.assertEqual(validate_manifest(manifest), [])
        res = compare_snapshots(
            expected,
            actual,
            id_map_expected=manifest["idMapExpected"],
            id_map_actual=manifest["idMapActual"],
            fixed_clock=manifest["fixedClock"],
            unordered_paths=set(manifest["unorderedPaths"]),
        )
        self.assertTrue(res["match"], res["diffs"])

    def test_manifest_rejects_non_synthetic_data(self) -> None:
        bad = {
            "id": "F001",
            "case": "prod_leak",
            "synthetic": False,
            "legacyRevision": "abc",
            "v1Revision": "def",
            "fixedClock": "2026-01-15T09:00:00Z",
            "timezone": "UTC",
            "currency": "RUB",
            "classification": "NONE",
            "decision": "OK",
        }
        errs = validate_manifest(bad)
        self.assertTrue(any("synthetic=true" in e for e in errs))


if __name__ == "__main__":
    unittest.main()
