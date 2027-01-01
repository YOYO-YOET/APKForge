import re
from pathlib import Path
from itertools import chain

SECRET = re.compile(
    r"""(?ix)(?:pass(?:word|wd|phrase)?|keypass|storepass|secret|token|api[_.-]?key|private[_-]?key|authorization|credential|signing\.key)\b['"]?\s*(?:[=:]|\s)"""
)
URL_AUTH = re.compile(r"(?i)(https?://)[^\s/]+@")
QUERY = re.compile(r"(?i)(https?://[^\s?]+)\?[^\s]+")


def redact(line):
    if SECRET.search(line) or "PRIVATE KEY-----" in line:
        return "[已隐藏含凭据的日志行]"
    return QUERY.sub(r"\1?[已隐藏]", URL_AUTH.sub(r"\1[已隐藏]@", line))[:8000]


def _load():
    rows = Path(__file__).with_name("diagnostics.tsv").read_text(encoding="utf8")
    for row in rows.splitlines():
        fields = row.split("\t")
        yield int(fields[1]), re.compile(fields[3], re.I), fields


RULES = tuple(_load())
ANSI = re.compile(r"\x1b\[[0-9;]*[mK]")
NOISE = re.compile(r"^(?:w: |warning[: ]|note: |\[warn\]|.{1,350}\.(?:java|kt|xml):[0-9: ]+warning:)", re.I)
LOCATION = re.compile(r"""([\w.-]{1,100}\.(?:gradle(?:\.kts)?|java|kt|xml|cpp|cc|cxx|c|h|hpp|cmake|toml)|CMakeLists\.txt)['"]?\s*(?::|line:?|第|\()\s*([0-9]{1,9})""", re.I)


def diagnose(lines, message="", *, numbered=True):
    """Read once. Keep the first specific error, ahead of generic Gradle wrappers."""
    score, _, fields = RULES[-1]
    key = nearby = location = ""
    failure = ""
    first = count = near_line = 0
    for pos, raw in chain(enumerate(lines, 1), ((0, s) for s in message.splitlines())):
        s = ANSI.sub("", raw[:1600]).strip()
        if not s or NOISE.match(s) or s.startswith(("at ", "> Task ")):
            continue
        if pos and not failure and s.startswith(("> ", "Caused by:", "Error:", "e: ")):
            failure = s
        if s == key:
            count += int(pos > 0)
            continue
        match = LOCATION.search(s) if "." in s and any(c in s for c in ":(第") else None
        here = ":".join(match.groups()) if match else ""
        if here:
            nearby, near_line = here, pos
        for rank, pattern, row in RULES:
            if rank <= score or not pattern.search(s):
                continue
            score, fields, key, first, count = rank, row, s, pos, 1
            location = here
            if not here and pos and pos - near_line <= 8 and (
                (row[0] in ("method", "dsl") and ".gradle" in nearby) or
                (row[0] == "exported" and nearby.startswith("AndroidManifest.xml:"))
            ):
                location = nearby
    if not numbered:
        first = 0
    code, _, category, _, title, fix, title_en, fix_en = fields
    # Build shareable text exclusively from bundled phrases and numeric counters.
    zh = f"APK Forge · {code}\n{title}\n建议先做 · {fix}"
    en = f"APK Forge · {code}\n{title_en}\nTry this · {fix_en}"
    if first:
        zh += f"\n构建日志第 {first} 行"
        en += f"\nbuild.log line {first}"
    if count > 1:
        zh += f" · 同一条出现 {count} 次"
        en += f" · {count} occurrences"
    return dict(category=category, code=code, title=title, fix=fix, titleEn=title_en,
                fixEn=fix_en, location=location, logLine=first, count=count,
                detail=redact(key or failure or message)[:1500], shareZh=zh, shareEn=en, score=score)


def diagnose_job(path, tail, message, capped):
    """Analyse the saved transcript, plus the separate live tail when disk logging stopped."""
    if path:
        try:
            with path.open(encoding="utf8", errors="replace") as stream:
                saved = diagnose(stream, message)
            if not capped:
                return saved
            recent = diagnose(tail, message, numbered=False)
            return recent if recent["score"] > saved["score"] else saved
        except OSError:
            pass
    return diagnose(tail, message, numbered=False)
