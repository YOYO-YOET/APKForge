"""Static hints only. Resolution is delegated to the actual Gradle configuration."""

import re


def inventory(text, catalog):
    entries = set(
        re.findall(
            r"""(?:implementation|api|classpath|compileOnly|runtimeOnly|kapt|ksp)\s*\(?\s*['"]([\w.-]+:[\w.-]+:[\w.+-]+)['"]""",
            text,
        )
    )
    for accessor in re.findall(r"\b(libs\.[\w.]+)", text):
        if accessor.startswith(("libs.versions.","libs.plugins.")):
            continue
        entries.add(accessor)
        alias=accessor.removeprefix("libs.")
        libraries=catalog.get("libraries",{})
        value=next((v for k,v in libraries.items() if re.sub("[-_]",".",k)==alias),None)
        if isinstance(value,str):
            entries.add(value)
        if isinstance(value,dict):
            module=value.get("module") or (str(value.get("group",""))+":"+str(value.get("name","")))
            version=value.get("version","")
            if isinstance(version,dict):
                version=catalog.get("versions",{}).get(version.get("ref",""),"")
            if isinstance(module,str) and re.fullmatch(r"[\w.-]+:[\w.-]+",module):
                entries.add(module+(":"+str(version) if version else ""))
    entries.update(re.findall(r"""(?:enforcedPlatform|platform)\s*\(\s*['"]([\w.-]+:[\w.-]+:[\w.+-]+)['"]""",text))
    repos = [
        name
        for name in (
            "google",
            "mavenCentral",
            "gradlePluginPortal",
            "mavenLocal",
            "maven",
        )
        if re.search(r"\b" + name + r"\s*[\(\{]", text)
    ]
    return dict(
        declarations=sorted(entries)[:120],
        repositories=repos,
        catalog=len(catalog.get("libraries", {})),
    )


def init_script(path):
    # Resolve the actual runtime graph of selected application variants, including flavors.
    path.write_text(
        """
gradle.taskGraph.whenReady { graph ->
    def requested = gradle.startParameter.taskNames
    def tasks = graph.allTasks
    println("FORGE_GRAPH " + tasks.size())
    tasks.findAll { requested.contains(it.path) }.each { task ->
        if (!task.project.plugins.hasPlugin("com.android.application")) {
            throw new GradleException("Requested module is not an Android application: " + task.path)
        }
        def suffix = task.name.replaceFirst('^(assemble|bundle)', '')
        def configs = task.project.configurations.findAll { c ->
            c.canBeResolved && c.name.toLowerCase().endsWith(suffix.toLowerCase()+"runtimeclasspath") &&
              !(c.name.toLowerCase() =~ /androidtest|unittest|testfixtures/)
        }
        configs.each { c ->
            println("FORGE_RESOLVE " + c.name)
            def graphResult = c.incoming.resolutionResult
            def errors = graphResult.allDependencies.findAll { it instanceof org.gradle.api.artifacts.result.UnresolvedDependencyResult }
            if (!errors.empty) {
                throw new GradleException("Could not resolve " + errors.first().attempted.displayName, errors.first().failure)
            }
            println("FORGE_COMPONENTS " + graphResult.allComponents.size())
        }
    }
    println("FORGE_READY")
}
""",
        encoding="utf8",
    )
