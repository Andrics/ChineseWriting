#!/usr/bin/env python3
"""Prints the images of a directory as base64, so that they can be looked at from the build log."""

import base64
import pathlib
import sys

for path in sorted(pathlib.Path(sys.argv[1]).glob("*.png")):
    print(f"SCREENSHOT {path.stem} {base64.b64encode(path.read_bytes()).decode()}")
