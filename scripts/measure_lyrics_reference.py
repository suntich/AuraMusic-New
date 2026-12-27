#!/usr/bin/env python3
"""Measure geometry from the supplied Apple Music reference stills.

This measures ink/luminance bounding boxes from the JPEG screenshots, not dp/sp
or animation values. Run from the repository root:

    python3 scripts/measure_lyrics_reference.py \
      --lyric-12 docs/ref-screens/Screenshot_2026-12-19-19-41-06-83_149003a2d400f6adb210d7e357a3a646.jpg \
      --lyric-17 docs/ref-screens/Screenshot_2026-12-19-20-02-34-53_149003a2d400f6adb210d7e357a3a646.jpg \
      --cover-16 docs/ref-screens/Screenshot_2026-12-19-20-00-07-14_149003a2d400f6adb210d7e357a3a646.jpg
"""
from __future__ import annotations

import argparse
from glob import glob
from pathlib import Path

from PIL import Image


def gray_rows(path: Path):
    im = Image.open(path).convert("L")
    w, h = im.size
    px = im.load()
    rows = [[px[x, y] for x in range(w)] for y in range(h)]
    return im, w, h, rows


def row_groups(rows, x0, x1, y0, y1, threshold, minimum, gap=1):
    hits = [y for y in range(y0, y1)
            if sum(1 for v in rows[y][x0:x1] if v >= threshold) >= minimum]
    groups = []
    if not hits:
        return groups
    start = prev = hits[0]
    for y in hits[1:]:
        if y > prev + gap:
            groups.append((start, prev + 1))
            start = y
        prev = y
    groups.append((start, prev + 1))
    return groups


def bbox(rows, x0, x1, y0, y1, threshold):
    pts = [(x, y) for y in range(y0, y1) for x in range(x0, x1) if rows[y][x] >= threshold]
    if not pts:
        return None
    return (min(x for x, _ in pts), min(y for _, y in pts),
            max(x for x, _ in pts) + 1, max(y for _, y in pts) + 1)


