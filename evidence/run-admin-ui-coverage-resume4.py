#!/usr/bin/env python3
"""Resume admin-ui gate after wasm truncated-download env failure.
Attempt1 legs preserved as legN-attempt1 + summary-attempt3interrupted.json.
Fresh wasm zip sha256 matched pin 65449430...; seeded into both checkouts.
Reruns legs 2,4 (head) and 7,8,9,10,11 (base transplant redo) only.
Legs 1,3,5,6 attempt1 exits 0 retained. Deviation solr-gradle.sh + chrome binary."""
import subprocess, os, shutil, json, datetime, fcntl, glob, time, hashlib
import xml.etree.ElementTree as ET
job='admin-ui-selection-test-coverage-linux-r1-20261215'
ev=f'/home/hatch/workspace/tools/gate-{job}/evidence'
wt=f'/home/hatch/workspace/tools/{job}-checkout'; wtbase=f'/home/hatch/workspace/tools/{job}-base-checkout'
chrome='/home/hatch/workspace/tools/agent-browser/chrome-linux64/chrome'
lock=open('/home/hatch/workspace/tools/.solr-test-queue.lock','w')
try: fcntl.flock(lock, fcntl.LOCK_EX|fcntl.LOCK_NB)
except BlockingIOError: print('LOCK HELD',flush=True); raise SystemExit(2)
def now(): return datetime.datetime.now(datetime.timezone.utc)
def ts(): return now().strftime('%Y-%m-%dT%H:%M:%SZ')
# preserve attempt1
if not os.path.exists(os.path.join(ev,'summary-attempt3interrupted.json')):
    shutil.copy(os.path.join(ev,'summary.json'), os.path.join(ev,'summary-attempt3interrupted.json'))
    shutil.copy(os.path.join(ev,'postflight.json'), os.path.join(ev,'postflight-attempt3interrupted.json'))
    for i in (2,):
        src=os.path.join(ev,f'leg{i}'); dst=os.path.join(ev,f'leg{i}-attempt3-interrupted')
        if os.path.isdir(src) and not os.path.exists(dst): shutil.move(src,dst)
summary=json.load(open(os.path.join(ev,'summary-attempt3interrupted.json')))
# seed wasm
fresh='/tmp/solr-ui-wasm-fresh.zip'
h=hashlib.sha256(open(fresh,'rb').read()).hexdigest()
assert h=='654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2', h
for co in (wt,wtbase):
    d=os.path.join(co,'solr/webapp/build/ui-download'); os.makedirs(d,exist_ok=True)
    shutil.copy(fresh, os.path.join(d,'solr-ui-wasm-473a55ef64a9a1605e00eb6c1c386887d4cb7dac.zip'))
resume={'started_utc':ts(),'reason':'attempt3 interrupted: gradle -Dwebdriver.chrome.driver not forwarded to forked test JVM (only tests.selenium.chrome.binary forwarded in solr/webapp/build.gradle), selenium-manager timed out, suite timeout 300000ms on AdminUiCollectionsScreenTest; leg2 attempt3 preserved interrupted, no exit recorded for that attempt. Attempt4 sets JAVA_TOOL_OPTIONS=-Dwebdriver.chrome.driver=<local ChromeDriver 154.0.8037.92> so every JVM including forked test JVM picks it up; solr-gradle.sh prepends IPv4 stack and preserves it. Rerun legs2,7,8,9,10,11. Leg4 attempt2 Antora-only failure stands, not rerun per Antora exclusion.','wasm_sha256':h}
json.dump(resume,open(os.path.join(ev,'resume4.json'),'w'),indent=2)
print('RESUME',resume,flush=True)
pre=json.load(open(os.path.join(ev,'preflight.json'))); orig=pre['commands']; cmds=[('JAVA_TOOL_OPTIONS=-Dwebdriver.chrome.driver=/home/hatch/workspace/tools/agent-browser/chromedriver-154/chromedriver-linux64/chromedriver '+c) if 'tests.selenium=true' in c else c for c in pre['executed']]
def heartbeat(leg):
    n=now(); rec={"id":job,"type":"heartbeat","created_utc":ts(),"author_host":"phone-agent","job":job,"lease_expires_utc":(n+datetime.timedelta(hours=4)).strftime('%Y-%m-%dT%H:%M:%SZ'),"leg":f"leg{leg}-rerun","note":f"starting leg{leg} rerun after wasm fresh download matched pin"}
    p=f'/home/hatch/workspace/tools/heartbeat-{job}.json'; json.dump(rec,open(p,'w'),indent=2)
    r=subprocess.run(['python3','/home/hatch/workspace/tools/board.py','post',p],capture_output=True,text=True)
    print('heartbeat',leg,r.returncode,r.stdout.strip(),r.stderr.strip()[-200:],flush=True)
