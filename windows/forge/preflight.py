"""Import-time, non-executing inspection. Actual resolution belongs to trusted Gradle."""
def inspect(project, env, runtime=None):
    issues = project["issues"]
    checks = []
    def add(key, state, detail):
        checks.append(dict(key=key, state=state, detail=detail))
    add("archive", "pass", "Validated working copy")
    add("project", "missing" if issues else "pass", project["kind"])
    add("jdk", "pass" if env["java"] else "missing", str(env["java"] or ""))
    add("gradle", "pass" if env["launcher"] else "missing", env["gradle"])
    add("sdk", "missing" if not env["platforms"] or any(x.startswith("platforms;") for x in env["missing"]) else "pass", ", ".join(env["platforms"]))
    add("build_tools", "missing" if not env["tools"] or any(x.startswith("build-tools;") for x in env["missing"]) else "pass", ", ".join(env["tools"]))
    add("space", "pass" if env["free"] >= 512 else "missing", f'{env["free"]} MiB')
    add("compatibility", "missing" if env["errors"] else "pending" if env["warnings"] else "pass", "Static compatibility check")
    add("runtime", "pass" if runtime is True else "missing" if runtime is False else "pending", "Trusted local tool executables launched" if runtime is True else "Local tool launch failed" if runtime is False else "Local tool launch not yet tested")
    add("dependencies", "pending", "Resolved by the trusted Gradle task graph")
    add("execution", "pending", "Compiler and runtime execution require a real build")
    add("verification", "pending", "APK validation and signature")
    return dict(schema=2, phase="static", state="blocked" if issues else "needs_tools" if env["errors"] or any(c["state"]=="missing" for c in checks) else "ready_for_build", checks=checks, missing=env["install"], issues=issues, errors=env["errors"], warnings=project["warnings"]+env["warnings"])
