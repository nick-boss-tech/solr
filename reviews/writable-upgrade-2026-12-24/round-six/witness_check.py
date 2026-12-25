"""Offline reference classifier for a complete, synthetic witness packet."""
import json
import sys


def require(condition):
    if not condition:
        raise ValueError("invalid or incomplete evidence")


def identifier(value):
    return isinstance(value, str) and bool(value.strip())


def integer(value, minimum=0):
    return type(value) is int and value >= minimum


def classify(p):
    """Return independent verdicts; malformed or uncertain packets are inconclusive."""
    no = {"same_batch": "inconclusive", "target": "inconclusive"}
    try:
        run, gen = p["run"], p["generation"]
        require(identifier(run) and identifier(gen))
        require(p["sealed"] is True and integer(p["loss"]) and p["loss"] == 0
                and integer(p["overflow"]) and p["overflow"] == 0)
        events = p["events"]
        require(isinstance(events, list) and bool(events))
        require(integer(p["last_seq"]) and p["last_seq"] == len(events))
        intent = p["intent"]
        require(intent["run"] == run and intent["generation"] == gen)
        require(intent["durable_before_send"] is True and intent["outcome"] == "ack")
        require(type(intent["rf"]) is int and intent["rf"] == 2)
        require(identifier(intent["target"]) and identifier(intent["value"]))
        require(integer(intent["old_version"], 1) and integer(intent["ack_version"], 1)
                and intent["old_version"] != intent["ack_version"])
        send, ingress, response, ack = (p[k] for k in
                                        ("send_seq", "ingress_seq", "response_seq", "ack_seq"))
        require(all(integer(n) for n in (send, ingress, response, ack)))
        require(send <= ingress <= response <= ack <= len(events))
        require(p["snapshots_causal"] is True and p["reconciled_after_target"] is True)
        copies = p["copies"]
        require(isinstance(copies, list) and len(copies) == 2)
        require(all(identifier(c["copy"]) for c in copies)
                and copies[0]["copy"] != copies[1]["copy"])
        require(all(c["target"] == intent["target"] and c["value"] == intent["value"]
                    and type(c["version"]) is int and c["version"] == intent["ack_version"]
                    for c in copies))
        active = None
        seen = set()
        last_batch = 0
        during_batches = set()
        after_batches = set()
        during = False
        target = False
        for seq, e in enumerate(events, 1):
            require(type(e["seq"]) is int and e["seq"] == seq
                    and e["run"] == run and e["generation"] == gen)
            require(identifier(e["attempt"]) and identifier(e["target"])
                    and integer(e["version"], 1) and integer(e["batch"], 1))
            if e["kind"] == "enter":
                require(active is None and e["attempt"] not in seen and e["batch"] >= last_batch)
                last_batch = e["batch"]
                seen.add(e["attempt"])
                active = e
            elif e["kind"] == "return":
                require(active is not None)
                require(all(e[k] == active[k] for k in ("attempt", "target", "version", "batch")))
                if ingress < active["seq"] and seq <= response:
                    during = True
                    during_batches.add(e["batch"])
                if active["seq"] > ack:
                    after_batches.add(e["batch"])
                    if e["target"] == intent["target"] and e["version"] == intent["old_version"]:
                        target = True
                active = None
            else:
                raise ValueError("unknown event")
        require(active is None)
        return {"same_batch": "observed" if during_batches.intersection(after_batches) else "inconclusive",
                "target": "observed" if during and target else "inconclusive"}
    except (KeyError, TypeError, ValueError, IndexError):
        return no


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as source:
        print(json.dumps(classify(json.load(source)), sort_keys=True))
