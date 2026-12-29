#!/usr/bin/env python3
"""Measure exactly what survived in the focused test's normal output."""
import argparse
import hashlib
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument('leg', choices=('passing', 'failing'))
parser.add_argument('directory', type=Path)
args = parser.parse_args()
root = args.directory.resolve(strict=True)
reference_path = root / 'retention-reference.txt'
xml_path = root / 'results' / 'test' / 'TEST-org.apache.solr.common.util.ExecutorUtilRetentionProbeTest.xml'
reference = reference_path.read_text(encoding='utf-8')
if 'Pool did not terminate; interrupting its tasks.' not in reference or 'THREAD DUMP:' not in reference or 'retention-probe-worker' not in reference:
    raise SystemExit('Missing expected warning or probe worker in reference')

suite = ET.parse(xml_path).getroot()
cases = suite.findall('testcase')
expected = 'testPassingSuite' if args.leg == 'passing' else 'testFailingSuite'
if len(cases) != 1 or cases[0].get('name') != expected:
    raise SystemExit('Expected exactly one matching test case')
failures = cases[0].findall('failure')
if args.leg == 'passing' and failures:
    raise SystemExit('Passing case failed')
if args.leg == 'failing' and (len(failures) != 1 or 'Intentional failure after recording the diagnostic warning' not in ''.join(failures[0].itertext())):
    raise SystemExit('Failure was not the expected assertion')
if cases[0].find('skipped') is not None or cases[0].find('error') is not None:
    raise SystemExit('Test was skipped or errored')

def measure(text):
    # Byte-for-byte text match is strongest. In-order line matching also tolerates
    # test-listener prefixes or blank-line formatting and is reported separately.
    pos = 0
    lines = [line for line in reference.splitlines() if line.strip()]
    matched = 0
    for line in lines:
        index = text.find(line, pos)
        if index < 0:
            break
        matched += 1
        pos = index + len(line)
    return {'exact_text': reference in text, 'nonblank_reference_lines': len(lines),
            'consecutive_ordered_lines_found': matched,
            'all_reference_lines_in_order': matched == len(lines),
            'warning_header': 'Pool did not terminate; interrupting its tasks.' in text,
            'probe_worker': 'retention-probe-worker' in text}

xml_text = ''.join(suite.itertext())
log_text = (root / 'gradle.log').read_text(encoding='utf-8', errors='replace')
output_files = sorted((root / 'results' / 'test' / 'outputs').glob('OUTPUT-*.txt'))
saved_output = '\n'.join(p.read_text(encoding='utf-8', errors='replace') for p in output_files)
report = {'leg': args.leg, 'case': expected, 'reference_bytes': len(reference.encode('utf-8')),
          'reference_sha256': hashlib.sha256(reference.encode('utf-8')).hexdigest(),
          'xml': measure(xml_text), 'gradle_log': measure(log_text),
          'listener_output': measure(saved_output), 'listener_output_files': len(output_files)}
print(json.dumps(report, indent=2))
