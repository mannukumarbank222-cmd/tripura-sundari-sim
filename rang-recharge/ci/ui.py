#!/usr/bin/env python3
"""ui.py <text|desc|any> <value> [last] : print the centre "x y" of a node in /sdcard dump, or nothing."""
import html, re, subprocess, sys
mode, val = sys.argv[1], sys.argv[2]
last = len(sys.argv) > 3 and sys.argv[3] == 'last'
subprocess.run(['adb', 'shell', 'uiautomator', 'dump', '/sdcard/ui.xml'], capture_output=True)
xml = subprocess.run(['adb', 'exec-out', 'cat', '/sdcard/ui.xml'], capture_output=True).stdout.decode('utf-8', 'replace')
hits = []
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r' content-desc="([^"]*)"', n)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b: continue
    t = html.unescape(t.group(1)) if t else ''; d = html.unescape(d.group(1)) if d else ''
    ok = (mode in ('text', 'any') and t == val) or (mode in ('desc', 'any') and d == val)
    if ok:
        x1, y1, x2, y2 = map(int, b.groups())
        if x2 > x1 and y2 > y1: hits.append((x1, y1, x2, y2))
if hits:
    x1, y1, x2, y2 = hits[-1] if last else hits[0]
    if len(sys.argv) > 3 and sys.argv[3] == 'bounds': print(x1, y1, x2, y2)
    else: print((x1 + x2) // 2, (y1 + y2) // 2)
