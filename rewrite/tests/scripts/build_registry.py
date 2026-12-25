#!/usr/bin/env python3
"""Deterministic generator for the 457-ID traceability & parity registry.

Reads docs/rewrite/{19,03,15,08,CONTRACTS}.md (read-only) and writes:
  - rewrite/tests/registry/traceability_457.json
  - rewrite/tests/registry/traceability_457.csv
  - rewrite/tests/registry/traceability_457.md

Never marks unverified IDs as ready: every ID starts as NOT_STARTED unless
verified evidence exists (managed separately by check_parity.py).
"""

from __future__ import annotations

import csv
import json
import re
import sys
from collections import Counter
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[3]
DOCS_DIR = REPO_ROOT / "docs" / "rewrite"
OUT_DIR = REPO_ROOT / "rewrite" / "tests" / "registry"

TRACEABILITY_MD = DOCS_DIR / "19_TRACEABILITY_MATRIX.md"
PARITY_MATRIX_MD = DOCS_DIR / "03_FEATURE_PARITY_MATRIX.md"
BACKLOG_MD = DOCS_DIR / "15_DEVELOPMENT_BACKLOG.md"
CONTRACTS_MD = DOCS_DIR / "CONTRACTS.md"
UI_SPEC_MD = DOCS_DIR / "08_UI_UX_SPECIFICATION.md"
FEATURE_INVENTORY_MD = DOCS_DIR / "02_FEATURE_INVENTORY.md"

LINK_RE = re.compile(r"\[([^\]]+)\]\(([^)]+)\)")
BACKTICK_RE = re.compile(r"`([^`]+)`")

# Mapping from legacy route file stem (in 19_TRACEABILITY_MATRIX.md) to target owner module (05_TARGET_ARCHITECTURE.md)
ROUTE_TO_OWNER: dict[str, str] = {
    "AnalyticsRoutes": "platform",
    "AuditRoutes": "platform",
    "HealthRoutes": "platform",
    "NotificationRoutes": "platform",
    "NotificationWebSocketRoutes": "platform",
    "PushRoutes": "platform",
    "SearchRoutes": "platform",
    "AssistantRoutes": "platform",
    "ApprovalRoutes": "approval",
    "AttachmentRoutes": "dms",
    "DocumentRoutes": "dms",
    "AuthRoutes": "iam",
    "DepartmentRoutes": "iam",
    "PermissionRoutes": "iam",
    "RoleRoutes": "iam",
    "UserRoutes": "iam",
    "BomRoutes": "production",
    "ProductionRoutes": "production",
    "ProductionExtrasRoutes": "production",
    "ChatRoutes": "chat",
    "ChatWebSocketRoutes": "chat",
    "ConversationRoutes": "chat",
    "ConversationMessengerRoutes": "chat",
    "ConversationWebSocketRoutes": "chat",
    "UnifiedChatRoutes": "chat",
    "ContractScheduleRoutes": "planning",
    "ProjectPlanRoutes": "planning",
    "ProjectRoutes": "planning",
    "TaskRoutes": "planning",
    "ErpEventWebSocketRoutes": "platform",
    "ErpExtrasRoutes": "platform",
    "DemandRoutes": "procurement",
    "PurchaseOrderRoutes": "procurement",
    "SupplierClaimRoutes": "procurement",
    "SupplierInvoiceRoutes": "procurement",
    "SupplierRoutes": "crm",
    "NomenclatureCardRoutes": "catalog",
    "ReceiptRoutes": "wms",
    "WmsInventoryRoutes": "wms",
    "WmsIssueRoutes": "wms",
    "WmsRoutes": "wms",
    "WmsTransferRoutes": "wms",
    "WmsWriteOffRoutes": "wms",
}

# Coarse wave assignment aligned with docs/rewrite/14_IMPLEMENTATION_ROADMAP.md
OWNER_TO_WAVE: dict[str, int] = {
    "iam": 1,
    "catalog": 1,
    "dms": 1,
    "planning": 2,
    "crm": 2,
    "chat": 2,
    "wms": 2,
    "procurement": 3,
    "approval": 2,
    "production": 3,
    "platform": 4,
    "ui": 4,
}


