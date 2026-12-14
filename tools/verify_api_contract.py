#!/usr/bin/env python3
"""Compare the web Express router with Android Retrofit declarations + SSE route."""
from __future__ import annotations
import re
import sys
from pathlib import Path

if len(sys.argv) != 2:
    raise SystemExit("Usage: python tools/verify_api_contract.py /path/to/web/server/api.ts")

server_path = Path(sys.argv[1])
if not server_path.is_file():
    raise SystemExit(f"Web API source not found: {server_path}")
root = Path(__file__).resolve().parents[1]
retrofit_path = root / "app/src/main/java/com/example/data/remote/LedgerApi.kt"
server = server_path.read_text(encoding="utf-8")
retrofit = retrofit_path.read_text(encoding="utf-8")

normalize = lambda path: re.sub(r":([A-Za-z0-9_]+)", r"{\1}", path)
server_routes = {
    (method.upper(), normalize(path))
    for method, path in re.findall(r"router\.(get|post|put|patch|delete)\(['\"]([^'\"]+)", server, re.I)
}
android_routes = {
    (method.upper(), "/" + path.lstrip("/"))
    for method, path in re.findall(r'@(GET|POST|PUT|PATCH|DELETE)\("([^"]+)"\)', retrofit)
}
# The event stream is intentionally implemented with OkHttp EventSource, not Retrofit.
android_routes.add(("GET", "/events"))
# The backend retains this legacy endpoint for non-Android clients. The Android
# app deliberately does not expose the server legacy login endpoint.
intentionally_unsupported: set[tuple[str, str]] = {("POST", "/auth/father-login")}
missing = server_routes - android_routes - intentionally_unsupported
extra = android_routes - server_routes

print(f"Server routes: {len(server_routes)}")
print(f"Android routes (Retrofit + SSE): {len(android_routes)}")
print("Intentionally unsupported:", ", ".join(f"{m} {p}" for m, p in sorted(server_routes & intentionally_unsupported)) or "none")
if missing:
    print("Missing Android routes:")
    for method, path in sorted(missing):
        print(f"  {method} {path}")
if extra:
    print("Android routes not found on server:")
    for method, path in sorted(extra):
        print(f"  {method} {path}")
if missing or extra:
    raise SystemExit(1)
print("Route contract check passed.")
