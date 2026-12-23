# Two layers, drawn from the game's own picture: height lines bending round a hollow, and the amber marble.
import numpy as np
from PIL import Image
import os
S=1024; SS=2; n=S*SS
out=os.path.expanduser('~/dev/hackathons/downside/game/art'); os.makedirs(out,exist_ok=True)
y,x=np.mgrid[0:n,0:n]/n
def smooth(a,b,v): t=np.clip((v-a)/(b-a),0,1); return t*t*(3-2*t)
# lines: a field that falls toward the marble at lower middle
r=np.hypot(x-.5,(y-.50))
h=(1-y)*8.0+2.3*np.exp(-((x-.5)/.19)**2)*smooth(.02,.55,y)*(1-.55*smooth(.62,1.,y))
g=np.hypot(*np.gradient(h))+1e-9
d=np.abs((h+.5)%1-.5)/g
w=np.where(np.round(h)%3==0,9,5)*SS
L=1-smooth(w*.5,w*.5+2*SS,d)
t=np.clip(1-y,0,1)[...,None]
line=np.array([255,122,36])*(1-t)+np.array([240,228,206])*t
glow=np.exp(-(r/.23)**2)[...,None]
bg=np.array([9,15,22])*(.8+.5*t)+np.array([150,66,14])*glow*.75
im=bg*(1-L[...,None])+line*L[...,None]
Image.fromarray(np.clip(im,0,255).astype('uint8')).resize((S,S),Image.LANCZOS).save(out+'/icon_back.png')
# marble
R=.205; px,py=(x-.5)/R,-(y-.50)/R; rr=np.hypot(px,py); z=np.sqrt(np.clip(1-rr**2,0,1))
a=.55; qx,qy=px*np.cos(a)-py*np.sin(a),px*np.sin(a)+py*np.cos(a)
tw=qy*2.4; u=np.abs(qx*np.cos(tw)+.0); core=(1-smooth(.15,.24,u))*(1-smooth(.72,.88,np.abs(qy)))
th=(1-smooth(.02,.05,np.abs(u-.36)))*(1-smooth(.5,.7,np.abs(qy)))
glass=np.array([188,66,10])*(.35+.75*z[...,None])+np.array([255,150,50])*(np.clip(-py,0,1)**2*.5)[...,None]
c=glass*(1-core[...,None])+np.array([255,196,84])*core[...,None]
c=c*(1-th[...,None]*.85)+np.array([255,244,222])*th[...,None]*.85
hl=np.exp(-(((px+.38)/.2)**2+((py-.48)/.13)**2)); c=c*(1-hl[...,None])+255*hl[...,None]
al=(1-smooth(.985,1.0,rr))*255
Image.fromarray(np.dstack([np.clip(c,0,255),al]).astype('uint8'),'RGBA').resize((S,S),Image.LANCZOS).save(out+'/icon_front.png')
b=Image.open(out+'/icon_back.png').convert('RGBA'); b.alpha_composite(Image.open(out+'/icon_front.png')); b.convert('RGB').save(out+'/icon_flat.png')
b.resize((400,400)).convert('RGB').save('/private/tmp/claude-501/s/789041839206/scratchpad/icon.png')
