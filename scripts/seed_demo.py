#!/usr/bin/env python3
"""Register a demo user, post 25 synthetic sessions, print the trend. Stdlib only.

    python scripts/seed_demo.py --profile declining
    python scripts/seed_demo.py --profile stable
"""
import argparse
import json
import random
import urllib.request
import uuid


def call(base, path, body=None, token=None):
    req = urllib.request.Request(base + path, method="POST" if body is not None else "GET",
                                 data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Content-Type": "application/json"})
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read())


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://localhost:8080")
    ap.add_argument("--profile", choices=["stable", "declining"], default="declining")
    ap.add_argument("--sessions", type=int, default=25)
    a = ap.parse_args()

    rnd = random.Random(42)
    user = "demo_" + uuid.uuid4().hex[:8]
    token = call(a.base, "/api/auth/register", {"username": user, "password": "demo-password-123"})["token"]
    drift = 0.010 if a.profile == "declining" else 0.0
    for i in range(a.sessions):
        d = drift * i
        call(a.base, "/api/sessions", {
            "gameType": "memory",
            "reactionMs": 900 * (1 + d) * rnd.lognormvariate(0, 0.05),
            "accuracy": min(1.0, max(0.0, 0.88 - 0.5 * d + rnd.gauss(0, 0.03))),
            "completionSec": 85 * (1 + 0.8 * d) * rnd.lognormvariate(0, 0.05),
            "rtStd": 180 * (1 + 1.5 * d) * rnd.lognormvariate(0, 0.08),
        }, token)
    print(f"user={user} profile={a.profile}")
    print(json.dumps(call(a.base, "/api/trend", token=token), indent=2))


if __name__ == "__main__":
    main()
