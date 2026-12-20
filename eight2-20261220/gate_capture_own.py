#!/usr/bin/env python3
import os,sys,json,subprocess,pathlib,shutil,glob,hashlib,time
def ev(): return pathlib.Path(os.environ["SOLRJ_EVIDENCE"])
def main():
    a=sys.argv[1:]
    if a[0]=="init":
        d=ev(); d.mkdir(parents=True,exist_ok=False)
        (d/"init.json").write_text(json.dumps({"job":a[1],"control":a[2],"candidate":a[3],"control_checkout":os.environ.get("SOLRJ_CONTROL_CHECKOUT"),"candidate_checkout":os.environ.get("SOLRJ_CANDIDATE_CHECKOUT"),"gradle":os.environ.get("SOLRJ_GRADLE"),"capture":"own implementation, phone-agent","started_utc":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime())},indent=1))
        return 0
    if a[0]=="seal":
        d=ev(); lines=[]
        for p in sorted(d.rglob("*")):
            if p.is_file() and p.name!="SHA256SUMS":
                lines.append(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(d)}")
        (d/"SHA256SUMS").write_text("\n".join(lines)+"\n")
        return 0
    label,side=a[0],a[1]; cmd=a[2:]
    checkout=os.environ["SOLRJ_CONTROL_CHECKOUT" if side=="control" else "SOLRJ_CANDIDATE_CHECKOUT"]
    d=ev()/label; d.mkdir(parents=True,exist_ok=True)
    start=time.time()
    with open(d/"console.log","w") as f:
        f.write(" ".join(cmd)+"\n"); f.flush()
        p=subprocess.run(cmd,cwd=checkout,stdout=f,stderr=subprocess.STDOUT)
    for x in glob.glob(checkout+"/solr/*/build/test-results/test/TEST-*.xml"):
        shutil.copy(x,d/pathlib.Path(x).name)
    (d/"result.json").write_text(json.dumps({"label":label,"side":side,"command":cmd,"exit":p.returncode,"seconds":round(time.time()-start,1)},indent=1))
    return p.returncode
if __name__=="__main__": sys.exit(main())
