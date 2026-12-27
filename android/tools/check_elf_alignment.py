#!/usr/bin/env python3
"""Fail closed when an APK contains ARM64 ELF load segments not aligned for 16 KiB pages.

Uses only Python's standard library. This is a release gate, not a substitute for
running the application on a real 16 KiB Android kernel.
"""
from __future__ import annotations

import argparse
import json
import struct
import sys
import zipfile
from pathlib import Path

PAGE_SIZE = 16 * 1024
EM_AARCH64 = 183
PT_LOAD = 1


class ELFError(ValueError):
    pass


def inspect_elf(data: bytes) -> dict:
    if len(data) < 64 or data[:4] != b"\x7fELF":
        raise ELFError("不是有效 ELF 文件")
    elf_class, encoding = data[4], data[5]
    if elf_class != 2 or encoding != 1:
        raise ELFError("要求 ELF64 little-endian ARM64")
    try:
        machine = struct.unpack_from("<H", data, 18)[0]
        phoff = struct.unpack_from("<Q", data, 32)[0]
        ehsize, phentsize, phnum = struct.unpack_from("<HHH", data, 52)
    except struct.error as exc:
        raise ELFError("ELF header 截断") from exc
    if machine != EM_AARCH64:
        raise ELFError(f"ELF machine={machine}，不是 AArch64")
    if ehsize < 64 or phentsize < 56 or phnum == 0 or phnum > 4096:
        raise ELFError("ELF program header 参数无效")
    end = phoff + phentsize * phnum
    if phoff < ehsize or end > len(data):
        raise ELFError("ELF program header 越界或截断")

    loads = []
    for index in range(phnum):
        off = phoff + index * phentsize
        try:
            p_type, p_flags = struct.unpack_from("<II", data, off)
            p_offset, p_vaddr, _p_paddr, p_filesz, p_memsz, p_align = struct.unpack_from(
                "<QQQQQQ", data, off + 8
            )
        except struct.error as exc:
            raise ELFError(f"program header #{index} 截断") from exc
        if p_type != PT_LOAD:
            continue
        loads.append({
            "index": index,
            "offset": p_offset,
            "vaddr": p_vaddr,
            "filesz": p_filesz,
            "memsz": p_memsz,
            "align": p_align,
            "flags": p_flags,
            "aligned": (
                p_align >= PAGE_SIZE
                and (p_align & (p_align - 1)) == 0
                and p_offset % PAGE_SIZE == p_vaddr % PAGE_SIZE
            ),
        })
    if not loads:
        raise ELFError("ELF 中没有 PT_LOAD 段")
    return {"machine": "AArch64", "load_segments": loads,
            "aligned": all(x["aligned"] for x in loads)}


def inspect_apk(path: Path) -> dict:
    result = {"apk": str(path), "required_page_size": PAGE_SIZE,
              "native_libraries": [], "passed": True}
    with zipfile.ZipFile(path) as archive:
        names = [n for n in archive.namelist()
                 if n.startswith("lib/arm64-v8a/") and n.endswith(".so")]
        for name in sorted(names):
            try:
                detail = inspect_elf(archive.read(name))
                item = {"path": name, **detail}
            except (ELFError, KeyError) as exc:
                item = {"path": name, "aligned": False, "error": str(exc)}
            result["native_libraries"].append(item)
            if not item.get("aligned", False):
                result["passed"] = False
    if not result["native_libraries"]:
        result["passed"] = False
        result["error"] = "APK 中没有 arm64-v8a 原生库；请确认 ABI 与构建产物"
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--json", action="store_true", help="输出机器可读 JSON")
    args = parser.parse_args()
    try:
        result = inspect_apk(args.apk)
    except (OSError, zipfile.BadZipFile) as exc:
        print(f"检查失败：{exc}", file=sys.stderr)
        return 2
    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        print(f"APK：{result['apk']}\n目标：16 KiB ELF LOAD 对齐")
        for lib in result["native_libraries"]:
            status = "PASS" if lib.get("aligned") else "FAIL"
            print(f"[{status}] {lib['path']}")
            if "error" in lib:
                print("  " + lib["error"])
            for seg in lib.get("load_segments", []):
                print(f"  LOAD#{seg['index']}: p_align=0x{seg['align']:x}, "
                      f"offset=0x{seg['offset']:x}, vaddr=0x{seg['vaddr']:x}")
        if result.get("error"):
            print(result["error"])
        print("总结果：" + ("PASS" if result["passed"] else "FAIL"))
    return 0 if result["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
