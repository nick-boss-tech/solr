#!/usr/bin/env python3
"""Own gate runner (phone-agent): claim already posted; run exact gate commands
serialized under queue flock, full log per leg, fresh XML per leg, heartbeats.
Deviation: ./gradlew -> ~/workspace/tools/solr-gradle.sh (vendored JDK21/Gradle,
IPv4 stack, proxy relay); gitignored gradle.properties copied into checkout.
Usage: run-gate-generic.py <job> [stop-after-leg]
"""
import subprocess, os, shutil, json, datetime, sys, fcntl, glob, time
import xml.etree.ElementTree as ET
sys.path.insert(0, '/home/hatch/workspace/tools')
import board

job = sys.argv[1]
stop_after = int(sys.argv[2]) if len(sys.argv) > 2 else 999
a = board.fetch_record('assignment', job)
g = board.fetch_record('gate', job)
assert a and g, 'assignment/gate missing'
head = g['source']['head']; branch = g['source']['branch']; base = g['base']
orig = g['commands']
wt = f'/home/hatch/workspace/tools/{job}-checkout'
wtbase = f'/home/hatch/workspace/tools/{job}-base-checkout'
basehead = '0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a'
chrome = '/home/hatch/workspace/tools/agent-browser/chrome-linux64/chrome'
ev = f'/home/hatch/workspace/tools/gate-{job}/evidence'
os.makedirs(ev, exist_ok=True)
lock = open('/home/hatch/workspace/tools/.solr-test-queue.lock', 'w')
try:
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
except BlockingIOError:
    print('LOCK HELD', flush=True); sys.exit(2)

def sh(cmd, cwd='/home/hatch/workspace/solr', check=False):
    r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True)
    print(' '.join(cmd), r.returncode, (r.stdout + r.stderr).strip()[-400:], flush=True)
    if check and r.returncode:
        raise SystemExit(f'setup failed: {cmd}')
    return r

def now():
    return datetime.datetime.now(datetime.timezone.utc)

if not os.path.exists(wt):
    sh(['git', 'fetch', 'fork', head], check=True)
    sh(['git', 'worktree', 'add', '--detach', wt, head], check=True)
    shutil.copy('/home/hatch/workspace/solr/gradle.properties', wt)
if not os.path.exists(wtbase):
    sh(['git', 'fetch', 'fork', basehead, head], check=True)
    sh(['git', 'worktree', 'add', '--detach', wtbase, basehead], check=True)
    shutil.copy('/home/hatch/workspace/solr/gradle.properties', wtbase)
cmds = []
for c in orig:
    e = c.replace('./gradlew', '~/workspace/tools/solr-gradle.sh')
    if 'tests.selenium=true' in e:
        e += f' -Dtests.selenium.chrome.binary={chrome}'
    cmds.append(e)
java = subprocess.run(['/home/hatch/workspace/tools/jdk21/jdk-21.0.12.1+1/bin/java', '-version'],
                      capture_output=True, text=True)
pre = {'job': job, 'assignment': a, 'gate': g,
       'head_before': sh(['git', 'rev-parse', 'HEAD'], cwd=wt).stdout.strip(),
       'base': base, 'branch': branch,
       'status_porcelain': sh(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=wt).stdout,
       'fork_ref': sh(['git', 'ls-remote', 'fork', f'refs/heads/{branch}']).stdout.strip(),
       'java_version': (java.stdout + java.stderr).strip(),
       'os': sh(['uname', '-a']).stdout.strip(),
       'disk': sh(['df', '-h', '/home/hatch']).stdout.strip(),
       'base_checkout_head': sh(['git', 'rev-parse', 'HEAD'], cwd=wtbase).stdout.strip(),
       'base_status_porcelain': sh(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=wtbase).stdout,
       'chrome_version': subprocess.run([chrome, '--version'], capture_output=True, text=True).stdout.strip(),
       'node_version': subprocess.run(['node', '--version'], capture_output=True, text=True).stdout.strip(),
       'environment': 'Linux VM, vendored JDK 21.0.12.1+1 and Gradle 9.7.0 via ~/workspace/tools/solr-gradle.sh (deviation: replaces ./gradlew, exact args otherwise plus -Dtests.selenium.chrome.binary=/home/hatch/workspace/tools/agent-browser/chrome-linux64/chrome on selenium legs because app Chromium cannot serve Admin UI Selenium; sets JAVA_HOME, IPv4 stack, proxy relay 127.0.0.1:3129); gitignored gradle.properties copied into disposable detached worktree checkouts; legs1-5 head checkout, legs6-11 separate base checkout at 0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a per gate environment; queue flock held; own runner run-admin-ui-coverage.py; full log per leg; fresh XML and screenshots copied per leg; transplanted file hashes recorded; all legs run regardless of earlier failure except setup failure stops before leg1',
       'commands': orig, 'executed': cmds,
       'started_utc': now().strftime('%Y-%m-%dT%H:%M:%SZ')}
shutil.copy(os.path.abspath(__file__), os.path.join(ev, 'runner.py'))
json.dump(pre, open(os.path.join(ev, 'preflight.json'), 'w'), indent=2)
if pre['head_before'] != head or pre['status_porcelain'].strip() or pre['base_checkout_head'] != basehead or pre['base_status_porcelain'].strip():
    print('PREFLIGHT MISMATCH', pre['head_before'], repr(pre['status_porcelain']), pre['base_checkout_head'], repr(pre['base_status_porcelain']), flush=True)
    sys.exit(3)
