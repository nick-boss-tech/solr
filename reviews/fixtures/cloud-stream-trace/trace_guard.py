#!/usr/bin/env python3
"""Temporarily enable one logger with bounded time, log growth and recovery."""
import argparse
import json
import os
from pathlib import Path
import re
import signal
import socket
import subprocess
import sys
import time
from urllib.parse import urlencode

LOGGER = 'org.eclipse.jetty.http2.HTTP2Stream'
MAX_SECONDS = 10
MAX_GROWTH = 8 * 1024 * 1024


def state(api, host):
    data = api(host, '/solr/admin/info/logging?' + urlencode({'wt': 'json', 'omitHeader': 'false'}))
    rows = [x for x in data.get('loggers', []) if x.get('name') == LOGGER]
    if len(rows) != 1 or not isinstance(rows[0].get('set'), bool):
        raise ValueError('logger state is missing or ambiguous')
    return {'level': rows[0].get('level'), 'set': rows[0]['set']}


def set_level(api, host, value):
    params = {'set': LOGGER + ':' + value, 'wt': 'json', 'omitHeader': 'false'}
    api(host, '/solr/admin/info/logging?' + urlencode(params))


def restore(api, host, original):
    current = state(api, host)
    if current == original:
        return 'already-restored'
    if current != {'level': 'DEBUG', 'set': True}:
        raise RuntimeError('logger changed by another actor; not overwriting')
    set_level(api, host, original['level'] if original['set'] else 'unset')
    if state(api, host) != original:
        raise RuntimeError('logger restoration not verified')
    return 'restored'


def window(api, host, log_path, original, seconds, max_growth, *, clock=time.monotonic, sleep=time.sleep, cancelled=lambda: False):
    before = log_path.stat()
    if log_path.is_symlink() or not log_path.is_file():
        raise ValueError('log path must be an existing regular file')
    if state(api, host) != original:
        raise RuntimeError('logger changed since preflight')
    result = {'reason': 'completed', 'growth_bytes': 0}
    try:
        if cancelled():
            raise InterruptedError('emergency guard stopped the window')
        # The request could take effect even if the response is lost. Always attempt restore.
        set_level(api, host, 'DEBUG')
        if cancelled():
            raise InterruptedError('emergency guard stopped the window')
        if state(api, host) != {'level': 'DEBUG', 'set': True}:
            raise RuntimeError('logger enable not verified')
        deadline = clock() + seconds
        while clock() < deadline:
            if cancelled():
                result['reason'] = 'emergency-stop'
                break
            cur = log_path.stat()
            if (cur.st_dev, cur.st_ino) != (before.st_dev, before.st_ino) or cur.st_size < before.st_size:
                result['reason'] = 'log-rotated-or-truncated'
                break
            result['growth_bytes'] = cur.st_size - before.st_size
            if result['growth_bytes'] >= max_growth:
                result['reason'] = 'growth-limit'
                break
            sleep(min(0.25, max(0, deadline - clock())))
    finally:
        result['restore'] = restore(api, host, original)
    return result


def append(path, event):
    with open(path, 'a', encoding='utf-8') as stream:
        stream.write(json.dumps(dict(at_utc=time.time(), **event), sort_keys=True) + '\n')
        stream.flush()
        os.fsync(stream.fileno())


def api_module():
    import baseline_capture
    return baseline_capture


