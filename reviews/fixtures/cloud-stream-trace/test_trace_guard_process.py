import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile
import time
import unittest

HERE = Path(__file__).resolve().parent
FAKE_MODULE = '''
import json, os, sys
from pathlib import Path
from urllib.parse import parse_qs, urlsplit
if os.environ.get("FAKE_EMERGENCY_CRASH") == "1" and len(sys.argv) > 1 and sys.argv[1] == "emergency":
    raise RuntimeError("synthetic child startup failure")
NODES = {"node": ("fake-node", "fake-core")}
def bounded_wrapper(host, path):
    p = Path(os.environ["FAKE_STATE"])
    state = json.loads(p.read_text())
    params = parse_qs(urlsplit(path).query)
    if "set" in params:
        value = params["set"][0].rsplit(":", 1)[1]
        state = {"level": "INFO", "set": False} if value == "unset" else {"level": value, "set": True}
        tmp = p.with_name(p.name + "." + str(os.getpid()))
        tmp.write_text(json.dumps(state))
        os.replace(tmp, p)
    return {"loggers": [{"name": "org.eclipse.jetty.http2.HTTP2Stream", **state}]}
'''


class ProcessTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.module = self.root / 'fake'
        self.module.mkdir()
        (self.module / 'baseline_capture.py').write_text(FAKE_MODULE)
        self.state = self.root / 'state.json'
        self.state.write_text(json.dumps({'level':'INFO', 'set':False}))
        self.log = self.root / 'mount/fake-node/export/home/solr/fixture/solr.log'
        self.log.parent.mkdir(parents=True)
        self.log.write_text('log')
        self.run = self.root / 'run'
        self.run.mkdir(mode=0o700)
        self.config = self.run / 'config.json'
        cfg = {'host':'fake-node', 'seconds':10, 'max_growth':1024,
               'log_path':str(self.log), 'audit':str(self.run/'trace-audit.jsonl'),
               'done':str(self.run/'trace-done'), 'cancel':str(self.run/'trace-cancel'),
               'ready':str(self.run/'trace-ready'), 'emergency_log':str(self.run/'trace-emergency.log')}
        self.config.write_text(json.dumps(cfg))
        self.config.chmod(0o600)
        self.env = dict(os.environ, PYTHONPATH=str(self.module), FAKE_STATE=str(self.state),
                        TRACE_ALLOWED_MAINTENANCE_HOST=socket.gethostname().split('.')[0],
                        TRACE_ALLOWED_INSTANCE='fixture', TRACE_ALLOWED_MOUNT_ROOT=str(self.root/'mount'))
    def tearDown(self): self.temp.cleanup()

    def start(self):
        return subprocess.Popen([sys.executable, str(HERE/'trace_guard.py'), 'run', str(self.config)],
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, env=self.env)

    def wait_state(self, expected, timeout=8):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            if json.loads(self.state.read_text()) == expected: return
            time.sleep(0.05)
        self.fail('synthetic logger did not reach expected state')

    def test_missing_child_readiness_does_not_enable_logger(self):
        self.env['FAKE_EMERGENCY_CRASH'] = '1'
        proc = self.start()
        proc.communicate(timeout=8)
        self.assertNotEqual(0, proc.returncode)
        self.assertEqual({'level':'INFO','set':False}, json.loads(self.state.read_text()))
        self.assertFalse((self.run/'trace-ready').exists())

    def test_killed_controller_is_restored_by_real_child(self):
        proc = self.start()
        try:
            self.wait_state({'level':'DEBUG','set':True})
            self.assertTrue((self.run/'trace-ready').is_file())
            proc.kill()
            proc.communicate(timeout=5)
            self.wait_state({'level':'INFO','set':False})
            self.assertTrue((self.run/'trace-cancel').is_file())
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.communicate(timeout=5)
            # Once verified, release the emergency child from its retry loop.
            (self.run/'trace-done').touch(exist_ok=True)
            time.sleep(1.2)


if __name__ == '__main__': unittest.main()
