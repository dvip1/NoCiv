"""Round signs of the city screen: python3 make/city.py
  art/discs/land-blue, specialists-blue (and -on: pale, while that state is open)     the four buttons under the city
  art/discs/focus-<what>-on|off      what the city aims for: the game's own signs of food, production …
  art/discs/plus-blue, out-steel     into the queue, out of the queue
  art/city/lock.png                  the tiny padlock at a citizen who has to stay on his tile"""
import os,sys,math
import numpy as np
from PIL import Image,ImageDraw,ImageFilter
D=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,D)
import relief
from relief import button,fit,bulge,blur,N
G=D+'/../art/symbols/';O=D+'/../art/discs/';C=D+'/../art/city/';S=600
relief.T['pale']=tuple(np.array(c,float) for c in((255,255,255),(222,230,236),(150,164,176)));relief.T['off']=tuple(np.array(c,float) for c in((96,132,170),(26,48,80),(8,16,30)))
def sign(f):
    a=Image.open(G+f).convert('RGBA').split()[-1];return a.resize((a.width*4,a.height*4),Image.LANCZOS) if a.width<150 else a
def onoff(mask,name,off=True):
    """Pale with a dark blue sign: on. Dark with a dull blue sign: off. Like the discs of the small map"""
    m=bulge(fit(mask,N/2*.60),.865);lit=np.clip(np.roll(m,3,0)-m,0,1)
    for tone,ink,edge in(('pale',(22,58,108),(255,255,255)),('off',(104,146,192),(150,186,222))):
        p=O+f'{name}-{"on" if tone=="pale" else "off"}.png'
        if tone=='off' and not off: continue
        button(None,tone,p);a=np.asarray(Image.open(p).convert('RGBA'),float).copy();grain=np.asarray(Image.open(D+'/tex/plaster.png').convert('L').resize((N,N)),float);grain=1+(grain-grain.mean())/255*.35
        shade=blur(m,2.2);c=np.array(ink,float)*(.86+.14*shade)[...,None]*grain[...,None];a[...,:3]=a[...,:3]*(1-m[...,None])+c*m[...,None]
        e=(np.clip(blur(np.roll(m,2,0),1.2)-m,0,1)*.45)[...,None];a[...,:3]=a[...,:3]*(1-e)+np.array(edge,float)*e
        if tone=='off': r=relief.r[...,None];a[...,:3]=np.where(r>.865,a[...,:3].mean(2,keepdims=True)*np.array([.60,.66,.76]),a[...,:3])
        Image.fromarray(a.clip(0,255).astype('uint8'),'RGBA').save(p)
def draw(f):
    i=Image.new('L',(S,S));f(ImageDraw.Draw(i));return i
hexagon=lambda r:[(S/2+r*math.cos(math.pi/3*k),S/2+r*math.sin(math.pi/3*k)) for k in range(6)]
def land(d):
    """A tile with a flag planted on it"""
    d.polygon(hexagon(292),fill=255);d.polygon(hexagon(236),fill=0);d.rounded_rectangle((222,150,254,452),12,fill=255);d.polygon([(254,160),(424,216),(254,290)],fill=255);d.rounded_rectangle((172,430,304,462),12,fill=255)
def cogwheel(d,t=8):
    """A citizen in a cog: at work in a building"""
    c=S/2;p=[]
    for k in range(t*4): a=math.pi*2*k/(t*4)-math.pi/(t*4)*1.0;r=286 if k%4 in(0,1) else 226;p.append((c+r*math.cos(a),c+r*math.sin(a)))
    d.polygon(p,fill=255);d.ellipse((c-178,c-178,c+178,c+178),fill=0)
