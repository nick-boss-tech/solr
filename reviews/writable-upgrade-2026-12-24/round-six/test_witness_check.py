import unittest

from witness_check import classify


NO = {"same_batch": "inconclusive", "target": "inconclusive"}


def packet():
    events = []
    for attempt, batch, target, version in [("a", 1, "other", 4), ("b", 1, "target", 7)]:
        for kind in ("enter", "return"):
            events.append(dict(seq=len(events) + 1, run="r", generation="g", kind=kind,
                               attempt=attempt, batch=batch, target=target, version=version))
    return dict(run="r", generation="g", sealed=True, loss=0, overflow=0, last_seq=4,
                events=events, send_seq=0, ingress_seq=0, response_seq=2, ack_seq=2,
                snapshots_causal=True, reconciled_after_target=True,
                intent=dict(run="r", generation="g", durable_before_send=True, outcome="ack",
                            rf=2, target="target", old_version=7, ack_version=8, value="new"),
                copies=[dict(copy="one", target="target", version=8, value="new"),
                        dict(copy="two", target="target", version=8, value="new")])


class WitnessTests(unittest.TestCase):
    def test_positive_and_separate_verdicts(self):
        p = packet()
        self.assertEqual(classify(p), {"same_batch": "observed", "target": "observed"})
        for e in p["events"][2:]:
            e["batch"] = 2
        self.assertEqual(classify(p), {"same_batch": "inconclusive", "target": "observed"})
        for e in p["events"][2:]:
            e["batch"], e["target"] = 1, "other"
        self.assertEqual(classify(p), {"same_batch": "observed", "target": "inconclusive"})

    def test_mismatched_pair_fields(self):
        for key, value in [("attempt", "x"), ("target", "x"), ("version", 9), ("batch", 2)]:
            for index in (2, 3):
                with self.subTest(key=key, index=index):
                    p = packet(); p["events"][index][key] = value
                    self.assertEqual(classify(p), NO)

    def test_uncertain_boundary_gaps_and_old_format(self):
        for field, value in [("ingress_seq", 1), ("response_seq", 1), ("ack_seq", 3)]:
            p = packet(); p[field] = value
            self.assertEqual(classify(p), NO)
        p = packet(); del p["ingress_seq"]; del p["response_seq"]
        self.assertEqual(classify(p), NO)
        p = packet(); p["ack_seq"] = 4
        self.assertEqual(classify(p), NO)
        p = packet(); p["snapshots_causal"] = False
        self.assertEqual(classify(p), NO)

    def test_incomplete_or_lost(self):
        for key, value in [("sealed", False), ("loss", 1), ("overflow", 1), ("last_seq", 5)]:
            p = packet(); p[key] = value
            self.assertEqual(classify(p), NO)
        p = packet(); del p["events"][1]
        self.assertEqual(classify(p), NO)
        p = packet(); p["events"][0]["generation"] = "wrong"
        self.assertEqual(classify(p), NO)

    def test_types_and_unknown(self):
        mutations = [lambda p: p.update(loss=False), lambda p: p.update(last_seq=True),
                     lambda p: p.update(send_seq=True), lambda p: p.update(run=""),
                     lambda p: p["intent"].update(outcome="unknown"),
                     lambda p: p["intent"].update(durable_before_send=False),
                     lambda p: p["intent"].update(rf=True),
                     lambda p: p["intent"].update(old_version=True),
                     lambda p: p.update(reconciled_after_target=False),
                     lambda p: p["copies"][1].update(version=7),
                     lambda p: p["events"][2].update(batch=True),
                     lambda p: p["events"][2].update(attempt=[])]
        for mutate in mutations:
            p = packet(); mutate(p)
            self.assertEqual(classify(p), NO)

    def test_large_trace(self):
        p = packet()
        for i in range(5000):
            for kind in ("enter", "return"):
                p["events"].append(dict(seq=len(p["events"]) + 1, run="r", generation="g",
                                        kind=kind, attempt="extra" + str(i), batch=2,
                                        target="other", version=4))
        p["last_seq"] = len(p["events"])
        self.assertEqual(classify(p)["target"], "observed")


if __name__ == "__main__":
    unittest.main()
