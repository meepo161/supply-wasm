#!/usr/bin/env python3
"""Synthetic business-rule & scenario invariant tests (docs/rewrite/12, 08, 09, 17)."""

from __future__ import annotations

import json
import threading
import unittest
from decimal import Decimal
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
FIXTURE_PATH = REPO_ROOT / "rewrite" / "tests" / "fixtures" / "synthetic_scenarios.json"


class _SyntheticStockLedger:
    """In-memory deterministic model matching the 12_TESTING_STRATEGY concurrency spec."""

    def __init__(self, physical: Decimal, reserved: Decimal) -> None:
        self._lock = threading.Lock()
        self.physical = physical
        self.reserved = reserved
        self.idempotency_store: dict[str, tuple[Decimal, tuple[int, str]]] = {}

    def free(self) -> Decimal:
        return self.physical - self.reserved

    def issue(self, key: str, qty: Decimal) -> tuple[int, str]:
        with self._lock:
            if key in self.idempotency_store:
                prev_qty, prev_resp = self.idempotency_store[key]
                if prev_qty != qty:
                    return (409, "IDEMPOTENCY_KEY_REUSED")
                return prev_resp
            if qty > self.free():
                resp = (409, "INSUFFICIENT_FREE_STOCK")
                self.idempotency_store[key] = (qty, resp)
                return resp
            self.physical -= qty
            resp = (200, "ISSUED")
            self.idempotency_store[key] = (qty, resp)
            return resp


class SyntheticScenariosTest(unittest.TestCase):
    def setUp(self) -> None:
        self.data = json.loads(FIXTURE_PATH.read_text(encoding="utf-8"))
        self.by_id = {s["id"]: s for s in self.data["scenarios"]}

    def test_fixture_is_strictly_synthetic_and_isolated(self) -> None:
        self.assertTrue(self.data["synthetic"])
        env = self.data["environment"]
        self.assertEqual(env["databaseName"], "supply_rewrite_test")
        self.assertIn("8091", env["apiBaseUrlDefault"])
        for subj in self.data["subjects"]:
            self.assertTrue(subj["login"].endswith(".synth"))

    def test_concurrent_issue_100_iterations_conservation_and_idempotency(self) -> None:
        spec = self.by_id["SCENARIO_CONCURRENT_ISSUE"]
        pre = spec["precondition"]
        exp = spec["expected"]
        iterations = exp["stressIterations"]

        for _ in range(iterations):
            ledger = _SyntheticStockLedger(
                Decimal(pre["physicalQty"]),
                Decimal(pre["reservedQty"]),
            )
            barrier = threading.Barrier(2)
            results: list[tuple[int, str]] = []
            res_lock = threading.Lock()

            def worker(key: str, qty: Decimal) -> None:
                barrier.wait()
                r = ledger.issue(key, qty)
                with res_lock:
                    results.append(r)

            a1 = spec["actions"][0]
            a2 = spec["actions"][1]
            t1 = threading.Thread(target=worker, args=(a1["idempotencyKey"], Decimal(a1["qty"])))
            t2 = threading.Thread(target=worker, args=(a2["idempotencyKey"], Decimal(a2["qty"])))
            t1.start()
            t2.start()
            t1.join()
            t2.join()

            statuses = sorted(r[0] for r in results)
            self.assertEqual(statuses, [200, 409])
            self.assertEqual(ledger.physical, Decimal(exp["physicalQty"]))
            self.assertEqual(ledger.reserved, Decimal(exp["reservedQty"]))
            self.assertEqual(ledger.free(), Decimal(exp["freeQty"]))

            # Replay winning key with same qty -> no state change
            replay = ledger.issue(a1["idempotencyKey"], Decimal(a1["qty"]))
            self.assertIn(replay[0], (200, 409))
            self.assertEqual(ledger.physical, Decimal(exp["physicalQty"]))

            # Replay same key with different qty -> 409 IDEMPOTENCY_KEY_REUSED
            mismatch = ledger.issue(a1["idempotencyKey"], Decimal("99"))
            self.assertEqual(mismatch, (409, "IDEMPOTENCY_KEY_REUSED"))

    def test_inventory_count_variance_invariants(self) -> None:
        spec = self.by_id["SCENARIO_INVENTORY_COUNT"]
        for variant in spec["variants"]:
            variance = 0
            after: dict[str, str] = {}
            for row in variant["snapshotRows"]:
                exp_qty = Decimal(row["expectedQty"])
                cnt = row["countedQty"]
                if cnt is None:
                    after[row["sku"]] = f"{exp_qty:.3f}"
                else:
                    cnt_qty = Decimal(cnt)
                    if cnt_qty != exp_qty:
                        variance += 1
                    after[row["sku"]] = f"{cnt_qty:.3f}"
            self.assertEqual(variance, variant["expectedVarianceRows"])
            self.assertEqual(after, variant["expectedAfterApproved"])

    def test_receipt_qc_split_separates_physical_and_available(self) -> None:
        spec = self.by_id["SCENARIO_RECEIPT_QC_SPLIT"]
        inp = spec["input"]
        exp = spec["expected"]
        self.assertEqual(
            Decimal(inp["acceptedQty"]) + Decimal(inp["defectQty"]),
            Decimal(inp["receivedQty"]),
        )
        self.assertEqual(Decimal(inp["acceptedQty"]), Decimal(exp["availableForReserve"]))
        self.assertEqual(Decimal(inp["defectQty"]), Decimal(exp["quarantineQty"]))

    def test_u022_receipt_scanner_rules(self) -> None:
        spec = self.by_id["SCENARIO_RECEIPT_ACCEPTANCE_U022"]
        for case in spec["cases"]:
            expected = Decimal(case["expected"])
            saved = Decimal(case["saved"])
            scans = case["scans"]
            manual = Decimal(case["manualInput"]) if case["manualInput"] is not None else None

            if scans == 0 and manual is None:
                displayed = expected - saved
            elif manual is not None:
                displayed = manual + Decimal(scans)
            elif saved > 0:
                displayed = saved + Decimal(scans)
            else:
                displayed = Decimal(scans)

            self.assertEqual(displayed, Decimal(case["displayed"]), case)

    def test_f031_cancel_never_creates_entity(self) -> None:
        spec = self.by_id["SCENARIO_ASSISTANT_CONFIRM_F031"]
        for case in spec["cases"]:
            if case["name"] in {"preview_only", "cancel_draft", "stale_params", "permission_revoked_between_steps"}:
                self.assertFalse(case["createsEntity"])


if __name__ == "__main__":
    unittest.main()