def strip_backticks(val: str) -> str:
    m = BACKTICK_RE.search(val)
    return m.group(1).strip() if m else val.strip()


def split_md_row(line: str) -> list[str]:
    stripped = line.strip()
    if not stripped.startswith("|") or not stripped.endswith("|"):
        return []
    return [cell.strip() for cell in stripped[1:-1].split("|")]


def parse_traceability(path: Path) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    for line in path.read_text(encoding="utf-8").splitlines():
        cols = split_md_row(line)
        if len(cols) != 6:
            continue
        item_id = cols[0]
        if not re.match(r"^[FBU]\d{3}$", item_id):
            continue
        src_raw = cols[5]
        m = LINK_RE.search(src_raw)
        src_label = m.group(1) if m else src_raw
        src_path = m.group(2) if m else ""
        route_stem = src_label.split(":")[0] if ":" in src_label else src_label
        kind = item_id[0]
        owner = ROUTE_TO_OWNER.get(route_stem, "platform" if kind == "B" else "ui")
        rows.append(
            {
                "id": item_id,
                "kind": kind,
                "rId": cols[1],
                "iId": cols[2],
                "tId": cols[3],
                "acId": cols[4],
                "owner": owner,
                "wave": OWNER_TO_WAVE.get(owner, 4),
                "sourceLabel": src_label,
                "sourcePath": src_path,
            }
        )
    return rows


def parse_parity_matrix(path: Path) -> dict[str, dict[str, str]]:
    result: dict[str, dict[str, str]] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        cols = split_md_row(line)
        if len(cols) != 4:
            continue
        item_id = cols[0]
        if not re.match(r"^[FBU]\d{3}$", item_id):
            continue
        legacy = strip_backticks(cols[1])
        target = strip_backticks(cols[2])
        result[item_id] = {
            "legacyEndpoint": legacy,
            "targetEndpoint": target,
        }
    return result


def parse_backlog(path: Path) -> dict[str, dict[str, str]]:
    result: dict[str, dict[str, str]] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        cols = split_md_row(line)
        if len(cols) != 7:
            continue
        task_id = cols[0]
        if not re.match(r"^I-[FBU]\d{3}$", task_id):
            continue
        item_id = task_id[2:]
        result[item_id] = {
            "backlogResult": cols[1],
            "priority": cols[2],
            "after": cols[3],
            "estimateDays": cols[4],
            "risk": cols[5],
        }
    return result


def parse_contracts(path: Path) -> dict[str, dict[str, str]]:
    result: dict[str, dict[str, str]] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        cols = split_md_row(line)
        if len(cols) != 5:
            continue
        item_id = cols[0]
        if not re.match(r"^F\d{3}$", item_id):
            continue
        method_path = strip_backticks(cols[1])
        parts = method_path.split(" ", 1)
        result[item_id] = {
            "method": parts[0] if parts else "",
            "legacyPath": parts[1] if len(parts) > 1 else "",
            "requestType": cols[2],
            "queryParams": cols[3],
            "responseContract": cols[4],
        }
    return result


def parse_ui_spec(path: Path) -> dict[str, dict[str, str]]:
    result: dict[str, dict[str, str]] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        cols = split_md_row(line)
        if len(cols) != 4:
            continue
        item_id = cols[0]
        if not re.match(r"^U\d{3}$", item_id):
            continue
        result[item_id] = {
            "title": cols[1],
            "verification": cols[3],
        }
    return result


def parse_background_jobs(path: Path) -> dict[str, str]:
    result: dict[str, str] = {}
    current_id: str | None = None
    for line in path.read_text(encoding="utf-8").splitlines():
        m = re.match(r"^###\s+(B\d{3})\s*·\s*(.+)$", line.strip())
        if m:
            current_id = m.group(1)
            result[current_id] = m.group(2).strip()
        else:
            current_id = None
    return result