if not pre['fork_ref'].startswith(head):
    print('FORK REF MOVED', pre['fork_ref'], flush=True); sys.exit(4)

def heartbeat(leg):
    n = now()
    rec = {"id": job, "type": "heartbeat", "created_utc": n.strftime('%Y-%m-%dT%H:%M:%SZ'),
           "author_host": "phone-agent", "job": job,
           "lease_expires_utc": (n + datetime.timedelta(hours=4)).strftime('%Y-%m-%dT%H:%M:%SZ'),
           "leg": f"leg{leg}", "note": f"starting leg{leg}"}
    p = f'/home/hatch/workspace/tools/heartbeat-{job}.json'
    json.dump(rec, open(p, 'w'), indent=2)
    r = subprocess.run(['python3', '/home/hatch/workspace/tools/board.py', 'post', p],
                       capture_output=True, text=True)
    print('heartbeat', leg, r.returncode, r.stdout.strip(), r.stderr.strip()[-200:], flush=True)

def xml_counts(d, since, cwd):
    out = []
    for pat in ('solr/*/build/test-results/**/TEST-*.xml',):
        for x in sorted(glob.glob(os.path.join(cwd, pat), recursive=True)):
            if os.path.getmtime(x) < since - 2:
                continue
            shutil.copy(x, os.path.join(d, os.path.basename(x)))
            try:
                root = ET.parse(x).getroot()
                cases = [{'name': c.get('name'), 'classname': c.get('classname'),
                          'skipped': c.find('skipped') is not None,
                          'failure': c.find('failure') is not None,
                          'error': c.find('error') is not None}
                         for c in root.iter('testcase')]
                out.append({'file': os.path.basename(x), 'tests': int(root.get('tests', 0)),
                            'failures': int(root.get('failures', 0)),
                            'errors': int(root.get('errors', 0)),
                            'skipped': int(root.get('skipped', 0)), 'cases': cases})
            except Exception as e:
                out.append({'file': os.path.basename(x), 'parse_error': str(e)})
    return out

summary = []
if os.path.exists(os.path.join(ev, 'summary.json')):
    summary = json.load(open(os.path.join(ev, 'summary.json')))
done = {s['leg'] for s in summary}
for i, (cmd, oc) in enumerate(zip(cmds, orig), 1):
    if i in done or i > stop_after:
        continue
    heartbeat(i)
    cwd = wt if i <= 5 else wtbase
    d = os.path.join(ev, f'leg{i}'); os.makedirs(d, exist_ok=True)
    start = now(); t0 = time.time()
    with open(os.path.join(d, 'console.log'), 'wb') as log:
        log.write(f"$ {cmd}\n# original: {oc}\n# cwd={cwd}\n# started_utc={start.strftime('%Y-%m-%dT%H:%M:%SZ')}\n".encode())
        log.flush()
        r = subprocess.run(['bash', '-c', cmd], cwd=cwd, stdout=log, stderr=subprocess.STDOUT)
    counts = xml_counts(d, t0, cwd)
    import hashlib
    shots = []
    for x in sorted(glob.glob(os.path.join(cwd, 'solr/webapp/build/**/*.png'), recursive=True)):
        if os.path.getmtime(x) >= t0 - 2:
            dst = os.path.join(d, os.path.basename(x)); shutil.copy(x, dst); shots.append(os.path.basename(x))
    hashes = {}
    for rel in ('solr/webapp/src/test/org/apache/solr/webapp/AdminUiNodePickerTest.java',
                'solr/webapp/src/test/org/apache/solr/webapp/AdminUiCollectionsScreenTest.java'):
        p = os.path.join(cwd, rel)
        if os.path.exists(p):
            hashes[rel] = hashlib.sha256(open(p, 'rb').read()).hexdigest()
    summary.append({'leg': i, 'command': oc, 'executed': cmd, 'cwd': cwd, 'exit': r.returncode,
                    'started_utc': start.strftime('%Y-%m-%dT%H:%M:%SZ'),
                    'ended_utc': now().strftime('%Y-%m-%dT%H:%M:%SZ'), 'xml': counts,
                    'screenshots': shots, 'test_file_sha256': hashes})
    summary.sort(key=lambda s: s['leg'])
    json.dump(summary, open(os.path.join(ev, 'summary.json'), 'w'), indent=2)
    print(i, r.returncode, [(c['file'], c.get('tests'), c.get('failures'), c.get('errors'), c.get('skipped')) for c in counts], flush=True)

post = {'head_after': sh(['git', 'rev-parse', 'HEAD'], cwd=wt).stdout.strip(),
        'status_porcelain': sh(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=wt).stdout,
        'base_head_after': sh(['git', 'rev-parse', 'HEAD'], cwd=wtbase).stdout.strip(),
        'base_status_porcelain': sh(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=wtbase).stdout,
        'fork_ref_after': sh(['git', 'ls-remote', 'fork', f'refs/heads/{branch}']).stdout.strip(),
        'ended_utc': now().strftime('%Y-%m-%dT%H:%M:%SZ')}
json.dump(post, open(os.path.join(ev, 'postflight.json'), 'w'), indent=2)
print('LEGS_DONE', [(s['leg'], s['exit']) for s in summary], post, flush=True)
