"""Build only the explicitly listed public sources and assets."""
from pathlib import Path
import os, subprocess, zipfile, tempfile, shutil, secrets, sys, hashlib, re

root = Path(__file__).resolve().parent
os.chdir(root)
release = '--release' in sys.argv
src = root / 'src/main'
def source(name):
    return src / 'java/app/luma/browser' / name if name.endswith('.java') else src / name

config = source('Publisher.java').read_text(encoding='utf8')
if release:
    for field in ('NAME','ISSUES'):
        if not re.search(field + r'\s*=\s*"[^"\s][^"]*"', config):
            raise SystemExit('Missing Publisher.' + field)
    if 'https://github.com/' not in config:
        raise SystemExit('Missing GitHub feedback URL')
sdk_home = os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT')
if sdk_home:
    home = Path(sdk_home)
    bt = max((p for p in (home/'build-tools').iterdir() if (p/'aapt2.exe').exists()),key=lambda p:p.name)
    sdk = max((home/'platforms').glob('android-*/android.jar'),key=lambda p:p.parent.name)
elif os.getenv('LUMA_TOOLCHAIN'):
    tools = Path(os.environ['LUMA_TOOLCHAIN'])
    bt = tools / 'build-tools'
    sdk = tools / 'android.jar'
else:
    raise SystemExit('Set ANDROID_HOME to your Android SDK directory')
javac=shutil.which('javac')
if not javac:
    raise SystemExit('Add JDK 17 bin to PATH')
jdk=Path(javac).parent
def run(*args):
    subprocess.run(list(map(str,args)),check=True)

keys=Path(os.environ['LOCALAPPDATA'])/'LumaPublicSigning'
keys.mkdir(exist_ok=True)
key=keys/'browser.p12'
pw=keys/'browser.pass'
if not key.exists():
    if pw.exists(): raise SystemExit('Restore the original signing key first')
    pw.write_text(secrets.token_hex(24),encoding='ascii')
    run(jdk/'keytool.exe','-genkeypair','-alias','browser','-keystore',key,'-storepass:file',pw,'-keyalg','RSA','-keysize',3072,'-validity',10000,'-dname','CN=Luma Browser')
files=['AndroidManifest.xml','Browser.java','Publisher.java','assets/reading.js','assets/night.js','assets/pull.js','res/drawable/wave.xml']
for name in files:
    data=source(name).read_bytes()
    if any(marker in data for marker in (b'gk_user_auth',b'seed_cookie',b'getCookie(',b'setCookie(')):
        raise SystemExit('Unexpected credential handling in '+name)
out=Path('dist')
out.mkdir(exist_ok=True)
dest=out/('Luma-2.0.apk' if release else 'Luma-2.0-RC.apk')
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    for name in files:
        (d/name).parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(source(name),d/name)
    run(bt/'aapt2.exe','compile','--dir',d/'res','-o',d/'res.zip')
    run(bt/'aapt2.exe','link','-I',sdk,'--manifest',d/'AndroidManifest.xml','-A',d/'assets','-o',d/'base.apk',d/'res.zip')
    run(jdk/'javac.exe','-encoding','UTF-8','--release','8','-classpath',sdk,'-d',d,d/'Browser.java',d/'Publisher.java')
    run(jdk/'java.exe','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--min-api','26','--lib',sdk,'--output',d,*d.rglob('*.class'))
    with zipfile.ZipFile(d/'base.apk','a',zipfile.ZIP_DEFLATED) as apk:
        apk.write(d/'classes.dex','classes.dex')
    run(bt/'zipalign.exe','-p','4',d/'base.apk',d/'aligned.apk')
    signer=[jdk/'java.exe','-jar',bt/'lib/apksigner.jar']
    run(*signer,'sign','--ks',key,'--ks-pass','file:'+str(pw),'--out',d/'signed.apk',d/'aligned.apk')
    run(*signer,'verify',d/'signed.apk')
    with zipfile.ZipFile(d/'signed.apk') as apk:
        if {n for n in apk.namelist() if not n.startswith('META-INF/')} != {'AndroidManifest.xml','resources.arsc','assets/reading.js','assets/night.js','assets/pull.js','classes.dex','res/drawable/wave.xml'}:
            raise SystemExit('Unexpected package entries')
    shutil.copyfile(d/'signed.apk',dest)
dest.with_suffix('.sha256').write_text(hashlib.sha256(dest.read_bytes()).hexdigest()+'  '+dest.name+'\n',encoding='ascii')
print(dest)
