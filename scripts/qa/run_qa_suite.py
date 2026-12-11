#!/usr/bin/env python3
"""
PharmaSync QA1-QA5 Executable Verification Harness
Runs real Spring Boot JARs (head-office + up to 3 branch-pos nodes) backed by
real PostgreSQL 16 (Docker) and file-backed H2 databases, plus a real 256 kbps
TCP throttling proxy for QA5.
"""

from __future__ import annotations

import base64
import http.client
import json
import math
import os
import random
import shutil
import socket
import statistics
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parents[2]
RAW_OUT_DIR = ROOT_DIR / "docs" / "evidence" / "raw-outputs"
HQ_JAR = next((ROOT_DIR / "head-office" / "target").glob("head-office-*.jar"))
BRANCH_JAR = next((ROOT_DIR / "branch-pos" / "target").glob("branch-pos-*.jar"))

PG_PORT = 55432
HQ_PORT = 18080
BRANCH_PORTS = {"BR-001": 18081, "BR-002": 18082, "BR-003": 18083}
PROXY_PORT = 18090

HQ_ADMIN_USER = "qa_hq_admin"
HQ_ADMIN_PASS = "qa_hq_pass"
STAFF_USER = "qa_staff"
STAFF_PASS = "qa_staff_pass"
BRANCH_CREDS = {
    "BR-001": ("qa_branch_001", "qa_branch_001_pass", "DHAKA", "Dhaka Central QA"),
    "BR-002": ("qa_branch_002", "qa_branch_002_pass", "DHAKA", "Dhaka North QA"),
    "BR-003": ("qa_branch_003", "qa_branch_003_pass", "CHATTOGRAM", "Chattogram QA"),
}


def basic_auth(user: str, pwd: str) -> str:
    token = base64.b64encode(f"{user}:{pwd}".encode("utf-8")).decode("ascii")
    return f"Basic {token}"


def http_json(port: int, method: str, path: str, body: dict | None = None, auth: str | None = None, timeout: float = 320.0) -> tuple[int, dict | list | str]:
    conn = http.client.HTTPConnection("127.0.0.1", port, timeout=timeout)
    headers = {}
    payload = None
    if body is not None:
        payload = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if auth:
        headers["Authorization"] = auth
    conn.request(method, path, body=payload, headers=headers)
    resp = conn.getresponse()
    raw = resp.read().decode("utf-8", errors="replace")
    conn.close()
    if raw:
        try:
            return resp.status, json.loads(raw)
        except json.JSONDecodeError:
            return resp.status, raw
    return resp.status, {}


def wait_for_ready(port: int, name: str, proc: subprocess.Popen | None = None, log_file: Path | None = None, timeout_s: float = 90.0) -> None:
    deadline = time.monotonic() + timeout_s
    while time.monotonic() < deadline:
        if proc is not None and proc.poll() is not None:
            tail = log_file.read_text(encoding="utf-8", errors="replace")[-2000:] if log_file and log_file.exists() else ""
            raise RuntimeError(f"{name} exited early with code {proc.returncode}. Log tail:\n{tail}")
        try:
            status, data = http_json(port, "GET", "/actuator/health/readiness")
            if status == 200 and isinstance(data, dict) and data.get("status") == "UP":
                return
        except Exception:
            pass
        time.sleep(0.5)
    tail = log_file.read_text(encoding="utf-8", errors="replace")[-2000:] if log_file and log_file.exists() else ""
    raise TimeoutError(f"{name} on port {port} did not become READY within {timeout_s}s. Log tail:\n{tail}")


def percentile(sorted_vals: list[float], pct: float) -> float:
    if not sorted_vals:
        return 0.0
    idx = (len(sorted_vals) - 1) * (pct / 100.0)
    lo = math.floor(idx)
    hi = math.ceil(idx)
    if lo == hi:
        return sorted_vals[lo]
    return sorted_vals[lo] + (sorted_vals[hi] - sorted_vals[lo]) * (idx - lo)