def split_method_path(endpoint: str) -> tuple[str, str]:
    parts = endpoint.strip().split(" ", 1)
    if len(parts) == 2 and parts[0].upper() in {
        "GET",
        "POST",
        "PUT",
        "PATCH",
        "DELETE",
        "WEBSOCKET",
    }:
        return parts[0].upper(), parts[1].strip()
    return "", endpoint.strip()


def refine_wave(item: dict[str, Any]) -> int:
    ep = item.get("targetEndpoint", "")
    if item["id"] in {"F169", "F170", "F171"}:
        return 1  # Health checks in P1
    if "/api/v1/auth/" in ep or "/api/v1/admin/bootstrap" in ep:
        return 1
    if "/api/v1/audit" in ep:
        return 1
    if item["kind"] == "B":
        return 2
    if item["kind"] == "U":
        return 4
    return OWNER_TO_WAVE.get(item["owner"], 4)


def build_registry() -> dict[str, Any]:
    trace_rows = parse_traceability(TRACEABILITY_MD)
    parity_map = parse_parity_matrix(PARITY_MATRIX_MD)
    backlog_map = parse_backlog(BACKLOG_MD)
    contracts_map = parse_contracts(CONTRACTS_MD)
    ui_map = parse_ui_spec(UI_SPEC_MD)
    bg_map = parse_background_jobs(FEATURE_INVENTORY_MD)

    items: list[dict[str, Any]] = []
    for row in trace_rows:
        item_id = row["id"]
        parity = parity_map.get(item_id, {})
        backlog = backlog_map.get(item_id, {})
        contract = contracts_map.get(item_id, {})
        ui_info = ui_map.get(item_id, {})

        target_ep = parity.get("targetEndpoint", "")
        legacy_ep = parity.get("legacyEndpoint", "")
        method, v1_path = split_method_path(target_ep)

        entry: dict[str, Any] = {
            "id": item_id,
            "kind": row["kind"],
            "owner": row["owner"],
            "rId": row["rId"],
            "iId": row["iId"],
            "tId": row["tId"],
            "acId": row["acId"],
            "priority": backlog.get("priority", "P1"),
            "after": backlog.get("after", "P3"),
            "estimateDays": backlog.get("estimateDays", ""),
            "risk": backlog.get("risk", ""),
            "method": method or contract.get("method", ""),
            "legacyEndpoint": legacy_ep,
            "targetEndpoint": target_ep,
            "v1Path": v1_path if row["kind"] == "F" else "",
            "requestType": contract.get("requestType", "—") if row["kind"] == "F" else "—",
            "queryParams": contract.get("queryParams", "—") if row["kind"] == "F" else "—",
            "responseContract": contract.get("responseContract", "—") if row["kind"] == "F" else "—",
            "title": ui_info.get("title") or bg_map.get(item_id) or "",
            "sourceLabel": row["sourceLabel"],
            "sourcePath": row["sourcePath"],
            "status": "NOT_STARTED",
            "parityStatus": "UNVERIFIED",
            "evidencePath": None,
            "verifiedAt": None,
        }
        entry["wave"] = refine_wave(entry)
        items.append(entry)

    by_kind = Counter(i["kind"] for i in items)
    by_owner = Counter(i["owner"] for i in items)
    by_priority = Counter(i["priority"] for i in items)
    by_wave = Counter(str(i["wave"]) for i in items)
    by_status = Counter(i["status"] for i in items)

    return {
        "schemaVersion": "1.0.0",
        "sourceDocs": {
            "traceability": "docs/rewrite/19_TRACEABILITY_MATRIX.md",
            "parityMatrix": "docs/rewrite/03_FEATURE_PARITY_MATRIX.md",
            "backlog": "docs/rewrite/15_DEVELOPMENT_BACKLOG.md",
            "contracts": "docs/rewrite/CONTRACTS.md",
            "uiSpec": "docs/rewrite/08_UI_UX_SPECIFICATION.md",
            "featureInventory": "docs/rewrite/02_FEATURE_INVENTORY.md",
        },
        "allowedStatuses": [
            "NOT_STARTED",
            "IN_PROGRESS",
            "IMPLEMENTED_UNVERIFIED",
            "VERIFIED",
            "BLOCKED",
        ],
        "summary": {
            "total": len(items),
            "byKind": dict(sorted(by_kind.items())),
            "byOwner": dict(sorted(by_owner.items())),
            "byPriority": dict(sorted(by_priority.items())),
            "byWave": dict(sorted(by_wave.items())),
            "byStatus": dict(sorted(by_status.items())),
            "verifiedCount": 0,
            "unverifiedCount": len(items),
        },
        "items": items,
    }