def emergency(config_path, *, api=None, clock=time.monotonic, sleep=time.sleep, alive=os.kill):
    cfg = json.loads(config_path.read_text(encoding='utf-8'))
    if api is None:
        api = api_module().bounded_wrapper
    Path(cfg['ready']).touch(mode=0o600, exist_ok=False)
    # This independent child runs even if the main guard is interrupted.
    deadline = clock() + MAX_SECONDS + 30
    reason = 'deadline'
    while clock() < deadline:
        if Path(cfg['done']).exists():
            return
        try:
            alive(cfg['parent_pid'], 0)
            log = Path(cfg['log_path'])
            current = log.stat()
            if (log.is_symlink() or (current.st_dev, current.st_ino) != (cfg['log_dev'], cfg['log_ino'])
                    or current.st_size < cfg['log_size'] or current.st_size - cfg['log_size'] >= cfg['max_growth']):
                reason = 'log-limit-or-rotation'
                break
        except (OSError, ProcessLookupError):
            reason = 'parent-or-log-unavailable'
            break
        sleep(0.25)
    Path(cfg['cancel']).touch(mode=0o600, exist_ok=True)
    # Keep retrying through a possibly in-flight enable request. The main guard
    # observes cancel and writes done only after it has verified restoration.
    retry_deadline = clock() + 30
    while clock() < retry_deadline:
        if Path(cfg['done']).exists():
            return
        try:
            outcome = restore(api, cfg['host'], cfg['original'])
            append(cfg['audit'], {'event': 'emergency_restore', 'reason': reason, 'outcome': outcome})
        except Exception as exc:
            append(cfg['audit'], {'event': 'emergency_restore_failed', 'error': type(exc).__name__})
        sleep(1)


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser()
    parser.add_argument('mode', choices=['run', 'emergency'])
    parser.add_argument('config', type=Path)
    args = parser.parse_args()
    allowed_maintenance = os.environ.get('TRACE_ALLOWED_MAINTENANCE_HOST')
    if not allowed_maintenance or socket.gethostname().split('.')[0] != allowed_maintenance:
        raise SystemExit('requires validated TEST maintenance host')
    if args.config.is_symlink() or not args.config.is_file():
        raise SystemExit('config must be a regular file')
    directory = args.config.parent
    directory_stat = directory.stat()
    if directory.is_symlink() or directory_stat.st_uid != os.getuid() or directory_stat.st_mode & 0o077:
        raise SystemExit('run directory must be private and owned by the current user')
    config_stat = args.config.stat()
    if config_stat.st_uid != os.getuid() or config_stat.st_mode & 0o077:
        raise SystemExit('config must be private and owned by the current user')
    if args.mode == 'emergency':
        emergency(args.config)
        return
    cfg = json.loads(args.config.read_text(encoding='utf-8'))
    baseline = api_module()
    if cfg['host'] not in {host for host, _ in baseline.NODES.values()}:
        raise SystemExit('unexpected TEST target')
    instance = os.environ.get('TRACE_ALLOWED_INSTANCE', '')
    if not re.fullmatch(r'[A-Za-z0-9_-]+', instance):
        raise SystemExit('expected an explicitly scoped instance')
    mount_root = os.environ.get('TRACE_ALLOWED_MOUNT_ROOT', '')
    if not mount_root or not Path(mount_root).is_absolute():
        raise SystemExit('expected an explicitly scoped mount root')
    expected_log = str(Path(mount_root) / cfg['host'] / 'export/home/solr' / instance / 'solr.log')
    if cfg['log_path'] != expected_log:
        raise SystemExit('unexpected TEST log path')
    for key, name in [('audit', 'trace-audit.jsonl'), ('done', 'trace-done'), ('cancel', 'trace-cancel'), ('ready', 'trace-ready'), ('emergency_log', 'trace-emergency.log')]:
        if Path(cfg[key]) != args.config.parent / name or Path(cfg[key]).exists() or Path(cfg[key]).is_symlink():
            raise SystemExit('trace output must stay inside the private run directory')
    if not 0 < cfg['seconds'] <= MAX_SECONDS or not 0 < cfg['max_growth'] <= MAX_GROWTH:
        raise SystemExit('trace limit exceeds scope')
    api = baseline.bounded_wrapper
    original = state(api, cfg['host'])
    if original.get('level') == 'DEBUG' or original.get('level') == 'TRACE':
        raise SystemExit('logger is already verbose')
    cfg['original'] = original
    log_path = Path(cfg['log_path'])
    if log_path.is_symlink() or not log_path.is_file():
        raise SystemExit('log path must be a regular file')
    stat = log_path.stat()
    cfg.update(parent_pid=os.getpid(), log_dev=stat.st_dev, log_ino=stat.st_ino, log_size=stat.st_size)
    # Config is a newly created, task-owned private file; callers must not reuse it.
    args.config.write_text(json.dumps(cfg, sort_keys=True), encoding='utf-8')
    if Path(cfg['done']).exists():
        raise SystemExit('completion marker already exists')
    with open(cfg['emergency_log'], 'ab', buffering=0) as log:
        child = subprocess.Popen([sys.executable, str(Path(__file__).resolve()), 'emergency', str(args.config)],
                                 stdin=subprocess.DEVNULL, stdout=log, stderr=log, start_new_session=True)
    append(cfg['audit'], {'event': 'emergency_started', 'pid': child.pid})
    ready_deadline = time.monotonic() + 5
    while not Path(cfg['ready']).is_file():
        if child.poll() is not None or time.monotonic() >= ready_deadline:
            if child.poll() is None:
                child.terminate()
            raise RuntimeError('emergency process did not become ready; logging was not changed')
        time.sleep(0.1)
    if child.poll() is not None or Path(cfg['cancel']).exists():
        raise RuntimeError('emergency process is not available; logging was not changed')
    def interrupt(signum, frame):
        raise InterruptedError('guard interrupted')
    signal.signal(signal.SIGTERM, interrupt)
    signal.signal(signal.SIGINT, interrupt)
    try:
        outcome = window(api, cfg['host'], Path(cfg['log_path']), original, cfg['seconds'], cfg['max_growth'],
                         cancelled=lambda: Path(cfg['cancel']).exists() or child.poll() is not None)
        append(cfg['audit'], {'event': 'window_finished', **outcome})
        Path(cfg['done']).touch(exist_ok=False, mode=0o600)
        print(json.dumps(outcome, sort_keys=True), flush=True)
    except BaseException as exc:
        append(cfg['audit'], {'event': 'window_failed', 'error': type(exc).__name__})
        raise


if __name__ == '__main__':
    main()
