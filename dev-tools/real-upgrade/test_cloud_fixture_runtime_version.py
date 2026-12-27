# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License. You may obtain a copy of the License at
#
#     https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Snapshot and source identity checks for disposable candidate nodes."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('cloud_fixture_runtime', Path(__file__).with_name('cloud-fixture.py'))
fixture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fixture)

HEAD = '0123456789abcdef0123456789abcdef01234567'


class RuntimeVersionTest(unittest.TestCase):
    def version_from_build(self, contents):
        with tempfile.TemporaryDirectory() as directory:
            (Path(directory) / 'build.gradle').write_text(contents, encoding='utf-8')
            return fixture.expected_runtime_snapshot(directory)

    def test_default_snapshots_derive_from_candidate_source(self):
        for base in ('10.2.0', '11.0.0'):
            with self.subTest(base=base):
                self.assertEqual(self.version_from_build(f"version = {{\n  String baseVersion = '{base}'\n}}\n"),
                                 base + '-SNAPSHOT')

    def test_missing_ambiguous_and_unsupported_base_versions_are_rejected(self):
        for contents in ('version = {}\n',
                         "String baseVersion = '10.2.0'\nString baseVersion = '11.0.0'\n",
                         "String baseVersion = '12.0.0'\n"):
            with self.subTest(contents=contents), self.assertRaises(RuntimeError):
                self.version_from_build(contents)

    def test_matching_10_and_11_snapshot_nodes_are_accepted(self):
        for expected in ('10.2.0-SNAPSHOT', '11.0.0-SNAPSHOT'):
            with self.subTest(expected=expected):
                version = f'{expected} {HEAD} - synthetic build'
                fixture.require_runtime_versions([version, version], expected, HEAD)

    def test_wrong_version_head_or_node_identity_is_rejected(self):
        expected = '11.0.0-SNAPSHOT'
        good = f'{expected} {HEAD} - synthetic build'
        variants = ([good, '10.2.0-SNAPSHOT ' + HEAD],
                    [f'10.2.0-SNAPSHOT {HEAD}'] * 2,
                    [f'{expected} ' + 'a' * 40] * 2,
                    [f'{expected} prefix{HEAD}suffix'] * 2,
                    [f'{expected}extra {HEAD}'] * 2,
                    [good, None],
                    [good])
        for versions in variants:
            with self.subTest(versions=versions), self.assertRaises(RuntimeError):
                fixture.require_runtime_versions(versions, expected, HEAD)
        with self.assertRaises(RuntimeError):
            fixture.require_runtime_versions([good, good], expected, HEAD[:12])


if __name__ == '__main__':
    unittest.main()
