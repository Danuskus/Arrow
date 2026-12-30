#!/usr/bin/env python3
"""Check the actual Android packages for unintended tester features."""
import argparse
from pathlib import Path
from zipfile import ZipFile


ASSET = "assets/arrow-tests.json"
QUESTIONS = Path(__file__).resolve().parents[1] / "app/src/debug" / ASSET
TEST_ONLY = ("ArrowReleaseChecklist", "arrow_checklist", "Release checklist",
             "arrow-tests.json", "release_tests_", "ArrowTestReport", "Copy Arrow ",
             "StreamFacts", "DecodedFrame", "Resolution readout")
SHARED = ("ArrowTutorialActivity", "arrow_tutorial", "pref_debug_info")


def check(path, tester):
    with ZipFile(path) as apk:
        names = apk.namelist()
        if (ASSET in names) != tester:
            raise ValueError(f"{path} has the wrong checklist assets")
        if tester and apk.read(ASSET) != QUESTIONS.read_bytes():
            raise ValueError("Tester APK questions do not match the current source")

        found = set()
        for name in names:
            if not name.endswith((".dex", ".arsc", ".xml")):
                continue
            data = apk.read(name)
            for token in TEST_ONLY + SHARED:
                if any(token.encode(encoding) in data for encoding in ("utf-8", "utf-16-le")):
                    found.add(token)
                    if not tester and token in TEST_ONLY:
                        raise ValueError(f"Tester content in {path} at {name} ({token})")
        missing = set(SHARED + (TEST_ONLY if tester else ())) - found
        if missing:
            raise ValueError(f"Missing expected package entries in {path} ({sorted(missing)})")
        print("Tester" if tester else "Public", "APK passed", path.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tester_apk", type=Path)
    parser.add_argument("public_apk", type=Path)
    args = parser.parse_args()
    check(args.tester_apk, True)
    check(args.public_apk, False)
