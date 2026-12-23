#!/usr/bin/env python3
"""RETIRED - do not run.

JustEdit's UI icons are no longer hand-drawn. They are Google's
official Material Symbols Rounded set (Apache License 2.0), fetched
by tools/fetch_material_icons.py into app/src/main/res/drawable/.
Running the old generator would overwrite those premium icons with
the previous hand-drawn polygons, so this file is now just a pointer.
"""
import sys

print("Retired: use tools/fetch_material_icons.py instead.")
sys.exit(1)