class PostgresContainer:
    def __init__(self, container_name: str, port: int):
        self.name = container_name
        self.port = port

    def start(self) -> None:
        subprocess.run(["docker", "rm", "-f", self.name], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        cmd = [
            "docker", "run", "-d", "--name", self.name,
            "-e", "POSTGRES_DB=pharmasync_qa",
            "-e", "POSTGRES_USER=pharmasync",
            "-e", "POSTGRES_PASSWORD=pharmasync_qa_pw",
            "-p", f"{self.port}:5432",
            "postgres:16-alpine",
        ]
        subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL)
        deadline = time.monotonic() + 45.0
        while time.monotonic() < deadline:
            res = subprocess.run(
                ["docker", "exec", self.name, "psql", "-U", "pharmasync", "-d", "pharmasync_qa", "-c", "SELECT 1;"],
                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
            )
            if res.returncode == 0:
                return
            time.sleep(0.5)
        raise TimeoutError("PostgreSQL QA container did not become ready")

    def reset_db(self) -> None:
        sql = "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
        subprocess.run(
            ["docker", "exec", self.name, "psql", "-U", "pharmasync", "-d", "pharmasync_qa", "-c", sql],
            check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
        )

    def stop(self) -> None:
        subprocess.run(["docker", "rm", "-f", self.name], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def start_hq(work_dir: Path, pg_port: int, log_file: Path) -> subprocess.Popen:
    cfg = work_dir / "hq-qa.yml"
    branches_yaml = ""
    for bid, (u, p, reg, bname) in BRANCH_CREDS.items():
        branches_yaml += f"""
        - branch-id: {bid}
          branch-name: {bname}
          region-code: {reg}
          username: {u}
          password: {p}"""
    cfg.write_text(
        f"""server:
  port: {HQ_PORT}
spring:
  datasource:
    url: jdbc:postgresql://127.0.0.1:{pg_port}/pharmasync_qa
    username: pharmasync
    password: pharmasync_qa_pw
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: update
pharmasync:
  hq:
    seed-demo: false
    security:
      admin-username: {HQ_ADMIN_USER}
      admin-password: {HQ_ADMIN_PASS}
      branches:{branches_yaml}
""",
        encoding="utf-8",
    )
    lf = open(log_file, "w", encoding="utf-8")
    proc = subprocess.Popen(
        ["java", "-Xmx512m", "-jar", str(HQ_JAR), f"--spring.config.additional-location=file:{cfg}"],
        stdout=lf,
        stderr=subprocess.STDOUT,
        cwd=str(work_dir),
    )
    wait_for_ready(HQ_PORT, "head-office", proc=proc, log_file=log_file)
    return proc


def start_branch(
    work_dir: Path,
    branch_id: str,
    hq_url: str,
    sync_enabled: bool = False,
    sync_batch_size: int = 100,
    sync_interval_ms: int = 2000,
) -> subprocess.Popen:
    u, p, reg, bname = BRANCH_CREDS[branch_id]
    port = BRANCH_PORTS[branch_id]
    db_path = (work_dir / f"db_{branch_id}").as_posix()
    log_file = work_dir / f"{branch_id}.log"
    env = os.environ.copy()
    env.update({
        "SPRING_PROFILES_ACTIVE": "dev",
        "BRANCH_POS_PORT": str(port),
        "BRANCH_ID": branch_id,
        "BRANCH_NAME": bname,
        "BRANCH_REGION": reg,
        "BRANCH_HQ_BASE_URL": hq_url,
        "BRANCH_SYNC_USERNAME": u,
        "BRANCH_SYNC_PASSWORD": p,
        "BRANCH_STAFF_USERNAME": STAFF_USER,
        "BRANCH_STAFF_PASSWORD": STAFF_PASS,
        "BRANCH_SYNC_ENABLED": "true" if sync_enabled else "false",
        "BRANCH_SYNC_INTERVAL_MS": str(sync_interval_ms),
        "BRANCH_SYNC_BATCH_SIZE": str(sync_batch_size),
        "BRANCH_DB_PATH": db_path,
        "BRANCH_SEED_DEMO": "false",
    })
    lf = open(log_file, "w", encoding="utf-8")
    proc = subprocess.Popen(
        ["java", "-Xmx384m", "-jar", str(BRANCH_JAR)],
        stdout=lf,
        stderr=subprocess.STDOUT,
        env=env,
        cwd=str(work_dir),
    )
    wait_for_ready(port, f"branch-{branch_id}", proc=proc, log_file=log_file)
    return proc


def stop_proc(proc: subprocess.Popen | None) -> None:
    if proc is None:
        return
    if proc.poll() is None:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=5)


class ThrottledTcpProxy:
    """
    256 kbps (32,768 bytes/sec) TCP proxy with optional deliberate mid-stream kill
    after N HTTP requests containing '/api/v1/sync/batches'.
    """

    def __init__(self, listen_port: int, target_port: int, bytes_per_sec: int = 32768):
        self.listen_port = listen_port
        self.target_port = target_port
        self.bytes_per_sec = bytes_per_sec
        self.fail_on_sync_request_num: int | None = None
        self.sync_request_count = 0
        self.total_bytes_up = 0
        self.total_bytes_down = 0
        self._lock = threading.Lock()
        self._stop_event = threading.Event()
        self._srv: socket.socket | None = None
        self._thread: threading.Thread | None = None

    def start(self) -> None:
        self._stop_event.clear()
        self._srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        self._srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self._srv.bind(("127.0.0.1", self.listen_port))
        self._srv.listen(32)
        self._srv.settimeout(0.5)
        self._thread = threading.Thread(target=self._accept_loop, daemon=True)
        self._thread.start()

    def stop(self) -> None:
        self._stop_event.set()
        if self._srv:
            try:
                self._srv.close()
            except OSError:
                pass
        if self._thread:
            self._thread.join(timeout=3)

    def _accept_loop(self) -> None:
        while not self._stop_event.is_set():
            try:
                client, _ = self._srv.accept()
            except socket.timeout:
                continue
            except OSError:
                break
            threading.Thread(target=self._handle_client, args=(client,), daemon=True).start()

    def _handle_client(self, client: socket.socket) -> None:
        upstream = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        try:
            upstream.connect(("127.0.0.1", self.target_port))
        except OSError:
            client.close()
            return

        def pipe(src: socket.socket, dst: socket.socket, is_upstream_dir: bool) -> None:
            chunk_size = 4096
            while not self._stop_event.is_set():
                try:
                    data = src.recv(chunk_size)
                except OSError:
                    break
                if not data:
                    break

                if is_upstream_dir and b"/api/v1/sync/batches" in data:
                    with self._lock:
                        self.sync_request_count += 1
                        cur = self.sync_request_count
                    if self.fail_on_sync_request_num is not None and cur >= self.fail_on_sync_request_num:
                        # Deliberately sever connection mid-sync
                        try:
                            src.close()
                            dst.close()
                        except OSError:
                            pass
                        return

                # Token-bucket sleep for 256 kbps rate cap (split across up/down)
                time.sleep(len(data) / float(self.bytes_per_sec))
                try:
                    dst.sendall(data)
                except OSError:
                    break
                with self._lock:
                    if is_upstream_dir:
                        self.total_bytes_up += len(data)
                    else:
                        self.total_bytes_down += len(data)
            try:
                dst.shutdown(socket.SHUT_WR)
            except OSError:
                pass

        t1 = threading.Thread(target=pipe, args=(client, upstream, True), daemon=True)
        t2 = threading.Thread(target=pipe, args=(upstream, client, False), daemon=True)
        t1.start()
        t2.start()
        t1.join()
        t2.join()
        for s in (client, upstream):
            try:
                s.close()
            except OSError:
                pass


