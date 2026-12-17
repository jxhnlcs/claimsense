#!/usr/bin/env bash
# Regenerates every diagram (LLD v1, flow maps, banner, HLD) and renders them to PNG at 2x.
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -z "${CHROME:-}" ]; then for c in "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" "/c/Program Files/Google/Chrome/Application/chrome.exe" "$(command -v google-chrome || true)"; do [ -x "$c" ] && CHROME="$c" && break; done; fi
PY="$(command -v py >/dev/null && echo py || echo python3)"
fileurl() { if command -v cygpath >/dev/null; then echo "file:///$(cygpath -m "$PWD/$1")"; else echo "file://$PWD/$1"; fi; }
winpath() { if command -v cygpath >/dev/null; then cygpath -m "$PWD/$1"; else echo "$PWD/$1"; fi; }
shot() { "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=2 --virtual-time-budget=4000 --window-size="$2,$3" --screenshot="$(winpath "$4")" "$(fileurl "$1")" 2>/dev/null; }
size() { $PY -c "import re,sys;m=re.search(r'viewBox=\"0 0 (\d+) (\d+)',open(sys.argv[1]).read());print(m[1],m[2])" "$1"; }
$PY architecture/draw_flows.py >/dev/null
for f in architecture/v*.svg architecture/flows/*.svg; do read w h < <(size "$f"); shot "$f" "$w" "$h" "${f%.svg}.png"; done
if [ -f assets/build.py ]; then
  bh=$($PY assets/build.py)
  shot assets/banner.html 1280 "$bh" assets/banner.png
  shot assets/hld.html 1200 500 assets/hld-light.png
fi
echo "rendered; now open every PNG and check it"
