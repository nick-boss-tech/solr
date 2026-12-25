import unittest

from witness_check import classify


def packet():
    events = []
    for attempt, batch, target, version in [("a", 1, "other", 4), ("b", 1, "target", 7)]:
        for kind in ("enter", "return"):
            events.append(dict(seq=len(events) + 1, run="r", generation="g", kind=kind,
                               attempt=attempt, batch=batch, target=target, version=version))
    return dict(run="r", generation="g", sealed=True, loss=0, overflow=0, last_seq=4,
                events=events, send_seq=0, ack_seq=2, snapshots_causal=True, reconciled_after_target=True,
                intent=dict(run="r", generation="g", durable_before_send=True, outcome="ack",
                            rf=2, target="target", old_version=7, ack_version=8, value="new"),
                copies=[dict(copy="one", target="target", version=8, value="new"),
                        dict(copy="two", target="target", version=8, value="new")])


class WitnessTests(unittest.TestCase):
    def test_positive_and_separate_verdicts(self):
        p = packet()
        self.assertEqual(classify(p), {"same_batch": "observed", "target": "observed"})
        p["events"][2]["batch"] = 2
        self.assertEqual(classify(p), {"same_batch": "inconclusive", "target": "observed"})
        p["events"][2]["target"] = "other"
        self.assertEqual(classify(p)["target"], "inconclusive")

    def test_incomplete_and_loss(self):
        for key, value in [("sealed", False), ("loss", 1), ("overflow", 1), ("last_seq", 5)]:
            p = packet(); p[key] = value
            self.assertEqual(classify(p)["target"], "inconclusive")
        p = packet(); del p["events"][1]
        self.assertEqual(classify(p)["target"], "inconclusive")

    def test_queued_export_is_not_order(self):
        p = packet(); p["ack_seq"] = 4
        self.assertEqual(classify(p)["target"], "inconclusive")
        p = packet(); p["snapshots_causal"] = False
        self.assertEqual(classify(p)["target"], "inconclusive")
        p = packet(); p["send_seq"] = 1
        self.assertEqual(classify(p)["same_batch"], "inconclusive")

    def test_identity_outcome_and_reconciliation(self):
        for mutate in (lambda p: p["events"][0].update(generation="wrong"),
                       lambda p: p["intent"].update(outcome="unknown"),
                       lambda p: p["intent"].update(durable_before_send=False),
                       lambda p: p["intent"].update(rf=1),
                       lambda p: p.update(reconciled_after_target=False),
                       lambda p: p["copies"][1].update(version=7),
                       lambda p: p["events"][2].update(version=8)):
            p = packet(); mutate(p)
            self.assertEqual(classify(p)["target"], "inconclusive")

    def test_bad_attempt_order(self):
        p = packet(); p["events"][1]["attempt"] = "wrong"
        self.assertEqual(classify(p)["same_batch"], "inconclusive")
        p = packet(); p["events"][2]["batch"] = 0
        self.assertEqual(classify(p)["same_batch"], "inconclusive")


if __name__ == "__main__":
    unittest.main()
