"""Import detectors return a framework name before considering nested native exports."""

import re


def detect(names, read):
    if "project.godot" in names or "godot-lib" in names:
        return "Godot"
    if "pubspec.yaml" in names and re.search(
        r"(?m)^\s*flutter\s*:", read("pubspec.yaml")
    ):
        return "Flutter"
    if any(n.startswith("capacitor.config.") for n in names):
        return "Capacitor"
    if "package.json" in names:
        pkg = read("package.json")
        for token, label in (
            ('"react-native"', "React Native"),
            ('"@capacitor/', "Capacitor"),
            ('"cordova', "Cordova"),
            ('"@cocos/', "Cocos"),
        ):
            if token in pkg:
                return label
    if "config.xml" in names and "<widget" in read("config.xml"):
        return "Cordova"
    if {"Assets", "ProjectSettings"} <= names or "unityLibrary" in names:
        return "Unity"
    if "project.json" in names and "cocos" in read("project.json").lower():
        return "Cocos"
    return None
