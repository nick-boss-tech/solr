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
    require(re.fullmatch("[0-9a-f]{40}", args.producer_check_head), "invalid smoke check head")
    require(re.fullmatch("[0-9a-f]{64}", args.producer_check_archive), "invalid smoke check digest")
    expected = {
        "fixture_source": "a8bc206a7629add58349fe7308e5129c4a13a5e0",
        "source": args.producer_check_head,
        "solr10_sha256": args.producer_check_archive,
        "solr9_sha512": "a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621",
        "old_doc_count": 150000,
        "old_corpus_sha256": "5fd34185df45e75a90c3a7e1920b07eb57a68e47c6e5a71d2d301cc690244da0",
        "schema_sha256": "03fdcf9a65c5f95da7a5e2dad7cf60504566cd2a5ae8dbb68aed3bae8aa2d7fe",
        "solrconfig_sha256": "b21d1a06ae862ff6b2181e59f5bc489c378553b734034351b397bd668ad9f1d6",
        "backup_manifest_sha256": args.manifest_sha256,
    }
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


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--manifest-sha256", required=True)
    parser.add_argument("--producer-check-head", default="3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7")
    parser.add_argument("--producer-check-archive", default="d9cba2567c713ee4077f9d1eba85d9f2c54da021cd5e5f8c3ad6b809b1b396d1")
    os.umask(0o077)
    checkout = Path(__file__).resolve().parents[2]
    stage(parser.parse_args(), checkout / "solr/core/build/real-cloud-backup")
