#!/usr/bin/env python3
"""Resume admin-menu gate legs 3-6 after interrupted leg3 (no exit recorded).
Preserves legs 1-2 summary and interrupted leg3 log. Deviations as preflight."""
import subprocess, os, shutil, json, datetime, fcntl, glob, time
import xml.etree.ElementTree as ET
import sys; sys.path.insert(0, '/home/hatch/workspace/tools'); import board
job = 'admin-menu-route-selection-linux-r1-20261215'
wt = f'/home/hatch/workspace/tools/{job}-checkout'
ev = f'/home/hatch/workspace/tools/gate-{job}/evidence'
pre = json.load(open(os.path.join(ev, 'preflight.json')))
orig, cmds, head = pre['commands'], pre['executed'], pre['head_before']
lock = open('/home/hatch/workspace/tools/.solr-test-queue.lock', 'w')
try:
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
except BlockingIOError:
    print('LOCK HELD', flush=True); raise SystemExit(2)
def ts(): return datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
def sh(cmd, cwd=wt):
    r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True)
    print(' '.join(cmd), r.returncode, (r.stdout + r.stderr).strip()[-300:], flush=True)
    return r
assert sh(['git', 'rev-parse', 'HEAD']).stdout.strip() == head
status = sh(['git', 'status', '--porcelain', '--untracked-files=all']).stdout
assert not status.strip(), status
summary = json.load(open(os.path.join(ev, 'summary.json')))
assert [s['leg'] for s in summary] == [1, 2], summary
# archive interrupted leg3 attempt
src = os.path.join(ev, 'leg3', 'console.log')
dst_dir = os.path.join(ev, 'leg3-attempt1-interrupted')
if os.path.exists(src) and not os.path.exists(os.path.join(dst_dir, 'console.log')):
    os.makedirs(dst_dir, exist_ok=True)
    shutil.move(src, os.path.join(dst_dir, 'console.log'))
resume = {'resumed_utc': ts(), 'from_leg': 3,
          'reason': 'leg3 attempt1 log ended 2026-12-24T15:34:42Z at selenium test start with no exit recorded and no runner process; host systemd started 2026-12-24T15:58Z (restart); legs 1-2 exit 0 preserved; leg3 rerun labeled attempt2 in summary notes',
          'head': head, 'status_porcelain_before_resume': status}
json.dump(resume, open(os.path.join(ev, 'resume.json'), 'w'), indent=2)
print('RESUME', resume, flush=True)
def heartbeat(leg):
    n = datetime.datetime.now(datetime.timezone.utc)
    rec = {"id": job, "type": "heartbeat", "created_utc": ts(), "author_host": "phone-agent",
           "job": job, "lease_expires_utc": (n + datetime.timedelta(hours=4)).strftime('%Y-%m-%dT%H:%M:%SZ'),
           "leg": f"leg{leg}", "note": f"self-heal resume starting leg{leg}"}
    p = f'/home/hatch/workspace/tools/heartbeat-{job}.json'; json.dump(rec, open(p, 'w'), indent=2)
    r = subprocess.run(['python3', '/home/hatch/workspace/tools/board.py', 'post', p], capture_output=True, text=True)
    print('heartbeat', leg, r.returncode, r.stdout.strip(), r.stderr.strip()[-200:], flush=True)
for i in range(3, 7):
    cmd, oc = cmds[i-1], orig[i-1]
    heartbeat(i); d = os.path.join(ev, f'leg{i}'); os.makedirs(d, exist_ok=True)
    start = ts(); t0 = time.time()
    with open(os.path.join(d, 'console.log'), 'wb') as log:
        log.write(f"$ {cmd}\n# original: {oc}\n# cwd={wt}\n# started_utc={start}\n# resume attempt2 for leg3, attempt1 interrupted log in leg3-attempt1-interrupted/\n".encode()); log.flush()
        r = subprocess.run(['bash', '-c', cmd], cwd=wt, stdout=log, stderr=subprocess.STDOUT)
    counts = []
    for x in sorted(glob.glob(os.path.join(wt, 'solr/*/build/test-results/**/TEST-*.xml'), recursive=True)):
        if os.path.getmtime(x) < t0 - 2: continue
        shutil.copy(x, os.path.join(d, os.path.basename(x))); root = ET.parse(x).getroot()
        counts.append({'file': os.path.basename(x), 'tests': int(root.get('tests', 0)),
                       'failures': int(root.get('failures', 0)), 'errors': int(root.get('errors', 0)),
                       'skipped': int(root.get('skipped', 0)),
                       'cases': [{'name': cc.get('name'), 'classname': cc.get('classname')} for cc in root.iter('testcase')]})
    shots = []
    for x in sorted(glob.glob(os.path.join(wt, 'solr/webapp/build/**/*.png'), recursive=True)):
        if os.path.getmtime(x) >= t0 - 2:
            shutil.copy(x, os.path.join(d, os.path.basename(x))); shots.append(os.path.basename(x))
    summary.append({'leg': i, 'command': oc, 'executed': cmd, 'cwd': wt, 'exit': r.returncode,
                    'started_utc': start, 'ended_utc': ts(), 'xml': counts, 'screenshots': shots,
                    'note': 'resume attempt2; attempt1 interrupted no exit' if i == 3 else 'resume run'})
    json.dump(summary, open(os.path.join(ev, 'summary.json'), 'w'), indent=2)
    print(i, r.returncode, [(x['file'], x['tests'], x['failures'], x['errors'], x['skipped']) for x in counts], flush=True)
post = {'head_after': sh(['git', 'rev-parse', 'HEAD']).stdout.strip(),
        'status_porcelain': sh(['git', 'status', '--porcelain', '--untracked-files=all']).stdout,
        'fork_ref_after': sh(['git', 'ls-remote', 'fork', f"refs/heads/{pre['branch']}"], cwd='/home/hatch/workspace/solr').stdout.strip(),
        'ended_utc': ts()}
json.dump(post, open(os.path.join(ev, 'postflight.json'), 'w'), indent=2)
print('LEGS_DONE', [(s['leg'], s['exit']) for s in summary], post, flush=True)
