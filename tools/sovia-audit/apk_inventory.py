#!/usr/bin/env python3
"""Collect reproducible APK evidence; never infer legal clearance from filenames."""
import argparse
import hashlib
import json
import re
import zipfile
from pathlib import Path

CHUNK = 1024 * 1024
NATIVE = re.compile(r"lib/([^/]+)/([^/]+[.]so)$")
NOTICE = re.compile(r"(^|/)(license|licence|copying|notice|third[-_ ]party)([./_-]|$)", re.I)
REVIEW_TERMS = {
    "newpipe": "Extractor licence and actual linkage",
    "innertubex": "Extractor licence and actual linkage",
    "ffmpeg": "Exact decoder artifact, configuration, codecs and licence terms",
    "jamesdsp": "Vendored mixed-licence DSP and static linkage",
    "libusb": "LGPL source, modification and relinking requirements",
}

def sha256(stream):
    digest = hashlib.sha256()
    for block in iter(lambda: stream.read(CHUNK), b""):
        digest.update(block)
    return digest.hexdigest()

def file_hash(path):
    with path.open("rb") as handle:
        return sha256(handle)

def collect(apk, dependencies, revision):
    native = []
    notices = []
    with zipfile.ZipFile(apk) as archive:
        entries = archive.infolist()
        names = set()
        for entry in entries:
            if entry.filename in names:
                raise ValueError("Duplicate APK ZIP entry: " + entry.filename)
            names.add(entry.filename)
            match = NATIVE.fullmatch(entry.filename)
            if match:
                with archive.open(entry) as handle:
                    digest = sha256(handle)
                native.append({
                    "path": entry.filename,
                    "abi": match.group(1),
                    "library": match.group(2),
                    "sha256": digest,
                    "bytes": entry.file_size,
                    "license_status": "REVIEW_REQUIRED",
                })
            elif not entry.is_dir() and NOTICE.search(entry.filename):
                notices.append(entry.filename)
    text = dependencies.read_text(encoding="utf-8")
    evidence = []
    for term, reason in REVIEW_TERMS.items():
        matches = [line.strip() for line in text.splitlines() if term in line.lower()]
        evidence.append({"term": term, "matches": list(dict.fromkeys(matches)),
                         "review": reason, "status": "REVIEW_REQUIRED"})
    return {
        "schema": 1,
        "revision": revision,
        "apk": {"name": apk.name, "bytes": apk.stat().st_size, "sha256": file_hash(apk)},
        "runtime_dependency_report_sha256": file_hash(dependencies),
        "native_libraries": sorted(native, key=lambda x: x["path"]),
        "notice_entry_names": sorted(notices),
        "dependency_review": evidence,
        "clearance": "NOT_ESTABLISHED",
        "limitations": [
            "Static linkage does not necessarily appear as a separate APK ZIP entry.",
            "Dependency name matches and packaged notice names do not determine licensing.",
            "An absent match is not evidence that a component is absent or cleared.",
            "Source provenance, complete transitive licences, build flags and rights require review.",
        ],
    }

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--dependencies", required=True, type=Path)
    parser.add_argument("--revision", required=True)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    result = collect(args.apk, args.dependencies, args.revision)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print("APK inventory: %d native entries; licence clearance NOT_ESTABLISHED" %
          len(result["native_libraries"]))

if __name__ == "__main__":
    main()
