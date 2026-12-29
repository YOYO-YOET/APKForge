import sys,zipfile
from pathlib import Path
dest=Path(sys.argv[1])
with zipfile.ZipFile(dest/'java.zip') as z:source={n:z.read(n) for n in z.namelist()}
root=next(n.split('settings.gradle')[0] for n in source if n.endswith('settings.gradle'))
def case(name,files):
 with zipfile.ZipFile(dest/(name+'.zip'),'w') as z:
  for k,v in files.items():z.writestr(k,v)
java=next(k for k in source if k.endswith('.java'))
case('loose',{'MainActivity.java':source[java]})
manifest=root+'app/src/main/AndroidManifest.xml'
case('missing',{**source,manifest:source[manifest].replace(b'Forge Sample',b'@string/app_name'),root+'app/backup/res/values/strings.xml':b'<resources><string name="app_name">Recovered Label</string></resources>'})
build=root+'app/build.gradle'
case('plugin',{**source,root+'buildSrc/build.gradle':b"plugins { id 'java-gradle-plugin' }",root+'buildSrc/src/main/java/demo/Label.java':b'''package demo;
public final class Label implements org.gradle.api.Plugin<org.gradle.api.Project> {
 public void apply(org.gradle.api.Project p){p.getExtensions().getExtraProperties().set("demoVersion","2.8.0");}
}''',build:source[build].replace(b'android {',b'apply plugin: demo.Label\nandroid {').replace(b'"1.2.0"',b'project.demoVersion')})
case('native',{**source,build:source[build]+b'''
android {
  ndkVersion "26.1.10909125"
  defaultConfig { ndk { abiFilters "arm64-v8a", "x86_64" } }
  externalNativeBuild { cmake { path file("src/main/cpp/CMakeLists.txt"); version "3.22.1" } }
}
''',root+'app/src/main/cpp/CMakeLists.txt':b'''cmake_minimum_required(VERSION 3.22)
project(mathdemo LANGUAGES CXX)
add_library(mathdemo SHARED demo.cpp)
target_link_options(mathdemo PRIVATE "-Wl,-z,max-page-size=16384")
''',root+'app/src/main/cpp/demo.cpp':b'''#include <jni.h>
extern "C" JNIEXPORT jint JNICALL Java_example_forge_MathDemo_twice(JNIEnv*, jclass, jint x){return x*2;}
''',root+'app/src/main/java/example/forge/MathDemo.java':b'package example.forge; public class MathDemo { static { System.loadLibrary("mathdemo"); } public static native int twice(int n); }'})
for api in (30,31,32,33,35,36):
 case('sdk'+str(api),{**source,build:source[build].replace(b'compileSdk = 34',b'compileSdk = '+str(api).encode())})
case('flavor',{**source,build:source[build]+b'''
android {
  flavorDimensions "tier"
  productFlavors {
    free { dimension "tier"; applicationIdSuffix ".free" }
    paid { dimension "tier"; applicationIdSuffix ".paid" }
  }
}
'''})
case('site',{'release/index.html':'<!doctype html><script src="js/app.js"></script>','release/js/app.js':'document.title="Forge";','release/.env':'secret'})
case('two-sites',{'one/index.html':'one','two/index.html':'two'})
case('unity-export',{**source,root+'unityLibrary/src/main/assets/data.txt':'fixture'})
settings=root+"settings.gradle"
case("mapped",{**source,settings:source[settings].replace(b":app",b":handset")+b"""\nproject(':handset').projectDir = file('app')\n"""})
