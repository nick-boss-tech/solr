"""Fail-closed checks for IPv4-only fixture host discovery."""
import errno
import importlib.util
from pathlib import Path
import subprocess
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('cloud_fixture', Path(__file__).with_name('cloud-fixture.py'))
fixture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fixture)


class SocketInventoryTest(unittest.TestCase):
    def check(self, ipv6_error, socket_effect=None):
        def read_table(path, *args, **kwargs):
            if str(path).endswith('tcp6'):
                raise ipv6_error
            return 'header\n'

        with patch.object(fixture.subprocess, 'run', return_value=SimpleNamespace(stdout='123\n')), \
             patch.object(Path, 'iterdir', return_value=iter(())), \
             patch.object(Path, 'read_text', autospec=True, side_effect=read_table), \
             patch.object(fixture.socket, 'socket', side_effect=socket_effect) as sock:
            fixture.require_listener(123, 18083)
            return sock

    def test_missing_ipv6_allowed_when_family_unsupported(self):
        self.check(FileNotFoundError(), OSError(errno.EAFNOSUPPORT, 'unsupported'))

    def test_missing_ipv6_rejected_when_supported(self):
        with self.assertRaises(FileNotFoundError):
            self.check(FileNotFoundError())

    def test_unreadable_ipv6_and_other_socket_errors_rejected(self):
        with self.assertRaises(PermissionError):
            self.check(PermissionError())
        with self.assertRaises(OSError):
            self.check(FileNotFoundError(), OSError(errno.EMFILE, 'resource limit'))


class ClusterIdentityTest(unittest.TestCase):
    def test_empty_cluster_requires_only_exact_loopback_node(self):
        expected = {'127.0.0.1:18083_solr'}
        for nodes, collections, accepted in [
            (['127.0.0.1:18083_solr'], {}, True),
            (['127.0.0.1_18083_solr'], {}, False),
            (['127.0.0.1:18083_solr', 'other:18083_solr'], {}, False),
            (['127.0.0.1:18083_solr'], {'unexpected': {}}, False),
        ]:
            status = {'cluster': {'live_nodes': nodes, 'collections': collections}}
            with self.subTest(nodes=nodes, collections=collections), patch.object(fixture, 'request', return_value=status):
                if accepted:
                    fixture.wait_empty_cluster(18083, expected)
                else:
                    with self.assertRaises(RuntimeError):
                        fixture.wait_empty_cluster(18083, expected)


class InspectorOutputTest(unittest.TestCase):
    def test_stderr_warnings_are_logged_but_not_counted_as_rows(self):
        result = SimpleNamespace(stdout='old_0000\tsegment\t9\t9\n', stderr='warning\n', returncode=0)
        with tempfile.TemporaryDirectory() as root, patch.object(fixture.subprocess, 'run', return_value=result) as run:
            log = Path(root) / 'inspector.log'
            rows = fixture.run(['inspector'], log=log, separate_stderr=True).splitlines()
            self.assertEqual(rows, ['old_0000\tsegment\t9\t9'])
            self.assertIn('warning', log.read_text())
            self.assertEqual(run.call_args.kwargs['stderr'], subprocess.PIPE)


if __name__ == '__main__':
    unittest.main()
