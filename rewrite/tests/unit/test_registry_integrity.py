#!/usr/bin/env python3
"""Integrity tests for the 457-ID traceability & parity registry."""

from __future__ import annotations

import json
import sys
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
SCRIPTS_DIR = REPO_ROOT / "rewrite" / "tests" / "scripts"
sys.path.insert(0, str(SCRIPTS_DIR))

from check_parity import extract_ids_from_19, run_check  # noqa: E402


class RegistryIntegrityTest(unittest.TestCase):
    def setUp(self) -> None:
        self.registry_path = REPO_ROOT / "rewrite" / "tests" / "registry" / "traceability_457.json"
        self.doc_19_path = REPO_ROOT / "docs" / "rewrite" / "19_TRACEABILITY_MATRIX.md"
        self.registry = json.loads(self.registry_path.read_text(encoding="utf-8"))

    def test_exact_457_ids_match_doc_19(self) -> None:
        doc_ids = extract_ids_from_19(self.doc_19_path)
        reg_ids = [item["id"] for item in self.registry["items"]]
        self.assertEqual(len(doc_ids), 457)
        self.assertEqual(len(reg_ids), 457)
        self.assertEqual(set(reg_ids), set(doc_ids))
        self.assertEqual(len(reg_ids), len(set(reg_ids)))

    def test_kind_breakdown(self) -> None:
        by_kind = self.registry["summary"]["byKind"]
        self.assertEqual(by_kind["F"], 423)
        self.assertEqual(by_kind["B"], 4)
        self.assertEqual(by_kind["U"], 30)

    def test_no_unverified_id_marked_ready(self) -> None:
        for item in self.registry["items"]:
            if item["status"] == "VERIFIED":
                self.assertIsNotNone(item["evidencePath"], f"{item['id']} lacks evidencePath")
            else:
                self.assertNotEqual(item["parityStatus"], "PARITY_OK", f"{item['id']} falsely marked PARITY_OK")

    def test_f_endpoints_use_api_v1_or_health(self) -> None:
        for item in self.registry["items"]:
            if item["kind"] == "F":
                path = item["v1Path"]
                self.assertTrue(
                    path.startswith("/api/v1/") or path == "/health",
                    f"{item['id']} has non-v1 path: {path}",
                )

    def test_automated_parity_gate_p0_p2_passes(self) -> None:
        ok, report = run_check(strict_complete=False)
        self.assertTrue(ok, f"Parity gate errors: {report['errors']}")
        self.assertEqual(report["total"], 457)
        self.assertEqual(report["verifiedCount"], 0)
        self.assertEqual(report["unverifiedCount"], 457)

    def test_strict_gate_refuses_incomplete_registry(self) -> None:
        ok, report = run_check(strict_complete=True)
        self.assertFalse(ok)
        self.assertTrue(any("457" in e for e in report["errors"]))


if __name__ == "__main__":
    unittest.main()
