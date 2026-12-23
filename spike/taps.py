#!/usr/bin/env python3
"""Tap points on the running emulator and compare each hit with where that aim should land."""
import subprocess, re, time, os, sys, math
ADB=[os.path.expanduser('~/Library/Android/sdk/platform-tools/adb'),'-s','emulator-5554']
K=0.80  # half width of the view at 1 m, from the first correct tap
def hits():
    o=subprocess.run(ADB+['logcat','-d','-s','DOWNSIDE'],capture_output=True,text=True).stdout
    return re.findall(r'TAP at \(([-\d.]+),([-\d.]+),([-\d.]+)\) m, head \(([-\d.]+),([-\d.]+),([-\d.]+)\)',o)
MODE=sys.argv[1] if len(sys.argv)>1 else 'plain'
ok=0; pts=[(.2,.3),(.85,.45),(.5,.75),(.3,.35),(.7,.25),(.5,.5)]
for x,y in pts:
    n=len(hits()); t=time.time()
    if MODE=='controller':
        cmd=['tap','--source','controller','--hand','right','--x',str(x),'--y',str(y)]
    elif MODE=='longhold':
        cmd=['tap','--source','eye_hand','--x',str(x),'--y',str(y),'--hold-ms','1200']
    else:
        cmd=['tap','--source','eye_hand','--x',str(x),'--y',str(y)]
    if MODE=='twice':  # first pinch only moves the gaze, the second one is measured
        subprocess.run(['pico-cli','emulator','input']+cmd,capture_output=True); time.sleep(.5); n=len(hits())
    subprocess.run(['pico-cli','emulator','input']+cmd,capture_output=True)
    sent=time.time()
    while len(hits())==n and time.time()-sent<4: time.sleep(.1)
    h=hits()
    if len(h)==n: print(f'aim {x},{y}: NO TAP'); continue
    v=[float(q) for q in h[-1]]; d=[v[0]-v[3],v[1]-v[4],v[2]-v[5]]
    e=[(x-.5)*2*K,(.5-y)*2*K,-1]
    c=sum(a*b for a,b in zip(d,e))/math.dist(d,[0]*3)/math.dist(e,[0]*3)
    off=math.degrees(math.acos(min(1,c))); good=off<3; ok+=good
    print(f'aim {x},{y}: hit ({v[0]},{v[1]},{v[2]}) off by {off:.1f} deg, {"PASS" if good else "CHECK"}, log came {time.time()-sent:.1f}s after the command, {len(h)-n} tap(s)')
print(f'TAPS {ok} of {len(pts)} landed where aimed'); sys.exit(ok!=len(pts))
