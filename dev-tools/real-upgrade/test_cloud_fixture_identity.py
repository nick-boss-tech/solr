"""Identity verification remains fail closed through transient empty environments."""
import importlib.util
from pathlib import Path
from types import SimpleNamespace
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('cloud_fixture_identity', Path(__file__).with_name('cloud-fixture.py'))
fixture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fixture)


class IdentityTest(unittest.TestCase):
    def check(self, environments, ticks=None):
        reads = list(environments)
        with patch.object(Path, 'stat', return_value=SimpleNamespace(st_uid=42)), \
             patch.object(Path, 'read_bytes', side_effect=reads) as env, \
             patch.object(fixture.os, 'getuid', return_value=42), \
             patch.object(fixture.os, 'readlink', side_effect=lambda p: '/tmp/fixture/child' if str(p).endswith('/cwd') else 'net:1'), \
             patch.object(fixture.os, 'sched_getaffinity', return_value={1}), \
             patch.object(fixture, 'start_ticks', side_effect=ticks or [99] * 6) as observed_ticks, \
             patch.object(fixture.time, 'sleep') as sleep:
            result = fixture.identity(123, 99, Path('/tmp/fixture'), 'token', [1, 2], 'net:1')
            return result, env.call_count, observed_ticks.call_count, sleep.call_count

    def test_empty_environment_then_marker_rechecks_identity(self):
        self.assertEqual(self.check([b'', b'SOLR_DISPOSABLE_FIXTURE=token\0']), (True, 2, 2, 1))

    def test_persistent_empty_environment_is_rejected(self):
        self.assertEqual(self.check([b''] * 6), (False, 6, 6, 5))

    def test_nonempty_environment_without_marker_is_rejected_immediately(self):
        self.assertEqual(self.check([b'OTHER=value\0']), (False, 1, 1, 0))

    def test_changed_start_time_after_empty_read_is_rejected(self):
        self.assertEqual(self.check([b''], ticks=[99, 100]), (False, 1, 2, 1))

    def test_unreadable_environment_is_rejected(self):
        self.assertEqual(self.check([PermissionError()]), (False, 1, 1, 0))


if __name__ == '__main__':
    unittest.main()
