#!/usr/bin/env python3
"""Sample only the uniquely identified Gradle test worker in this diagnostic job."""
import datetime
import os
from pathlib import Path
import subprocess
import sys
import time

root = Path(sys.argv[1]).resolve(strict=True)
leg = Path(sys.argv[2]).resolve(strict=True)
if leg.parent != root / 'legs' or Path(os.environ['GRADLE_USER_HOME']).resolve() != root / 'gradle':
    raise SystemExit('unexpected job or leg path')
marker = b'GRADLE_USER_HOME=' + os.fsencode(str(root / 'gradle'))
jcmd = Path(os.environ['JAVA_HOME']) / 'bin' / 'jcmd'
dumps = leg / 'dumps'
dumps.mkdir(mode=0o700)
status = leg / 'watcher.log'

def log(msg):
    with status.open('a', encoding='utf-8') as out:
        out.write(datetime.datetime.now(datetime.timezone.utc).isoformat() + ' ' + msg + '\n')

log('watcher started; 12-second interval; ambiguous workers are not sampled')
consecutive_close_waits = 0
last_worker = None
while not (leg / 'workload.done').exists():
    async_log = leg / 'logs' / 'solr.log'
    if async_log.is_file() and not (leg / 'suspected-stall.txt').exists():
        try:
            with async_log.open('rb') as stream:
                stream.seek(0, os.SEEK_END)
                stream.seek(max(0, stream.tell() - 131072))
                if b'Pool did not terminate; interrupting its tasks.' in stream.read():
                    name = datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S.%fZ')
                    (leg / 'suspected-stall.txt').write_text(name + ' timeout warning observed\n', encoding='utf-8')
                    log('suspected stall: timeout warning observed; preserving further samples')
        except OSError as exc:
            log('log scan error=' + type(exc).__name__)
    workers = []
    for proc in Path('/proc').iterdir():
        if not proc.name.isdigit():
            continue
        try:
            if proc.stat().st_uid != os.getuid():
                continue
            if marker not in (proc / 'environ').read_bytes().split(b'\0'):
                continue
            cmd = (proc / 'cmdline').read_bytes().replace(b'\0', b' ')
            if b'GradleWorkerMain' in cmd and b'Gradle Test Executor' in cmd:
                stat = (proc / 'stat').read_text()
                workers.append((int(proc.name), stat[stat.rfind(')') + 2:].split()[19]))
        except (FileNotFoundError, ProcessLookupError, PermissionError):
            continue
    if len(workers) > 1:
        consecutive_close_waits = 0
        last_worker = None
        log('multiple job-scoped test workers; skipped capture ' + repr(workers))
    elif not workers:
        consecutive_close_waits = 0
        last_worker = None
    elif len(workers) == 1:
        pid, start = workers[0]
        name = datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S.%fZ')
        target = dumps / (name + '-pid-' + str(pid) + '.txt')
        try:
            stat = Path('/proc', str(pid), 'stat').read_text()
            if stat[stat.rfind(')') + 2:].split()[19] != start:
                log('pid reused; skipped ' + str(pid))
                continue
            with target.open('wb') as out:
                result = subprocess.run([str(jcmd), str(pid), 'Thread.print', '-l'], stdout=out,
                                        stderr=subprocess.STDOUT, timeout=8, check=False)
            log('capture pid=%s start=%s rc=%s file=%s' % (pid, start, result.returncode, target.name))
            text = target.read_text(encoding='utf-8', errors='replace') if result.returncode == 0 else ''
            close_wait = any(block.startswith('closeThreadPool') and 'ManagedSelector.doStop' in block
                             for block in text.split('\n"'))
            if close_wait:
                consecutive_close_waits = consecutive_close_waits + 1 if last_worker == (pid, start) else 1
                last_worker = (pid, start)
            else:
                consecutive_close_waits = 0
                last_worker = None
            if consecutive_close_waits >= 2 and not (leg / 'suspected-stall.txt').exists():
                (leg / 'suspected-stall.txt').write_text(name + ' repeated selector close wait\n', encoding='utf-8')
                log('suspected stall: repeated selector close wait; preserving further samples')
        except (OSError, subprocess.TimeoutExpired) as exc:
            consecutive_close_waits = 0
            last_worker = None
            log('capture error pid=%s error=%s' % (pid, type(exc).__name__))
    time.sleep(12)
log('watcher ended')
