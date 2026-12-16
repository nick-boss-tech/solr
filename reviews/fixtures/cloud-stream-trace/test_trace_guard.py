import tempfile
import json
from pathlib import Path
import unittest
from urllib.parse import parse_qs, urlsplit
import trace_guard as guard


class FakeApi:
    def __init__(self, level='INFO', explicit=False):
        self.level, self.explicit = level, explicit
        self.raise_after_enable = False

    def __call__(self, host, path):
        params = parse_qs(urlsplit(path).query)
        if 'set' in params:
            _, level = params['set'][0].rsplit(':', 1)
            self.level, self.explicit = ('INFO', False) if level == 'unset' else (level, True)
            if level == 'DEBUG' and self.raise_after_enable:
                raise TimeoutError('simulated unknown outcome')
        return {'loggers': [{'name': guard.LOGGER, 'level': self.level, 'set': self.explicit}]}


class Clock:
    def __init__(self, file, grow=0):
        self.t = 0.0
        self.file, self.grow = file, grow
    def now(self): return self.t
    def sleep(self, seconds):
        self.t += seconds
        if self.grow:
            with self.file.open('ab') as f: f.write(b'x' * self.grow)


class GuardTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.log = Path(self.temp.name) / 'log'
        self.log.write_bytes(b'start')
        self.api = FakeApi()
        self.original = {'level':'INFO', 'set':False}
    def tearDown(self): self.temp.cleanup()

    def test_duration_restores_original_inherited_level(self):
        clock = Clock(self.log)
        result = guard.window(self.api, 'test', self.log, self.original, 1, 100,
                              clock=clock.now, sleep=clock.sleep)
        self.assertEqual('completed', result['reason'])
        self.assertEqual('restored', result['restore'])
        self.assertEqual(self.original, guard.state(self.api, 'test'))

    def test_growth_limit_stops_and_restores(self):
        clock = Clock(self.log, grow=8)
        result = guard.window(self.api, 'test', self.log, self.original, 10, 16,
                              clock=clock.now, sleep=clock.sleep)
        self.assertEqual('growth-limit', result['reason'])
        self.assertEqual(16, result['growth_bytes'])
        self.assertEqual(self.original, guard.state(self.api, 'test'))

    def test_uncertain_enable_still_restores(self):
        self.api.raise_after_enable = True
        with self.assertRaises(TimeoutError):
            guard.window(self.api, 'test', self.log, self.original, 1, 100)
        self.assertEqual(self.original, guard.state(self.api, 'test'))

    def test_explicit_level_is_restored(self):
        self.api = FakeApi('WARN', True)
        original = {'level':'WARN', 'set':True}
        clock = Clock(self.log)
        guard.window(self.api, 'test', self.log, original, 1, 100, clock=clock.now, sleep=clock.sleep)
        self.assertEqual(original, guard.state(self.api, 'test'))

    def test_external_change_is_not_overwritten(self):
        self.api = FakeApi('ERROR', True)
        with self.assertRaises(RuntimeError):
            guard.restore(self.api, 'test', self.original)
        self.assertEqual({'level':'ERROR', 'set':True}, guard.state(self.api, 'test'))

    def test_symlink_rejected_before_enabling(self):
        link = Path(self.temp.name) / 'link'
        link.symlink_to(self.log)
        with self.assertRaises(ValueError):
            guard.window(self.api, 'test', link, self.original, 1, 100)
        self.assertEqual(self.original, guard.state(self.api, 'test'))

    def test_emergency_restores_if_controller_dies(self):
        self.api = FakeApi('DEBUG', True)
        config = Path(self.temp.name) / 'config.json'
        stat = self.log.stat()
        config.write_text(json.dumps({'ready':str(Path(self.temp.name)/'ready'), 'done':str(Path(self.temp.name)/'done'), 'cancel':str(Path(self.temp.name)/'cancel'), 'audit':str(Path(self.temp.name)/'audit'),
            'host':'test', 'original':self.original, 'parent_pid':123, 'log_path':str(self.log),
            'log_dev':stat.st_dev, 'log_ino':stat.st_ino, 'log_size':stat.st_size, 'max_growth':16}))
        def dead(pid, sig): raise ProcessLookupError()
        clock = Clock(self.log)
        guard.emergency(config, api=self.api, alive=dead, clock=clock.now, sleep=clock.sleep)
        self.assertEqual(self.original, guard.state(self.api, 'test'))
        result = json.loads((Path(self.temp.name)/'audit').read_text().splitlines()[0])
        self.assertEqual('parent-or-log-unavailable', result['reason'])

    def test_emergency_restores_when_growth_exceeds_limit(self):
        self.api = FakeApi('DEBUG', True)
        config = Path(self.temp.name) / 'config.json'
        stat = self.log.stat()
        config.write_text(json.dumps({'ready':str(Path(self.temp.name)/'ready'), 'done':str(Path(self.temp.name)/'done'), 'cancel':str(Path(self.temp.name)/'cancel'), 'audit':str(Path(self.temp.name)/'audit'),
            'host':'test', 'original':self.original, 'parent_pid':123, 'log_path':str(self.log),
            'log_dev':stat.st_dev, 'log_ino':stat.st_ino, 'log_size':stat.st_size, 'max_growth':1}))
        with self.log.open('ab') as f: f.write(b'x')
        clock = Clock(self.log)
        guard.emergency(config, api=self.api, alive=lambda pid,sig:None, clock=clock.now, sleep=clock.sleep)
        self.assertEqual(self.original, guard.state(self.api, 'test'))
        result = json.loads((Path(self.temp.name)/'audit').read_text().splitlines()[0])
        self.assertEqual('log-limit-or-rotation', result['reason'])


if __name__ == '__main__': unittest.main()
