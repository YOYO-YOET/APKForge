"""Optional Windows Sandbox entry point for the portable distribution."""

from pathlib import Path
import os
import shutil
import sys
import tempfile
import xml.etree.ElementTree as ET
from forge.importer import UPLOAD_LIMIT


def config(app, export, online):
    root = ET.Element("Configuration")
    ET.SubElement(root, "Networking").text = "Enable" if online else "Disable"
    for device in (
        "ClipboardRedirection",
        "AudioInput",
        "VideoInput",
        "PrinterRedirection",
        "vGPU",
    ):
        ET.SubElement(root, device).text = "Disable"
    ET.SubElement(root, "MemoryInMB").text = "6144"
    folders = ET.SubElement(root, "MappedFolders")
    for src, target, ro in (
        (app, r"C:\Forge", "true"),
        (export, r"C:\Export", "false"),
    ):
        folder = ET.SubElement(folders, "MappedFolder")
        ET.SubElement(folder, "HostFolder").text = str(src)
        ET.SubElement(folder, "SandboxFolder").text = target
        ET.SubElement(folder, "ReadOnly").text = ro
    login = ET.SubElement(root, "LogonCommand")
    ET.SubElement(
        login, "Command"
    ).text = r"C:\Forge\runtime\python.exe -B C:\Forge\start.py --sandbox"
    return ET.ElementTree(root)


def main():
    if (
        os.name != "nt"
        or not (Path(os.environ["SystemRoot"]) / "System32/WindowsSandbox.exe").exists()
    ):
        sys.exit("请先在支持 Windows Sandbox 的系统中启用该功能。")
    source = Path(sys.argv[1] if len(sys.argv) > 1 else "")
    if not source.is_file() or source.stat().st_size > UPLOAD_LIMIT:
        sys.exit("请将 512 MiB 以内的源码压缩包拖到 Sandbox.cmd。")
    print(
        "沙箱将只读挂载程序和所选压缩包，并可写入一个全新的导出目录。请勿直接运行导出物。"
    )
    print(
        "默认断网，仅供分析。联网才能在全新的沙箱中下载工具和依赖，构建脚本也能访问网络。"
    )
    online = (
        input("输入 ONLINE 允许联网，回车保持断网，Ctrl+C 退出：").strip() == "ONLINE"
    )
    root = Path(__file__).resolve().parent
    target = Path.home() / "APKForge-Sandbox"
    target.mkdir(exist_ok=True)
    run = Path(tempfile.mkdtemp(dir=target, prefix="session-"))
    app = run / "app"
    export = run / "Output"
    app.mkdir()
    export.mkdir()
    for folder in ("runtime", "forge", "ui"):
        shutil.copytree(
            root / folder, app / folder, ignore=shutil.ignore_patterns("__pycache__")
        )
    shutil.copyfile(root / "start.py", app / "start.py")
    shutil.copyfile(source, app / "Input.zip")
    wsb = run / "Forge.wsb"
    config(app, export, online).write(wsb, encoding="utf-8", xml_declaration=True)
    print("启动后，在沙箱浏览器点击「返回任务」查看分析，联网模式下可按需准备工具。")
    print("输出目录", export)
    print("关闭沙箱后请手动清理本次会话目录，内含源码副本", run)
    os.startfile(str(wsb))


if __name__ == "__main__":
    main()