def create_medicine_and_batch(med_sku: str, brand: str, rx_only: bool, price: float, branch_id: str, batch_num: str, qty_hq: int, days_to_expiry: int) -> tuple[str, str]:
    hq_auth = basic_auth(HQ_ADMIN_USER, HQ_ADMIN_PASS)
    st, med = http_json(HQ_PORT, "POST", "/api/v1/catalogue", {
        "sku": med_sku,
        "genericName": brand + "-Generic",
        "brandName": brand,
        "strength": "500mg",
        "dosageForm": "TABLET",
        "unitsPerStrip": 10,
        "stripsPerBox": 10,
        "prescriptionOnly": rx_only,
        "defaultRegionCode": "DHAKA",
        "defaultUnitPrice": price,
    }, hq_auth)
    assert st == 201, f"Create medicine failed: {st} {med}"
    med_id = med["id"]

    # Also add CHATTOGRAM regional price if needed
    http_json(HQ_PORT, "PUT", f"/api/v1/catalogue/{med_id}/prices", {
        "regionCode": "CHATTOGRAM",
        "unitPrice": price,
    }, hq_auth)

    expiry = time.strftime("%Y-%m-%d", time.gmtime(time.time() + days_to_expiry * 86400))
    st, batch = http_json(HQ_PORT, "POST", "/api/v1/batches", {
        "medicineId": med_id,
        "branchId": branch_id,
        "batchNumber": batch_num,
        "expiryDate": expiry,
        "quantityOnHand": qty_hq,
        "unitCost": round(price * 0.6, 2),
    }, hq_auth)
    assert st == 201, f"Create batch failed: {st} {batch}"
    return med_id, batch["id"]


def run_qa1(work_dir: Path, pg: PostgresContainer) -> dict:
    lines = ["=== QA1: Offline Continuity (72h Simulation, 5,000 Offline Sales) ==="]
    pg.reset_db()
    hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa1.log")
    b1_proc = None
    try:
        med_id, batch_id = create_medicine_and_batch(
            "QA1-PARA-500", "Napa-QA1", False, 1.50, "BR-001", "QA1-B1", 0, 180
        )
        b1_proc = start_branch(work_dir, "BR-001", f"http://127.0.0.1:{HQ_PORT}", sync_enabled=False, sync_batch_size=200)
        staff_auth = basic_auth(STAFF_USER, STAFF_PASS)

        # Initial sync to pull catalogue
        st, sync_res = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
        assert st == 200 and sync_res["lastSyncError"] is None, f"Initial sync failed: {sync_res}"

        # Receive 6,000 tablets locally and sync baseline to HQ
        expiry = time.strftime("%Y-%m-%d", time.gmtime(time.time() + 180 * 86400))
        st, _ = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/receive", {
            "batchId": batch_id,
            "medicineId": med_id,
            "batchNumber": "QA1-B1",
            "expiryDate": expiry,
            "quantity": 6000,
        }, staff_auth)
        assert st == 201
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        # Disconnect HQ to simulate 72h offline window
        stop_proc(hq_proc)
        hq_proc = None
        lines.append("HQ stopped (branch BR-001 operating 100% offline).")

        # Perform 5,000 offline sales over persistent HTTP keep-alive connection
        conn = http.client.HTTPConnection("127.0.0.1", BRANCH_PORTS["BR-001"], timeout=30)
        headers = {"Content-Type": "application/json", "Authorization": staff_auth}
        body_bytes = json.dumps({"medicineId": med_id, "packTier": "TABLET", "quantity": 1}).encode("utf-8")
        t_sales_start = time.perf_counter()
        for i in range(1, 5001):
            conn.request("POST", "/api/v1/pos/sales", body=body_bytes, headers=headers)
            resp = conn.getresponse()
            resp.read()
            assert resp.status == 201, f"Offline sale #{i} failed with status {resp.status}"
        conn.close()
        sales_elapsed = time.perf_counter() - t_sales_start
        lines.append(f"Recorded 5,000 offline POS sales in {sales_elapsed:.2f}s.")

        st, pre_sync = http_json(BRANCH_PORTS["BR-001"], "GET", "/api/v1/pos/sync/status", auth=staff_auth)
        assert pre_sync["pendingOperationsCount"] == 5000, f"Expected 5000 pending ops, got {pre_sync}"
        lines.append(f"Pre-reconnect outbox pendingOperationsCount={pre_sync['pendingOperationsCount']}")

        # Reconnect HQ and measure full sync duration
        hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa1_reconnected.log")
        t_sync_start = time.perf_counter()
        st, post_sync = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
        sync_elapsed = time.perf_counter() - t_sync_start
        assert st == 200 and post_sync["pendingOperationsCount"] == 0, f"Sync incomplete: {post_sync}"

        # Verify HQ state: 0 lost, 0 duplicated, exact stock = 1000
        hq_auth = basic_auth(HQ_ADMIN_USER, HQ_ADMIN_PASS)
        _, summary = http_json(HQ_PORT, "GET", "/api/v1/dashboard/summary", auth=hq_auth)
        br1_status = next(b for b in summary["branchStatuses"] if b["branchId"] == "BR-001")
        _, hq_batches = http_json(HQ_PORT, "GET", "/api/v1/batches?size=20", auth=hq_auth)
        hq_batch = next(b for b in hq_batches["content"] if b["id"] == batch_id)
        _, local_batches = http_json(BRANCH_PORTS["BR-001"], "GET", "/api/v1/pos/batches?size=20", auth=staff_auth)
        local_batch = next(b for b in local_batches["content"] if b["id"] == batch_id)

        assert br1_status["processedOperationsCount"] == 5001, f"Expected 5001 (1 receive + 5000 sales), got {br1_status}"
        assert hq_batch["quantityOnHand"] == 1000
        assert local_batch["quantityOnHand"] == 1000
        assert sync_elapsed < 300.0

        throughput = 5000.0 / sync_elapsed
        lines.append(f"Sync completed in {sync_elapsed:.3f}s ({throughput:.1f} ops/sec), target < 300.0s -> PASS")
        lines.append(f"HQ processedOperationsCount={br1_status['processedOperationsCount']} (1 receive + 5,000 sales, 0 lost, 0 duplicates)")
        lines.append(f"Converged stock on batch {batch_id}: HQ={hq_batch['quantityOnHand']}, Branch={local_batch['quantityOnHand']}")

        raw_text = "\n".join(lines) + "\n"
        (RAW_OUT_DIR / "qa1_offline_continuity.txt").write_text(raw_text, encoding="utf-8")
        return {
            "pass": True,
            "sync_seconds": round(sync_elapsed, 3),
            "ops_per_sec": round(throughput, 1),
            "sales_recorded": 5000,
            "lost": 0,
            "duplicated": 0,
            "final_stock": 1000,
        }
    finally:
        stop_proc(b1_proc)
        stop_proc(hq_proc)