def people(cog):
    h=sign('citizen.png');h=h.crop(h.getbbox());h=h.resize((round(h.width*250/h.height),250),Image.LANCZOS);cog.paste(255,((S-h.width)//2,(S-h.height)//2),h);return cog
def coin(d):
    d.ellipse((10,10,590,590),fill=255);d.ellipse((52,52,548,548),fill=0);d.ellipse((78,78,522,522),fill=255);c=S/2
    d.polygon([(c+(170 if k%2==0 else 70)*math.sin(math.pi/5*k),c-(170 if k%2==0 else 70)*math.cos(math.pi/5*k)) for k in range(10)],fill=0)
def pair(a,b):
    """Two aims at once, next to each other"""
    i=Image.new('L',(S,S))
    for m,x in((a,150),(b,450)): m=m.crop(m.getbbox());k=min(284/m.width,330/m.height);m=m.resize((round(m.width*k),round(m.height*k)),Image.LANCZOS);i.paste(m,(x-m.width//2,(S-m.height)//2))
    return i
def plus(d): d.rounded_rectangle((250,90,350,510),26,fill=255);d.rounded_rectangle((90,250,510,350),26,fill=255)
def cross(): return draw(plus).rotate(45)
if __name__=='__main__':
    L=draw(land);P=people(draw(cogwheel))
    for m,n in((L,'land'),(P,'specialists')): button(m,'blue',O+n+'-blue.png');onoff(m,n,False)
    onoff(draw(lambda d:[d.ellipse((x-62,238,x+62,362),fill=255) for x in(110,300,490)]),'more',False)
    button(draw(plus),'blue',O+'plus-blue.png',rad=.50);button(cross(),'steel',O+'out-steel.png',rad=.50)
    for n,f in(('food','food'),('production','unit-worker'),('science','science'),('culture','culture'),('faith','faith')): onoff(sign(f+'.png'),'focus-'+n)
    onoff(draw(coin),'focus-gold');onoff(sign('citizen.png'),'focus-manual');onoff(pair(draw(coin),sign('food.png')),'focus-gold-food');onoff(pair(sign('unit-worker.png'),sign('food.png')),'focus-production-food')
    s=draw(lambda d:(d.rounded_rectangle((286,110,314,520),10,fill=255),d.rounded_rectangle((90,146,510,176),12,fill=255),d.polygon([(300,70),(336,150),(264,150)],fill=255),d.chord((40,250,220,430),0,180,fill=255),d.chord((380,250,560,430),0,180,fill=255),d.line([(130,176),(56,340)],fill=255,width=12),d.line([(130,176),(204,340)],fill=255,width=12),d.line([(470,176),(396,340)],fill=255,width=12),d.line([(470,176),(544,340)],fill=255,width=12),d.rounded_rectangle((200,496,400,528),12,fill=255)))
    onoff(s,'focus-default')
    k=Image.open(D+'/../art/flat/other/LockSmall.webp').convert('RGBA').split()[-1];k=k.crop(k.getbbox());k.thumbnail((78,84),Image.LANCZOS);f=Image.new('L',(112,112));f.paste(k,((112-k.width)//2,(112-k.height)//2));k=f;w=Image.new('RGBA',(112,112));w.paste((8,10,14,255),(0,0),k.filter(ImageFilter.MaxFilter(13)))
    y=np.linspace(0,1,112)[:,None,None];g=(np.array([250,226,164])*(1-y)+np.array([168,128,60])*y)*np.ones((112,112,1));w.paste(Image.fromarray(g.astype('uint8')),(0,0),k);w.save(C+'lock.png')
    # round pictures of the land that can be bought: cut out of the map and made as light as the city's own land
    from PIL import ImageEnhance as En
    m=Image.open(D+'/../art/maps/city.jpg').convert('RGB');k=m.width/1600
    for n,x,y in(('deer',1141,418),('se',1172,580),('ne',1105,290),('north',529,78),('north2',800,72),('river',116,425),('west',185,295),('hill',1085,185),('plains',999,680),('south',800,797)):
        r=44*k;c=m.crop((round(x*k-r),round(y*k-r),round(x*k+r),round(y*k+r))).resize((160,160),Image.LANCZOS);En.Color(En.Contrast(En.Brightness(c).enhance(2.0)).enhance(1.1)).enhance(1.7).save(C+'land-'+n+'.webp',quality=90)
    Image.open(D+'/../art/relief/building/Cristo Redentor.webp').convert('RGB').crop((25,25,167,167)).resize((208,208),Image.LANCZOS).save(C+'cristo-redentor.png')   # for the ring and the city's name plate, which take only square pictures
