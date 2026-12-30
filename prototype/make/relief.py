"""How a flat sign becomes a round button of enamel under glass with a brass rim: button(mask, tone, path). Used by discs.py and icons.py.
Round buttons as glass domes: a bowl in the button's colour, the symbol inside it, glass with reflections over it, and a round metal tube as rim."""
import os,sys
import numpy as np
from PIL import Image,ImageDraw,ImageFilter
L=os.path.dirname(os.path.abspath(__file__));KEEP={}
N=320;yy,xx=np.mgrid[:N,:N];X=(xx-N/2+.5)/(N/2);Y=(yy-N/2+.5)/(N/2);r=np.hypot(X,Y);ang=np.arctan2(Y,X)
def edt(m,R):
    n=m.shape[1];ix=np.arange(n)[None,:];l=np.maximum.accumulate(np.where(m,-9999,ix),1);q=np.minimum.accumulate(np.where(m,9999,ix)[:,::-1],1)[:,::-1]
    h=np.minimum(np.minimum(ix-l,q-ix),R).astype(float);p=np.pad(h,((R,R),(0,0)));o=np.full(h.shape,float(R))
    for d in range(-R,R+1): o=np.minimum(o,np.hypot(p[R+d:R+d+h.shape[0]],d))
    return o
def blur(a,s):
    k=int(s*3)+1;w=np.exp(-np.arange(-k,k+1)**2/(2*s*s));w/=w.sum();a=np.pad(a,k,mode='edge')
    f=np.lib.stride_tricks.sliding_window_view
    a=f(a,2*k+1,axis=1)@w; return f(a,2*k+1,axis=0)@w
sm=lambda a,b,v:(lambda t:t*t*(3-2*t))(np.clip((v-a)/(b-a),0,1))
col=lambda *c:np.array(c,float)
# light, middle and deep tone of the glass
T=dict(blue=(col(126,188,226),col(24,84,136),col(6,26,54)),sky=(col(178,232,255),col(48,142,212),col(8,58,112)),violet=(col(226,160,255),col(104,36,168),col(32,4,72)),
 slate=(col(172,190,214),col(58,72,98),col(16,22,38)),brown=(col(222,184,160),col(92,60,48),col(34,18,14)),red=(col(255,160,140),col(160,34,30),col(62,6,10)),grey=(col(176,188,200),col(62,72,84),col(18,23,30)),
 steel=(col(142,176,198),col(36,62,84),col(11,21,32)),amber=(col(255,206,140),col(158,96,30),col(58,28,6)),green=(col(170,226,150),col(48,100,48),col(12,36,16)),teal=(col(160,226,214),col(30,98,96),col(8,34,38)),bone=(col(255,252,240),col(206,198,180),col(120,110,92)),navy=(col(142,168,255),col(42,62,150),col(10,18,62)))
