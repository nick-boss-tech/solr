#!/usr/bin/env python3
"""Compare in-process chunk events with real Log4j-rendered test output."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument('leg', choices=('passing', 'failing', 'unit'))
parser.add_argument('directory', type=Path)
args = parser.parse_args()
root = args.directory.resolve(strict=True)
name = 'ExecutorUtilTest' if args.leg == 'unit' else 'ExecutorUtilRetentionProbeTest'
xml_path = root / 'results' / 'test' / ('TEST-org.apache.solr.common.util.' + name + '.xml')
suite = ET.parse(xml_path).getroot()
cases = suite.findall('testcase')

if args.leg == 'unit':
    names = [case.get('name') for case in cases]
    required = {'testThreadDumpChunksRoundTrip', 'testExecutorUtilAwaitsTerminationWhenTaskIgnoresInterupt'}
    if not required.issubset(names) or any(case.find('failure') is not None or case.find('error') is not None or case.find('skipped') is not None for case in cases):
        raise SystemExit('Missing unit control or unexpected failure/skip')
    print(json.dumps({'leg': args.leg, 'test_count': len(cases), 'required_cases': sorted(required)}, indent=2))
    raise SystemExit(0)

expected = 'testPassingSuite' if args.leg == 'passing' else 'testFailingSuite'
if not cases or any(case.get('name') != expected for case in cases):
    raise SystemExit('Expected only matching test cases')
if args.leg == 'passing' and len(cases) != 1:
    raise SystemExit('Passing case was unexpectedly retried')
if args.leg == 'failing' and len(cases) > 4:
    raise SystemExit('More than the configured three retries')
for case in cases:
    failures = case.findall('failure')
    if args.leg == 'passing' and failures:
        raise SystemExit('Passing case failed')
    if args.leg == 'failing' and (len(failures) != 1 or
            'Intentional failure after recording the diagnostic warning' not in
            ((failures[0].get('message') or '') + ''.join(failures[0].itertext()))):
        raise SystemExit('Failure was not the expected assertion')
    if case.find('skipped') is not None or case.find('error') is not None:
        raise SystemExit('Test was skipped or errored')

encoded = (root / 'retention-reference.txt').read_text(encoding='ascii').splitlines()
events = [base64.b64decode(line, validate=True).decode('utf-8') for line in encoded]
if len(events) < 3 or 'Pool did not terminate; interrupting its tasks.' not in events[0]:
    raise SystemExit('Missing warning header or chunk events')
pattern = re.compile(r'^THREAD DUMP: id=([0-9a-z]+-\d+) part=(\d+)/(\d+)\n', re.DOTALL)
parts = []
dump_id = None
for number, event in enumerate(events[1:], 1):
    match = pattern.match(event)
    if not match or int(match.group(2)) != number or int(match.group(3)) != len(events) - 1:
        raise SystemExit('Missing or out-of-order chunk metadata')
    if dump_id is None:
        dump_id = match.group(1)
    if dump_id != match.group(1):
        raise SystemExit('Chunks have mixed dump identifiers')
    part = event[match.end():]
    if len(part.encode('utf-16-le')) // 2 > 2048:
        raise SystemExit('Chunk exceeds configured bound')
    parts.append(part)
snapshot = ''.join(parts)
worker_offset = snapshot.find('retention-probe-worker')
worker_block = snapshot[worker_offset:].split('\n\n', 1)[0] if worker_offset >= 0 else ''
long_thread = 'retention-probe-long-' + 'x' * 4099 + '-END'
if len(snapshot) <= 10240 or worker_offset <= 10240 or long_thread not in snapshot or 'java.util.concurrent.CountDownLatch.await' not in worker_block:
    raise SystemExit('Reference does not contain a late blocked worker in an oversized dump')

def without_listener_prefixes(text):
    return re.sub(r'(?m)^[ \t]*[12]> ?', '', text)

def measure(text, listener_prefixes=False):
    if listener_prefixes:
        text = without_listener_prefixes(text)
    starts = [m.start() for m in re.finditer(re.escape(events[0]), text)]
    counts = []
    for i, start in enumerate(starts):
        segment = text[start:starts[i + 1] if i + 1 < len(starts) else len(text)]
        cursor = 0
        matched = 0
        for event in events:
            index = segment.find(event, cursor)
            if index < 0:
                break
            matched += 1
            cursor = index + len(event)
        counts.append(matched)
    return {'candidate_bundles': len(starts), 'events_matched_per_bundle': counts,
            'all_reference_events_in_one_bundle': len(events) in counts,
            'worker_present': 'retention-probe-worker' in text}

xml_text = ''.join(suite.itertext())
log_text = (root / 'gradle.log').read_text(encoding='utf-8', errors='replace')
output_files = sorted((root / 'results' / 'test' / 'outputs').glob('OUTPUT-*.txt'))
saved_output = '\n'.join(p.read_text(encoding='utf-8', errors='replace') for p in output_files)
report = {'leg': args.leg, 'case': expected, 'attempts': len(cases), 'events': len(events),
          'parts': len(parts), 'snapshot_bytes': len(snapshot.encode('utf-8')),
          'snapshot_sha256': hashlib.sha256(snapshot.encode('utf-8')).hexdigest(),
          'worker_offset': worker_offset, 'long_thread_preserved': long_thread in snapshot,
          'xml': measure(xml_text),
          'gradle_log': measure(log_text, True), 'listener_output': measure(saved_output, True),
          'listener_output_files': len(output_files)}
print(json.dumps(report, indent=2))
if not report['xml']['all_reference_events_in_one_bundle']:
    raise SystemExit('XML did not preserve all in-process events')
if args.leg == 'failing' and not all(report[key]['all_reference_events_in_one_bundle'] for key in ('gradle_log', 'listener_output')):
    raise SystemExit('Failing-suite output did not preserve all in-process events')
