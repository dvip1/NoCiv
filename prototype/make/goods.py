"""Small solid signs for what a city brings, as things in their own colour: python3 make/goods.py -> art/goods/. The others are from the earlier prototype."""
import os,sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from relief import *
OUT=os.path.dirname(os.path.abspath(__file__))+'/../art/goods/'
def thing(mask,ramp3,out,rad=.96,cap=.17):
    m=fit(mask,N/2*rad);t=relief(m,int(N*cap),4);shine=np.exp(-(((X+.28)/.34)**2+((Y+.42)/.26)**2)*1.4)
    c=ramp(np.clip(t*(1.08-.30*(Y*.5+.5)),0,1),*[col(*v) for v in ramp3]);c=c+(255-c)*(shine*.10)[...,None];c=c.mean(2,keepdims=True)*.16+c*.84;c*=(material('stone',.09,len(out)*31)*material('metal',.07,5))[...,None]
    e=np.clip(blur(m,5)*2.2,0,1);c=c*m[...,None];Image.fromarray(np.dstack([c,np.maximum(m,e*.6)*255]).clip(0,255).astype(np.uint8),'RGBA').resize((160,160),Image.LANCZOS).save(OUT+out+'.png')
def mask(d):
    """Happiness: the laughing mask of the theatre, in old brass. Not a yellow face: that is an emoji"""
    d.polygon([(90,120),(250,70),(400,60),(550,70),(710,120),(722,330),(676,530),(560,690),(400,756),(240,690),(124,530),(78,330)],fill=255)
    for s in(-1,1):
        x=400+s*158;d.chord((x-86,236,x+86,408),180,360,fill=0);d.chord((x-62,292,x+62,416),180,360,fill=255)       # eyes that laugh
        d.line([(400+s*70,196),(400+s*160,158),(400+s*250,190)],fill=0,width=22,joint='curve')
    d.polygon([(376,300),(424,300),(452,452),(400,474),(348,452)],fill=255);d.line([(352,456),(400,480),(448,456)],fill=0,width=16,joint='curve')
    d.chord((206,350,594,668),18,162,fill=0);d.chord((262,420,538,610),30,150,fill=255) if False else None
i=Image.new('L',(800,800));mask(ImageDraw.Draw(i));i=i.filter(ImageFilter.GaussianBlur(5)).point(lambda v:min(255,max(0,(v-100)*5)))
thing(i,((74,40,8),(212,146,46),(255,226,150)),'happiness',cap=.09)