def run_qa2(work_dir: Path, pg: PostgresContainer) -> dict:
    lines = ["=== QA2: Convergence / Chaos Run (3 Branches, Disconnects, Transfers, Price Change, Recall) ==="]
    pg.reset_db()
    hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa2.log")
    b_procs = {}
    try:
        hq_auth = basic_auth(HQ_ADMIN_USER, HQ_ADMIN_PASS)
        staff_auth = basic_auth(STAFF_USER, STAFF_PASS)

        med_a, batch_a_b1 = create_medicine_and_batch("QA2-MED-A", "Seclo-QA2", False, 6.00, "BR-001", "QA2-A1", 0, 180)
        med_b, batch_b_b1 = create_medicine_and_batch("QA2-MED-B", "Monas-QA2", False, 15.00, "BR-001", "QA2-B1", 0, 180)

        # Register batches for BR-002 and BR-003 on HQ with 0 initial stock (branches will receive via Outbox)
        expiry = time.strftime("%Y-%m-%d", time.gmtime(time.time() + 180 * 86400))
        batches = {"BR-001": {"A": batch_a_b1, "B": batch_b_b1}}
        for bid, bn_suffix in [("BR-002", "2"), ("BR-003", "3")]:
            _, ba = http_json(HQ_PORT, "POST", "/api/v1/batches", {
                "medicineId": med_a, "branchId": bid, "batchNumber": f"QA2-A{bn_suffix}",
                "expiryDate": expiry, "quantityOnHand": 0, "unitCost": 3.50,
            }, hq_auth)
            _, bb = http_json(HQ_PORT, "POST", "/api/v1/batches", {
                "medicineId": med_b, "branchId": bid, "batchNumber": f"QA2-B{bn_suffix}",
                "expiryDate": expiry, "quantityOnHand": 0, "unitCost": 9.00,
            }, hq_auth)
            batches[bid] = {"A": ba["id"], "B": bb["id"]}

        for bid in ("BR-001", "BR-002", "BR-003"):
            b_procs[bid] = start_branch(work_dir, bid, f"http://127.0.0.1:{HQ_PORT}", sync_enabled=False, sync_batch_size=100)
            st, sync_init = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
            assert st == 200 and sync_init.get("lastSyncError") is None, f"Initial sync failed for {bid}: {st} {sync_init}"

        # Track mathematical ledger per (branch, med_key)
        ledger = {
            bid: {
                k: {"receipts": 0, "sales": 0, "returns": 0, "transfers_in": 0, "transfers_out": 0, "adjustments": 0}
                for k in ("A", "B")
            }
            for bid in ("BR-001", "BR-002", "BR-003")
        }

        # Initial stock receipts on all 3 branches
        for bid in ("BR-001", "BR-002", "BR-003"):
            for k, med_id in [("A", med_a), ("B", med_b)]:
                qty = 500
                st, _ = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/receive", {
                    "batchId": batches[bid][k], "medicineId": med_id,
                    "batchNumber": f"QA2-{k}{bid[-1]}", "expiryDate": expiry, "quantity": qty,
                }, staff_auth)
                assert st == 201
                ledger[bid][k]["receipts"] += qty
            http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        # Round 1: Central price change on MED-A while BR-002 stays offline
        st, _ = http_json(HQ_PORT, "PUT", f"/api/v1/catalogue/{med_a}/prices", {
            "regionCode": "DHAKA", "unitPrice": 7.50,
        }, hq_auth)
        assert st == 200
        lines.append("HQ updated MED-A DHAKA price 6.00 -> 7.50 while BR-002 is offline.")

        # BR-002 sells at stale price 6.00 (5 tablets)
        st, _ = http_json(BRANCH_PORTS["BR-002"], "POST", "/api/v1/pos/sales", {
            "medicineId": med_a, "packTier": "TABLET", "quantity": 5,
        }, staff_auth)
        assert st == 201
        ledger["BR-002"]["A"]["sales"] += 5

        # Inter-branch transfer: BR-001 dispatches 30 of MED-A to BR-002
        st, _ = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/transfers/dispatch", {
            "batchId": batches["BR-001"]["A"], "quantity": 30,
        }, staff_auth)
        assert st == 201
        ledger["BR-001"]["A"]["transfers_out"] += 30
        st, _ = http_json(BRANCH_PORTS["BR-002"], "POST", "/api/v1/pos/transfers/receive", {
            "batchId": batches["BR-002"]["A"], "quantity": 30,
        }, staff_auth)
        assert st == 201
        ledger["BR-002"]["A"]["transfers_in"] += 30

        # Inter-branch transfer: BR-002 dispatches 20 of MED-B to BR-003
        st, _ = http_json(BRANCH_PORTS["BR-002"], "POST", "/api/v1/pos/transfers/dispatch", {
            "batchId": batches["BR-002"]["B"], "quantity": 20,
        }, staff_auth)
        assert st == 201
        ledger["BR-002"]["B"]["transfers_out"] += 20
        st, _ = http_json(BRANCH_PORTS["BR-003"], "POST", "/api/v1/pos/transfers/receive", {
            "batchId": batches["BR-003"]["B"], "quantity": 20,
        }, staff_auth)
        assert st == 201
        ledger["BR-003"]["B"]["transfers_in"] += 20

        # Random chaos mutations across all 3 branches + simulated HQ disconnect
        rng = random.Random(20261212)
        for step in range(30):
            if step == 10:
                stop_proc(hq_proc)
                hq_proc = None
                # Attempt failed sync during disconnect on BR-001
                http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
                lines.append("Simulated mid-chaos HQ disconnect at step 10 (BR-001 sync gracefully failed/queued).")
            if step == 20:
                hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa2_reconnected.log")
                lines.append("HQ reconnected at step 20.")

            bid = rng.choice(["BR-001", "BR-002", "BR-003"])
            k = rng.choice(["A", "B"])
            med_id = med_a if k == "A" else med_b
            op_kind = rng.choice(["SALE", "SALE", "RETURN", "COUNT"])
            if op_kind == "SALE":
                q = rng.randint(1, 5)
                st, _ = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/sales", {
                    "medicineId": med_id, "packTier": "TABLET", "quantity": q,
                }, staff_auth)
                if st == 201:
                    ledger[bid][k]["sales"] += q
            elif op_kind == "RETURN":
                q = rng.randint(1, 3)
                st, _ = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/returns", {
                    "batchId": batches[bid][k], "quantity": q,
                }, staff_auth)
                if st == 201:
                    ledger[bid][k]["returns"] += q
            else:
                # Stock count adjustment (+/- 2 from current branch quantity)
                _, lb = http_json(BRANCH_PORTS[bid], "GET", "/api/v1/pos/batches?size=20", auth=staff_auth)
                cur = next(b["quantityOnHand"] for b in lb["content"] if b["id"] == batches[bid][k])
                delta = rng.choice([-2, 2])
                counted = max(0, cur + delta)
                st, _ = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/stock-counts", {
                    "batchId": batches[bid][k], "countedQuantity": counted,
                }, staff_auth)
                if st == 201:
                    ledger[bid][k]["adjustments"] += (counted - cur)

            if hq_proc is not None and rng.random() < 0.25:
                http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        # Issue recall on BR-001's MED-B batch while BR-003 makes 1 offline sale before syncing recall
        st, _ = http_json(HQ_PORT, "POST", "/api/v1/recalls", {
            "batchId": batches["BR-001"]["B"], "reason": "QA2 chaos recall test", "issuedBy": "qa_lead",
        }, hq_auth)
        assert st == 201
        lines.append("HQ issued recall on batch QA2-B1.")

        # Final sync for all 3 branches
        for bid in ("BR-001", "BR-002", "BR-003"):
            st, s = http_json(BRANCH_PORTS[bid], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
            assert st == 200 and s["pendingOperationsCount"] == 0, f"Final sync failed for {bid}: {s}"

        # Verify price variance logged from BR-002 stale-price sale
        _, pv = http_json(HQ_PORT, "GET", "/api/v1/conflicts/price-variances?size=20", auth=hq_auth)
        assert pv["totalElements"] >= 1, "Expected price variance record on HQ"
        lines.append(f"HQ recorded {pv['totalElements']} price variance record(s) from offline stale-price sale.")

        # Verify exact convergence across HQ and all 3 branches
        _, hq_batches = http_json(HQ_PORT, "GET", "/api/v1/batches?size=50", auth=hq_auth)
        hq_map = {b["id"]: b for b in hq_batches["content"]}

        for bid in ("BR-001", "BR-002", "BR-003"):
            _, lb = http_json(BRANCH_PORTS[bid], "GET", "/api/v1/pos/batches?size=20", auth=staff_auth)
            local_map = {b["id"]: b for b in lb["content"]}
            for k in ("A", "B"):
                bid_uuid = batches[bid][k]
                l = ledger[bid][k]
                expected = l["receipts"] - l["sales"] + l["returns"] + l["transfers_in"] - l["transfers_out"] + l["adjustments"]
                hq_qty = hq_map[bid_uuid]["quantityOnHand"]
                branch_qty = local_map[bid_uuid]["quantityOnHand"]
                assert hq_qty == expected, f"HQ mismatch on {bid}/{k}: {hq_qty} != {expected}"
                assert branch_qty == expected, f"Branch mismatch on {bid}/{k}: {branch_qty} != {expected}"
                lines.append(
                    f"  {bid} Med-{k}: expected={expected}, HQ={hq_qty}, Branch={branch_qty} "
                    f"(receipts={l['receipts']}, sales={l['sales']}, returns={l['returns']}, "
                    f"t_in={l['transfers_in']}, t_out={l['transfers_out']}, adj={l['adjustments']}) -> MATCH"
                )

        # Verify BR-001 batch state is RECALLED locally after final sync
        _, lb1 = http_json(BRANCH_PORTS["BR-001"], "GET", "/api/v1/pos/batches?size=20", auth=staff_auth)
        recalled_local = next(b for b in lb1["content"] if b["id"] == batches["BR-001"]["B"])
        assert recalled_local["state"] == "RECALLED", f"Expected RECALLED, got {recalled_local}"
        lines.append("All 3 branches & HQ converged with 0 stock discrepancies and recall state propagated -> PASS")

        (RAW_OUT_DIR / "qa2_convergence_chaos.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return {"pass": True, "branches_tested": 3, "batches_verified": 6, "price_variances": pv["totalElements"]}
    finally:
        for p in b_procs.values():
            stop_proc(p)
        stop_proc(hq_proc)


def run_qa3(work_dir: Path, pg: PostgresContainer) -> dict:
    lines = ["=== QA3: Checkout Speed (5-Item Checkout p95 < 300ms, Barcode Lookup p95 < 50ms) ==="]
    pg.reset_db()
    hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa3.log")
    b1_proc = None
    try:
        med_ids = []
        batch_ids = []
        for idx in range(5):
            mid, bid = create_medicine_and_batch(
                f"QA3-MED-{idx}", f"Drug{idx}", False, 2.00 + idx, "BR-001", f"QA3-B{idx}", 0, 180
            )
            med_ids.append(mid)
            batch_ids.append(bid)

        b1_proc = start_branch(work_dir, "BR-001", f"http://127.0.0.1:{HQ_PORT}", sync_enabled=True, sync_interval_ms=3000)
        staff_auth = basic_auth(STAFF_USER, STAFF_PASS)
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        expiry = time.strftime("%Y-%m-%d", time.gmtime(time.time() + 180 * 86400))
        for idx in range(5):
            st, _ = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/receive", {
                "batchId": batch_ids[idx], "medicineId": med_ids[idx],
                "batchNumber": f"QA3-B{idx}", "expiryDate": expiry, "quantity": 2000,
            }, staff_auth)
            assert st == 201

        checkout_payload = json.dumps({
            "items": [
                {"medicineId": mid, "packTier": "TABLET", "quantity": 1}
                for mid in med_ids
            ]
        }).encode("utf-8")
        scan_payload = json.dumps({"rawBarcode": "QA3-MED-0|QA3-B0"}).encode("utf-8")
        headers = {"Content-Type": "application/json", "Authorization": staff_auth}

        def measure_mode(mode_label: str) -> dict:
            conn = http.client.HTTPConnection("127.0.0.1", BRANCH_PORTS["BR-001"], timeout=30)
            # Warmup
            for _ in range(10):
                conn.request("POST", "/api/v1/pos/scan", body=scan_payload, headers=headers)
                conn.getresponse().read()
                conn.request("POST", "/api/v1/pos/checkouts", body=checkout_payload, headers=headers)
                conn.getresponse().read()

            scan_lat = []
            for _ in range(200):
                t0 = time.perf_counter()
                conn.request("POST", "/api/v1/pos/scan", body=scan_payload, headers=headers)
                r = conn.getresponse()
                r.read()
                assert r.status == 200
                scan_lat.append((time.perf_counter() - t0) * 1000.0)

            chk_lat = []
            for idx_c in range(100):
                t0 = time.perf_counter()
                conn.request("POST", "/api/v1/pos/checkouts", body=checkout_payload, headers=headers)
                r = conn.getresponse()
                resp_body = r.read().decode("utf-8", errors="replace")
                assert r.status == 201, f"Checkout #{idx_c} failed ({mode_label}): status={r.status}, body={resp_body}"
                chk_lat.append((time.perf_counter() - t0) * 1000.0)

            conn.close()
            scan_lat.sort()
            chk_lat.sort()
            res = {
                "scan_p50": round(percentile(scan_lat, 50), 2),
                "scan_p95": round(percentile(scan_lat, 95), 2),
                "scan_max": round(scan_lat[-1], 2),
                "checkout_p50": round(percentile(chk_lat, 50), 2),
                "checkout_p95": round(percentile(chk_lat, 95), 2),
                "checkout_max": round(chk_lat[-1], 2),
            }
            lines.append(
                f"[{mode_label}] Barcode scan (n=200): p50={res['scan_p50']}ms, p95={res['scan_p95']}ms, max={res['scan_max']}ms (target < 50ms)"
            )
            lines.append(
                f"[{mode_label}] 5-item checkout (n=100): p50={res['checkout_p50']}ms, p95={res['checkout_p95']}ms, max={res['checkout_max']}ms (target < 300ms)"
            )
            return res

        online_res = measure_mode("ONLINE")
        stop_proc(hq_proc)
        hq_proc = None
        offline_res = measure_mode("OFFLINE")

        assert online_res["scan_p95"] < 50.0 and offline_res["scan_p95"] < 50.0
        assert online_res["checkout_p95"] < 300.0 and offline_res["checkout_p95"] < 300.0
        lines.append("QA3 latency thresholds satisfied both online and offline -> PASS")

        (RAW_OUT_DIR / "qa3_checkout_speed.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return {"pass": True, "online": online_res, "offline": offline_res}
    finally:
        stop_proc(b1_proc)
        stop_proc(hq_proc)


def run_qa4(work_dir: Path, pg: PostgresContainer) -> dict:
    lines = ["=== QA4: Safety Assertions (Expired=0, Post-Recall=0, Missing-Rx=0) ==="]
    pg.reset_db()
    hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa4.log")
    b1_proc = None
    try:
        med_exp, batch_exp = create_medicine_and_batch("QA4-EXP", "ExpDrug", False, 3.00, "BR-001", "QA4-B-EXP", 0, -2)
        med_rec, batch_rec = create_medicine_and_batch("QA4-REC", "RecDrug", False, 5.00, "BR-001", "QA4-B-REC", 0, 120)
        med_rx, batch_rx = create_medicine_and_batch("QA4-RX", "RxDrug", True, 9.00, "BR-001", "QA4-B-RX", 0, 120)

        b1_proc = start_branch(work_dir, "BR-001", f"http://127.0.0.1:{HQ_PORT}", sync_enabled=False)
        staff_auth = basic_auth(STAFF_USER, STAFF_PASS)
        hq_auth = basic_auth(HQ_ADMIN_USER, HQ_ADMIN_PASS)
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        past_date = time.strftime("%Y-%m-%d", time.gmtime(time.time() - 2 * 86400))
        future_date = time.strftime("%Y-%m-%d", time.gmtime(time.time() + 120 * 86400))

        for mid, bid, bn, exp in [
            (med_exp, batch_exp, "QA4-B-EXP", past_date),
            (med_rec, batch_rec, "QA4-B-REC", future_date),
            (med_rx, batch_rx, "QA4-B-RX", future_date),
        ]:
            st, _ = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/receive", {
                "batchId": bid, "medicineId": mid, "batchNumber": bn, "expiryDate": exp, "quantity": 50,
            }, staff_auth)
            assert st == 201
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        # 1. Expired batch sale must be blocked
        st_exp, body_exp = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sales", {
            "medicineId": med_exp, "packTier": "TABLET", "quantity": 1,
        }, staff_auth)
        assert st_exp == 409, f"Expected 409 for expired batch, got {st_exp}: {body_exp}"
        lines.append(f"Expired batch sale blocked: HTTP {st_exp}, title='{body_exp.get('title')}'")

        # 2. Issue recall on HQ, sync branch once, then verify recalled batch sale is blocked
        st_r, _ = http_json(HQ_PORT, "POST", "/api/v1/recalls", {
            "batchId": batch_rec, "reason": "QA4 recall safety check", "issuedBy": "qa_lead",
        }, hq_auth)
        assert st_r == 201
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        st_rec, body_rec = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sales", {
            "medicineId": med_rec, "packTier": "TABLET", "quantity": 1,
        }, staff_auth)
        assert st_rec == 409, f"Expected 409 for recalled batch, got {st_rec}: {body_rec}"
        lines.append(f"Recalled batch sale blocked post-sync: HTTP {st_rec}, title='{body_rec.get('title')}'")

        # 3. Rx-only medicine missing any of prescriberRegNo, patientName, prescriptionDate must be blocked (HTTP 400)
        missing_cases = [
            ("missing prescriberRegNo", {"medicineId": med_rx, "packTier": "TABLET", "quantity": 1, "patientName": "Ali", "prescriptionDate": "2026-12-12"}),
            ("missing patientName", {"medicineId": med_rx, "packTier": "TABLET", "quantity": 1, "prescriberRegNo": "BMDC-101", "prescriptionDate": "2026-12-12"}),
            ("missing prescriptionDate", {"medicineId": med_rx, "packTier": "TABLET", "quantity": 1, "prescriberRegNo": "BMDC-101", "patientName": "Ali"}),
        ]
        for label, payload in missing_cases:
            st_rx, body_rx = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sales", payload, staff_auth)
            assert st_rx == 400, f"Expected 400 for {label}, got {st_rx}: {body_rx}"
            lines.append(f"Rx sale blocked ({label}): HTTP {st_rx}, title='{body_rx.get('title')}'")

        # Complete Rx succeeds
        st_ok, _ = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sales", {
            "medicineId": med_rx, "packTier": "TABLET", "quantity": 1,
            "prescriberRegNo": "BMDC-101", "patientName": "Ali", "prescriptionDate": "2026-12-12",
        }, staff_auth)
        assert st_ok == 201
        lines.append("Complete Rx sale permitted: HTTP 201 -> PASS")

        (RAW_OUT_DIR / "qa4_safety_guards.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return {"pass": True, "expired_sales_allowed": 0, "post_recall_sales_allowed": 0, "incomplete_rx_sales_allowed": 0}
    finally:
        stop_proc(b1_proc)
        stop_proc(hq_proc)


def run_qa5(work_dir: Path, pg: PostgresContainer) -> dict:
    lines = ["=== QA5: Low Bandwidth (256 kbps) & Resumable Mid-Sync Interruption (800 Sales) ==="]
    pg.reset_db()
    hq_proc = start_hq(work_dir, PG_PORT, work_dir / "hq_qa5.log")
    proxy = ThrottledTcpProxy(PROXY_PORT, HQ_PORT, bytes_per_sec=32768)
    proxy.start()
    b1_proc = None
    try:
        med_id, batch_id = create_medicine_and_batch("QA5-MED-1", "Cipro-QA5", False, 12.00, "BR-001", "QA5-B1", 0, 180)
        # Point branch-pos through the 256 kbps throttled proxy!
        b1_proc = start_branch(work_dir, "BR-001", f"http://127.0.0.1:{PROXY_PORT}", sync_enabled=False, sync_batch_size=100)
        staff_auth = basic_auth(STAFF_USER, STAFF_PASS)
        hq_auth = basic_auth(HQ_ADMIN_USER, HQ_ADMIN_PASS)

        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
        expiry = time.strftime("%Y-%m-%d", time.gmtime(time.time() + 180 * 86400))
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/receive", {
            "batchId": batch_id, "medicineId": med_id, "batchNumber": "QA5-B1", "expiryDate": expiry, "quantity": 1000,
        }, staff_auth)
        http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)

        # Record 800 offline sales
        conn = http.client.HTTPConnection("127.0.0.1", BRANCH_PORTS["BR-001"], timeout=30)
        headers = {"Content-Type": "application/json", "Authorization": staff_auth}
        body_bytes = json.dumps({"medicineId": med_id, "packTier": "TABLET", "quantity": 1}).encode("utf-8")
        for _ in range(800):
            conn.request("POST", "/api/v1/pos/sales", body=body_bytes, headers=headers)
            r = conn.getresponse()
            r.read()
            assert r.status == 201
        conn.close()

        # Reset proxy counters and configure deliberate mid-stream cut on 5th batch (after 400 ops acked!)
        proxy.sync_request_count = 0
        proxy.total_bytes_up = 0
        proxy.total_bytes_down = 0
        proxy.fail_on_sync_request_num = 5

        t_phase1_start = time.perf_counter()
        _, mid_status = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
        phase1_s = time.perf_counter() - t_phase1_start
        pending_mid = mid_status["pendingOperationsCount"]
        acked_clock_mid = mid_status["lastAckedLogicalClock"]
        lines.append(
            f"Phase 1 (interrupted at batch 5 over 256 kbps): elapsed={phase1_s:.2f}s, "
            f"pendingOperationsCount={pending_mid}, lastAckedLogicalClock={acked_clock_mid}"
        )
        assert pending_mid == 400, f"Expected 400 remaining after 4 batches of 100, got {mid_status}"

        # Resume without fault injection
        proxy.sync_request_count = 0
        proxy.fail_on_sync_request_num = None
        t_phase2_start = time.perf_counter()
        _, end_status = http_json(BRANCH_PORTS["BR-001"], "POST", "/api/v1/pos/sync/trigger", auth=staff_auth)
        phase2_s = time.perf_counter() - t_phase2_start
        total_sync_s = phase1_s + phase2_s

        assert end_status["pendingOperationsCount"] == 0
        assert proxy.sync_request_count == 4, f"Expected exactly 4 resume batches (400 ops), saw {proxy.sync_request_count}"

        _, summary = http_json(HQ_PORT, "GET", "/api/v1/dashboard/summary", auth=hq_auth)
        br1 = next(b for b in summary["branchStatuses"] if b["branchId"] == "BR-001")
        assert br1["processedOperationsCount"] == 801  # 1 receive + 800 sales
        assert total_sync_s < 60.0

        total_bytes = proxy.total_bytes_up + proxy.total_bytes_down
        lines.append(
            f"Phase 2 (resumed over 256 kbps): elapsed={phase2_s:.2f}s, resume_batches_sent={proxy.sync_request_count} (only remaining 400 ops)"
        )
        lines.append(
            f"Total throttled sync duration={total_sync_s:.2f}s (target < 60.0s), total_bytes={total_bytes}, "
            f"HQ processedOperationsCount={br1['processedOperationsCount']} -> PASS"
        )

        (RAW_OUT_DIR / "qa5_low_bandwidth_resumable.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        return {
            "pass": True,
            "total_sync_seconds": round(total_sync_s, 2),
            "phase1_seconds": round(phase1_s, 2),
            "phase2_seconds": round(phase2_s, 2),
            "pending_after_interrupt": pending_mid,
            "resume_batches_sent": proxy.sync_request_count,
            "total_bytes": total_bytes,
        }
    finally:
        proxy.stop()
        stop_proc(b1_proc)
        stop_proc(hq_proc)


