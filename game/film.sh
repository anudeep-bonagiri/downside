#!/bin/bash
# Film the running game while pinching. Usage: film.sh out.mp4 seconds "x,y@t" "x,y@t" ...
A="$HOME/Library/Android/sdk/platform-tools/adb -s emulator-5554"; OUT=$1; T=$2; shift 2
rm -f "$OUT"; pico-cli capture record --out "$OUT" -t $T --replace >/dev/null 2>&1 & R=$!
sleep 1.5; S=$(python3 -c 'import time;print(time.time())')
for p in "$@"; do xy=${p%@*}; at=${p#*@}
  python3 -c "import time;d=$S+$at-time.time();time.sleep(max(0,d))"
  $A shell am broadcast -a com.downside.PINCH --ef x ${xy%,*} --ef y ${xy#*,} >/dev/null; done
wait $R; ls -la "$OUT" | awk '{print $5,$9}'
