"""Test de încărcare ușor pentru ResQ (Etapa 7): măsoară latența p50/p95 și rata de succes."""

from __future__ import annotations

import argparse
from concurrent.futures import ThreadPoolExecutor
import statistics
import time
import urllib.request


def apeleaza(url: str) -> tuple[int, float]:
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(url, timeout=5) as resp:
            resp.read()
            return resp.status, (time.perf_counter() - t0) * 1000.0
    except Exception:
        return 0, (time.perf_counter() - t0) * 1000.0


def main() -> None:
    parser = argparse.ArgumentParser(description="Test de încărcare ResQ (p50/p95)")
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--cereri", type=int, default=100)
    parser.add_argument("--concurenta", type=int, default=10)
    args = parser.parse_args()

    tinte = [
        f"{args.base_url}/actuator/health",
        f"{args.base_url}/api/judete",
        f"{args.base_url}/api/facilitati",
        f"{args.base_url}/api/nevoi-publice",
    ]
    urls = [tinte[i % len(tinte)] for i in range(args.cereri)]

    t_start = time.perf_counter()
    with ThreadPoolExecutor(max_workers=args.concurenta) as pool:
        rezultate = list(pool.map(apeleaza, urls))
    durata_s = time.perf_counter() - t_start

    ok = [ms for cod, ms in rezultate if 200 <= cod < 300]
    latente = sorted(ms for _, ms in rezultate)
    p50 = statistics.median(latente) if latente else 0.0
    p95 = latente[int(len(latente) * 0.95) - 1] if latente else 0.0

    print(f"Total cereri: {len(rezultate)} | Succes 2xx: {len(ok)} | Durată: {durata_s:.2f}s")
    print(f"Throughput: {len(rezultate) / max(durata_s, 0.01):.1f} req/s | p50: {p50:.1f} ms | p95: {p95:.1f} ms")


if __name__ == "__main__":
    main()
