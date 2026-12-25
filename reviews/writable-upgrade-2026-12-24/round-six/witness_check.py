"""Offline reference classifier for a complete, synthetic witness packet."""
import json
import sys


def classify(p):
    """Return independent verdicts; malformed or uncertain packets are inconclusive."""
    no = {"same_batch": "inconclusive", "target": "inconclusive"}
    try:
        run, gen = p["run"], p["generation"]
        assert isinstance(run, str) and run and isinstance(gen, str) and gen
        assert p["sealed"] is True and p["loss"] == 0 and p["overflow"] == 0
        events = p["events"]
        assert isinstance(events, list) and events
        assert type(p["last_seq"]) is int and p["last_seq"] == len(events)
        for seq, e in enumerate(events, 1):
            assert e["seq"] == seq and e["run"] == run and e["generation"] == gen
        intent = p["intent"]
        assert intent["run"] == run and intent["generation"] == gen
        assert intent["durable_before_send"] is True
        assert intent["outcome"] == "ack" and intent["rf"] == 2
        assert intent["target"] and intent["old_version"] != intent["ack_version"]
        assert intent["ack_version"] is not None and intent["old_version"] is not None
        send, ack = p["send_seq"], p["ack_seq"]
        assert type(send) is int and type(ack) is int and 0 <= send <= ack <= len(events)
        assert p["snapshots_causal"] is True
        assert p["reconciled_after_target"] is True
        copies = p["copies"]
        assert len(copies) == 2 and len({c["copy"] for c in copies}) == 2
        assert all(c["target"] == intent["target"] and c["value"] == intent["value"]
                   and c["version"] == intent["ack_version"] for c in copies)
        active = None
        last_batch = 0
        attempts = []
        for e in events:
            if e["kind"] == "enter":
                assert active is None and e["attempt"] and e["target"]
                assert type(e["batch"]) is int and e["batch"] >= last_batch and e["batch"] > 0
                last_batch = e["batch"]
                assert e["version"] is not None
                active = e
            elif e["kind"] == "return":
                assert active is not None and e["attempt"] == active["attempt"]
                attempts.append((active, e))
                active = None
            else:
                raise ValueError("unknown event")
        assert active is None
        assert len({a["attempt"] for a, _ in attempts}) == len(attempts)
        during = [(a, b) for a, b in attempts if send < a["seq"] and b["seq"] <= ack]
        after = [(a, b) for a, b in attempts if a["seq"] > ack]
        same = any(a["batch"] == c["batch"] for a, _ in during for c, _ in after)
        target = any(a["target"] == intent["target"] and a["version"] == intent["old_version"]
                     for a, _ in after) and bool(during)
        return {"same_batch": "observed" if same else "inconclusive",
                "target": "observed" if target else "inconclusive"}
    except (AssertionError, KeyError, TypeError, ValueError):
        return no


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as source:
        print(json.dumps(classify(json.load(source)), sort_keys=True))
