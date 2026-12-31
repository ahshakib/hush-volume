"""Local release checks for Hush Volume. Requires the same SDK and JDK as build.py."""
from pathlib import Path
import hashlib
import os
import re
import struct
import subprocess
import sys
from zipfile import ZipFile

root = Path(__file__).resolve().parents[1]
apk = Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/Hush-Volume-3.0.2.apk'
sdk = Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
tools = sdk/'build-tools'/os.environ.get('BUILD_TOOLS','36.1.0')
suffix = '.exe' if os.name=='nt' else ''
java = Path(os.environ['JAVA_HOME'])/'bin'/('java'+suffix)
aapt = tools/('aapt2'+suffix)

def check(ok, description):
    if not ok:
        raise SystemExit('Unexpected release configuration: '+description)
    print('PASS', description)

def out(*cmd):
    return subprocess.check_output([str(p) for p in cmd],encoding='utf-8')

def xml(name):
    return out(aapt,'dump','xmltree',apk,'--file',name)

cert = out(java,'-jar',tools/'lib/apksigner.jar','verify','--verbose','--print-certs',apk)
check('Number of signers: 1' in cert and all(re.search('Verified using '+v+' scheme .*: true',cert)
        for v in ['v2','v3']), 'One verified signer, APK signature schemes v2 and v3')
print(next(line for line in cert.splitlines() if 'certificate SHA-256 digest' in line))
print('APK SHA-256',hashlib.sha256(apk.read_bytes()).hexdigest())
manifest = xml('AndroidManifest.xml')
names = re.findall(r'uses-permission: name=\x27([^\x27]+)',out(aapt,'dump','permissions',apk))
expected = {'android.permission.'+p for p in ['SYSTEM_ALERT_WINDOW','MODIFY_AUDIO_SETTINGS',
    'FOREGROUND_SERVICE','FOREGROUND_SERVICE_SPECIAL_USE','RECEIVE_BOOT_COMPLETED','POST_NOTIFICATIONS']}
check(set(names)==expected and len(names)==6 and manifest.count('E: uses-permission')==6,
      'Only the six Hush 2.4 permission declarations')
check('package="app.hush.volume"' in manifest and re.search(r':versionName[^=]*="3[.]0[.]2"',manifest)
      and all(re.search(':'+field+r'\(.*?\)=false',manifest)
        for field in ['allowBackup','debuggable','usesCleartextTraffic']), 'Release identity and application flags')
components=re.split(r'E: (?:activity|activity-alias|receiver|provider|service) \(line=',manifest)[1:]
check(len(components)==4 and all(
    any('"'+name+'"' in c and re.search(r':exported\(.+?\)='+exposed,c)
        and (name!='.LockHandle' or '"android.permission.BIND_ACCESSIBILITY_SERVICE"' in c)
        for c in components)
    for name,exposed in [('.Boot','false'),('.MainActivity','true'),('.EdgeService','false'),('.LockHandle','true')]),
    'Private receiver and edge service, permission-protected lock service, launcher')
check(manifest.count(':directBootAware(')==1 and ':defaultToDeviceProtectedStorage' not in manifest
      and any('".LockHandle"' in c and re.search(r':directBootAware[(].*?[)]=true',c) for c in components),
      'Only the system-bound lock service can wait for first unlock, default credential storage retained')
lock=xml('res/xml/lock_handle.xml')
check(':accessibilityEventTypes' not in lock and ':accessibilityFlags' not in lock
      and len(re.findall(r':can\w+\(.*?\)=false',lock))==6 and '=true' not in lock,
      'No requested event types, flags or enabled accessibility capabilities')
with ZipFile(apk) as z:
    names=z.namelist()
    check(z.testzip() is None and len(names)==len(set(names)) and all(
        name in {'classes.dex','resources.arsc','AndroidManifest.xml','META-INF/HUSH.SF',
                  'META-INF/HUSH.RSA','META-INF/MANIFEST.MF'} or
        (name.startswith('res/') and name.endswith('.xml')) for name in names),
        'Single DEX, Android resources and signature files only')
    dex=z.read('classes.dex')
def uint(at):
    return struct.unpack_from('<I',dex,at)[0]
def string(number):
    i=uint(uint(60)+4*number)
    while dex[i]&128:
        i+=1
    return dex[i+1:dex.index(0,i+1)].decode('ascii',errors='replace')
types=[string(uint(uint(68)+4*i)) for i in range(uint(64))]
classes=[types[uint(uint(100)+32*i)] for i in range(uint(96))]
check(classes and all(c.startswith('Lapp/hush/volume/') for c in classes),
      'All '+str(len(classes))+' class definitions are in the Hush package')
check(not any(t.startswith(('Ljava/net/','Ljavax/net/','Landroid/webkit/','Ldalvik/system/',
    'Landroid/hardware/Sensor','Landroid/media/AudioRecord','Landroid/media/MediaRecorder',
    'Ljava/lang/Runtime;','Ljava/lang/ProcessBuilder;','Ljava/lang/reflect/')) for t in types),
    'No direct references to the checked networking, browser, sensor, recording or code-loading types')
