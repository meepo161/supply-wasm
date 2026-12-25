#!/usr/bin/env python3
"""Executable API smoke tests against isolated rewrite server on port 8091.

Usage:
  python rewrite/tests/smoke/smoke_api_8091.py
  python rewrite/tests/smoke/smoke_api_8091.py --base-url http://127.0.0.1:8091 --out report.json

Exit codes:
  0 = all smoke checks passed
  1 = server responded, but one or more smoke checks failed
  2 = server on target port is unreachable (honest UNREACHABLE, never fake pass)
"""

from __future__ import annotations

import argparse
import http.cookiejar
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

DEFAULT_BASE_URL = "http://127.0.0.1:8091"
LOCAL_HOSTS = {"127.0.0.1", "localhost", "::1"}


def _request(
    opener: urllib.request.OpenerDirector,
    method: str,
    url: str,
    *,
    body: dict[str, Any] | None = None,
    timeout: float = 5.0,
) -> tuple[int, dict[str, str], str]:
    data = json.dumps(body).encode("utf-8") if body is not None else None
    headers = {"Accept": "application/json"}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with opener.open(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            return resp.status, {k.lower(): v for k, v in resp.headers.items()}, raw
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        return e.code, {k.lower(): v for k, v in e.headers.items()}, raw


def run_smoke(base_url: str, *, allow_non_local: bool = False, timeout: float = 5.0) -> tuple[int, dict[str, Any]]:
    parsed = urllib.parse.urlparse(base_url)
    if not allow_non_local and parsed.hostname not in LOCAL_HOSTS:
        return 1, {
            "ok": False,
            "baseUrl": base_url,
            "error": f"Refusing non-local target {parsed.hostname!r}; pass --allow-non-local explicitly",
        }

    cj = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
    base = base_url.rstrip("/")

    results: list[dict[str, Any]] = []

    # 1. Reachability + /health
    try:
        status, _, raw = _request(opener, "GET", f"{base}/health", timeout=timeout)
    except (urllib.error.URLError, TimeoutError, ConnectionError, OSError) as exc:
        return 2, {
            "ok": False,
            "status": "UNREACHABLE",
            "baseUrl": base,
            "reason": str(exc),
            "note": "Server is not listening on port 8091 yet. Smoke tests were NOT falsely marked passed.",
        }

    results.append(
        {
            "check": "health",
            "id": "F169",
            "method": "GET",
            "path": "/health",
            "expectedStatus": [200],
            "actualStatus": status,
            "passed": status == 200,
        }
    )

    # 2. Public bootstrap status (F043)
    st, _, raw = _request(opener, "GET", f"{base}/api/v1/admin/bootstrap-status", timeout=timeout)
    results.append(
        {
            "check": "bootstrap_status_public",
            "id": "F043",
            "method": "GET",
            "path": "/api/v1/admin/bootstrap-status",
            "expectedStatus": [200],
            "actualStatus": st,
            "passed": st == 200,
        }
    )

    # 3. Protected /api/v1/auth/me without session -> 401 (F047)
    st, _, raw = _request(opener, "GET", f"{base}/api/v1/auth/me", timeout=timeout)
    envelope_ok = True
    try:
        payload = json.loads(raw) if raw else {}
        if isinstance(payload, dict) and "success" in payload:
            envelope_ok = payload.get("success") is False and isinstance(payload.get("error"), dict)
    except json.JSONDecodeError:
        envelope_ok = False
    results.append(
        {
            "check": "auth_me_requires_session",
            "id": "F047",
            "method": "GET",
            "path": "/api/v1/auth/me",
            "expectedStatus": [401],
            "actualStatus": st,
            "errorEnvelopeValid": envelope_ok,
            "passed": st == 401 and envelope_ok,
        }
    )

    # 4. Protected list endpoint /api/v1/wms/transfers without session -> 401 (F410)
    st, _, raw = _request(opener, "GET", f"{base}/api/v1/wms/transfers", timeout=timeout)
    results.append(
        {
            "check": "wms_transfers_requires_session",
            "id": "F410",
            "method": "GET",
            "path": "/api/v1/wms/transfers",
            "expectedStatus": [401],
            "actualStatus": st,
            "passed": st == 401,
        }
    )

    # 5. Invalid login credentials -> 401 (F045)
    st, _, raw = _request(
        opener,
        "POST",
        f"{base}/api/v1/auth/login",
        body={"login": "nonexistent.synth", "password": "wrong-synthetic-password"},
        timeout=timeout,
    )
    results.append(
        {
            "check": "login_invalid_credentials_rejected",
            "id": "F045",
            "method": "POST",
            "path": "/api/v1/auth/login",
            "expectedStatus": [401],
            "actualStatus": st,
            "passed": st == 401,
        }
    )

    # 6. Unknown v1 endpoint -> 404 (or 401 if auth filter runs first)
    st, _, raw = _request(opener, "GET", f"{base}/api/v1/does-not-exist-smoke", timeout=timeout)
    results.append(
        {
            "check": "unknown_v1_route",
            "id": "CONTRACT-09",
            "method": "GET",
            "path": "/api/v1/does-not-exist-smoke",
            "expectedStatus": [401, 404],
            "actualStatus": st,
            "passed": st in (401, 404),
        }
    )

    passed_all = all(r["passed"] for r in results)
    return (0 if passed_all else 1), {
        "ok": passed_all,
        "status": "PASSED" if passed_all else "FAILED",
        "baseUrl": base,
        "passedCount": sum(1 for r in results if r["passed"]),
        "totalCount": len(results),
        "checks": results,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Smoke test API rewrite server on port 8091.")
    parser.add_argument(
        "--base-url",
        default=os.environ.get("SUPPLY_REWRITE_BASE_URL", DEFAULT_BASE_URL),
        help="Target base URL (default: http://127.0.0.1:8091)",
    )
    parser.add_argument("--allow-non-local", action="store_true")
    parser.add_argument("--timeout", type=float, default=5.0)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()

    code, report = run_smoke(args.base_url, allow_non_local=args.allow_non_local, timeout=args.timeout)
    text = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
    if args.out:
        args.out.write_text(text, encoding="utf-8")
    else:
        print(text, end="")
    return code


if __name__ == "__main__":
    raise SystemExit(main())
