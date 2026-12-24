#!/usr/bin/env python3
"""Own runner admin-menu gate: exact commands, flock, heartbeat/leg, full log, XML.
Deviations: solr-gradle.sh, chrome.binary, JAVA_TOOL_OPTIONS webdriver driver, wasm seed."""
import subprocess,os,shutil,json,datetime,fcntl,glob,time,hashlib
import xml.etree.ElementTree as ET
import sys; sys.path.insert(0,'/home/hatch/workspace/tools'); import board
job='admin-menu-route-selection-linux-r1-20261215'
a=board.fetch_record('assignment',job); g=board.fetch_record('gate',job); assert a and g
head=g['source']['head']; branch=g['source']['branch']; orig=g['commands']
wt=f'/home/hatch/workspace/tools/{job}-checkout'; ev=f'/home/hatch/workspace/tools/gate-{job}/evidence'; os.makedirs(ev,exist_ok=True)
lock=open('/home/hatch/workspace/tools/.solr-test-queue.lock','w')
try: fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
except BlockingIOError: print('LOCK HELD',flush=True); raise SystemExit(2)
def sh(cmd,cwd='/home/hatch/workspace/solr',check=False):
    r=subprocess.run(cmd,cwd=cwd,capture_output=True,text=True); print(' '.join(cmd),r.returncode,(r.stdout+r.stderr).strip()[-300:],flush=True)
    if check and r.returncode: raise SystemExit(f'setup {cmd}')
    return r
def ts(): return datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
if not os.path.exists(wt):
    sh(['git','fetch','fork',head],check=True); sh(['git','worktree','add','--detach',wt,head],check=True)
    shutil.copy('/home/hatch/workspace/solr/gradle.properties',wt)
# seed wasm fresh (pin from this checkout gradle.properties may differ; only seed if sha matches pin)
props=open(os.path.join(wt,'gradle.properties')).read()
import re
m=re.search(r'solr\.ui\.wasmSha256=([0-9a-f]+)',props); c=re.search(r'solr\.ui\.commit=([0-9a-f]+)',props)
wasm_note='not seeded'
if m and os.path.exists('/tmp/solr-ui-wasm-fresh.zip'):
    h=hashlib.sha256(open('/tmp/solr-ui-wasm-fresh.zip','rb').read()).hexdigest()
    if h==m.group(1) and c:
        d=os.path.join(wt,'solr/webapp/build/ui-download'); os.makedirs(d,exist_ok=True)
        shutil.copy('/tmp/solr-ui-wasm-fresh.zip',os.path.join(d,f'solr-ui-wasm-{c.group(1)}.zip')); wasm_note=f'seeded fresh wasm sha256 {h} matches pin commit {c.group(1)}'
print('WASM',wasm_note,flush=True)
chrome='/home/hatch/workspace/tools/agent-browser/chrome-linux64/chrome'
cmds=[]
for cmd in orig:
    e=cmd.replace('./gradlew','~/workspace/tools/solr-gradle.sh')
    if 'tests.selenium=true' in e: e=f'JAVA_TOOL_OPTIONS=-Dwebdriver.chrome.driver=/home/hatch/workspace/tools/agent-browser/chromedriver-154/chromedriver-linux64/chromedriver '+e+f' -Dtests.selenium.chrome.binary={chrome}'
    cmds.append(e)
