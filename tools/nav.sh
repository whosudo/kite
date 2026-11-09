#!/usr/bin/env bash
# 用法: nav.sh <desc-or-text>  → dump UI, 找到匹配节点, 点中心
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
KEY="$1"
"$A" -s "$S" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
"$A" -s "$S" shell cat /sdcard/ui.xml > /tmp/ui.xml
python3 - "$KEY" << 'PY'
import sys, re, subprocess
key = sys.argv[1].lower()
xml = open('/tmp/ui.xml', encoding='utf-8').read()
nodes = re.findall(r'<node[^>]*>', xml)
best = None
for n in nodes:
    desc = (re.search(r'content-desc="([^"]*)"', n) or [None,''])[1] if re.search(r'content-desc="([^"]*)"', n) else ''
    txt = (re.search(r'text="([^"]*)"', n) or [None,''])[1] if re.search(r'text="([^"]*)"', n) else ''
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b: continue
    if key in desc.lower() or key in txt.lower():
        x1,y1,x2,y2 = map(int, b.groups())
        best = ((x1+x2)//2, (y1+y2)//2)
        break
if best:
    print("TAP", best[0], best[1])
    subprocess.run(['/home/sugar/Android/Sdk/platform-tools/adb','-s','emulator-5556','shell','input','tap',str(best[0]),str(best[1])])
else:
    print("NOT_FOUND", key)
PY