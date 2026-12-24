#!/usr/bin/env python3
"""Fetch JustEdit's UI icons from Google's official Material Symbols set.

Style: Material Symbols Rounded, weight 500, fill 0, optical size 24 -
the premium rounded style used across Google's own apps, browsed at
https://fonts.google.com/icons . Material Symbols are licensed under
the Apache License 2.0 (Google LLC); see NOTICE.md.

Each icon is downloaded as the official Android vector drawable XML
that Google Fonts serves, the theme tint attribute is removed (the app
tints icons in code per theme), and an attribution comment is added.
No hand-drawn paths: every glyph is Google's published design.

Regenerate (needs network) with:
    python3 tools/fetch_material_icons.py
"""
import os
import re
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/res/drawable")
BASE = ("https://fonts.gstatic.com/s/i/short-term/release/"
        "materialsymbolsrounded/{name}/wght500/24px.xml")

# JustEdit drawable -> Material Symbols name (fallbacks tried in order).
ICONS = {
    "ic_back": ["arrow_back"],
    "ic_block": ["block"],
    "ic_dark": ["dark_mode"],
    "ic_devtools": ["build", "construction"],
    "ic_filter": ["filter_alt"],
    "ic_globe": ["language", "public"],
    "ic_terminal": ["terminal"],
    "ic_backup": ["cloud_upload", "backup"],
    "ic_cache": ["cached", "memory"],
    "ic_calendar": ["calendar_month"],
    "ic_case": ["match_case", "text_fields"],
    "ic_chart": ["bar_chart", "monitoring"],
    "ic_check": ["check"],
    "ic_chevron_right": ["chevron_right"],
    "ic_close": ["close"],
    "ic_code": ["code"],
    "ic_copy": ["content_copy"],
    "ic_cut": ["content_cut"],
    "ic_database": ["database"],
    "ic_dedupe": ["copy_all", "filter_list"],
    "ic_dots": ["more_vert"],
    "ic_down": ["expand_more", "keyboard_arrow_down"],
    "ic_edit": ["edit"],
    "ic_eye": ["visibility"],
    "ic_file": ["description", "draft"],
    "ic_file_code": ["code_blocks", "data_object", "integration_instructions"],
    "ic_folder": ["folder"],
    "ic_folder_open": ["folder_open"],
    "ic_font": ["format_size", "text_fields"],
    "ic_hash": ["tag"],
    "ic_help": ["help"],
    "ic_info": ["info"],
    "ic_menu": ["menu"],
    "ic_more": ["more_horiz"],
    "ic_new_file": ["note_add"],
    "ic_new_folder": ["create_new_folder"],
    "ic_palette": ["palette"],
    "ic_paste": ["content_paste"],
    "ic_pin": ["push_pin"],
    "ic_play": ["play_arrow"],
    "ic_plus": ["add"],
    "ic_properties": ["list_alt", "list"],
    "ic_recent": ["history"],
    "ic_redo": ["redo"],
    "ic_refresh": ["refresh"],
    "ic_reload": ["sync", "autorenew"],
    "ic_restore": ["cloud_download", "restore"],
    "ic_save": ["save"],
    "ic_save_as": ["save_as", "drive_file_rename_outline"],
    "ic_search": ["search"],
    "ic_select_all": ["select_all"],
    "ic_settings": ["settings"],
    "ic_share": ["share"],
    "ic_sort": ["sort"],
    "ic_storage": ["storage", "sd_storage"],
    "ic_trash": ["delete"],
    "ic_trim": ["ink_eraser", "backspace", "format_clear"],
    "ic_undo": ["undo"],
    "ic_up": ["expand_less", "keyboard_arrow_up"],
    "ic_update": ["download"],
    "ic_whitespace": ["space_bar", "format_space"],
    "ic_wrap": ["wrap_text"],
}


def fetch(name):
    request = urllib.request.Request(
        BASE.format(name=name),
        headers={"User-Agent": "JustEdit icon fetch (Apache-2.0 icons)"})
    with urllib.request.urlopen(request, timeout=20) as response:
        return response.read().decode("utf-8")


def main():
    os.makedirs(OUT, exist_ok=True)
    failed = []
    for drawable, candidates in sorted(ICONS.items()):
        xml = None
        used = None
        for candidate in candidates:
            try:
                xml = fetch(candidate)
                used = candidate
                break
            except Exception as error:  # 404 -> try the fallback name
                print(f"  {candidate}: {error}")
        if xml is None or "<vector" not in xml:
            failed.append(drawable)
            print(f"FAIL {drawable}: no candidate downloaded")
            continue
        # The app tints icons in code; drop Google's theme tint so the
        # two never fight. Keep autoMirrored on directional icons.
        xml = re.sub(r"\s*android:tint=\"\?attr/colorControlNormal\"", "", xml)
        header = ("<!-- Material Symbols Rounded \"" + used + "\" "
                  "(Google, Apache License 2.0), weight 500, fill 0, "
                  "24px.\n     Source: https://fonts.google.com/icons "
                  "- fetched by tools/fetch_material_icons.py.\n"
                  "     White fill; tinted in code per theme. -->\n")
        xml = xml.replace("<vector", header + "<vector", 1)
        with open(os.path.join(OUT, drawable + ".xml"), "w",
                  encoding="utf-8") as handle:
            handle.write(xml)
        print(f"wrote {drawable}.xml  <-  {used}")
    print(len(ICONS) - len(failed), "icons fetched")
    if failed:
        print("FAILED:", ", ".join(failed))
        sys.exit(1)


if __name__ == "__main__":
    main()
