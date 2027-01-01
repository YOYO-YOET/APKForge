"""Native GUI entry point. The x64 launcher runs this file with the embedded interpreter."""
import os
from pathlib import Path
import sys
import traceback


def main():
    try:
        from forge.desktop import run
        return run()
    except Exception:
        error=traceback.format_exc()
        if os.name!="nt":
            raise
        import ctypes
        message="APK Forge 启动失败 / Startup failed\n\n"+error[-1300:]
        ctypes.windll.user32.MessageBoxW(None,message,"APK Forge",0x10)
        return 1


if __name__=="__main__":
    sys.exit(main())
