#!/usr/bin/env python3
"""The signs that lie on the land of the 3D map: what a tile yields, and its resource. art/ground/<name>.webp
They are the same things as everywhere else, but matt, a little darker than the interface, and with the shadow they throw
on the ground baked in, so that they belong to the field and need no dark plate behind them.
  python3 make/ground.py     then make/to_game.py"""
import os,sys
import numpy as np
from PIL import Image,ImageFilter
HERE=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,HERE);A=os.path.join(HERE,'../art/')
import relief
SIZE,ROOM=96,.80   # of the picture, the rest is for the shadow
YIELDS=dict(food=(1,1.10),production=(1,1.10),gold=(.96,1.04),science=(1,1.06),culture=(1,1.08),faith=(1,1),happiness=(.96,1.02))   # strength of its colour, brightness
# Bonus: field green. Luxury: amber. Strategic: steel. The same enamel as the round buttons
TONES=dict(Bonus='green',Luxury='amber',Strategic='steel')
KINDS=dict(Bonus='Cattle Sheep Deer Bananas Wheat Stone Fish Bison',Strategic='Horses Iron Coal Oil Aluminum Uranium')

def lay(im,strength=1.,bright=1.,shadow=.60,spread=.05,drop=.05):
    """Matt, with its shadow on the ground: a dark line where it touches, a soft one around"""
    k=4*SIZE;im=im.convert('RGBA');im=im.crop(im.getchannel('A').point(lambda a:255*(a>12)).getbbox());s=k*ROOM/max(im.size)
    im=im.resize((round(im.width*s),round(im.height*s)),Image.LANCZOS);c=Image.new('RGBA',(k,k));c.paste(im,((k-im.width)//2,round((k-im.height)*.42)))
    a=np.array(c).astype(float);al=a[...,3:]/255;rgb=a[...,:3];grey=(rgb@np.array([.3,.59,.11]))[...,None];rgb=(grey+(rgb-grey)*strength)*bright
    rgb=255*(1-(1-rgb/255)**1.0);rgb-=np.clip(rgb-222,0,None)*.45   # no strong shine
    m=c.getchannel('A');under=np.zeros((k,k))
    for blur,x,y,p in((spread,.01,drop,shadow),(.016,.0,.014,shadow*.8)):
        b=np.array(m.filter(ImageFilter.GaussianBlur(k*blur))).astype(float)/255;b=np.roll(b,(round(k*y),round(k*x)),(0,1));under=1-(1-under)*(1-b*p)
    under=under[...,None];out=al+under*(1-al);col=(rgb*al+np.array([14,13,8])*under*(1-al))/np.maximum(out,1e-4)
    return Image.fromarray(np.dstack([col,out*255]).clip(0,255).astype(np.uint8),'RGBA').resize((SIZE,SIZE),Image.LANCZOS)

def lit(im):
    """Only the rim, of bright brass: over a resource that you have"""
    a=np.array(lay(im,1,1)).astype(float);n=np.hypot(*(np.mgrid[:SIZE,:SIZE]-np.array([SIZE*(.42*(1-ROOM)+ROOM/2)-.5,SIZE/2-.5])[:,None,None]))/(SIZE*ROOM/2)
    on=np.clip((n-.84)/.03,0,1)*np.clip((1.02-n)/.02,0,1);a[...,:3]=(a[...,:3]@np.array([.3,.59,.11]))[...,None]*np.array([2.05,1.72,1.02])+np.array([26,18,4]);a[...,3]*=on
    return Image.fromarray(a.clip(0,255).astype(np.uint8),'RGBA')

def save(im,name): im.save(f'{A}ground/{name}.webp',quality=92,method=6)

if __name__=='__main__':
    for d in('resource','improvement'): os.makedirs(A+'ground/'+d,exist_ok=True)
    for name,(strength,bright) in YIELDS.items(): save(lay(Image.open(f'{A}goods/{name}.png'),strength,bright),name)
    kind={n:k for k,l in KINDS.items() for n in l.split()};tmp=A+'ground/tmp.png'
    for tone in TONES.values():
        relief.button(None,tone,tmp);save(lay(Image.open(tmp),.95,1.06),'blank-'+tone)   # for what a mod adds
    for f in sorted(os.listdir(A+'flat/resource')):
        n=f[:-5]
        if n=='Circle': continue
        relief.button(Image.open(A+'flat/resource/'+f).convert('RGBA').getchannel('A'),TONES[kind.get(n,'Luxury')],tmp,rad=.70);save(lay(Image.open(tmp),.95,1.06),'resource/'+n)
    for f in sorted(os.listdir(A+'flat/improvement')):
        if f=='Circle.webp': continue
        relief.button(Image.open(A+'flat/improvement/'+f).convert('RGBA').getchannel('A'),'grey',tmp,rad=.66);save(lay(Image.open(tmp),.95,1.06),'improvement/'+f[:-5])
    relief.button(None,'grey',tmp);save(lay(Image.open(tmp),.95,1.06),'blank-grey')
    save(lit(Image.open(tmp)),'connected')
    os.remove(tmp)
