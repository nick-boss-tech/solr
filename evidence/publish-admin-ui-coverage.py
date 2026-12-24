#!/usr/bin/env python3
import subprocess, os, shutil, json, datetime, hashlib, glob
job='admin-ui-selection-test-coverage-linux-r1-20261215'; head='0559cec9a3b368fc48ed236cbd85f8eee2716ad8'
ev=f'/home/hatch/workspace/tools/gate-{job}/evidence'
pub=f'/home/hatch/workspace/tools/publish-{job}'; branch=f'evidence-{job}'
def sh(cmd,cwd='/home/hatch/workspace/solr'):
    r=subprocess.run(cmd,cwd=cwd,capture_output=True,text=True)
    print(' '.join(cmd),r.returncode,(r.stdout+r.stderr).strip()[-300:],flush=True); return r
def ts(): return datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
# copy runner scripts into evidence
for f in ('run-admin-ui-coverage.py','run-admin-ui-coverage-resume.py','run-admin-ui-coverage-resume3.py','run-admin-ui-coverage-resume4.py','publish-admin-ui-coverage.py'):
    shutil.copy(f'/home/hatch/workspace/tools/{f}', os.path.join(ev,f))
if os.path.isdir(os.path.join(ev,'attempt1-wasm')) and not os.listdir(os.path.join(ev,'attempt1-wasm')):
    os.rmdir(os.path.join(ev,'attempt1-wasm'))
if not os.path.exists(pub):
    sh(['git','fetch','fork',head]); r=sh(['git','worktree','add','-b',branch,pub,head])
    assert r.returncode==0
dst=os.path.join(pub,'evidence')
if os.path.exists(dst): shutil.rmtree(dst)
shutil.copytree(ev,dst)
# inventory
inv=[]
for root,dirs,files in os.walk(dst):
    for fn in sorted(files):
        p=os.path.join(root,fn); rel=os.path.relpath(p,pub)
        inv.append({'path':rel,'bytes':os.path.getsize(p),'sha256':hashlib.sha256(open(p,'rb').read()).hexdigest()})
json.dump(inv,open(os.path.join(dst,'inventory.json'),'w'),indent=2)
sh(['git','add','evidence'],cwd=pub)
r=sh(['git','commit','-m',f'evidence {job}'],cwd=pub); assert r.returncode==0, r.stdout+r.stderr
r=sh(['git','push','fork',branch],cwd=pub); assert r.returncode==0
evhead=sh(['git','rev-parse','HEAD'],cwd=pub).stdout.strip()
sh(['git','ls-remote','fork',f'refs/heads/{branch}'])
print('EVIDENCE',branch,evhead,flush=True)
summary=json.load(open(os.path.join(ev,'summary.json'))); pre=json.load(open(os.path.join(ev,'preflight.json'))); post=json.load(open(os.path.join(ev,'postflight.json')))
causes={1:'clean exact head',2:'attempt4: 12 tests (AdminUiCollectionsScreenTest 7, AdminUiNodePickerTest 5), 0 failures/errors/skipped, BUILD SUCCESSFUL; attempt1 wasm truncated, attempt2 chromedriver missing, attempt3 interrupted suite timeout (preserved)',3:'tidy exit0',4:'attempt2 exit1 only :solr:solr-ref-guide:buildLocalAntoraSite Failed to download UI bundle https://nightlies.apache.org/solr/solr-reference-guide-ui-bundle/ui-bundle.zip; Antora excluded per standing direction, named deviation, no other check task failure in log; attempt1 wasm truncated',5:'clean after tidy/check attempt1',6:'clean exact base 0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a',7:'transplant AdminUiNodePickerTest.java sha256 89cfd5c19e4805385840e0075126d676da3a41cb3eff0646be37f07bd5380f88',8:'transplant AdminUiCollectionsScreenTest.java sha256 6d04f13f4bd841f72507b180d87280f97b5c05e86fdbd4ecc90a1a28ae953a6d',9:'expected negative proof: 1 test 1 failure AssertionError Timed out waiting for visible element at By.cssSelector: #plugins #navigation a[rel] (AdminUiNodePickerTest.java:135), screenshot.png archived; product timeout, not driver/fixture',10:'expected negative proof: 1 test 1 failure AssertionError Timed out waiting for text containing uimulticollectionalias at By.cssSelector: #dashboard #collection h2 (AdminUiCollectionsScreenTest.java:155), screenshot.png archived; product timeout',11:'base files restored, clean'}
legs=[]
for s in summary:
    legs.append({'leg':s['leg'],'command':s['command'],'executed':s['executed'],'cwd':s['cwd'],'exit':s['exit'],'started_utc':s['started_utc'],'ended_utc':s['ended_utc'],'attempt':s.get('attempt',1),'xml':[{'file':x['file'],'tests':x.get('tests'),'failures':x.get('failures'),'errors':x.get('errors'),'skipped':x.get('skipped')} for x in s['xml']],'screenshots':s['screenshots'],'test_file_sha256':s['test_file_sha256'],'cause':causes[s['leg']],'evidence':f"evidence/leg{s['leg']}/console.log"})
