"""Signs drawn by us, where the game has none or a poor one, as enamel reliefs: python3 make/own_signs.py  -> art/relief/own/<name>.webp
Which thing uses which: OWN_RELIEF in ui/thing.js. Another shape: change its drawing here."""
import os,sys,math
from PIL import Image,ImageDraw
D=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,D);from relief import button
O=D+'/../art/relief/own/';os.makedirs(O,exist_ok=True);N=1200
def sheet(): i=Image.new('L',(N,N),0);return i,ImageDraw.Draw(i)
def smooth(half,n=14):
    """A curve through the points (Catmull-Rom)"""
    o=[];p=[half[0]]+half+[half[-1]]
    for a,b,c,d in zip(p,p[1:],p[2:],p[3:]):
        for k in range(n): t=k/n;o.append(tuple(.5*(2*b[j]+(c[j]-a[j])*t+(2*a[j]-5*b[j]+4*c[j]-d[j])*t*t+(3*b[j]-a[j]-3*c[j]+d[j])*t**3) for j in(0,1)))
    return o+[half[-1]]
def plane(engines,span,chord,tip,tail,body,length,turn):
    """An aeroplane from above, nose up, then turned. All in parts of the picture's width, x from the middle"""
    i,d=sheet();c=N/2;P=lambda l:[(c+x*N,y*N) for x,y in l];both=lambda half:P(smooth(half)+[(-x,y) for x,y in smooth(half)[::-1]])
    y0=(1-length)/2;w=body
    d.polygon(both([(0,y0),(w*.62,y0+.02),(w*.95,y0+.09),(w,y0+.25),(w*.9,y0+length*.6),(w*.45,y0+length*.9),(0,y0+length)]),fill=255)
    wy=y0+length*.27;d.polygon(both([(0,wy),(span*.45,wy+.012),(span*.9,wy+.045),(span,wy+.045+tip*.5),(span*.9,wy+.045+tip),(span*.4,wy+chord*.96),(0,wy+chord)]),fill=255)
    ty=y0+length*.86;d.polygon(both([(0,ty),(tail*.85,ty+.022),(tail,ty+.05),(tail*.85,ty+.075),(0,ty+.085)]),fill=255)
    for x in engines:
        for s in(-1,1): e=c+s*x*N;d.rounded_rectangle([e-.024*N,(wy-.055)*N,e+.024*N,(wy+.10)*N],.024*N,fill=255);d.rounded_rectangle([e-.062*N,(wy-.071)*N,e+.062*N,(wy-.057)*N],.006*N,fill=255)
    if not engines: d.rounded_rectangle([c-.105*N,(y0-.014)*N,c+.105*N,(y0+.004)*N],.008*N,fill=255)
    return i.rotate(-turn,Image.BICUBIC)
def drawer():
    """Where the saved games are: a drawer pulled open, with sheets in it (screens/saves.js has the same one)"""
    i,d=sheet();u=lambda *v:[k*N for k in v]
    for x,y in((.30,.16),(.40,.10)): d.rounded_rectangle(u(x,y,x+.32,.50),.02*N,fill=255);d.line(u(x+.32,.20,x+.32,.50),fill=0,width=int(.014*N));[d.line(u(x+.05,y+.07+k*.055,x+.25,y+.07+k*.055),fill=0,width=int(.014*N)) for k in range(2)]
    d.polygon([(a*N,b*N) for a,b in((.13,.46),(.21,.36),(.79,.36),(.87,.46))],fill=255);d.line(u(.13,.475,.87,.475),fill=0,width=int(.022*N))
    d.rounded_rectangle(u(.10,.485,.90,.86),.03*N,fill=255);d.rounded_rectangle(u(.33,.555,.67,.655),.015*N,fill=0);d.rounded_rectangle(u(.355,.58,.645,.63),.01*N,fill=255)
    d.arc(u(.41,.62,.59,.79),10,170,fill=0,width=int(.032*N));return i
def wreath():
    """Laurel: two branches with few, large leaves, so that it is still a wreath when it is small"""
    i,d=sheet();c=N/2;R=.33*N
    def leaf(x,y,a,l,w): d.polygon([(x+l*t*math.cos(a)-s*w*math.sin(math.pi*t**.8)*math.sin(a),y+l*t*math.sin(a)+s*w*math.sin(math.pi*t**.8)*math.cos(a)) for s,r in((1,range(17)),(-1,range(16,-1,-1))) for t in[k/16 for k in r]],fill=255)
    for side in(-1,1):
        P=lambda t:(c+side*R*math.sin(t),c+R*math.cos(t)+.02*N)
        d.line([P(.10+k*.066) for k in range(40)],fill=255,width=int(.020*N))
        for k in range(7):
            t=.30+k*.36;x,y=P(t);a=math.atan2(-math.sin(t),side*math.cos(t));q=1-.045*k
            for out in(-.62,.62): leaf(x,y,a+out,.215*N*q,.050*N*q)
        x,y=P(2.66);leaf(x,y,math.atan2(-math.sin(2.66),side*math.cos(2.66)),.15*N,.040*N)
    return i
if __name__=='__main__':
    from icons import KINDS
    unit=KINDS['unit'][1]
    button(plane((.16,.30),.47,.135,.055,.17,.046,.80,38),unit,O+'b17.webp',size=192,rad=.66)
    button(plane((),.42,.155,.07,.15,.05,.72,38),unit,O+'zero.webp',size=192,rad=.64)
    button(drawer(),'blue',O+'drawer.webp',size=192,rad=.62);button(wreath(),KINDS['victory'][1],O+'wreath.webp',size=192,rad=.62)
