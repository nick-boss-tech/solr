#!/usr/bin/env python3
"""Check a completed opt-in control's server-style rolling-file output."""
import json
from pathlib import Path
import re
import sys

path = Path(sys.argv[1]).resolve(strict=True)
text = path.read_text(encoding='utf-8', errors='strict')
header = re.compile(r'ASYNC CONTROL THREAD DUMP: \[dump id=([0-9a-z]+-\d+), parts=(\d+)\]')
headers = list(header.finditer(text))
if len(headers) != 1:
    raise SystemExit('expected exactly one async control header')
dump_id, total_text = headers[0].groups()
total = int(total_text)
entry = re.compile(r'(?m)^\d{4}-\d\d-\d\d \d\d:\d\d:\d\d\.\d{3} [^\n]*')
part = re.compile(r'THREAD DUMP: id=([0-9a-z]+-\d+) part=(\d+)/(\d+)\n')
records = []
entries = list(entry.finditer(text))
for index, match in enumerate(entries):
    end = entries[index + 1].start() if index + 1 < len(entries) else len(text)
    event = text[match.start():end]
    found = part.search(event)
    if found and found.group(1) == dump_id:
        payload = event[found.end():]
        if not payload.endswith('\n'):
            raise SystemExit('missing layout newline or incomplete final event')
        records.append((int(found.group(2)), int(found.group(3)), payload[:-1]))
if len(records) != total or [n for n, _, _ in records] != list(range(1, total + 1)):
    raise SystemExit('missing, duplicated or reordered async chunks')
if any(count != total or len(payload.encode('utf-16-le')) // 2 > 2048 for _, count, payload in records):
    raise SystemExit('inconsistent chunk count or payload bound')
snapshot = ''.join(payload for _, _, payload in records)
worker_offset = snapshot.find('async-probe-worker')
worker_block = snapshot[worker_offset:].split('\n\n', 1)[0] if worker_offset >= 0 else ''
if (worker_offset <= 10240 or 'java.util.concurrent.CountDownLatch.await' not in worker_block
        or 'async-probe-long-' + 'x' * 4099 + '-END' not in snapshot):
    raise SystemExit('late blocked worker or complete long thread name not retained')
print(json.dumps({'parts': total, 'snapshot_bytes': len(snapshot.encode('utf-8')),
                  'worker_offset': worker_offset, 'long_thread_preserved': True}, indent=2))
