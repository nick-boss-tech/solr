#!/usr/bin/env python3
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License. You may obtain a copy of the License at
# http://www.apache.org/licenses/LICENSE-2.0
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Validate and stage only a disposable Cloud fixture backup for the opt-in Java test."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import stat


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    with path.open("rb") as stream:
        h = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
        return h.hexdigest()


def unique(items):
    result = {}
    for key, value in items:
        require(key not in result, "duplicate metadata key")
        result[key] = value
    return result


def inventory(root):
    require(root.is_dir() and not root.is_symlink(), "expected a backup directory")
    result = {}
    for path in root.rglob("*"):
        mode = path.lstat().st_mode
        require(stat.S_ISREG(mode) or stat.S_ISDIR(mode), "only plain files and directories allowed")
        if stat.S_ISREG(mode):
            relative = path.relative_to(root)
            require(relative.parts[0] == "fixture_backup", "unexpected backup name")
            result[relative.as_posix()] = digest(path)
    require(result, "empty backup")
    return result


def stage(args, target):
    root = args.root
    require(root.is_absolute() and root.is_dir() and not root.is_symlink(), "invalid fixture root")
    require(not target.exists() and not target.is_symlink(), "staging target already exists")
    require(re.fullmatch("[0-9a-f]{64}", args.manifest_sha256), "invalid SHA-256")
    expected = {
        "solr9_sha512": "a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621",
        "solrconfig_sha256": "b21d1a06ae862ff6b2181e59f5bc489c378553b734034351b397bd668ad9f1d6",
        "backup_manifest_sha256": args.manifest_sha256,
    }
    require(not (args.preservation and args.search_impact), "choose only one historical input")
    if args.preservation or args.search_impact:
        # This producer stops after backup. The Java test owns both Solr 10 restores.
        require(args.producer_check_head == DEFAULT_CHECK_HEAD
                and args.producer_check_archive == DEFAULT_CHECK_ARCHIVE,
                "the preservation input has no external Solr 10 smoke run")
        expected.update({
            "fixture_source": ("a55cb392dc6a74dade493649bfdf49f0f8935758" if args.search_impact
                               else "bf99dd2d5583fdb53e089b14291755ff722f2c5c"),
            "old_doc_count": 4,
            "old_corpus_sha256": "0492e0c28f840c529d1e074101524e44d251492852381f6952f28c03f3d9178b",
            "schema_sha256": ("f5a5a95500148b27347c6b339e23d1f9a00781ef521506c2ee2c242c0cc2b99e" if args.search_impact
                              else "e4b8c9c9af6b5039a55dc20241ad4e21c4a3c0dbc498e9694937db7bd3964a6e"),
            "ingest_sha256": "becdb5bf9b48a8098d01fa989dce4829f6784cf3f63474703143f213485d15fa",
        })
        for path, key in (("ingest.json", "ingest_sha256"),
                          ("preservation-conf/schema.xml", "schema_sha256"),
                          ("preservation-conf/solrconfig.xml", "solrconfig_sha256")):
            require(digest(root / path) == expected[key], "unexpected " + path)
        if args.search_impact:
            expected["search_baseline_sha256"] = "25a5c61b87abc9799132bccf1a8b6a7494c8475911a886c3bbb61dbe5bd34e92"
            require(digest(root / "search-baseline.json") == expected["search_baseline_sha256"],
                    "unexpected search baseline")
        state = json.loads((root / "state.json").read_bytes(), object_pairs_hook=unique)
        require(state["processes"] == [] and "watchdog" not in state
                and not (root / "watchdog-result.json").exists(), "producer shutdown incomplete")
    else:
        require(re.fullmatch("[0-9a-f]{40}", args.producer_check_head), "invalid smoke check head")
        require(re.fullmatch("[0-9a-f]{64}", args.producer_check_archive), "invalid smoke check digest")
        expected.update({
            "fixture_source": "a8bc206a7629add58349fe7308e5129c4a13a5e0",
            "source": args.producer_check_head,
            "solr10_sha256": args.producer_check_archive,
            "old_doc_count": 150000,
            "old_corpus_sha256": "5fd34185df45e75a90c3a7e1920b07eb57a68e47c6e5a71d2d301cc690244da0",
            "schema_sha256": "03fdcf9a65c5f95da7a5e2dad7cf60504566cd2a5ae8dbb68aed3bae8aa2d7fe",
        })
    provenance = json.loads((root / "provenance.json").read_bytes(), object_pairs_hook=unique)
    for key, value in expected.items():
        require(provenance.get(key) == value, "mismatched " + key)
    raw = (root / "backup-manifest.json").read_bytes()
    require(hashlib.sha256(raw).hexdigest() == args.manifest_sha256, "manifest digest mismatch")
    manifest = json.loads(raw, object_pairs_hook=unique)
    source = root / "backup"
    require(inventory(source) == manifest, "backup differs from manifest")
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copytree(source, target, symlinks=True)
    require(inventory(target) == manifest, "copied backup differs from manifest")
    print("Verified", len(manifest), "backup files, manifest", args.manifest_sha256)


DEFAULT_CHECK_HEAD = "3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7"
DEFAULT_CHECK_ARCHIVE = "d9cba2567c713ee4077f9d1eba85d9f2c54da021cd5e5f8c3ad6b809b1b396d1"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--manifest-sha256", required=True)
    parser.add_argument("--producer-check-head", default=DEFAULT_CHECK_HEAD)
    parser.add_argument("--producer-check-archive", default=DEFAULT_CHECK_ARCHIVE)
    parser.add_argument("--preservation", action="store_true", help="stage only the four-ID copy-field input")
    parser.add_argument("--search-impact", action="store_true", help="stage the separate search-impact input")
    args = parser.parse_args()
    os.umask(0o077)
    checkout = Path(__file__).resolve().parents[2]
    destination = ("search-impact-backup" if args.search_impact else
                   "preservation-backup" if args.preservation else "real-cloud-backup")
    stage(args, checkout / "solr/core/build" / destination)
