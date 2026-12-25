"""Offline tests for the board lease protocol. No credentials or network required."""

import base64
import io
import json
import unittest
from contextlib import redirect_stderr, redirect_stdout
from datetime import datetime, timezone
from unittest.mock import patch

import board


class Clock(datetime):
    @classmethod
    def now(cls, tz=None):
        return cls(2026, 12, 25, 12, tzinfo=timezone.utc)


def lease(kind="claim", host="first", expiry="11:58", **extra):
    obj = dict(type=kind, id="job", job="job", author_host=host,
               created_utc="2026-12-25T11:55:00Z", lease_expires_utc=f"2026-12-25T{expiry}:00Z")
    if kind == "claim":
        obj["owner"] = host
    return dict(obj, **extra)


def takeover(**changes):
    return dict(lease(host="next", expiry="12:28", supersedes="job",
                      created_utc="2026-12-25T11:59:59Z", id="job-20261225T115959Z"), **changes)


class BoardTests(unittest.TestCase):
    def setUp(self):
        self.files = {
            "records/assignment/job.json": {"type": "assignment", "id": "job"},
            "records/assignment/unrelated.json": {"type": "assignment", "id": "unrelated"},
            "records/claim/job.json": lease(),
            "records/heartbeat/job.json": lease("heartbeat", expiry="11:59"),
        }
        self.head = "a" * 40
        self.race = self.failed = None
        self.truncated = False
        self.writes = []
        self.out = io.StringIO()
        for cm in [patch.object(board, "api", self.api), patch.object(board, "datetime", Clock),
                   redirect_stdout(self.out), redirect_stderr(self.out)]:
            cm.__enter__()
            self.addCleanup(cm.__exit__, None, None, None)

    def api(self, method, path, body=None):
        if method == "GET":
            if "/git/ref/" in path:
                return 200, {"object": {"sha": self.head}}
            if "/git/trees/" in path:
                self.assertIn(self.head, path)
                return 200, {"tree": [{"path": p} for p in self.files], "truncated": self.truncated}
            key, sha = path.split("/contents/")[1].split("?ref=")
            self.assertEqual(sha, self.head)
            if self.failed and self.failed in key:
                return 503, {}
            return 200, {"content": base64.b64encode(json.dumps(self.files[key]).encode()).decode()}
        self.assertEqual((method, path), ("POST", "/graphql"))
        change = body["variables"]["input"]
        self.assertEqual(change["branch"]["refName"], board.BRANCH)
        if self.race:
            self.files.update(self.race)
            self.head = "b" * 40
            self.race = None
        if change["expectedHeadOid"] != self.head:
            return 200, {"errors": [{"type": "STALE_DATA"}]}
        addition, = change["fileChanges"]["additions"]
        self.writes.append(addition["path"])
        self.files[addition["path"]] = json.loads(base64.b64decode(addition["contents"]))
        self.head = "c" * 40
        return 200, {"data": {"createCommitOnBranch": {"commit": {"oid": self.head}}}}

    def post(self, obj):
        with patch.object(board.Path, "read_text", return_value=json.dumps(obj)):
            return board.post("unused.json")

    def test_failed_reads_are_local_and_block_takeover(self):
        for kind in ("claim", "heartbeat"):
            with self.subTest(kind=kind):
                self.failed = kind
                self.out.truncate(0)
                self.out.seek(0)
                self.assertEqual(1, board.census())
                self.assertIn("unknown: job", self.out.getvalue())
                self.assertIn("open: unrelated", self.out.getvalue())
                self.assertNotIn("stalled: job", self.out.getvalue())
                self.assertEqual(1, board.show("job"))
                self.assertNotIn("null", self.out.getvalue())
                self.assertEqual(0, board.show("unrelated"))
                with self.assertRaises(SystemExit):
                    self.post(takeover())
                self.assertFalse(self.writes)

    def test_truncated_tree_cannot_hide_renewal(self):
        self.truncated = True
        with self.assertRaises(SystemExit):
            self.post(takeover())
        self.assertFalse(self.writes)

    def test_invalid_expiry(self):
        self.files["records/heartbeat/job.json"]["lease_expires_utc"] = "bad time"
        self.assertEqual(1, board.census())
        with self.assertRaises(SystemExit):
            self.post(takeover())

    def test_live_renewal_even_with_offset(self):
        self.files["records/heartbeat/job.json"]["lease_expires_utc"] = "2026-12-25T07:03:00-05:00"
        self.assertEqual(0, board.census())
        self.assertIn("'claimed': 1", self.out.getvalue())
        with self.assertRaises(SystemExit):
            self.post(takeover())

    def test_expired_replace_and_renew(self):
        self.assertEqual(0, board.census())
        self.assertIn("stalled: job", self.out.getvalue())
        self.assertEqual(0, self.post(takeover()))
        self.assertEqual(0, board.census())
        self.assertIn("'claimed': 1", self.out.getvalue())
        old = lease("heartbeat", expiry="12:29", created_utc="2026-12-25T12:00:00Z")
        for obj in (old, dict(old, author_host="next")):
            with self.assertRaises(SystemExit):
                self.post(obj)
        self.assertEqual(0, self.post(dict(old, author_host="next", id=takeover()["id"])))
        self.assertEqual(["records/claim/job.json", "records/heartbeat/job.json"], self.writes)

    def test_wrong_or_missing_predecessor_and_reused_id(self):
        for obj in (lease(), takeover(supersedes="other"), takeover(id="job")):
            with self.assertRaises(SystemExit):
                self.post(obj)
        self.assertFalse(self.writes)

    def test_competing_claim(self):
        other = takeover(owner="competitor")
        self.race = {"records/claim/job.json": other}
        with self.assertRaises(SystemExit):
            self.post(takeover())
        self.assertFalse(self.writes)
        self.assertEqual(other, self.files["records/claim/job.json"])

    def test_heartbeat_arrives_during_takeover(self):
        self.race = {"records/heartbeat/job.json": lease("heartbeat", expiry="12:20")}
        with self.assertRaises(SystemExit):
            self.post(takeover())
        with self.assertRaises(SystemExit):
            self.post(takeover())
        self.assertFalse(self.writes)

    def test_takeover_arrives_during_heartbeat(self):
        self.race = {"records/claim/job.json": takeover()}
        with self.assertRaises(SystemExit):
            self.post(lease("heartbeat", expiry="12:20"))
        self.assertFalse(self.writes)

    def test_terminal_or_missing_assignment(self):
        for kind in ("report", "release", "receipt"):
            suffix = "-receipt" if kind == "receipt" else ""
            key = f"records/{kind}/job{suffix}.json"
            self.files[key] = {"type": kind}
            with self.assertRaises(SystemExit):
                self.post(takeover())
            del self.files[key]
        del self.files["records/assignment/job.json"]
        with self.assertRaises(SystemExit):
            self.post(takeover())

    def test_first_claim_and_heartbeat(self):
        del self.files["records/claim/job.json"], self.files["records/heartbeat/job.json"]
        with self.assertRaises(SystemExit):
            self.post(lease(expiry="12:26"))
        self.assertEqual(0, self.post(lease(expiry="12:20")))
        self.assertEqual(0, self.post(lease("heartbeat", expiry="12:21")))


if __name__ == "__main__":
    unittest.main()