def lyric_metrics(path: Path):
    im, w, h, rows = gray_rows(path)
    rgb = Image.open(path).convert("RGB")
    print(f"\nLyric still: {path.name} {w}x{h}")
    groups = row_groups(rows, 0, w, int(.22 * h), int(.44 * h), 180, 6)
    print("active_line_ink_groups:", groups)
    for i, (a, b) in enumerate(groups):
        print(f"  line{i}_bbox:", bbox(rows, 0, w, a, b, 180))
    last = groups[-1][1]
    trans = row_groups(rows, 0, int(.85 * w), last + 6, min(h, last + 100), 45, 8)
    print("translation_candidate_groups:", trans[:3])
    if trans:
        a, b = trans[0]
        print("translation_bbox_t45:", bbox(rows, 0, int(.85 * w), a, b, 45))
    text_right = int(.72 * w)
    print("title_bbox_t180:", bbox(rows, 160, text_right, int(.115 * h), int(.142 * h), 180))
    print("artist_bbox_t80:", bbox(rows, 160, text_right, int(.143 * h), int(.160 * h), 80))
    # Small cover is a rounded, dark-blending image; report the high-contrast
    # envelope only (the dark lower edge is not separable reliably).
    bg = rgb.getpixel((20, int(.15 * h)))
    pts = []
    for y in range(int(.06 * h), int(.20 * h)):
        for x in range(20, min(158, w)):
            r, g, b = rgb.getpixel((x, y))
            if abs(r - bg[0]) + abs(g - bg[1]) + abs(b - bg[2]) > 25:
                pts.append((x, y))
    if pts:
        x0, y0 = min(x for x, _ in pts), min(y for _, y in pts)
        x1, y1 = max(x for x, _ in pts) + 1, max(y for _, y in pts) + 1
        print("small_cover_color_envelope:", (x0, y0, x1, y1), "approx_width", x1 - x0)
    # Longest horizontal run at >=70 in the progress region gives the track;
    # >=140 gives the played fill inside that track.
    for threshold in (70, 140):
        best = (0, 0, 0, 0, 0)
        for y in range(int(.62 * h), int(.70 * h)):
            cur = start = 0
            for x in range(w):
                if rows[y][x] >= threshold:
                    if cur == 0:
                        start = x
                    cur += 1
                    if cur > best[0]:
                        best = (cur, start, y, start + cur, threshold)
                else:
                    cur = 0
            # contiguous rows are summarized below by caller-visible rows
        print(f"progress_longest_run_t{threshold}:", best)
    track_rows = []
    for y in range(int(.62 * h), int(.70 * h)):
        cur = start = 0
        longest = 0
        for x in range(w):
            if rows[y][x] >= 70:
                if cur == 0:
                    start = x
                cur += 1
                longest = max(longest, cur)
            else:
                cur = 0
        if longest > .60 * w:
            track_rows.append(y)
    if track_rows:
        print("progress_track_rows_t70:", track_rows[0], track_rows[-1] + 1, "thickness", len(track_rows))
    for x0, x1 in ((0, w // 3), (w // 3, 2 * w // 3), (2 * w // 3, w)):
        print("transport_ink_bbox_t200:", bbox(rows, x0, x1, int(.73 * h), int(.83 * h), 200))


def cover_metrics(path: Path):
    im, w, h, rows = gray_rows(path)
    print(f"\nCover still: {path.name} {w}x{h}")
    for name, x0, x1, y0, y1, t in (
        ("title_bbox_t235", 60, 380, 935, 1000, 235),
        ("artist_bbox_t235", 60, 380, 995, 1060, 235),
    ):
        print(name + ":", bbox(rows, x0, x1, y0, y1, t))
    # Track = longest run >=190 in progress rows; played segment >=245.
    track = []
    played = []
    for y in range(int(.60 * h), int(.66 * h)):
        cur = start = 0
        longest = 0
        for x in range(w):
            if rows[y][x] >= 190:
                if cur == 0:
                    start = x
                cur += 1
                longest = max(longest, cur)
            else:
                cur = 0
        if longest > .60 * w:
            track.append(y)
        cur = start = 0
        longest = 0
        for x in range(w):
            if rows[y][x] >= 245:
                if cur == 0:
                    start = x
                cur += 1
                if cur > longest:
                    played.append((cur, start, y, start + cur))
            else:
                cur = 0
    if track:
        print("progress_track_rows_t190:", track[0], track[-1] + 1,
              "thickness", len(track), "center_y", (track[0] + track[-1] + 1) / 2)
    if played:
        print("progress_played_longest_t245:", max(played))
    for x0, x1 in ((0, w // 3), (w // 3, 2 * w // 3), (2 * w // 3, w)):
        print("transport_ink_bbox_t220:", bbox(rows, x0, x1, int(.71 * h), int(.80 * h), 220))


def pick(pattern: str | None, fallback: str) -> Path | None:
    if pattern:
        return Path(pattern)
    matches = sorted(glob(fallback))
    return Path(matches[0]) if matches else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lyric-12")
    ap.add_argument("--lyric-17")
    ap.add_argument("--cover-16")
    args = ap.parse_args()
    sroot = "docs/ref-screens"
    for kind, pattern, fallback in (
        ("lyric", args.lyric_12, f"{sroot}/*2026-12-19-19-41-06*"),
        ("lyric", args.lyric_17, f"{sroot}/*2026-12-19-20-02-34*"),
        ("cover", args.cover_16, f"{sroot}/*2026-12-19-20-00-07*"),
    ):
        path = pick(pattern, fallback)
        if not path or not path.is_file():
            print(f"Unconfirmed: no {kind} image for {pattern or fallback}")
            continue
        if not path.resolve().is_relative_to(Path(sroot).resolve()):
            ap.error("Reference images must be inside docs/ref-screens")
        try:
            (lyric_metrics if kind == "lyric" else cover_metrics)(path)
        except (OSError, ValueError, IndexError, Image.DecompressionBombError):
            print(f"Unconfirmed: cannot measure {kind} image")


if __name__ == "__main__":
    main()
