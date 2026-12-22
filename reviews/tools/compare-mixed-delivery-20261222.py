#!/usr/bin/env python3
"""Verify and compare the two immutable mixed-update evidence archives.

Fetch the two evidence branches into a Solr Git repository first, then run:
  python compare-mixed-delivery-20261222.py --repo /path/to/solr
This reads Git objects only and does not run a Solr build or test.
"""
import argparse
import hashlib
import re
import subprocess
import xml.etree.ElementTree as ET

ARCHIVES = {
    "baseline": (
        "39a6dc1a57cbe1cad52183f1cbd3cb251a8410bb",
        "solrj-mixed-server-baseline-linux-r1-20261221",
    ),
    "candidate": (
        "7409027c4d4a9c582f8b6c5ae3dbd0fa232ab230",
        "solrj-mixed-server-candidate-linux-r1-20261221",
    ),
}


def run(repo, git):
    if not __debug__:
        raise RuntimeError("Run without -O so archive assertions are enabled")

    def read(sha, path):
        return subprocess.check_output([git, "-C", repo, "show", sha + ":" + path])

    runs = {}
    placements = []
    for name, (sha, root) in ARCHIVES.items():
        manifest = read(sha, root + "/SHA256SUMS").decode().splitlines()
        for line in manifest:
            digest, relative = line.split(maxsplit=1)
            assert hashlib.sha256(read(sha, root + "/" + relative.lstrip("*"))).hexdigest() == digest
        print(f"{name}: {len(manifest)} archived files match SHA256SUMS")
        for leg in (1, 2):
            path = f"{root}/leg{leg}/TEST-org.apache.solr.cloud.MixedUpdateDeliveryDiagnosticTest.xml"
            suite = ET.fromstring(read(sha, path))
            assert suite.get("tests") == "30"
            assert all(suite.get(key) == "0" for key in ("skipped", "failures", "errors"))
            stdout = "\n".join(node.text or "" for node in suite.iter("system-out"))
            rows = re.findall(r"MIXED_RESULT[^\r\n]*", stdout)
            assert len(rows) == 30
            result = {}
            for row in rows:
                fields = ["path", "writer", "shape", "outcome", "mapPresent", "iteratorPresent",
                          "deletePresent", "iteratorRemaining", "routeCalls"]
                values = {key: re.search(r"(?<![A-Za-z])" + key + r"=([^\s]+)", row).group(1)
                          for key in fields}
                key = tuple(values.pop(field) for field in ("path", "writer", "shape"))
                assert key not in result, key
                ids = {re.search(r"\bmapId=(\d+)", row).group(1): "map",
                       re.search(r"\biteratorId=(\d+)", row).group(1): "iterator"}
                bodies = re.findall(r"ids=\[([^\]]*)\]:delete=", row)
                values["bodyRoles"] = tuple(tuple(ids.get(i, "other:" + i) for i in b.split(", ") if i)
                                            for b in bodies)
                values["bodyDeletes"] = tuple(re.findall(r":delete=(true|false):decodedParameter=", row))
                values["bodyParameters"] = tuple(re.findall(r":parameter=([^:\]]+):complete=", row))
                values["fallback"] = "routes=[fallback]" in row
                values["emptyRoutes"] = "routes=[]" in row
                values["completeBodies"] = row.count(":complete=true")
                if key[0] == "CLOUD_ROUTE" and key[2] == "ITERATOR_DELETE":
                    # The original fixture logged the route core, not a deleteShard field.
                    # Compare the target in the route and queued URL with the iterator shard.
                    iterator_shard = re.search(r"\biteratorShard=(shard\d+)", row).group(1)
                    delete_id = re.search(r"\bdeleteId=(\d+)", row).group(1)
                    route = re.search(
                        r"routes=\[([^|]+/mixed_writer_delivery_(shard\d+)_replica_\w+/)"
                        r"\|docs=\|deletes=\[(\d+)\]\|iterator=false\]", row
                    )
                    assert route and route.group(3) == delete_id, (name, leg, key, row)
                    assert f"attempts=[{route.group(1)}update?" in row, row
                    assert values["outcome"] == "ok" and values["iteratorRemaining"] == "true"
                    assert values["iteratorPresent"] == values["deletePresent"] == "false"
                    assert values["bodyRoles"] == ((),) and values["bodyDeletes"] == ("true",)
                    placement = "same" if iterator_shard == route.group(2) else "different"
                    placements.append(placement)
                    print(f"{name} seed {leg} {key[1]}: iterator {iterator_shard}, "
                          f"delete route {route.group(2)} ({placement})")
                result[key] = values
            runs[(name, leg)] = result
            errors = len(re.findall(r"(?m)^org\.apache\.solr\.client\.solrj\.RemoteSolrException:.*Illegal to have multiple roots", stdout))
            print(f"{name} seed {leg}: 30 unique rows; {errors} multiple-root exceptions")

    assert len(placements) == 8
    print(f"Routed iterator + delete: {placements.count('same')} same shard, "
          f"{placements.count('different')} different shard, iterator omitted in all")
    reference = runs[("baseline", 1)]
    for run_name, result in runs.items():
        assert result.keys() == reference.keys(), run_name
        for key, values in result.items():
            if values != reference[key]:
                raise AssertionError((run_name, key, reference[key], values))
    for key, values in sorted(reference.items()):
        print("/".join(key), values)
    print("Compared normalized outcomes, body roles, deletes, parameters and route classification: all match")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True, help="Solr Git repository containing the archive commits")
    parser.add_argument("--git", default="git", help="Git executable")
    args = parser.parse_args()
    run(args.repo, args.git)