def write_csv(registry: dict[str, Any], path: Path) -> None:
    fields = [
        "id",
        "kind",
        "owner",
        "wave",
        "priority",
        "after",
        "method",
        "legacyEndpoint",
        "targetEndpoint",
        "rId",
        "iId",
        "tId",
        "acId",
        "status",
        "parityStatus",
        "estimateDays",
        "risk",
        "sourceLabel",
        "evidencePath",
    ]
    with path.open("w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        for item in registry["items"]:
            writer.writerow(item)


def write_markdown(registry: dict[str, Any], path: Path) -> None:
    s = registry["summary"]
    lines: list[str] = [
        "# Реестр прослеживаемости и паритета (457 ID)",
        "",
        "Сгенерировано автоматически из `docs/rewrite/19_TRACEABILITY_MATRIX.md`, `03_FEATURE_PARITY_MATRIX.md`, `15_DEVELOPMENT_BACKLOG.md`, `CONTRACTS.md`, `08_UI_UX_SPECIFICATION.md`.",
        "Скрипт генерации: [build_registry.py](../scripts/build_registry.py).",
        "",
        "> **Правило честности:** ни один ID не помечается `VERIFIED` / готовым без протокола `T-<ID>`, файла доказательства `rewrite/tests/parity/<ID>/<case>/manifest.json` и нулевого необъяснённого diff.",
        "",
        "## Сводка",
        "",
        f"- Всего ID: **{s['total']}**",
        f"- По типам: `F` = {s['byKind'].get('F', 0)}, `B` = {s['byKind'].get('B', 0)}, `U` = {s['byKind'].get('U', 0)}",
        f"- По приоритетам (15): " + ", ".join(f"`{k}` = {v}" for k, v in s["byPriority"].items()),
        f"- По волнам (14): " + ", ".join(f"W{k} = {v}" for k, v in s["byWave"].items()),
        f"- Подтверждённых (`VERIFIED`): **{s['verifiedCount']}** / {s['total']}",
        f"- Непроверенных (`UNVERIFIED`): **{s['unverifiedCount']}** / {s['total']}",
        "",
        "## Распределение по владельцам (05)",
        "",
        "|Владелец|Количество|",
        "|---|---|",
    ]
    for owner, count in s["byOwner"].items():
        lines.append(f"|{owner}|{count}|")

    lines.extend(
        [
            "",
            "## Полный реестр",
            "",
            "|ID|Тип|Владелец|Волна|Приор.|Метод и цель v1|Тест|Приёмка|Статус|Паритет|Источник|",
            "|---|---|---|---|---|---|---|---|---|---|---|",
        ]
    )
    for item in registry["items"]:
        target = item["targetEndpoint"] or item["title"] or "—"
        target = target.replace("|", "\\|")
        lines.append(
            f"|{item['id']}|{item['kind']}|{item['owner']}|W{item['wave']}|{item['priority']}|"
            f"`{target}`|{item['tId']}|{item['acId']}|{item['status']}|{item['parityStatus']}|{item['sourceLabel']}|"
        )

    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    registry = build_registry()

    total = registry["summary"]["total"]
    if total != 457:
        print(f"ERROR: expected 457 IDs, got {total}", file=sys.stderr)
        return 1

    json_path = OUT_DIR / "traceability_457.json"
    csv_path = OUT_DIR / "traceability_457.csv"
    md_path = OUT_DIR / "traceability_457.md"

    json_path.write_text(
        json.dumps(registry, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    write_csv(registry, csv_path)
    write_markdown(registry, md_path)

    print(json.dumps(registry["summary"], ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
