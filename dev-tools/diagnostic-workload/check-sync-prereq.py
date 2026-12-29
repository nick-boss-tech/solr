#!/usr/bin/env python3
"""Do not start another workload if the preceding one needs investigation."""
import json
from pathlib import Path
import sys

data = json.loads(Path(sys.argv[1]).read_text(encoding='utf-8'))
if (data.get('complete') is not True or data.get('possible_stall') is not False
        or data.get('workload_exit') != 0 or data.get('capture_problems') != 0
        or not isinstance(data.get('successful_captures'), int) or data['successful_captures'] < 1):
    raise SystemExit('prior synchronous workload is incomplete or requires investigation')
print('preceding synchronous workload completed without a suspected stall')
