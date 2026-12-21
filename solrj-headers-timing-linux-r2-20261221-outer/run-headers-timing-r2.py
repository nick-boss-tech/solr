#!/usr/bin/env python3
"""Own outer capture for solrj-headers-timing-linux-r2-20261221.
9 literal commands serialized, full outer log per leg, heartbeat each leg
and every 4 min, host queue flock held whole run (non-inheritable).
Deviation: HEADERS_GRADLE=solr-gradle.sh (isolated Gradle 9.7.0+JDK21+
IPv4/proxy relay) instead of ./gradlew, per gate allowance, disclosed.
Stop rule: any test-leg failure stops further test legs; seal still runs.
"""
import fcntl, json, os, subprocess, threading
from datetime import datetime, timedelta, timezone
from pathlib import Path
JOB="solrj-headers-timing-linux-r2-20261221"
BASE=Path.home()/"workspace/tools/gate-headers-timing-r2"
CHECKOUT=BASE/"checkout"; EVIDENCE=BASE/JOB; OUTER=BASE/"outer"
COMMANDS=[
 "python3 dev-tools/jetty-headers/run.py init 2c676378149109da03e734cfba9b46255cc63263",
 "python3 dev-tools/jetty-headers/run.py 01-control",
 "python3 dev-tools/jetty-headers/run.py 02-baseline",
 "python3 dev-tools/jetty-headers/run.py 03-sham",
 "python3 dev-tools/jetty-headers/run.py 04-sample",
 "python3 dev-tools/jetty-headers/run.py 05-sample",
 "python3 dev-tools/jetty-headers/run.py 06-sham",
 "python3 dev-tools/jetty-headers/run.py 07-baseline",
 "python3 dev-tools/jetty-headers/run.py seal",
]
stop_hb=threading.Event(); current_leg=["pre-init"]
def now(): return datetime.now(timezone.utc)
def heartbeat(note):
    rec={"id":JOB,"type":"heartbeat","created_utc":now().strftime("%Y-%m-%dT%H:%M:%SZ"),
     "author_host":"phone-agent","job":JOB,
     "lease_expires_utc":(now()+timedelta(minutes=30)).strftime("%Y-%m-%dT%H:%M:%SZ"),
     "leg":current_leg[0],"note":note}
    p=BASE/"heartbeat.json"; p.write_text(json.dumps(rec,indent=2,sort_keys=True)+"\n")
    r=subprocess.run(["python3",str(Path.home()/"workspace/tools/board.py"),"post",str(p)],
                     capture_output=True,text=True,timeout=120)
    print(f"heartbeat {current_leg[0]} exit={r.returncode} {r.stdout.strip()} {r.stderr.strip()}",flush=True)
def hb_loop():
    while not stop_hb.wait(240):
        try: heartbeat("renewal during leg")
        except Exception as e: print(f"heartbeat loop error: {e}",flush=True)
def main():
    OUTER.mkdir(exist_ok=True)
    assert not EVIDENCE.exists(), f"evidence exists {EVIDENCE}"
    lock_fd=os.open(Path.home()/"workspace/tools/.solr-test-queue.lock",os.O_RDWR)
    fcntl.flock(lock_fd,fcntl.LOCK_EX|fcntl.LOCK_NB)
    print(f"host lock acquired {now().isoformat()}",flush=True)
    env=dict(os.environ); jdk=str(Path.home()/"workspace/tools/jdk21/jdk-21.0.12.1+1")
    env["JAVA_HOME"]=jdk; env["PATH"]=f"{jdk}/bin:"+env["PATH"]
    env["HEADERS_EVIDENCE"]=str(EVIDENCE)
    env["HEADERS_GRADLE"]=str(Path.home()/"workspace/tools/solr-gradle.sh")
    summary=[]; threading.Thread(target=hb_loop,daemon=True).start()
    stopped=None
    try:
        for i,cmd in enumerate(COMMANDS,1):
            leg="init" if " init " in cmd else cmd.split()[-1]
            if stopped and leg!="seal":
                summary.append({"leg":i,"label":leg,"command":cmd,"exit":None,"not_run":stopped})
                (OUTER/"summary.json").write_text(json.dumps(summary,indent=2)+"\n"); continue
            current_leg[0]=f"{i:02d}-{leg}"; heartbeat("renewal before leg")
            log_path=OUTER/f"leg{i:02d}-{leg}.log"; start=now()
            print(f"LEG {i} {cmd} start {start.isoformat()}",flush=True)
            with log_path.open("wb") as log:
                log.write(f"command: {cmd}\nstart_utc: {start.isoformat()}\ncwd: {CHECKOUT}\nJAVA_HOME={jdk}\nHEADERS_EVIDENCE={EVIDENCE}\nHEADERS_GRADLE={env['HEADERS_GRADLE']}\n".encode()); log.flush()
                r=subprocess.run(cmd.split(),cwd=CHECKOUT,env=env,stdout=log,stderr=subprocess.STDOUT)
                end=now(); log.write(f"\nexit: {r.returncode}\nend_utc: {end.isoformat()}\n".encode())
            print(f"LEG {i} exit={r.returncode} end {end.isoformat()}",flush=True)
            summary.append({"leg":i,"label":leg,"command":cmd,"exit":r.returncode,
              "start_utc":start.isoformat(),"end_utc":end.isoformat(),"outer_log":str(log_path)})
            (OUTER/"summary.json").write_text(json.dumps(summary,indent=2)+"\n")
            if r.returncode!=0 and leg!="seal":
                stopped=f"stopped after leg {i} {leg} exit {r.returncode} per gate stop-on-failure rule; seal still run"
                print(stopped,flush=True)
    finally:
        stop_hb.set(); current_leg[0]="post-run"
        try: heartbeat("gate legs finished, publishing evidence")
        except Exception as e: print(f"final heartbeat error: {e}",flush=True)
        fcntl.flock(lock_fd,fcntl.LOCK_UN); os.close(lock_fd)
    (OUTER/"summary.txt").write_text("\n".join(
      f"{JOB} leg{s['leg']} {s['label']} exit={s['exit']}" for s in summary)+"\nDONE\n")
    print(json.dumps(summary,indent=2),flush=True)
if __name__=="__main__": main()
