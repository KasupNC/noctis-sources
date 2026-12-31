#!/usr/bin/env python3
"""Écrit version.json pour un APK : python3 scripts/version-json.py APK SORTIE [VERSION CODE]

La version vient de gradle.properties, les nouveautés de NOTES-DE-VERSION.md.
"""
import hashlib, json, os, re, sys

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
apk, out = sys.argv[1:3]
props = dict(l.strip().split("=", 1) for l in open(f"{root}/gradle.properties", encoding="utf-8") if "=" in l and not l.startswith("#"))
name, code = sys.argv[3:5] if len(sys.argv) > 4 else (props["noctis.versionName"], props["noctis.versionCode"])
section = re.search(rf"^## {re.escape(name)} .*?$(.*?)(?=^## |\Z)", open(f"{root}/NOTES-DE-VERSION.md", encoding="utf-8").read(), re.M | re.S)
if not section and len(sys.argv) <= 4:
    sys.exit(f"NOTES-DE-VERSION.md n'a pas de section pour la {name}.")
data = open(apk, "rb").read()
release = {
    "versionName": name, "versionCode": int(code), "file": os.path.basename(apk), "size": len(data),
    "sha256": hashlib.sha256(data).hexdigest(), "notes": re.findall(r"^- (.+)$", section[1], re.M) if section else [],
}
json.dump(release, open(out, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