def material(name,k,seed=0):
    """A photographed material as light and dark around 1, k is how strong"""
    a=np.array(Image.open(f'{L}/tex/{name}.png')).astype(float);o=seed*37%(a.shape[0]-N);a=a[o:o+N,o//2:o//2+N];a=blur(a,.7);return 1+np.clip((a-a.mean())/(a.std()+1e-6),-2.6,2.6)*k
def fit(a,rad):
    """The symbol's mask, as large as fits in a circle of this radius"""
    a=a.crop(a.getbbox());p=np.argwhere(np.array(a)>90).astype(float);m=(p.max(0)+p.min(0))/2
    for _ in range(300): v=p-m;q=np.argmax((v**2).sum(1));m=m+v[q]*.02
    k=rad/np.sqrt(((p-m)**2).sum(1).max());a=a.resize((max(1,round(a.width*k)),max(1,round(a.height*k))),Image.LANCZOS)
    c=Image.new('L',(N,N));c.paste(a,(round(N/2-m[1]*k),round(N/2-m[0]*k)));m=blur(np.array(c)/255.,1.5);return np.clip((m-.5)*3.4+.5,0,1)
def bulge(m,ri,amount=.16):
    """Seen through a dome: the middle comes closer"""
    q=np.clip(r/ri,0,1);f=1-amount*(1-q*q);sx=np.clip((X*f+1)*N/2-.5,0,N-1.01);sy=np.clip((Y*f+1)*N/2-.5,0,N-1.01);a=sx.astype(int);b=sy.astype(int);u=sx-a;v=sy-b
    return m[b,a]*(1-u)*(1-v)+m[b,a+1]*u*(1-v)+m[b+1,a]*(1-u)*v+m[b+1,a+1]*u*v
def relief(m,cap,soft):
    """Full, rounded shape: light from the top left, 0 dark to 1 light"""
    d=edt(m>.5,cap)/cap;h=np.sqrt(np.clip(1-(1-d)**2,0,1))*cap*.8;e=edt(m>.5,5)*.9;h=blur(h,soft)*.62+blur(e,1.0)*1.35
    gy,gx=np.gradient(h);nz=1.0;n=np.sqrt(gx*gx+gy*gy+nz*nz);l=np.array([-.42,-.74,.55]);l/=np.linalg.norm(l)
    return np.clip(.74+((-gx*l[0]-gy*l[1]+nz*l[2])/n-l[2])*.80,0,1)
def ramp(t,a,b,c): t=t[...,None];return np.where(t<.6,a+(b-a)*(t/.6),b+(c-b)*((t-.6)/.4))
def button(mask,tone,out,size=N,rim=.135,rad=.61,plain=False):
    z=sum(map(ord,out));stone=material('stone',.060,z);paint=material('paint',.050,z)*material('plaster',.035,z);metal=material('metal',.055,z)*material('paint',.07,z+5)
    hi,mid,lo=T[tone];ri=1-rim;q=r/ri;c=np.zeros((N,N,3))
    # the bowl: dark band through the middle and sides, glow at the bottom, reflection at the top
    c[:]=mid*.62+lo*.38; c=c+(lo-c)*(sm(.30,.98,q)*.92)[...,None]
    glow=np.exp(-(((X/ri)/.74)**2+(((Y/ri)-.98)/.50)**2)*1.25);c=c+(hi*.70+mid*.22-c)*(glow*.68)[...,None]
    top=np.exp(-(((X/ri)/.56)**2+(((Y/ri)+.74)/.27)**2)*1.35);c=c+(hi*.75+mid*.25-c)*(top*.36)[...,None];c*=paint[...,None]
    if mask is not None:
        m=bulge(fit(mask,N/2*rad),ri)
        s=blur(np.roll(m,9,0),9);c=c*(1-.68*s*(q<1))[...,None];s=blur(np.roll(m,3,0),3);c=c*(1-.45*s)[...,None]
        t=np.clip(relief(m,int(N*.06),2.2)*(1.12-.40*(Y*.5+.5)),0,1)
        sym=ramp(t,mid*.62+lo*.38+6,hi*.20+col(196,196,192)*.72,col(240,238,231));sym=sym*stone[...,None]
        c=c*(1-m[...,None])+sym*m[...,None]
    # the glass over it: a faint window at the top and a thin bright line along the bottom
    g=np.clip(top*1.1,0,1)*.045;c=c+(255-c)*g[...,None]
    line=np.exp(-((q-.945)/.026)**2)*np.clip(Y/np.maximum(r,.01),0,1)**2.2;c=c+(hi*.6+102-c)*(line*.26)[...,None]
    line=np.exp(-((q-.93)/.03)**2)*np.clip(-Y/np.maximum(r,.01),0,1)**4;c=c+(hi-c)*(line*.12)[...,None]
    c*=(1-sm(.955,1.0,q)*.9)[...,None]
    # the rim: a tube, lit from above
    u=np.clip((r-(ri+1)/2)/(rim/2),-1,1);ny=u*Y/np.maximum(r,.01);nx=u*X/np.maximum(r,.01);nz=np.sqrt(np.clip(1-u*u,0,1))
    l=np.clip(-ny*.74-nx*.30+nz*.48,0,1);b=ramp(np.clip(l*1.18+.02,0,1),col(38,30,18),col(134,115,80),col(214,196,154));b*=metal[...,None]
    b*=(1-.75*sm(.72,1,np.abs(u)))[...,None]
    k=sm(ri-.008,ri+.008,r)[...,None];c=c*(1-k)+b*k
    al=(1-sm(.985,.998,r))*255
    i=Image.fromarray(np.dstack([c,al]).clip(0,255).astype(np.uint8),'RGBA');(i if size==N else i.resize((size,size),Image.LANCZOS)).save(out)