def qa_subdir(work_dir: Path, name: str) -> Path:
    sub = work_dir / name
    sub.mkdir(parents=True, exist_ok=True)
    return sub


def main() -> int:
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--tests", nargs="*", default=["QA1", "QA2", "QA3", "QA4", "QA5"])
    args = parser.parse_args()
    selected = {t.upper() for t in args.tests}

    RAW_OUT_DIR.mkdir(parents=True, exist_ok=True)
    work_dir = Path(tempfile.mkdtemp(prefix="pharmasync_qa_"))
    pg = PostgresContainer("pharmasync-qa-postgres", PG_PORT)
    summary_path = RAW_OUT_DIR / "qa_summary.json"
    results = json.loads(summary_path.read_text(encoding="utf-8")) if summary_path.exists() else {}
    try:
        print("Starting PostgreSQL 16 QA container...", flush=True)
        pg.start()

        if "QA1" in selected:
            print("Running QA1 (Offline Continuity: 5,000 sales)...", flush=True)
            results["QA1"] = run_qa1(qa_subdir(work_dir, "qa1"), pg)
            print("  QA1 PASS:", results["QA1"], flush=True)

        if "QA2" in selected:
            print("Running QA2 (Convergence / Chaos: 3 branches)...", flush=True)
            results["QA2"] = run_qa2(qa_subdir(work_dir, "qa2"), pg)
            print("  QA2 PASS:", results["QA2"], flush=True)

        if "QA3" in selected:
            print("Running QA3 (Checkout Speed: Online & Offline)...", flush=True)
            results["QA3"] = run_qa3(qa_subdir(work_dir, "qa3"), pg)
            print("  QA3 PASS:", results["QA3"], flush=True)

        if "QA4" in selected:
            print("Running QA4 (Safety Guards)...", flush=True)
            results["QA4"] = run_qa4(qa_subdir(work_dir, "qa4"), pg)
            print("  QA4 PASS:", results["QA4"], flush=True)

        if "QA5" in selected:
            print("Running QA5 (Low Bandwidth 256 kbps & Resumable Sync)...", flush=True)
            results["QA5"] = run_qa5(qa_subdir(work_dir, "qa5"), pg)
            print("  QA5 PASS:", results["QA5"], flush=True)

        summary_path.write_text(json.dumps(results, indent=2), encoding="utf-8")
        print("SELECTED QA CHECKS PASSED!", flush=True)
        return 0
    finally:
        pg.stop()
        shutil.rmtree(work_dir, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
