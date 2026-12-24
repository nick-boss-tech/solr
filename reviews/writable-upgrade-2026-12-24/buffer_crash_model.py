"""Small deterministic crash model. Abstract durable writes, never a Solr or hardware test."""
from itertools import permutations

# One key, a frozen base, then a conditional replace, increment, delete and recreate.
# Each input represents the already validated request with its stable identity.
BASE = (40, 2)  # logical version, value
REQUESTS = (("a", "replace", 40, 10), ("b", "inc", 41, 3),
            ("c", "delete", 42, None), ("d", "create", None, 7))
EXPECTED = (BASE, (41, 10), (42, 13), (43, None), (44, 7))


def resolve(current, request):
    _, verb, precondition, amount = request
    version, value = current
    if (version if value is not None else None) != precondition:
        raise ValueError("conflict")
    result = value + amount if verb == "inc" else amount
    return version + 1, result


class Gap(Exception):
    pass


class Store:
    def __init__(self):
        self.files = [{}, {}]  # durable journal positions on each disk
        self.checkpoints = [{0: (BASE, {})}, {0: (BASE, {})}]
        self.committed = self.published = self.replied = 0
        self.owner = 1  # metadata authority survives any one data disk

    def publish(self, owner, position, expected_prefix, checkpoint=False):
        if owner != self.owner or expected_prefix != self.committed:
            return False
        copies = self.checkpoints if checkpoint else self.files
        if position not in copies[0] or copies[0][position] != copies[1].get(position):
            return False
        if checkpoint:
            if not self.published < position <= self.committed:
                return False
            self.published = position
        else:
            if position != self.committed + 1:
                return False
            self.committed = position
        return True

    def recover(self, disk):
        # Ignore durable but unpublished tails. Never infer completion from file length.
        state, receipts = self.checkpoints[disk][self.published]
        receipts = dict(receipts)
        for seq in range(self.published + 1, self.committed + 1):
            if seq not in self.files[disk]:
                raise Gap(seq)
            request, result = self.files[disk][seq]
            state = result  # no re-execution of an increment
            receipts[request[0]] = (request, seq, result)
        return state, receipts

    def lookup(self, disk, request):
        receipt = self.recover(disk)[1].get(request[0])
        if receipt and request != receipt[0]:
            raise ValueError("operation ID reused with different contents")
        return receipt

    def verify(self):
        # Crash here, discard volatile state, lose either disk. Recovery is read-only
        # until two durable data copies are available again.
        assert self.replied <= self.committed
        for disk in (0, 1):
            state, receipts = self.recover(disk)
            assert state == EXPECTED[self.committed]
            assert len(receipts) == self.committed
            for i, request in enumerate(REQUESTS, 1):
                expected = (request, i, EXPECTED[i]) if i <= self.committed else None
                assert self.lookup(disk, request) == expected
        return 2


def run(order, checkpoint_order, cut):
    s = Store()
    checks = s.verify()
    for seq, request in enumerate(REQUESTS, 1):
        old, _ = s.recover(order[0])
        record = request, resolve(old, request)
        for disk in order:
            s.files[disk][seq] = record
            checks += s.verify()
        assert not s.publish(0, seq, seq - 1)  # former writer
        assert not s.publish(1, seq, seq - 2)  # stale prefix
        assert s.publish(1, seq, seq - 1)
        checks += s.verify()  # lost reply after publication
        s.replied = seq
        checks += s.verify()
        if seq == cut:
            for disk in checkpoint_order:
                s.checkpoints[disk][seq] = s.recover(disk)
                checks += s.verify()
            assert s.publish(1, seq, seq, checkpoint=True)
            checks += s.verify()
            for disk in order:
                s.files[disk].clear()
                checks += s.verify()
    try:
        s.lookup(0, ("b", "inc", 41, 300))
    except ValueError:
        return checks
    raise AssertionError("identity mismatch went unnoticed")


def negative_controls():
    # One-copy acknowledgement loses the replacement when that disk fails.
    s = Store()
    s.files[0][1] = REQUESTS[0], EXPECTED[1]
    assert not s.publish(1, 1, 0)
    assert s.recover(1)[0] != EXPECTED[1]
    # Trimming the journal before publishing the checkpoint creates a gap.
    s.files[1][1] = s.files[0][1]
    assert s.publish(1, 1, 0)
    s.files[0].clear()
    try:
        s.recover(0)
    except Gap:
        pass
    else:
        raise AssertionError("missing position went unnoticed")
    # Model the replica version comparison on a full-document replay.
    def apply(stored, incoming):
        return stored if abs(stored[0]) >= incoming[0] else incoming
    assert apply((42, BASE[1]), EXPECTED[1]) != EXPECTED[1]
    assert apply(BASE, EXPECTED[1]) == EXPECTED[1]
    # Two evaluations against a stale base lose one increment.
    first = resolve(BASE, ("i", "inc", 40, 1))
    stale = resolve(BASE, ("j", "inc", 40, 1))
    try:
        resolve(first, ("j", "inc", 40, 1))
    except ValueError:
        pass  # the accepted view detects the stale client's precondition
    else:
        raise AssertionError("conflicting increment accepted")
    ordered = resolve(first, ("j", "inc", 41, 1))
    assert stale[1] == 3 and ordered[1] == 4


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("run with assertions enabled")
    total = sum(run(order, checkpoint_order, cut)
                for order in permutations((0, 1))
                for checkpoint_order in permutations((0, 1))
                for cut in range(len(REQUESTS) + 1))
    negative_controls()
    print(f"PASS: {total} survivor checks across 20 schedules, plus negative controls")
