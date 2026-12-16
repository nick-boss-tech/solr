#!/usr/bin/env python3
"""Inspect only bounded synthetic fixture logs; do not print their contents."""
import json
from pathlib import Path
import re
import sys

root = Path(sys.argv[1])
identity = re.compile(r'HTTP2Stream#(\d+)@([0-9a-f]+)')
result = {}
for mode in ('progress', 'blocked'):
    path = root / f'{mode}-server-trace.log'
    if not path.is_file() or path.is_symlink() or path.stat().st_size > 4 * 1024 * 1024:
        raise SystemExit(f'{mode}: missing, unsafe or oversized trace')
    content = path.read_text(encoding='utf-8', errors='strict')
    if 'FIXTURE_ONLY_AUTH_SENTINEL_7349' in content or 'FIXTURE_ONLY_BODY_SENTINEL_7349' in content:
        raise SystemExit(f'{mode}: synthetic authorization or body leaked to trace')
    lines = content.splitlines()
    starts = [line for line in lines if '/solr/fixture/update' in line and 'Data received,' in line and 'stream recv window' in line]
    matches = {identity.search(line).groups() for line in starts if identity.search(line)}
    if len(matches) != 1:
        raise SystemExit(f'{mode}: unable to identify exactly one request stream')
    stream = next(iter(matches))
    events = sum('Data received,' in line and 'stream recv window' in line and
                 identity.search(line) is not None and identity.search(line).groups() == stream
                 for line in lines)
    if mode == 'progress' and events < 2:
        raise SystemExit('progress: insufficient same-stream received-data events')
    result[mode] = {'size_bytes': path.stat().st_size, 'matching_request_streams': len(matches),
                    'matching_data_events': events, 'sentinel_leaked': False}
print(json.dumps(result, sort_keys=True))