verdict='gate-partial'
notes=(f"Head before {pre['head_before']}, head after {post['head_after']}, base assignment {pre['base']}, base checkout 0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a before/after clean, branch admin-ui-selection-test-coverage fork ref before {pre['fork_ref']} after {post['fork_ref_after']}. "
f"Environment: {pre['environment']} Chrome {pre['chrome_version']}, ChromeDriver 154.0.8037.92 local, node {pre['node_version']}, java {pre['java_version']}, os {pre['os']}, disk {pre['disk']}. "
"Deviations named: ./gradlew replaced by ~/workspace/tools/solr-gradle.sh (vendored JDK21/Gradle9.7.0, IPv4, proxy relay); -Dtests.selenium.chrome.binary=/home/hatch/workspace/tools/agent-browser/chrome-linux64/chrome on selenium legs; attempt4 JAVA_TOOL_OPTIONS=-Dwebdriver.chrome.driver=/home/hatch/workspace/tools/agent-browser/chromedriver-154/chromedriver-linux64/chromedriver because selenium-manager proxy authorization failed and gradle -Dwebdriver.chrome.driver is not forwarded to forked test JVM; gitignored gradle.properties copied into disposable checkouts; fresh solr-ui-wasm.zip curl-seeded into both checkouts build/ui-download after truncated downloads (fresh 5237370 bytes sha256 654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2 matches pin); leg4 Antora buildLocalAntoraSite UI bundle download failure is the sole leg4 failure and Antora is excluded per standing direction, so verdict gate-partial not gate-green; attempts preserved legN-attempt1/attempt2/leg2-attempt3-interrupted with summary-attempt*.json and resume*.json; own runners archived in evidence. "
f"Evidence inventory {len(inv)} files before inventory.json, full paths/sizes/sha256 in evidence/inventory.json at {branch}@{evhead}. "
"Requirements check: leg2 both full Selenium classes 12/12 pass at head seed 5282DEC15; legs9/10 transplanted methods at base both product-timeout failures (fail-before established for both); transplant hashes recorded legs7/8; tidy leg3 exit0; root check -x test leg4 exit1 Antora bundle download only; screenshots legs9/10 archived, none leg2 (pass).")
excl='Exact test-branch head only; separate from source gate admin-menu-route-selection-linux-r1-20261215. No source repair, no public communication. Antora leg4 failure excluded per standing direction but verdict kept gate-partial. Selenium proof is the two named classes/methods seed 5282DEC15 only.'
receipt={'type':'receipt','id':job+'-receipt','job':job,'author_host':'phone-agent','created_utc':ts(),'head':head,'verdict':verdict,'legs':legs,'evidence_archive':f'{branch}@{evhead} evidence/','exclusions':excl,'notes':notes}
report={'type':'report','id':job,'job':job,'author_host':'phone-agent','created_utc':ts(),'verdict':verdict,
'summary':f"{verdict} at {head}: "+'; '.join(f"leg{s['leg']} exit{s['exit']} {s['started_utc']}..{s['ended_utc']} {causes[s['leg']]}" for s in summary),
'evidence':f'{branch}@{evhead} evidence/','limits':excl,'notes':notes}
release={'type':'release','id':job,'job':job,'author_host':'phone-agent','created_utc':ts(),'note':f'{verdict}; receipt and report posted; evidence {branch}@{evhead}; leg2 12/12 pass, legs9/10 base product timeouts, leg4 Antora bundle download only'}
for name,obj in (('receipt',receipt),('report',report),('release',release)):
    p=f'/home/hatch/workspace/tools/{name}-{job}.json'; json.dump(obj,open(p,'w'),indent=2)
    print(name,os.path.getsize(p),'bytes',flush=True)
    r=sh(['python3','/home/hatch/workspace/tools/board.py','post',p]); assert r.returncode==0, r.stdout+r.stderr
print('PUBLISHED',job,verdict,evhead,flush=True)
