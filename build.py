"""Build a signed APK with stock Android SDK tools. No Gradle downloads."""
import os, sys, zipfile, subprocess, shutil, secrets, tempfile
from pathlib import Path
os.chdir(Path(__file__).resolve().parent)
sdk = Path(os.getenv('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
jdk = Path(os.environ['JAVA_HOME'])/'bin'
bt = sdk/'build-tools'/os.getenv('BUILD_TOOLS','36.1.0')
android = sdk/'platforms'/'android-36'/'android.jar'
exe = '.exe' if os.name=='nt' else ''
def run(*args):
    subprocess.run([str(a) for a in args], check=True)
java = jdk/('java'+exe)
javac = jdk/('javac'+exe)
def sign(*args):
    run(java,'-jar',bt/'lib/apksigner.jar',*args)
out=Path('build')
out.mkdir(exist_ok=True)
keys=Path(os.getenv('HUSH_KEYS','signing'))
keys.mkdir(mode=0o700,exist_ok=True)
key=keys/'hush.p12'
secret=keys/'password'
if not key.exists() and not secret.exists():
    secret.write_text(secrets.token_hex(24),encoding='ascii')
    secret.chmod(0o600)
    run(jdk/('keytool'+exe),'-genkeypair','-keystore',key,'-alias','hush','-storetype','PKCS12',
        '-storepass:file',secret,'-dname','CN=Hush Volume personal build','-keyalg','RSA','-keysize','3072','-validity','11000')
with tempfile.TemporaryDirectory(dir=out) as name:
    temp=Path(name)
    cls=temp/'classes'
    gen=temp/'gen'
    dex=temp/'dex'
    for f in (cls,gen,dex): f.mkdir()
    aapt=bt/('aapt2'+exe)
    run(aapt,'compile','--dir','res','-o',temp/'res.zip')
    run(aapt,'link','-I',android,'--manifest','AndroidManifest.xml','--java',gen,
        '--no-auto-version','-o',temp/'raw.apk',temp/'res.zip')
    run(javac,'-encoding','UTF-8','-source','8','-target','8','-bootclasspath',str(bt/'core-lambda-stubs.jar')+os.pathsep+str(android),
        '-g:none','-d',cls,*Path('src').glob('*.java'),*gen.rglob('*.java'))
    run(javac,'-encoding','UTF-8','-cp',cls,'-d',temp,'test/Checks.java')
    run(java,'-ea','-cp',str(temp)+os.pathsep+str(cls),'app.hush.volume.Checks')
    run(java,'-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','26',
        '--lib',android,'--output',dex,*cls.rglob('*.class'))
    with zipfile.ZipFile(temp/'raw.apk','a',compression=zipfile.ZIP_DEFLATED) as z:
        z.write(dex/'classes.dex','classes.dex')
    run(bt/('zipalign'+exe),'-P','16','-f','4',temp/'raw.apk',temp/'aligned.apk')
    apk=out/'Hush-Volume-3.0.2.apk'
    sign('sign','--ks',key,'--ks-pass','file:'+str(secret),'--ks-key-alias','hush',
        '--v4-signing-enabled','false','--out',apk,temp/'aligned.apk')
    sign('verify','--verbose','--print-certs',apk)
    run(bt/('zipalign'+exe),'-c','-P','16','4',apk)
    print(apk, apk.stat().st_size,'bytes')



