#!/usr/bin/env python3
"""Run the 1.5 host gate from a Git revision, never writing synthetic outputs into the checkout.
Usage: python3 tests/adversarial/v15/regression.py HEAD /tmp/stillwave-qa [jobs]
The legacy 1.3 oracle needs the project Git history. Use the history bundle if starting from a ZIP.
"""
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path
import json, os, subprocess, sys, tempfile, time

if not 3 <= len(sys.argv) <= 4: raise SystemExit(__doc__)
root=Path(__file__).resolve().parents[3]
pin=subprocess.check_output(['git','-C',root,'rev-parse','--verify',sys.argv[1]+'^{commit}'],text=True).strip()
out=Path(sys.argv[2]).resolve()/pin[:12]; out.mkdir(parents=True,exist_ok=True)
jobs=min(8,max(1,int(sys.argv[3]))) if len(sys.argv)>3 else 3
files=set(subprocess.check_output(['git','-C',root,'ls-tree','-r','--name-only',pin],text=True).splitlines())
cmd=[]
for name in sorted(files):
    p=Path(name)
    if ((p.parent==Path('tools') and p.match('test-*.sh')) or
        (p.parent==Path('tests/adversarial') and p.suffix=='.sh') or
        (p.parent==Path('tests/adversarial/v12') and p.match('*check.sh')) or
        (p.parent==Path('tests/adversarial/v15') and p.suffix=='.sh')): cmd.append(['bash',name])
for name in ['tests/ui/theme_layout_test.py','tests/adversarial/v12/resampled_peaks.py','tools/check_expansion.py','tools/check_packaged_audio.py']:cmd.append(['python3',name])
cmd.append(['python3','tools/make_recorded_envelopes.py','--check'])
for phase in ['pcm','wire','visual']:cmd.append(['bash','tests/adversarial/v13/run.sh','.',phase])
env=os.environ.copy(); env.update(OPENBLAS_NUM_THREADS='1',OMP_NUM_THREADS='1'); env.setdefault('JAVA_TOOL_OPTIONS','-Xmx150m -XX:ActiveProcessorCount=2')
def run(c):
    t=time.monotonic(); log=out/('-'.join(c[1:]).replace('/','-')+'.log')
    with tempfile.TemporaryDirectory(prefix='stillwave-suite-') as tmp,log.open('w') as f:
        f.write('SHA '+pin+'\n$ '+' '.join(c)+'\n');f.flush()
        subprocess.run(['git','clone','-q','--local','--shared','--no-checkout',root,tmp],check=True)
        subprocess.run(['git','-C',tmp,'checkout','-q','--detach',pin],check=True)
        try: rc=subprocess.run(c,cwd=tmp,stdout=f,stderr=subprocess.STDOUT,env=env,timeout=420).returncode
        except subprocess.TimeoutExpired: rc=124
    row=dict(suite=' '.join(c[1:]),rc=rc,seconds=round(time.monotonic()-t,1),log=log.name)
    print(('PASS' if not rc else 'FAIL')+' '+row['suite'],flush=True);return row
print(f'Host gate {pin}: {len(cmd)} checks; {jobs} isolated workspaces',flush=True)
with ThreadPoolExecutor(max_workers=jobs) as pool: results=[f.result() for f in as_completed([pool.submit(run,c) for c in cmd])]
(out/'summary.json').write_text(json.dumps({'pin':pin,'results':sorted(results,key=lambda r:r['suite'])},indent=2)+'\n')
sys.exit(any(row['rc']!=0 for row in results))
