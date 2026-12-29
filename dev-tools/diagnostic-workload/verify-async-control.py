#!/usr/bin/env python3
"""Validate fresh JUnit control and rendered server-style file output."""
import json
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET

leg = Path(sys.argv[1]).resolve(strict=True)
xml = leg / 'results/test/TEST-org.apache.solr.cloud.AsyncDiagnosticLogControlTest.xml'
suite = ET.parse(xml).getroot()
cases = suite.findall('testcase')
if (len(cases) != 1 or cases[0].get('name') != 'testServerStyleAsyncDump'
        or any(cases[0].find(name) is not None for name in ('failure', 'error', 'skipped'))
        or 'ASYNC_CONTROL_CONFIG ' not in ''.join(suite.itertext())):
    raise SystemExit('async control was missing, skipped, failed, or did not identify its logger')
script = Path(__file__).with_name('assess-async-control.py')
result = subprocess.run([sys.executable, '-B', str(script), str(leg / 'logs/solr.log')],
                        check=True, capture_output=True, text=True)
payload = json.loads(result.stdout)
payload.update({'junit_tests': 1, 'config_control_passed': True,
                'source_head': (leg / 'source-head.txt').read_text().strip(),
                'config_blob': (leg / 'config-blob.txt').read_text().strip(),
                'jdk_home': (leg / 'jdk-home.txt').read_text().strip()})
print(json.dumps(payload, indent=2))
