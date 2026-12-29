#!/usr/bin/env python3
"""Summarize one preserved run; failures or a suspected stall stop the sequence."""
import json
import os
from pathlib import Path
import re
import sys
import xml.sax

leg = Path(sys.argv[1]).resolve(strict=True)
reports = list((leg / 'results').rglob('TEST-org.apache.solr.cloud.CloudClientWorkloadTest.xml'))
class Handler(xml.sax.ContentHandler):
    def __init__(self):
        self.suites = []
        self.cases = []
    def startElement(self, name, attrs):
        if name == 'testsuite':
            self.suites.append({k: attrs.get(k) for k in ('name', 'tests', 'failures', 'errors', 'skipped', 'time')})
        elif name == 'testcase':
            self.cases.append({k: attrs.get(k) for k in ('name', 'classname', 'time')})

info = {'xml_count': len(reports)}
if len(reports) == 1:
    handler = Handler()
    xml.sax.parse(str(reports[0]), handler)
    info['suites'], info['cases'] = handler.suites, handler.cases
    needles = [b'Pool did not terminate; interrupting its tasks.', b'ManagedSelector.doStop', b'CLOUD_LOAD ', b'CLOUD_RECREATED ', b'ASYNC_CONTROL_CONFIG ']
    counts = {needle: 0 for needle in needles}
    tail = b''
    overlap = max(map(len, needles)) - 1
    with reports[0].open('rb') as stream:
        while True:
            chunk = stream.read(1024 * 1024)
            if not chunk:
                break
            block = tail + chunk
            for needle in needles:
                counts[needle] += block.count(needle) - tail.count(needle)
            tail = block[-overlap:]
    info['output_counts'] = {key.decode(): value for key, value in counts.items()}
watch = (leg / 'watcher.log').read_text(encoding='utf-8')
info['successful_captures'] = sum('capture pid=' in line and ' rc=0 ' in line for line in watch.splitlines())
info['capture_problems'] = sum(('capture error' in line or 'log scan error' in line or 'multiple job-scoped' in line or 'pid reused' in line or ('capture pid=' in line and ' rc=0 ' not in line)) for line in watch.splitlines())
info['watcher_ended'] = 'watcher ended' in watch
dumps = sorted((leg / 'dumps').glob('*.txt'))
info['dump_files'] = len(dumps)
info['readable_thread_dumps'] = 0
close_waits = []
for dump in dumps:
    text = dump.read_text(encoding='utf-8', errors='replace')
    if 'java.lang.Thread.State:' in text:
        info['readable_thread_dumps'] += 1
    for block in re.split(r'(?m)^"', text):
        if block.startswith('closeThreadPool') and 'ManagedSelector.doStop' in block:
            close_waits.append(dump.name)
            break
info['close_wait_dumps'] = close_waits
async_mode = os.environ.get('DIAGNOSTIC_LOG_MODE') == 'async'
async_files = sorted((leg / 'logs').glob('solr.log*')) if async_mode else []
async_warning = 0
for path in async_files:
    needle = b'Pool did not terminate; interrupting its tasks.'
    tail = b''
    with path.open('rb') as stream:
        while True:
            chunk = stream.read(1024 * 1024)
            if not chunk:
                break
            block = tail + chunk
            async_warning += block.count(needle) - tail.count(needle)
            tail = block[-(len(needle) - 1):]
info['async_log_files'] = len(async_files)
info['async_warning_count'] = async_warning
info['possible_stall'] = bool(info.get('output_counts', {}).get('Pool did not terminate; interrupting its tasks.', 0) or async_warning or len(close_waits) >= 2)
info['workload_exit'] = int((leg / 'workload-exit.txt').read_text().strip())
suites = info.get('suites', [])
valid = len(suites) == 1 and suites[0].get('tests') == '3' and suites[0].get('failures') == '0' and suites[0].get('errors') == '0' and suites[0].get('skipped') == '0'
valid = valid and info['successful_captures'] > 0 and info['capture_problems'] == 0 and info['watcher_ended'] and info['workload_exit'] == 0
valid = valid and info['dump_files'] == info['successful_captures'] == info['readable_thread_dumps']
valid = valid and {case.get('name') for case in info.get('cases', [])} == {'testZk', 'testHttp', 'testRecreation'}
counts = info.get('output_counts', {})
valid = valid and counts.get('CLOUD_LOAD ') == 104 and counts.get('CLOUD_RECREATED ') == 2
if async_mode:
    valid = valid and counts.get('ASYNC_CONTROL_CONFIG ', 0) > 0 and bool(async_files)
info['complete'] = bool(valid)
(leg / 'summary.json').write_text(json.dumps(info, indent=2) + '\n', encoding='utf-8')
print(json.dumps(info, indent=2))
if info['possible_stall']:
    raise SystemExit(10)
if not valid:
    raise SystemExit(2)