java=subprocess.run(['/home/hatch/workspace/tools/jdk21/jdk-21.0.12.1+1/bin/java','-version'],capture_output=True,text=True)
pre={'job':job,'assignment':a,'gate':g,'head_before':sh(['git','rev-parse','HEAD'],cwd=wt).stdout.strip(),'base':g['base'],'branch':branch,'status_porcelain':sh(['git','status','--porcelain','--untracked-files=all'],cwd=wt).stdout,'fork_ref':sh(['git','ls-remote','fork',f'refs/heads/{branch}']).stdout.strip(),'java_version':(java.stdout+java.stderr).strip(),'os':sh(['uname','-a']).stdout.strip(),'disk':sh(['df','-h','/home/hatch']).stdout.strip(),'chrome_version':subprocess.run([chrome,'--version'],capture_output=True,text=True).stdout.strip(),'chromedriver_version':subprocess.run(['/home/hatch/workspace/tools/agent-browser/chromedriver-154/chromedriver-linux64/chromedriver','--version'],capture_output=True,text=True).stdout.strip(),'node_version':subprocess.run(['node','--version'],capture_output=True,text=True).stdout.strip(),'wasm':wasm_note,'environment':'Linux VM vendored JDK21/Gradle9.7.0 via solr-gradle.sh deviation; chrome.binary + JAVA_TOOL_OPTIONS webdriver.chrome.driver local ChromeDriver 154.0.8037.92 deviations (selenium-manager proxy auth fails); gradle.properties copied; queue flock; own runner; full log/XML/screenshots per leg','commands':orig,'executed':cmds,'started_utc':ts()}
shutil.copy(os.path.abspath(__file__),os.path.join(ev,'runner.py')); json.dump(pre,open(os.path.join(ev,'preflight.json'),'w'),indent=2)
assert pre['head_before']==head and not pre['status_porcelain'].strip() and pre['fork_ref'].startswith(head), pre
def heartbeat(leg):
    n=datetime.datetime.now(datetime.timezone.utc); rec={"id":job,"type":"heartbeat","created_utc":ts(),"author_host":"phone-agent","job":job,"lease_expires_utc":(n+datetime.timedelta(hours=4)).strftime('%Y-%m-%dT%H:%M:%SZ'),"leg":f"leg{leg}","note":f"starting leg{leg}"}
    p=f'/home/hatch/workspace/tools/heartbeat-{job}.json'; json.dump(rec,open(p,'w'),indent=2)
    r=subprocess.run(['python3','/home/hatch/workspace/tools/board.py','post',p],capture_output=True,text=True); print('heartbeat',leg,r.returncode,r.stdout.strip(),flush=True)
summary=[]
for i,(cmd,oc) in enumerate(zip(cmds,orig),1):
    heartbeat(i); d=os.path.join(ev,f'leg{i}'); os.makedirs(d,exist_ok=True); start=ts(); t0=time.time()
    with open(os.path.join(d,'console.log'),'wb') as log:
        log.write(f"$ {cmd}\n# original: {oc}\n# cwd={wt}\n# started_utc={start}\n".encode()); log.flush()
        r=subprocess.run(['bash','-c',cmd],cwd=wt,stdout=log,stderr=subprocess.STDOUT)
    counts=[]
    for x in sorted(glob.glob(os.path.join(wt,'solr/*/build/test-results/**/TEST-*.xml'),recursive=True)):
        if os.path.getmtime(x)<t0-2: continue
        shutil.copy(x,os.path.join(d,os.path.basename(x))); root=ET.parse(x).getroot()
        counts.append({'file':os.path.basename(x),'tests':int(root.get('tests',0)),'failures':int(root.get('failures',0)),'errors':int(root.get('errors',0)),'skipped':int(root.get('skipped',0)),'cases':[{'name':cc.get('name'),'classname':cc.get('classname')} for cc in root.iter('testcase')]})
    shots=[]
    for x in sorted(glob.glob(os.path.join(wt,'solr/webapp/build/**/*.png'),recursive=True)):
        if os.path.getmtime(x)>=t0-2: shutil.copy(x,os.path.join(d,os.path.basename(x))); shots.append(os.path.basename(x))
    summary.append({'leg':i,'command':oc,'executed':cmd,'cwd':wt,'exit':r.returncode,'started_utc':start,'ended_utc':ts(),'xml':counts,'screenshots':shots})
    json.dump(summary,open(os.path.join(ev,'summary.json'),'w'),indent=2)
    print(i,r.returncode,[(x['file'],x['tests'],x['failures'],x['errors'],x['skipped']) for x in counts],flush=True)
post={'head_after':sh(['git','rev-parse','HEAD'],cwd=wt).stdout.strip(),'status_porcelain':sh(['git','status','--porcelain','--untracked-files=all'],cwd=wt).stdout,'fork_ref_after':sh(['git','ls-remote','fork',f'refs/heads/{branch}']).stdout.strip(),'ended_utc':ts()}
json.dump(post,open(os.path.join(ev,'postflight.json'),'w'),indent=2); print('LEGS_DONE',[(s['leg'],s['exit']) for s in summary],post,flush=True)
