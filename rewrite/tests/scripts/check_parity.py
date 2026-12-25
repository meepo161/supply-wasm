#!/usr/bin/env python3
"""Automated parity & traceability gate for the 457-ID rewrite.

Checks:
1. Registry exists and contains exactly all 457 IDs from docs/rewrite/19_TRACEABILITY_MATRIX.md
   (423 F + 4 B + 30 U), with no duplicates and no orphans.
2. Every entry has valid owner (05), rId/iId/tId/acId, status, and v1 target path (for F).
3. NO entry may be marked VERIFIED without an existing evidence bundle under
   rewrite/tests/parity/<ID>/<case>/manifest.json that passes manifest validation
   and zero unexplained diff (enforces honesty rule).
4. Re-validates every non-template evidence bundle under rewrite/tests/parity/.

By default exits 0 in P0/P2 mode when integrity passes and all present bundles match.
Pass --strict-complete to require 457/457 VERIFIED (release gate from 17_ACCEPTANCE_CRITERIA.md).
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))

from parity_compare import compare_snapshots, validate_manifest  # noqa: E402

REPO_ROOT = Path(__file__).resolve().parents[3]
TRACEABILITY_MD = REPO_ROOT / "docs" / "rewrite" / "19_TRACEABILITY_MATRIX.md"
REGISTRY_JSON = REPO_ROOT / "rewrite" / "tests" / "registry" / "traceability_457.json"
PARITY_DIR = REPO_ROOT / "rewrite" / "tests" / "parity"

VALID_OWNERS = {
    "iam",
    "planning",
    "catalog",
    "crm",
    "procurement",
    "approval",
    "wms",
    "production",
    "dms",
    "chat",
    "platform",
    "ui",
}
VALID_STATUSES = {
    "NOT_STARTED",
    "IN_PROGRESS",
    "IMPLEMENTED_UNVERIFIED",
    "VERIFIED",
    "BLOCKED",
}


def extract_ids_from_19(path: Path) -> list[str]:
    ids: list[str] = []
    for line in path.read_text(encoding="utf-8").splitlines():
        m = re.match(r"^\|([FBU]\d{3})\s*\|", line.strip())
        if m:
            ids.append(m.group(1))
    return ids


def verify_bundle(bundle_dir: Path) -> list[str]:
    errors: list[str] = []
    manifest_path = bundle_dir / "manifest.json"
    expected_path = bundle_dir / "expected.json"
    actual_path = bundle_dir / "actual.json"

    for p in (manifest_path, expected_path, actual_path):
        if not p.exists():
            errors.append(f"{bundle_dir}: missing {p.name}")
    if errors:
        return errors

    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    m_errors = validate_manifest(manifest)
    for err in m_errors:
        errors.append(f"{bundle_dir}/manifest.json: {err}")

    expected = json.loads(expected_path.read_text(encoding="utf-8"))
    actual = json.loads(actual_path.read_text(encoding="utf-8"))
    cmp_result = compare_snapshots(
        expected,
        actual,
        id_map_expected=manifest.get("idMapExpected", {}),
        id_map_actual=manifest.get("idMapActual", {}),
        fixed_clock=manifest.get("fixedClock"),
        unordered_paths=set(manifest.get("unorderedPaths", [])),
    )

    classification = manifest.get("classification")
    if not cmp_result["match"] and classification not in {"APPROVED_CHANGE", "LEGACY_BUG"}:
        errors.append(
            f"{bundle_dir}: {cmp_result['diffCount']} unexplained diff(s) with classification={classification!r}"
        )
    return errors


def run_check(*, strict_complete: bool = False) -> tuple[bool, dict[str, Any]]:
    errors: list[str] = []
    warnings: list[str] = []

    if not REGISTRY_JSON.exists():
        return False, {"errors": [f"Missing registry file: {REGISTRY_JSON}"]}

    doc_ids = extract_ids_from_19(TRACEABILITY_MD)
    registry = json.loads(REGISTRY_JSON.read_text(encoding="utf-8"))
    items = registry.get("items", [])

    reg_ids = [item.get("id") for item in items]
    if len(reg_ids) != len(set(reg_ids)):
        errors.append("Duplicate IDs found in registry")
    if len(doc_ids) != 457:
        errors.append(f"Expected 457 IDs in 19_TRACEABILITY_MATRIX.md, found {len(doc_ids)}")
    if set(reg_ids) != set(doc_ids):
        missing = sorted(set(doc_ids) - set(reg_ids))
        extra = sorted(set(reg_ids) - set(doc_ids))
        if missing:
            errors.append(f"Missing IDs in registry: {missing[:10]} (total {len(missing)})")
        if extra:
            errors.append(f"Extra IDs in registry: {extra[:10]} (total {len(extra)})")

    verified_count = 0
    unverified_count = 0
    by_kind = {"F": 0, "B": 0, "U": 0}

    for item in items:
        item_id = item.get("id", "<unknown>")
        kind = item.get("kind")
        if kind in by_kind:
            by_kind[kind] += 1
        else:
            errors.append(f"{item_id}: invalid kind {kind!r}")

        owner = item.get("owner")
        if owner not in VALID_OWNERS:
            errors.append(f"{item_id}: invalid owner {owner!r}")

        for ref in ("rId", "iId", "tId", "acId"):
            if not item.get(ref):
                errors.append(f"{item_id}: missing {ref}")

        if kind == "F":
            v1_path = item.get("v1Path", "")
            # Per docs/rewrite/09_API_SPECIFICATION.md line 7, /health remains a service path without /api/v1 prefix
            if not (v1_path.startswith("/api/v1/") or v1_path == "/health"):
                errors.append(f"{item_id}: v1Path must start with /api/v1/ (or be /health), got {v1_path!r}")

        status = item.get("status")
        if status not in VALID_STATUSES:
            errors.append(f"{item_id}: invalid status {status!r}")

        if status == "VERIFIED":
            verified_count += 1
            ev = item.get("evidencePath")
            if not ev:
                errors.append(f"{item_id}: marked VERIFIED without evidencePath")
            else:
                ev_dir = REPO_ROOT / ev
                if not ev_dir.exists():
                    errors.append(f"{item_id}: evidencePath does not exist: {ev}")
                else:
                    errors.extend(verify_bundle(ev_dir))
        else:
            unverified_count += 1
            if item.get("parityStatus") == "PARITY_OK":
                errors.append(f"{item_id}: parityStatus=PARITY_OK while status={status!r}")

    # Validate any parity bundles currently present on disk (skip _template)
    checked_bundles = 0
    if PARITY_DIR.exists():
        for id_dir in sorted(PARITY_DIR.iterdir()):
            if not id_dir.is_dir() or id_dir.name.startswith("_"):
                continue
            for case_dir in sorted(id_dir.iterdir()):
                if case_dir.is_dir():
                    checked_bundles += 1
                    errors.extend(verify_bundle(case_dir))

    if strict_complete and verified_count != 457:
        errors.append(f"Strict completeness gate failed: {verified_count}/457 VERIFIED")
    elif verified_count == 0:
        warnings.append("0/457 IDs verified against live legacy ERP and v1 server (expected during P0/P2 bootstrap)")

    report = {
        "ok": len(errors) == 0,
        "mode": "strict-complete" if strict_complete else "p0-p2-integrity",
        "total": len(items),
        "byKind": by_kind,
        "verifiedCount": verified_count,
        "unverifiedCount": unverified_count,
        "checkedEvidenceBundles": checked_bundles,
        "errors": errors,
        "warnings": warnings,
    }
    return report["ok"], report


def main() -> int:
    parser = argparse.ArgumentParser(description="Automated parity & traceability gate.")
    parser.add_argument("--strict-complete", action="store_true", help="Require 457/457 VERIFIED")
    parser.add_argument("--out", type=Path, help="Optional path to write JSON report")
    args = parser.parse_args()

    ok, report = run_check(strict_complete=args.strict_complete)
    text = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
    if args.out:
        args.out.write_text(text, encoding="utf-8")
    else:
        print(text, end="")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