def xml_counts(d,since,cwd):
    out=[]
    for x in sorted(glob.glob(os.path.join(cwd,'solr/*/build/test-results/**/TEST-*.xml'),recursive=True)):
        if os.path.getmtime(x)<since-2: continue
        shutil.copy(x,os.path.join(d,os.path.basename(x)))
        try:
            root=ET.parse(x).getroot()
            cases=[{'name':c.get('name'),'classname':c.get('classname'),'skipped':c.find('skipped') is not None,'failure':c.find('failure') is not None,'error':c.find('error') is not None} for c in root.iter('testcase')]
            out.append({'file':os.path.basename(x),'tests':int(root.get('tests',0)),'failures':int(root.get('failures',0)),'errors':int(root.get('errors',0)),'skipped':int(root.get('skipped',0)),'cases':cases})
        except Exception as e: out.append({'file':os.path.basename(x),'parse_error':str(e)})
    return out
for i in (2,7,8,9,10,11):
    heartbeat(i); cwd=wt if i<=5 else wtbase; cmd=cmds[i-1]; oc=orig[i-1]
    d=os.path.join(ev,f'leg{i}'); os.makedirs(d,exist_ok=True)
    start=ts(); t0=time.time()
    with open(os.path.join(d,'console.log'),'wb') as log:
        log.write(f"$ {cmd}\n# original: {oc}\n# cwd={cwd}\n# started_utc={start}\n# rerun attempt4 with local ChromeDriver 154.0.8037.92 via JAVA_TOOL_OPTIONS=-Dwebdriver.chrome.driver (attempt3 gradle -Dwebdriver.chrome.driver not forwarded to test JVM, suite timeout, interrupted and preserved; selenium-manager proxy auth failed attempt2) leg{i}-attempt3-interrupted\n".encode()); log.flush()
        r=subprocess.run(['bash','-c',cmd],cwd=cwd,stdout=log,stderr=subprocess.STDOUT)
    counts=xml_counts(d,t0,cwd); shots=[]
    for x in sorted(glob.glob(os.path.join(cwd,'solr/webapp/build/**/*.png'),recursive=True)):
        if os.path.getmtime(x)>=t0-2:
            dst=os.path.join(d,os.path.basename(x)); shutil.copy(x,dst); shots.append(os.path.basename(x))
    hashes={}
    for rel in ('solr/webapp/src/test/org/apache/solr/webapp/AdminUiNodePickerTest.java','solr/webapp/src/test/org/apache/solr/webapp/AdminUiCollectionsScreenTest.java'):
        p=os.path.join(cwd,rel)
        if os.path.exists(p): hashes[rel]=hashlib.sha256(open(p,'rb').read()).hexdigest()
    summary=[s for s in summary if s['leg']!=i]
    summary.append({'leg':i,'command':oc,'executed':cmd,'cwd':cwd,'exit':r.returncode,'started_utc':start,'ended_utc':ts(),'xml':counts,'screenshots':shots,'test_file_sha256':hashes,'attempt':4})
    summary.sort(key=lambda s:s['leg']); json.dump(summary,open(os.path.join(ev,'summary.json'),'w'),indent=2)
    print(i,r.returncode,[(c['file'],c.get('tests'),c.get('failures'),c.get('errors'),c.get('skipped')) for c in counts],flush=True)
def sh(cmd,cwd):
    r=subprocess.run(cmd,cwd=cwd,capture_output=True,text=True); return r.stdout.strip()
post={'head_after':sh(['git','rev-parse','HEAD'],wt),'status_porcelain':sh(['git','status','--porcelain','--untracked-files=all'],wt),'base_head_after':sh(['git','rev-parse','HEAD'],wtbase),'base_status_porcelain':sh(['git','status','--porcelain','--untracked-files=all'],wtbase),'fork_ref_after':sh(['git','ls-remote','fork','refs/heads/admin-ui-selection-test-coverage'],'/home/hatch/workspace/solr'),'ended_utc':ts(),'resume':resume}
json.dump(post,open(os.path.join(ev,'postflight.json'),'w'),indent=2)
print('LEGS_DONE',[(s['leg'],s['exit']) for s in summary],post,flush=True)
