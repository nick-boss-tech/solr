"""Per-shard fluid model for a pinned upgrade journal. No Solr calls or input data."""
import argparse
import csv
from fractions import Fraction as F
import sys

GIB = 2**30


def positive(raw):
    try:
        n = F(raw)
    except (ValueError, ZeroDivisionError):
        raise argparse.ArgumentTypeError("expected a finite number") from None
    if n <= 0:
        raise argparse.ArgumentTypeError("must be positive")
    return n


def display(n):
    return "unbounded" if n is None else f"{float(n):.3f}"


def limits(replay, pause, size, space, window):
    """Maximum rates at equality, excluding admission and per-key bottlenecks."""
    records = space / size
    return (replay * records / (replay * pause + records),
            max(F(0), replay * (1 - pause / window)))


def model(rate, replay, pause, size, space, window, admission):
    """Net replay is applied work minus accepted arrivals. Pin all records to cutover."""
    if rate > admission:
        return None  # Would require queuing or declining part of the offered traffic.
    backlog = rate * pause
    catchup = None if rate >= replay else backlog / (replay - rate)
    frozen = None if catchup is None else pause + catchup
    peak = None if frozen is None else frozen * rate * size
    fill = space / (rate * size)
    violations = []
    if catchup is None:
        violations.append("no-drain")
    if peak is None or peak > space:
        violations.append("space")
    if frozen is None or frozen > window:
        violations.append("age")
    if peak == space or frozen == window or rate == admission:
        violations.append("at-limit")
    return backlog, catchup, frozen, peak, fill, "+".join(violations) or "inside"


def check():
    # 600 s with no replay, 1000/s effective replay, 4 KiB records, 8 GiB per copy.
    args = tuple(map(F, (1000, 600, 4096, 8 * GIB, 1800, 1500)))
    assert model(F(500), *args)[:4] == (300000, 600, 1200, 2457600000)
    assert model(F(750), *args)[5] == "age"
    assert model(F(800), *args)[5] == "space+age"
    assert model(F(1000), *args)[5] == "no-drain+space+age"
    assert model(F(1100), *args)[1] is None
    assert model(F(1501), *args) is None
    disk, age = limits(*args[:-1])
    assert age == F(2000, 3)
    assert model(disk, *args)[3] == args[3]
    assert model(age, *args)[2] == args[4]
    assert limits(*args[:4], F(300))[1] == 0
    # Independent one-second recurrence. Completion occurs within the last tick.
    for lam in [1, 5, 250, 499, 500, 600, 750, 800, 999, 1000, 1200]:
        q = 600 * lam
        t = 0
        while q and t < 601000:
            q = max(0, q + lam - 1000)
            t += 1
            if lam >= 1000:
                break
        expected = model(F(lam), *args)[1]
        assert (expected is None and q > 0) or (q == 0 and t - 1 < expected <= t)
    print("PASS: algebra, limits, overload and 11 discrete queue traces")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--rates", type=positive, nargs="+", default=list(map(F, (
        5, 100, 250, 500, 650, 667, 750, 777, 778, 800, 900, 1000, 1100, 1600))),
        help="offered operations/s per shard")
    for name, default, meaning in [
        ("replay", 1000, "total effective replay operations/s during intake"),
        ("pause", 600, "seconds without replay, including stalls"),
        ("size", 4096, "encoded journal bytes per accepted operation per copy"),
        ("gib", 8, "available journal GiB per copy after reserves"),
        ("window", 1800, "seconds available for pause and catch-up combined"),
        ("admission", 1500, "sustainable durable accepts/s under the desired latency limit"),
    ]:
        p.add_argument("--" + name, type=positive, default=F(default),
                       help=f"{meaning} (default {default})")
    p.add_argument("--check", action="store_true")
    a = p.parse_args()
    if a.check:
        if not __debug__:
            p.error("checks require assertions enabled")
        check()
        return
    args = a.replay, a.pause, a.size, a.gib * GIB, a.window
    disk, age = limits(*args)
    print(f"Equality limits (ops/s): space {display(disk)}, age {display(age)}, "
          f"admission {display(a.admission)}. Keep headroom.", file=sys.stderr)
    out = csv.writer(sys.stdout, lineterminator="\n")
    out.writerow(("offered_ops_s", "queued_at_resume", "drain_s", "pause_plus_drain_s",
                  "required_gib_each", "fill_s_if_retained", "constraints"))
    for rate in a.rates:
        result = model(rate, *args, a.admission)
        if result is None:
            out.writerow((display(rate), "", "", "", "", "", "admission-exceeded"))
        else:
            q, d, frozen, peak, fill, status = result
            out.writerow([display(n) for n in (rate, q, d, frozen,
                                                None if peak is None else peak / GIB, fill)]
                         + [status])


if __name__ == "__main__":
    main()
