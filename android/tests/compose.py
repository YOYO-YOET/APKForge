from zipfile import ZipFile
import sys
with ZipFile(sys.argv[1]) as z,ZipFile(sys.argv[2],'w') as out:
 for name in z.namelist():
  b=z.read(name)
  if name.endswith('/app/build.gradle.kts'):
   b+=b'''
android {
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}
dependencies { implementation("androidx.compose.runtime:runtime:1.6.8") }
'''
  if name.endswith('MainActivity.kt'):
   b+=b'''
@androidx.compose.runtime.Composable
fun Greeting(name: String): String {
    val label = androidx.compose.runtime.remember(name) { "Hello " + name }
    return label
}
'''
  out.writestr(name,b)
