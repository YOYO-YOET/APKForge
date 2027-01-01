# APK Forge 0.9.3 · Windows x64

Windows 10/11 x64。便携版先完整解压到本地可写目录，双击 APKForge.exe。安装版默认安装到当前账号的 Programs 目录，创建桌面和开始菜单快捷方式。

1. 拖入一个或多个源码 ZIP、TAR、TGZ 或工程目录，等待静态扫描和本机工具检查。也可以先运行内置 Java 示例。
2. 查看预检详情。使用「修复预览」在副本中补齐资源，默认只用规则。选用本地模型时才会按需下载并校验权重。回滚会按原始快照重新预检。
3. 选择应用模块、渠道和输出类型。多选后可批量入队。只授权信任的项目，Gradle 插件与脚本拥有当前账号的权限。
4. 环境页可检测和安装缺少的官方工具。Google SDK 需接受许可。仅离线缓存要求本地已有全部工具、插件和依赖。离线选项控制工具下载和 Gradle 解析，项目脚本仍可自行联网。
5. 在任务页查看实时日志、取消、重试或复制脱敏诊断。在历史页双击记录查看完整报告。打开目录可取得产物。未签名的 APK 需要另行签名，AAB 供分发平台使用。

默认工作区为 %USERPROFILE%\.apkforge。可在启动前设置 FORGE_HOME。Output 保存构建报告和产物，imports 保存源文件快照，tools 和 gradle-cache 可跨项目复用。升级或卸载时保留工作区。请检查原始日志后再分享。

快捷键包括 Ctrl+O 导入源码包，Ctrl+Shift+O 选择目录，Ctrl+1 至 Ctrl+4 切换页面，Ctrl+Enter 打开构建授权。

## English

Extract the complete portable directory and open APKForge.exe on Windows 10/11 x64, or run Setup. Drop archives or folders, review preflight details, then choose modules, flavor and output. Select multiple rows to queue builds. Approve only trusted projects. Scripts run with your account privileges. Offline mode requires cached tools and dependencies. Scripts can still access the network.

Preview fixes on a copy. Optional AI models are off by default. Discard reimports the original snapshot. Use Tasks for logs, retry and cancellation, Tools for provisioning, and History for reports and output folders. The workspace defaults to %USERPROFILE%\.apkforge. See NOTICE.md and licenses for component licenses.
