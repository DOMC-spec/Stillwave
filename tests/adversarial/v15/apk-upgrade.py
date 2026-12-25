#!/usr/bin/env python3
"""1.4→1.5 binary compatibility facts. Does not install or launch Android."""
from pathlib import Path
import hashlib, os, re, subprocess, sys, zipfile

if len(sys.argv)!=3: raise SystemExit('usage: apk-upgrade.py RELEASE-1.4.apk RELEASE-1.5.apk')
prior,candidate=map(Path,sys.argv[1:]); bt=Path(os.environ['ANDROID_HOME'])/'build-tools'/'35.0.0'
def command(tool,*args): return subprocess.check_output([str(bt/tool),*map(str,args)],text=True)
def sha(raw): return hashlib.sha256(raw).hexdigest()
def facts(apk):
    cert=command('apksigner','verify','--verbose','--print-certs',apk)
    for scheme in ['v2','v3']:
        assert re.search(r'Verified using '+scheme+r' scheme .*: true',cert), (apk,scheme)
    identity = re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$',cert,re.M)
    assert len(identity)==1,identity
    command('zipalign','-c','-P','16','4',apk)
    desc=command('aapt','dump','badging',apk)
    app=re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'",desc,re.M).groups()
    assert "sdkVersion:'26'" in desc and "targetSdkVersion:'35'" in desc
    perms=re.findall(r"^uses-permission: name='([^']+)'",desc,re.M)
    with zipfile.ZipFile(apk) as z:
        assert z.testzip() is None
        assert len(z.namelist())==len(set(z.namelist())), 'duplicate archive entry'
        seen={n:sha(z.read(n)) for n in z.namelist() if n.endswith('.ogg')}
    return app,identity[0],set(perms),seen
old,cert1,perms1,media1=facts(prior);new,cert2,perms2,media2=facts(candidate)
assert old==('io.domc.stillwave.beta','5','1.4.0') and new==(old[0],'6','1.5.0'),(old,new)
assert cert1==cert2=='fcc5a2936e297256f00c4d7162c7cf540c5a213db253e4310d433a27a22bd4b8', (cert1,cert2)
assert perms1==perms2, (perms1,perms2)
assert len(media1)==16 and media1==media2, 'changed resource identifiers or recorded bytes'
print(f'PASS: {old[0]} {old[1:]} → {new[1:]}; same SHA-256 signing certificate {cert2}; both v2/v3, zipalign and CRC verified. Same permissions and 16 original Ogg paths/bytes. No physical update claimed.')
print(f'Candidate: {candidate.stat().st_size} bytes, SHA-256 {sha(candidate.read_bytes())}')
