"""Fail-closed checks for IPv4-only fixture host discovery."""
import errno
import importlib.util
from pathlib import Path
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


if __name__ == '__main__':
    unittest.main()
