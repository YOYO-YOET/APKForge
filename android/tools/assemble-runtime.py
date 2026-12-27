import subprocess,shutil,re,os
from pathlib import Path as P
base=P("runtime-arm")
home=base/'jdk'
home.mkdir(exist_ok=True)
native=P("native")
native.mkdir(exist_ok=True)
for d in ['lib','conf','legal','include']:
 shutil.copytree(P("jdk")/d,home/d,dirs_exist_ok=True,ignore=shutil.ignore_patterns("cacerts","jspawnhelper","jexec","libjsound.so","libjavajpeg.so","liblcms.so","libjdwp.so","libinstrument.so"))
shutil.copy("jdk/release",home)
for exe in ['java','keytool','javac','jar','javap','jlink','jmod','javadoc','jarsigner','jspawnhelper']:
 src=P('jdk')/('lib' if exe=='jspawnhelper' else 'bin')/exe
 shutil.copy(src,native/('libjdk'+exe+'.so'))
shutil.copy('prefix/bin/aapt2',native/'libaapt2.so')
def deps(f):
 return re.findall(r'Shared library: \[(.*?)\]',subprocess.check_output(['readelf','-d',f],text=True))
done=set()
def collect(f):
 if f.name in done:return
 done.add(f.name)
 for n in deps(f):
  if n in ('liblog.so','libc.so','libm.so','libdl.so','libandroid.so','libz.so'): continue
  if (home/'lib'/n).exists() or n=='libjvm.so':continue
  dst=base/'lib'/n
  if not dst.exists():shutil.copy(P('prefix/lib')/n,dst)
  collect(dst)
for f in list(home.rglob('*.so'))+list(native.glob('*.so')):collect(f)
print(len(done))
