#!/usr/bin/env python3
"""Parity comparison & normalization engine (docs/rewrite/12_TESTING_STRATEGY.md).

Features:
- Normalizes random/generated IDs via explicit id_map (entity/field aware).
- Normalizes ISO-8601 UTC timestamps relative to a fixed clock (no float drift).
- Preserves exact decimal/numeric quantities (Decimal, never rounded to float).
- Respects contract-defined ordering (ordered=True vs order-insensitive sort).
- Compares HTTP status, selected headers, body, db_projection, and events.
- Validates manifest.json required fields and diff classifications.
- Never overwrites baselines automatically.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime, timezone
from decimal import Decimal, InvalidOperation
from pathlib import Path
from typing import Any

VALID_CLASSIFICATIONS = {
    "NONE",
    "REGRESSION",
    "LEGACY_BUG",
    "APPROVED_CHANGE",
    "ENV_DIFF",
}

ISO_TS_RE = re.compile(
    r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$"
)
DECIMAL_STR_RE = re.compile(r"^-?\d+\.\d+$")

REQUIRED_MANIFEST_FIELDS = (
    "id",
    "case",
    "synthetic",
    "legacyRevision",
    "v1Revision",
    "fixedClock",
    "timezone",
    "currency",
    "classification",
    "decision",
)


def parse_utc(value: str) -> datetime:
    if value.endswith("Z"):
        value = value[:-1] + "+00:00"
    dt = datetime.fromisoformat(value)
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


def format_relative_offset(ts: datetime, fixed_clock: datetime) -> str:
    delta = ts - fixed_clock
    total_seconds = delta.total_seconds()
    sign = "+" if total_seconds >= 0 else "-"
    abs_sec = abs(total_seconds)
    if abs_sec == int(abs_sec):
        return f"<CLOCK{sign}{int(abs_sec)}s>"
    # Format with exact microsecond precision, stripping trailing zeros
    secs = Decimal(str(delta.days * 86400 + delta.seconds)).copy_abs()
    micros = Decimal(delta.microseconds) / Decimal(1_000_000)
    if total_seconds < 0:
        # Handle negative fractional timedelta accurately
        total_us = abs(int(delta.total_seconds() * 1_000_000))
        exact = (Decimal(total_us) / Decimal(1_000_000)).normalize()
    else:
        exact = (secs + micros).normalize()
    return f"<CLOCK{sign}{exact:f}s>"


def canonical_decimal_str(val: str) -> str:
    try:
        d = Decimal(val)
    except InvalidOperation:
        return val
    # Normalize trailing zeros ONLY for decimal strings without rounding significant digits
    normalized = format(d.normalize(), "f")
    return normalized


def _is_quantity_or_exact_decimal(key: str | None) -> bool:
    if not key:
        return False
    low = key.lower()
    return any(
        tok in low
        for tok in ("qty", "quantity", "amount", "price", "sum", "total", "balance", "reserved", "free", "stock", "loss")
    )


def normalize_value(
    value: Any,
    *,
    id_map: dict[str, str] | None = None,
    fixed_clock: datetime | None = None,
    key_name: str | None = None,
) -> Any:
    id_map = id_map or {}

    if value is None or isinstance(value, bool):
        return value

    if isinstance(value, int):
        if key_name and (key_name == "id" or key_name.endswith("Id")) and str(value) in id_map:
            return id_map[str(value)]
        return value

    if isinstance(value, float):
        # Convert via str to avoid binary float artifacts; never round quantities
        return f"<FLOAT:{value!r}>" if _is_quantity_or_exact_decimal(key_name) else value

    if isinstance(value, str):
        if value in id_map and key_name and (
            key_name == "id" or key_name.endswith("Id") or key_name == "eventId" or key_name == "traceId"
        ):
            return id_map[value]
        if fixed_clock is not None and ISO_TS_RE.match(value):
            try:
                return format_relative_offset(parse_utc(value), fixed_clock)
            except ValueError:
                return value
        if _is_quantity_or_exact_decimal(key_name) and re.match(r"^-?\d+(?:\.\d+)?$", value):
            # Exact decimal comparison without rounding!
            return canonical_decimal_str(value)
        return value

    if isinstance(value, list):
        return [
            normalize_value(item, id_map=id_map, fixed_clock=fixed_clock, key_name=key_name)
            for item in value
        ]

    if isinstance(value, dict):
        return {
            k: normalize_value(v, id_map=id_map, fixed_clock=fixed_clock, key_name=k)
            for k, v in sorted(value.items())
        }

    return value


def _stable_sort_key(item: Any) -> str:
    return json.dumps(item, ensure_ascii=False, sort_keys=True, separators=(",", ":"))


def diff_values(
    expected: Any,
    actual: Any,
    path: str = "$",
    *,
    unordered_paths: set[str] | None = None,
) -> list[dict[str, Any]]:
    unordered_paths = unordered_paths or set()
    diffs: list[dict[str, Any]] = []

    if type(expected) is not type(actual):
        diffs.append({"path": path, "kind": "type_mismatch", "expected": expected, "actual": actual})
        return diffs

    if isinstance(expected, dict):
        exp_keys = set(expected.keys())
        act_keys = set(actual.keys())
        for k in sorted(exp_keys - act_keys):
            diffs.append({"path": f"{path}.{k}", "kind": "missing_key", "expected": expected[k], "actual": None})
        for k in sorted(act_keys - exp_keys):
            diffs.append({"path": f"{path}.{k}", "kind": "extra_key", "expected": None, "actual": actual[k]})
        for k in sorted(exp_keys & act_keys):
            diffs.extend(
                diff_values(
                    expected[k],
                    actual[k],
                    f"{path}.{k}",
                    unordered_paths=unordered_paths,
                )
            )
        return diffs

    if isinstance(expected, list):
        if path in unordered_paths:
            exp_sorted = sorted(expected, key=_stable_sort_key)
            act_sorted = sorted(actual, key=_stable_sort_key)
        else:
            exp_sorted = expected
            act_sorted = actual

        if len(exp_sorted) != len(act_sorted):
            diffs.append(
                {
                    "path": path,
                    "kind": "length_mismatch",
                    "expected": len(exp_sorted),
                    "actual": len(act_sorted),
                }
            )
            return diffs

        for idx, (e_item, a_item) in enumerate(zip(exp_sorted, act_sorted)):
            diffs.extend(
                diff_values(
                    e_item,
                    a_item,
                    f"{path}[{idx}]",
                    unordered_paths=unordered_paths,
                )
            )
        return diffs

    if expected != actual:
        diffs.append({"path": path, "kind": "value_mismatch", "expected": expected, "actual": actual})
    return diffs


def compare_snapshots(
    expected: dict[str, Any],
    actual: dict[str, Any],
    *,
    id_map_expected: dict[str, str] | None = None,
    id_map_actual: dict[str, str] | None = None,
    fixed_clock: str | None = None,
    unordered_paths: set[str] | None = None,
) -> dict[str, Any]:
    clock_dt = parse_utc(fixed_clock) if fixed_clock else None
    norm_exp = normalize_value(expected, id_map=id_map_expected, fixed_clock=clock_dt)
    norm_act = normalize_value(actual, id_map=id_map_actual, fixed_clock=clock_dt)
    diffs = diff_values(norm_exp, norm_act, "$", unordered_paths=unordered_paths)
    return {
        "match": len(diffs) == 0,
        "diffCount": len(diffs),
        "classification": "NONE" if len(diffs) == 0 else "REGRESSION",
        "diffs": diffs,
        "normalizedExpected": norm_exp,
        "normalizedActual": norm_act,
    }


def validate_manifest(manifest: dict[str, Any]) -> list[str]:
    errors: list[str] = []
    for field in REQUIRED_MANIFEST_FIELDS:
        if field not in manifest or manifest[field] in (None, ""):
            errors.append(f"Missing required manifest field: {field}")
    if manifest.get("synthetic") is not True:
        errors.append("Manifest must set synthetic=true (no production data in repo)")
    classification = manifest.get("classification")
    if classification not in VALID_CLASSIFICATIONS:
        errors.append(f"Invalid classification {classification!r}; expected one of {sorted(VALID_CLASSIFICATIONS)}")
    fixed_clock = manifest.get("fixedClock")
    if isinstance(fixed_clock, str):
        try:
            parse_utc(fixed_clock)
        except ValueError:
            errors.append(f"Invalid fixedClock ISO-8601 UTC timestamp: {fixed_clock!r}")
    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description="Compare normalized legacy vs v1 parity snapshots.")
    parser.add_argument("--expected", required=True, type=Path)
    parser.add_argument("--actual", required=True, type=Path)
    parser.add_argument("--manifest", type=Path)
    parser.add_argument("--fixed-clock", type=str)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()

    expected = json.loads(args.expected.read_text(encoding="utf-8"))
    actual = json.loads(args.actual.read_text(encoding="utf-8"))

    fixed_clock = args.fixed_clock
    id_map_exp: dict[str, str] = {}
    id_map_act: dict[str, str] = {}
    unordered_paths: set[str] = set()

    if args.manifest:
        manifest = json.loads(args.manifest.read_text(encoding="utf-8"))
        manifest_errors = validate_manifest(manifest)
        if manifest_errors:
            print(json.dumps({"ok": False, "manifestErrors": manifest_errors}, ensure_ascii=False, indent=2))
            return 1
        fixed_clock = fixed_clock or manifest.get("fixedClock")
        id_map_exp = manifest.get("idMapExpected", {})
        id_map_act = manifest.get("idMapActual", {})
        unordered_paths = set(manifest.get("unorderedPaths", []))

    result = compare_snapshots(
        expected,
        actual,
        id_map_expected=id_map_exp,
        id_map_actual=id_map_act,
        fixed_clock=fixed_clock,
        unordered_paths=unordered_paths,
    )
    output_text = json.dumps(result, ensure_ascii=False, indent=2) + "\n"
    if args.out:
        args.out.write_text(output_text, encoding="utf-8")
    else:
        print(output_text, end="")

    return 0 if result["match"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
