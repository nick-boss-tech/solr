#!/usr/bin/env python3
"""Require an async positive control for this source, server config and JDK."""
import json
from pathlib import Path
import sys

path, expected_head, expected_config, expected_jdk = sys.argv[1:]
data = json.loads(Path(path).read_text(encoding='utf-8'))
if (data.get('config_control_passed') is not True or data.get('junit_tests') != 1
        or not isinstance(data.get('parts'), int) or data['parts'] < 1
        or data.get('source_head') != expected_head or data.get('config_blob') != expected_config
        or data.get('jdk_home') != expected_jdk):
    raise SystemExit('async positive control is missing, stale or mismatched')
print('matching async positive control verified')
