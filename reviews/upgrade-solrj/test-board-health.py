"""Exercise the offline audit without Git or network access."""

import runpy
from datetime import datetime, timezone
from pathlib import Path
from unittest import TestCase, main

audit = runpy.run_path(str(Path(__file__).with_name("board-health.py")))["audit"]
now = datetime(2026, 12, 25, 12, tzinfo=timezone.utc)


def gate(job):
    return {"assignment": {"id": job, "type": "assignment"},
            "gate": {"job": job, "type": "gate", "commands": ["one", "two"],
                     "source": {"head": "same", "repository": "example"}}}


class HealthTest(TestCase):
    def test_duplicate_candidates_and_terminal_evidence(self):
        a, b = gate("a"), gate("b")
        self.assertEqual({"same_head_and_commands_check_supersession": [["a", "b"]]},
                         audit({"a": a, "b": b}, now))
        b["report"] = {"job": "b", "type": "report", "verdict": "gate-green"}
        result = audit({"a": a, "b": b}, now)
        self.assertEqual(["b"], result["green_without_same_key_receipt"])
        self.assertNotIn("same_head_and_commands_check_supersession", result)
        b["receipt"] = {"job": "b", "type": "receipt", "head": "different",
                        "legs": [{"command": "one"}]}
        result = audit({"b": b}, now)
        self.assertEqual(["b"], result["check_command_differences"])
        self.assertEqual(["b"], result["receipt_head_mismatch"])

    def test_expired_unknown_and_live_renewals(self):
        a = gate("a")
        a["claim"] = {"type": "claim", "job": "a", "author_host": "worker",
                      "lease_expires_utc": "2026-12-25T11:59:00Z"}
        self.assertIn("expired_check_execution", audit({"a": a}, now))
        a["heartbeat"] = dict(a["claim"], type="heartbeat", lease_expires_utc="invalid")
        self.assertEqual({"lease_unknown": ["a"]}, audit({"a": a}, now))
        a["heartbeat"]["lease_expires_utc"] = "2026-12-25T13:10:00+01:00"
        self.assertEqual({}, audit({"a": a}, now))
        del a["assignment"]
        self.assertEqual(["a"], audit({"a": a}, now)["claim_without_assignment"])


if __name__ == "__main__":
    main()
