#!/usr/bin/env python3
"""Generate JustEdit original vector drawable icons (res/drawable/ic_*.xml).

Simple clean geometric 24dp icons, white fill (tinted in code per theme).
Paths use only M/L/Z (circles are polygon approximations) so aapt accepts
them everywhere. Regenerate with: python3 tools/gen_vector_icons.py
"""
import math
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/res/drawable")


def fmt(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s else "0"


def poly(pts):
    return "M" + "L".join(f"{fmt(x)},{fmt(y)}" for x, y in pts) + "Z"


def rect(x, y, w, h):
    return poly([(x, y), (x + w, y), (x + w, y + h), (x, y + h)])


def circle(cx, cy, r, n=16):
    return poly([(cx + r * math.cos(2 * math.pi * i / n),
                  cy + r * math.sin(2 * math.pi * i / n)) for i in range(n)])


def ring(cx, cy, r_out, r_in):
    return circle(cx, cy, r_out) + circle(cx, cy, r_in)


def bar(x1, y1, x2, y2, w):
    """Thick line segment as a polygon."""
    dx, dy = x2 - x1, y2 - y1
    length = math.hypot(dx, dy) or 1
    nx, ny = -dy / length * w / 2, dx / length * w / 2
    return poly([(x1 + nx, y1 + ny), (x2 + nx, y2 + ny),
                 (x2 - nx, y2 - ny), (x1 - nx, y1 - ny)])


def chevron(cx, cy, size, w, direction):
    """direction: -1 left, +1 right, 0 up (rotate), 2 down."""
    if direction in (-1, 1):
        tip = (cx + direction * size / 2, cy)
        a = (cx - direction * size / 2, cy - size / 2)
        b = (cx - direction * size / 2, cy + size / 2)
    elif direction == 0:
        tip = (cx, cy - size / 2)
        a = (cx - size / 2, cy + size / 2)
        b = (cx + size / 2, cy + size / 2)
    else:
        tip = (cx, cy + size / 2)
        a = (cx - size / 2, cy - size / 2)
        b = (cx + size / 2, cy - size / 2)
    return bar(a[0], a[1], tip[0], tip[1], w) + bar(tip[0], tip[1], b[0], b[1], w)


DOC = poly([(6, 3), (14, 3), (18, 7), (18, 21), (6, 21)]) \
    + poly([(14, 3), (14, 7), (18, 7)])
DOC_HOLE = rect(8.5, 5.5, 3.5, 13)  # not used; docs are outline style below

ICONS = {
    "ic_menu": rect(4, 6, 16, 2) + rect(4, 11, 16, 2) + rect(4, 16, 16, 2),
    "ic_dots": circle(12, 5, 1.8) + circle(12, 12, 1.8) + circle(12, 19, 1.8),
    "ic_folder": poly([(3, 6), (9, 6), (11, 8), (21, 8), (21, 18), (3, 18)]),
    "ic_folder_open": poly([(3, 6), (9, 6), (11, 8), (21, 8), (19.5, 18),
                            (4.5, 18), (3, 10)]),
    "ic_file": poly([(6, 3), (14, 3), (18, 7), (18, 21), (6, 21)]),
    "ic_file_code": poly([(6, 3), (14, 3), (18, 7), (18, 21), (6, 21)])
        + chevron(10.2, 13.5, 5.5, 1.7, -1)
        + chevron(14.8, 13.5, 5.5, 1.7, 1),
    "ic_new_file": poly([(6, 3), (14, 3), (18, 7), (18, 21), (6, 21)])
        + rect(11.1, 10, 1.8, 7) + rect(8.5, 12.6, 7, 1.8),
    "ic_save": poly([(5, 4), (16, 4), (19, 7), (19, 20), (5, 20)])
        + rect(8, 4, 7, 5) + rect(8, 14, 8, 6),
    "ic_save_as": poly([(5, 4), (16, 4), (19, 7), (19, 20), (5, 20)])
        + rect(8, 4, 7, 5) + rect(11.1, 12.5, 1.8, 5.5)
        + rect(9.25, 14.35, 5.5, 1.8),
    "ic_reload": ring(12, 12, 7.5, 5.6)
        + poly([(12, 2.5), (17, 6.5), (11, 7.5)]),
    "ic_refresh": ring(12, 12, 7.5, 5.6)
        + poly([(12, 2.5), (17, 6.5), (11, 7.5)]),
    "ic_edit": poly([(4, 20), (5.2, 15.8), (16.6, 4.4), (19.6, 7.4),
                     (8.2, 18.8)])
        + poly([(14.8, 6.2), (17.8, 9.2), (19.6, 7.4), (16.6, 4.4)]),
    "ic_share": circle(6, 12, 2.6) + circle(17.5, 5.5, 2.6)
        + circle(17.5, 18.5, 2.6)
        + bar(8.2, 10.8, 15.3, 6.7, 1.8) + bar(8.2, 13.2, 15.3, 17.3, 1.8),
    "ic_close": bar(6, 6, 18, 18, 2.1) + bar(18, 6, 6, 18, 2.1),
    "ic_undo": poly([(9, 5), (4, 10), (9, 15), (9, 11.5), (14, 11.5),
                     (17, 14.5), (17, 19), (19.5, 19), (19.5, 14),
                     (16, 9.5), (9, 9.5)]),
    "ic_redo": poly([(15, 5), (20, 10), (15, 15), (15, 11.5), (10, 11.5),
                     (7, 14.5), (7, 19), (4.5, 19), (4.5, 14),
                     (8, 9.5), (15, 9.5)]),
    "ic_cut": ring(7, 7, 3.2, 1.6) + ring(7, 17, 3.2, 1.6)
        + bar(9.2, 8.8, 19, 17.5, 1.8) + bar(9.2, 15.2, 19, 6.5, 1.8),
    "ic_copy": rect(9, 9, 11, 12) + poly([(5, 15), (5, 3), (15, 3),
                                          (15, 6), (8, 6), (8, 15)]),
    "ic_paste": rect(6, 5, 12, 16) + rect(9, 3, 6, 4),
    "ic_select_all": rect(4, 4, 6, 2) + rect(14, 4, 6, 2)
        + rect(4, 18, 6, 2) + rect(14, 18, 6, 2)
        + rect(4, 4, 2, 6) + rect(4, 14, 2, 6)
        + rect(18, 4, 2, 6) + rect(18, 14, 2, 6),
    "ic_search": ring(10.5, 10.5, 6.5, 4.7) + bar(15.2, 15.2, 20.5, 20.5, 2.4),
    "ic_settings": rect(4, 6.2, 16, 1.9) + rect(4, 11, 16, 1.9)
        + rect(4, 15.8, 16, 1.9)
        + circle(15.5, 7.15, 2.7) + circle(8.5, 11.95, 2.7)
        + circle(16.5, 16.75, 2.7),
    "ic_info": ring(12, 12, 8.6, 6.9) + circle(12, 8.2, 1.5)
        + rect(10.9, 11, 2.2, 6),
    "ic_help": ring(12, 12, 8.6, 6.9)
        + poly([(9.6, 9.2), (11, 7.6), (13.4, 7.6), (14.8, 9.4),
                (14.2, 11.2), (12.9, 12.2), (12.9, 13.6), (11.1, 13.6),
                (11.1, 11.4), (12.7, 10.2), (12.6, 9.3), (11.2, 9.3),
                (10.6, 10.3)])
        + circle(12, 16.4, 1.4),
    "ic_storage": poly([(5, 5), (19, 5), (19, 19), (5, 19)])
        + rect(7.5, 7.5, 9, 2) + rect(7.5, 11, 9, 2) + rect(7.5, 14.5, 5, 2),
    "ic_database": poly([(12, 3), (19, 5.5), (19, 18.5), (12, 21),
                         (5, 18.5), (5, 5.5)])
        + rect(5, 9.6, 14, 1.7) + rect(5, 14, 14, 1.7),
    "ic_pin": poly([(14.5, 3.5), (20.5, 9.5), (17.5, 10.5), (15, 13),
                    (15.5, 17.5), (13.5, 18.5), (10.5, 14), (6, 18.5),
                    (5.5, 18), (10, 13.5), (5.5, 10.5), (6.5, 8.5),
                    (11, 9), (13.5, 6.5)]),
    "ic_recent": ring(12, 12, 8.6, 6.9)
        + bar(12, 7.5, 12, 12.5, 2) + bar(12, 12.5, 15.8, 14.5, 2),
    "ic_code": chevron(7.5, 12, 8, 2.2, -1) + chevron(16.5, 12, 8, 2.2, 1)
        + bar(13.8, 5, 10.2, 19, 2),
    "ic_wrap": rect(4, 5.5, 13, 2) + rect(4, 10, 10, 2)
        + poly([(15.5, 13.5), (19.5, 17.5), (15.5, 21.5), (15.5, 18.6),
                (6, 18.6), (6, 15.8), (15.5, 15.8)]),
    "ic_hash": bar(9.5, 4, 8, 20, 2) + bar(16.5, 4, 15, 20, 2)
        + rect(4, 8.6, 16, 2) + rect(4, 13.4, 16, 2),
    "ic_eye": poly([(2.5, 12), (6.5, 6), (12, 4.6), (17.5, 6), (21.5, 12),
                    (17.5, 18), (12, 19.4), (6.5, 18)])
        + poly([(5.2, 12), (8, 8.2), (12, 7.2), (16, 8.2), (18.8, 12),
                (16, 15.8), (12, 16.8), (8, 15.8)])
        + circle(12, 12, 2.6),
    "ic_whitespace": poly([(5, 9), (7, 9), (7, 14), (17, 14), (17, 9),
                           (19, 9), (19, 16), (5, 16)]),
    "ic_font": poly([(5, 5), (19, 5), (19, 8), (13.4, 8), (13.4, 19),
                     (10.6, 19), (10.6, 8), (5, 8)]),
    "ic_palette": circle(12, 12, 8.6)
        + circle(8.4, 9.4, 1.7) + circle(13.4, 7.6, 1.7)
        + circle(16.4, 11.4, 1.7) + circle(9, 15.6, 2.1),
    "ic_calendar": rect(4, 6, 16, 14) + rect(7, 3.5, 2.2, 5)
        + rect(14.8, 3.5, 2.2, 5) + rect(6.5, 10, 11, 2),
    "ic_sort": bar(5, 5, 5, 17, 2) + poly([(2.8, 15), (7.2, 15), (5, 19.5)])
        + rect(10, 6, 10, 2) + rect(10, 11, 7, 2) + rect(10, 16, 4.5, 2),
    "ic_dedupe": rect(8, 8, 12, 12)
        + poly([(4, 16), (4, 4), (16, 4), (16, 6.5), (6.5, 6.5), (6.5, 16)]),
    "ic_trim": ring(7, 7, 3.2, 1.6) + ring(7, 17, 3.2, 1.6)
        + bar(9.2, 8.8, 19, 17.5, 1.8) + bar(9.2, 15.2, 19, 6.5, 1.8)
        + rect(15, 3.5, 6, 1.8),
    "ic_case": bar(5, 18, 9, 6, 2) + bar(9, 6, 13, 18, 2)
        + rect(6.4, 13.6, 5.2, 1.8)
        + bar(14.5, 17, 17.5, 10, 1.7) + bar(17.5, 10, 20.5, 17, 1.7)
        + rect(15.9, 14.4, 3.2, 1.5),
    "ic_chart": rect(4, 4, 2, 16) + rect(4, 18, 16, 2)
        + rect(8, 12, 2.6, 6) + rect(12, 8.5, 2.6, 9.5)
        + rect(16, 5.5, 2.6, 12.5),
    "ic_check": poly([(9.2, 16.6), (4.6, 12), (6.4, 10.2), (9.2, 13),
                      (17.6, 4.6), (19.4, 6.4)]),
    "ic_back": bar(19, 11, 8, 11, 2.2)
        + poly([(11.5, 5.5), (5, 12), (11.5, 18.5), (13.2, 16.8),
                (9.2, 12), (13.2, 7.2)]),
    "ic_up": chevron(12, 12, 10, 2.4, 0),
    "ic_down": chevron(12, 12, 10, 2.4, 2),
    "ic_plus": rect(10.9, 5, 2.2, 14) + rect(5, 10.9, 14, 2.2),
    "ic_trash": rect(5, 6.5, 14, 2)
        + poly([(7, 8.5), (17, 8.5), (16.2, 20), (7.8, 20)])
        + rect(9.5, 3.8, 5, 2)
        + rect(10.2, 11, 1.6, 6) + rect(13, 11, 1.6, 6),
    "ic_properties": rect(5, 6, 3, 2.2) + rect(10, 6, 9, 2.2)
        + rect(5, 11, 3, 2.2) + rect(10, 11, 9, 2.2)
        + rect(5, 16, 3, 2.2) + rect(10, 16, 6, 2.2),
    "ic_chevron_right": chevron(12, 12, 9, 2.4, 1),
    "ic_backup": poly([(12, 4), (17, 9.5), (14.2, 9.5), (14.2, 15),
                       (9.8, 15), (9.8, 9.5), (7, 9.5)])
        + rect(5, 17.5, 14, 2.2),
    "ic_restore": poly([(12, 15), (7, 9.5), (9.8, 9.5), (9.8, 4),
                        (14.2, 4), (14.2, 9.5), (17, 9.5)])
        + rect(5, 17.5, 14, 2.2),
    "ic_cache": poly([(4, 8), (12, 4.5), (20, 8), (20, 16), (12, 19.5),
                      (4, 16)])
        + rect(4, 10.6, 16, 1.8),
    "ic_new_folder": poly([(3, 6), (9, 6), (11, 8), (21, 8), (21, 18),
                           (3, 18)])
        + rect(11.1, 10.5, 1.8, 6) + rect(9, 12.6, 6, 1.8),
    "ic_more": circle(5, 12, 1.8) + circle(12, 12, 1.8) + circle(19, 12, 1.8),
}

# Icons whose inner shapes are holes (even-odd fill).
EVEN_ODD = {"ic_search", "ic_info", "ic_help", "ic_recent", "ic_cut",
            "ic_trim", "ic_eye", "ic_palette", "ic_reload", "ic_refresh",
            "ic_file_code", "ic_new_file", "ic_save", "ic_save_as",
            "ic_paste", "ic_new_folder", "ic_storage", "ic_database",
            "ic_cache", "ic_calendar", "ic_trash"}

TEMPLATE = """<?xml version="1.0" encoding="utf-8"?>
<!-- JustEdit original icon, generated by tools/gen_vector_icons.py.
     White fill; tinted in code per theme. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFF"{fill_type}
        android:pathData="{path}"/>
</vector>
"""


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, path in sorted(ICONS.items()):
        fill_type = '\n        android:fillType="evenOdd"' \
            if name in EVEN_ODD else ""
        with open(os.path.join(OUT, name + ".xml"), "w") as f:
            f.write(TEMPLATE.format(path=path, fill_type=fill_type))
        print("wrote", name + ".xml")
    print(len(ICONS), "icons")


if __name__ == "__main__":
    main()
