"use strict";
const phrases = new Map(`
构建 Android 应用|Build Android apps
导入项目源码，自动识别工程结构并检查本机构建环境。|Import a project to identify its structure and test the local toolchain.
将源码包拖到这里|Drop your source archive here
源码仅导入本机，分析时不执行脚本|Local import. No project scripts run during inspection.
选择源码包|Choose archive
选择文件夹|Choose folder
构建环境|Toolchain
重新检测|Retest
检测依赖仓库连接|Test repository access
查看本机路径|Local paths
可用空间|Free storage
缺少匹配版本|Matching version missing
按项目匹配|Matched to project
缺少 JDK|JDK missing
缺少本地 Gradle|Local Gradle missing
缺少兼容的完整 JDK|Compatible full JDK missing
未安装|Not installed
未找到|Not found
未匹配|Not matched
未确定|Unknown
本机运行|Local session
退出本地服务|Exit local service
工作台|Workspace
构建历史|History
最近构建|Recent activity
全部历史|View all
还没有构建记录|No activity yet
完成首次构建后，可在这里查看结果、下载 APK 或重新构建。|Your tests, results, logs and APKs will appear here.
最近 100 次构建|Last 100 tests and builds
导入新项目|Import project
清理全部源码副本|Clear imported copies
返回任务|Resume task
输出目录|Output folder
已完成|Completed
未签名|Unsigned
进行中|Running
已取消|Cancelled
任务已取消|Task cancelled
已中断|Interrupted
失败|Failed
分析完成|Inspection complete
已找到|Found
请拖入一个源码包，文件夹请通过按钮选择|Drop one archive, or use Choose folder.
源码大小超过|Source exceeds
导入到本机|Import locally
导入失败|Import failed
无法连接本地服务|Cannot connect to local service
下载缺少的工具到私有目录|Download missing tools to private storage
我已阅读并同意|I have read and accept the
Android SDK 许可协议|Android SDK License Agreement
应用模块|Application module
全部应用|All apps
项目分析|Project inspection
未找到工程根目录|Project root not found
工程信息|Project information
开发语言|Languages
最低 JDK|Minimum JDK
Kotlin 插件|Kotlin plugin
未检测到|Not detected
模块数量|Module count
Wrapper 配置|Wrapper configuration
原生工具|Native tools
未发现要求|No requirements detected
非应用|Library / other
依赖声明|Dependency declarations
条 / 版本目录|entries / version catalog
未识别仓库|Repositories not identified
实际依赖图在构建时解析。|The actual dependency graph is resolved during build.
原件保留。工作副本会移除 local.properties 的 sdk.dir 行，使用本机选定的 SDK。|Original retained. Only sdk.dir is removed from the working copy to use the selected SDK.
导入其他项目|Import another project
清理源码副本|Clear source copy
构建选项|Build options
构建类型|Build type
Gradle 离线模式|Gradle offline mode
Gradle 脚本拥有当前用户的文件和网络权限。工作副本不提供系统沙箱。陌生源码请在隔离虚拟机中处理，离线选项也无法阻止脚本自行联网。|Gradle scripts have the current user's file and network permissions. Use a separate VM for untrusted sources. Offline mode cannot prevent scripts from using the network.
我信任这份源码，允许在本机执行构建脚本|I trust this source and authorize local execution of its build scripts.
开始构建|Build
使用项目已有签名配置。未签名 APK 不能直接安装，签名通过也不代表已取得上架资格。|Uses the project's signing configuration. Unsigned APKs cannot be installed. Signature verification does not establish store eligibility.
准备环境并构建|Prepare and build
取消任务|Cancel task
实时日志|Live log
已观察到|Observed
个 Gradle 任务|Gradle tasks
完整日志|Full log
构建报告|Build report
耗时|Elapsed
保存 APK|Save APK
文件大小|File size
架构|ABI
无原生库|No native libraries
重新构建|Rebuild
导入副本已清理，历史产物仍可下载。|Source copy removed. Previous artifacts remain available.
查看最近日志|Recent log
已请求停止任务|Cancellation requested
移除这份导入的本机副本？所有历史 APK 和报告都会保留，重新构建需要再次导入。|Remove the imported copy? Historical APKs and reports are retained. Rebuilding requires another import.
正在检测官方仓库…|Testing official repositories…
清理全部已导入的源码副本？可保留 APK、报告和日志。之后需要重新导入才能构建。|Clear all imported copies? APKs, reports and logs are retained. Import again to build.
已清理全部导入副本|Imported copies cleared
退出本地服务？下次使用请重新运行启动器。|Exit the local service? Run the launcher again to return.
本地服务已关闭|Local service closed
可以关闭本页。|You can close this page.
请求失败|Request failed
正在解压源码|Extracting source
正在分析项目结构|Inspecting project
正在检测构建环境|Checking toolchain
正在准备本地工具|Preparing tools
正在复检构建环境|Rechecking toolchain
正在检查项目依赖|Resolving dependencies
正在准备构建任务|Preparing tasks
正在编译项目|Compiling project
正在生成 APK|Packaging APK
正在查找 APK|Locating APK
正在验证 APK|Verifying APK
构建完成|Build complete
构建失败|Build failed
生成未签名 APK|Unsigned APK generated
连接失败|Connection failed
未识别|Unrecognized
本机环境|Local environment
构建配置|Build configuration
依赖或插件无法解析|Dependency or plugin resolution failed
依赖仓库连接失败|Repository connection failed
Java 工具链缺失或不兼容|Java toolchain missing or incompatible
Android SDK 缺少所需组件|Required Android SDK components missing
Gradle 与插件不兼容|Gradle/plugin incompatibility
Java 编译失败|Java compilation failed
Kotlin 编译失败|Kotlin compilation failed
源码|Source
依赖|Dependencies
网络|Network
模块|Module
产物|Artifact
最大|Limit
`.trim().split("\n").map(x=>x.split("|")));
const lang=()=>localStorage.getItem("forge.lang") || "zh";
const tr=(zh,en)=>lang()==="en"?en:zh;
const translate=s=>{
  if(lang()!=="en"||!s)return s;
  if(phrases.has(s))return phrases.get(s);
  s=s.replace(/（至少 (\d+)，已检测 ([^）]+)）/g,(_,v,d)=>" (minimum "+v+", detected "+(d==="无"?"none":d)+")");
  for(const [a,b] of [...phrases].sort((x,y)=>y[0].length-x[0].length)) if(a.length>1)s=s.split(a).join(b);
  return s;
};
function localize(root){
  if(lang()!=="en")return;
  const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
  let n;
  while((n=walker.nextNode())) if(!n.parentElement?.closest("pre,code,script,style,[data-raw]")){const s=translate(n.nodeValue);if(s!==n.nodeValue)n.nodeValue=s;}
  for(const el of root.querySelectorAll("[aria-label],[title]")) for(const a of ["aria-label","title"])if(el.hasAttribute(a))el.setAttribute(a,translate(el.getAttribute(a)));
}
for(const pair of `
没有找到 settings.gradle(.kts)、build.gradle(.kts) 或可识别的 Android 工程。|No settings.gradle(.kts), build.gradle(.kts) or recognizable Android project found.
检测到多个独立工程，请单独导入其中一个：|Multiple independent projects detected; import one:
已识别 |Detected 
。本版只执行原生 Android Gradle 构建，请使用该框架的 SDK 和官方构建流程。|. This version runs native Android Gradle builds only; use the framework's official SDK and build workflow.
版本目录解析失败，需检查 libs.versions.toml。|Version catalog parsing failed; check libs.versions.toml.
工程模块过多，超出本版扫描上限 300。|More than 300 modules; scan limit exceeded.
无法确定 Wrapper 指定的稳定 Gradle 版本，已停止。|Cannot determine a stable Wrapper version; stopped.
自定义 Wrapper 地址不会被执行或下载，仅匹配本地 Gradle。|Custom Wrapper URLs are not executed or downloaded; local Gradle is matched.
无 Wrapper 版本声明，只能尝试本地 Gradle。|No Wrapper version; only locally installed Gradle can be attempted.
缺少 Wrapper JAR，将直接使用匹配的 Gradle 发行版。|Wrapper JAR missing; matching Gradle distribution will be used.
没有确认到 com.android.application 模块，可能只有库，或使用了自定义插件、动态目录映射。|No confirmed Android application module; may be libraries or custom plugins/mappings.
未发现标准 src/main/AndroidManifest.xml，请核对自定义源集。|No standard manifest; check custom source sets.
AGP 版本不在内置兼容表中，需由 Gradle 实际验证。|AGP not in compatibility table; actual Gradle verification required.
compileSdk 使用动态值或缺失，需由 Gradle 确认。|compileSdk dynamic or absent; Gradle must confirm.
SDK 缺少 |SDK missing 
可能需要额外安装 |May require installing 
，请核对工程要求。|; check project requirements.
ANDROID_HOME 与 ANDROID_SDK_ROOT 不一致，子进程将统一使用选定 SDK。|ANDROID_HOME and ANDROID_SDK_ROOT differ; selected SDK will be used.
本地可用空间低于 512 MiB。|Local free space below 512 MiB.
可用空间不足 4 GiB，下载或编译可能失败。|Less than 4 GiB free; downloads or builds may fail.
至少要求 Gradle|requires Gradle
，项目声明|; project declares
的 Android 工具链至少需要 AGP| Android toolchain requires at least AGP
Java 与 Kotlin 的 JVM 目标版本不一致|Java/Kotlin JVM target mismatch
核对同一模块的 compileOptions、jvmTarget 或 JVM toolchain，统一目标版本。|Match compileOptions, jvmTarget or JVM toolchain for the module.
检查 JAVA_HOME，使用与项目 AGP 和 Gradle 版本匹配的完整 JDK。|Check JAVA_HOME and match the full JDK to AGP and Gradle.
核对 Wrapper 与 AGP 的最低版本要求，先在副本中验证。|Check Wrapper and AGP requirements; test on a copy first.
安装日志列出的 Platform 和 Build Tools，检查 SDK 路径及许可。|Install the listed Platform and Build Tools; check SDK path and license.
检查代理、证书、仓库地址和网络。离线时需预先缓存所有依赖。|Check proxy, certificates, repository URL and network; offline mode requires cached dependencies.
依赖版本或变体冲突|Dependency version or variant conflict
比较冲突双方的坐标、版本与发布变体，不要直接删除依赖。|Compare conflicting coordinates, versions and published variants; keep dependencies unless verified.
核对关键日志中的依赖坐标、仓库和版本。离线缓存不足时请联网重试。|Check coordinates, repositories and versions in logs. Retry online if the cache is incomplete.
Manifest 合并失败|Manifest merge failed
查看错误指出的属性和行号，检查 exported、权限及库清单冲突。|Check reported attributes and lines, exported, permissions and library manifests.
Android 资源编译失败|Android resource compilation failed
按日志检查 res 目录的文件名、重复资源和缺失引用。|Check resource filenames, duplicates and missing references.
优先修复首个 .kt 文件报错，核对引用和 Kotlin 插件版本。|Fix the first Kotlin file error; verify references and plugin version.
根据文件路径和行号检查语法、类型与缺失的类。|Inspect syntax, types and missing classes using the reported file and line.
未找到应用模块或构建任务|App module or task not found
核对 settings.gradle 中的 include、插件声明和构建类型。|Check settings.gradle includes, plugin declarations and build type.
APK 输出或验证失败|APK output or verification failed
检查构建变体、默认输出目录、APK 完整性和签名配置。|Check variant, default output directory, integrity and signing.
磁盘空间不足|Insufficient disk space
清理不再使用的临时文件，保留成功的输出。|Clear unused temporary files and retain completed outputs.
检查完整日志中 What went wrong 或第一处 error。修复源码副本或环境后再试。|Review What went wrong or the first error in the full log. Fix the copy or environment and retry.
导入测试完成|Import test complete
请先完成源码导入测试|Complete source preflight first
`.trim().split("\n")){const i=pair.indexOf("|");phrases.set(pair.slice(0,i),pair.slice(i+1));}

phrases.set("正在检查本机工具启动","Checking local tool launch");phrases.set("本机工具启动检查失败，请查看完整日志。","Local tool launch failed. Review the full log.");phrases.set("Local tool launch failed","Local tool launch failed");
phrases.set("源码包已变化或未经预检，请重新导入","Source changed or not checked. Import again.");
phrases.set("工具启动超时","Tool launch timed out");
phrases.set("请先确认源码可信","Confirm that you trust the source first.");
phrases.set("未确定","Unknown");
phrases.set("未识别","Unrecognized");
