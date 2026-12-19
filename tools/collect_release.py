#!/usr/bin/env python3
"""Copy the release APK into dist/ with a readable name, write dist/NOTES.md from CHANGELOG.md, and write
dist/update.json for the built-in Updater (package, versionCode, file name, SHA-256 and size).

Since 3.0 all official modules are built into the single Dynamic Island APK, so there is one APK per
release. (Third-party add-on modules are installed separately through the module system and are not
built from this repository.)

    python3 tools/collect_release.py 3.0.0 dist
"""
import hashlib, json, pathlib, re, shutil, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
version, out = sys.argv[1], ROOT / sys.argv[2]
out.mkdir(parents=True, exist_ok=True)

app_version = re.search(r'versionName\s*=\s*"([^"]+)"', (ROOT / "app/build.gradle.kts").read_text()).group(1)
if app_version != version:
    sys.exit(f"Tag v{version} doesn't match the app's versionName {app_version}")


def gradle(path, key):
    return re.search(rf'{key}\s*=\s*"?([^"\n]+)"?', (ROOT / path).read_text()).group(1).strip()


apps = []


def add(src, name, package, version_code, version_name, file):
    shutil.copy(src, out / file)
    data = (out / file).read_bytes()
    apps.append({"package": package, "name": name, "versionCode": int(version_code), "versionName": version_name,
                 "file": file, "sha256": hashlib.sha256(data).hexdigest(), "size": len(data)})


add(ROOT / "app/build/outputs/apk/release/app-release.apk", "Dynamic Island", gradle("app/build.gradle.kts", "applicationId"),
    gradle("app/build.gradle.kts", "versionCode"), version, f"DynamicIsland-v{version}.apk")

# Sanity: every official module is a library now; no module APKs should be shipped.
for mod in json.loads((ROOT / "docs/features.json").read_text(encoding="utf-8"))["modules"]:
    build = ROOT / "modules" / mod["id"] / "build.gradle.kts"
    if build.exists() and "com.android.application" in build.read_text(encoding="utf-8"):
        sys.exit(f"Official module '{mod['id']}' is still an application module; it should be a library built into :app")

log = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
m = re.search(rf"^## {re.escape(version)}\b.*?$(.*?)(?=^## |\Z)", log, re.M | re.S)
notes = (m.group(1).strip() if m else "") + "\n\n**Install:** download `DynamicIsland-v%s.apk`. Guide: docs/INSTALL.md" % version
(out / "NOTES.md").write_text(notes, encoding="utf-8")
(out / "update.json").write_text(json.dumps({"schema": 1, "release": version, "tag": f"v{version}",
    "notes": m.group(1).strip() if m else "", "apps": apps}, indent=1), encoding="utf-8")
print("\n".join(sorted(p.name for p in out.iterdir())))
