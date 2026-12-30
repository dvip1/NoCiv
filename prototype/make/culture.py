"""Painted pictures for policies, beliefs and great people that had none, or the same one as a neighbour.
    python3 make/culture.py [game's repository]        -> art/culture/<kind>/<name>.webp and their list, art/culture/list.json
All from 0 A.D. (Wildfire Games, CC BY-SA 3.0), made smaller, trees put on the ground colour of the others. The aurora is painted here.
Another picture: change its line and run it again."""
import json,os,sys
from PIL import Image
D=os.path.dirname(os.path.abspath(__file__));G=sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
P=G+'/assets_staging/0ad_repo/binaries/data/mods/public/art/textures/ui/session/portraits/';T,S,A='technologies/','structures/','gaia/'
WHICH={
 'policy':{'Aristocracy':T+'architecture','Oligarchy':S+'tower','Trade Unions':T+'handcart_empty','Professional Army':T+'armor_cuirass_empire',
  'Reformation':T+'sibylline_books','Free Religion':T+'olives','Cultural Diplomacy':T+'amphore',
  'Secularism':S+'statue','Humanism':T+'sibylline_books','Free Thought':T+'cartography','Sovereignty':T+'coinage',
  'Freedom':T+'pigeon','Constitution':T+'monumental_architecture','Universal Suffrage':T+'shields_generic_bronze','Civil Society':T+'gather_basket','Free Speech':T+'carnyx','Democracy':S+'tholos',
  'Autocracy':T+'helmet_corinthian_metal','Militarism':T+'sword_gladius','Fascism':T+'battle_axe','Total War':T+'fire_arrows',
  'Order':T+'sickle_2','United Front':T+'shield_scutum','Planned Economy':T+'engineering','Communism':T+'mining_metal'},
 'belief':{'Goddess of the Hunt':T+'fletching','Messenger of the Gods':T+'hospital','Dance of the Aurora':'aurora','God of the Sea':A+'fauna_fish','One with Nature':A+'flora_tree_carob','Oral Tradition':T+'olives','Sacred Path':A+'fauna_tiger','Sacred Waters':T+'irrigation','Stone Circles':T+'stone_blocks',
  'Choral Music':T+'carnyx','Peace Gardens':A+'flora_tree_cypress','Papal Primacy':T+'political_face','World Church':T+'cartography','Holy Order':T+'shield_parma','Just War':T+'sword_cross','Messiah':T+'signal_fires','Missionary Zeal':T+'caligae','Religious Unity':T+'torsion_springs','Reliquary':T+'amphore','Tithe':T+'coins','Interfaith Dialogue':T+'handshake',
  # those that let you buy a building
  'Cathedrals':S+'temple_vesta','Mosques':S+'yakhchal','Pagodas':S+'paifang','Monasteries':S+'stoa'},
 # great people as things, so that they look like one set
 'person':{'Great Scientist':S+'statue','Great Engineer':T+'calipers','Great Merchant':T+'trade_caravan','Great Artist':S+'gymnasium','Great General':T+'helmet_hero_side','Great Admiral':T+'trihemiolia','Great Prophet':T+'cauldron'}}
LIGHTER={'Great Prophet':1.35,'Goddess of the Hunt':1.12};CALMER={'Messenger of the Gods':.62}
def ground(n=256):
    """The dark slate, lighter in the middle, that 0 A.D. paints behind its things"""
    import numpy as np
    y,x=np.mgrid[:n,:n]/n;t=np.exp(-(((x-.52)/.42)**2+((y-.62)/.40)**2))[...,None];return Image.fromarray((np.array([18,26,30])*(1-t)+np.array([74,92,98])*t).astype('uint8')).convert('RGBA')
def aurora(n=768):
    """Northern lights over snow and pines"""
    import numpy as np
    from PIL import ImageDraw,ImageFilter
    R=np.random.default_rng(5);y,x=np.mgrid[:n,:n]/n;c=np.array([10,20,46])*(1-y[...,None])+np.array([34,78,96])*y[...,None]
    grain=np.asarray(Image.fromarray((R.random((1,46))*255).astype('uint8')).resize((n,1),Image.BICUBIC),float)[0]/255
    for amp,base,h,k,col,ph in((.075,.52,.34,1.0,(92,226,150),0),(.06,.40,.30,.75,(70,190,170),1.9),(.05,.30,.22,.5,(140,110,200),3.4)):
        foot=base+amp*np.sin(x*7+ph)+amp*.5*np.sin(x*15+ph*2);d=foot-y;a=np.where(d>0,np.exp(-d/h*1.9),np.exp(d/.018));a*=(.45+.75*grain[None,:])*k;c=c+(np.array(col)-c*.35)*np.clip(a,0,1)[...,None]*.9
    for _ in range(90): q=(R.random(2)*[n*.55,n]).astype(int);c[q[0]:q[0]+2,q[1]:q[1]+2]+=R.random()*110
    i=Image.fromarray(c.clip(0,255).astype('uint8'));d=ImageDraw.Draw(i)
    for z,(top,col) in enumerate((( .70,(70,104,118)),(.77,(150,184,190)),(.85,(206,224,224)))):
        l=[(u*n,(top+.03*np.sin(u*5+z*2)+.015*np.sin(u*13+z))*n) for u in np.linspace(0,1,60)];d.polygon([(0,n)]+l+[(n,n)],fill=col)
        for _ in range((16,9,4)[z]):
            u=R.random();b=(top+.03*np.sin(u*5+z*2)+.02)*n;h=(.10,.16,.25)[z]*n*R.uniform(.7,1.1);w=h*.24
            for t in range(6): yy=b-h*t/6;ww=w*(1-t/6.4);d.polygon([(u*n-ww,yy),(u*n,yy-h*.30),(u*n+ww,yy)],fill=((20,44,50),(14,32,36),(8,20,23))[z])
    return i.filter(ImageFilter.MedianFilter(7)).filter(ImageFilter.GaussianBlur(.8)).convert('RGBA')
if __name__=='__main__':
    from PIL import ImageEnhance
    for kind,which in WHICH.items():
        os.makedirs(f'{D}/../art/culture/{kind}',exist_ok=True)
        for name,file in which.items():
            f=P+file+'.png'
            if file!='aurora' and not os.path.exists(f): print('not there:',name,file);continue
            i=aurora() if file=='aurora' else Image.open(f).convert('RGBA');b=Image.new('RGBA',i.size,(26,24,20,255))
            if 'flora' in file:   # trees stand on black: that goes, and they get light
                import numpy as np
                a=np.asarray(i,float).copy();a[...,3]*=np.clip((a[...,:3].max(2)-10)/26,0,1);a[...,:3]=(a[...,:3]*1.45+6).clip(0,255);i=Image.fromarray(a.astype('uint8'),'RGBA');b=ground().resize(i.size)
            b.alpha_composite(i);b=b.convert('RGB')
            if name in LIGHTER: b=ImageEnhance.Brightness(b).enhance(LIGHTER[name])
            if name in CALMER: b=ImageEnhance.Color(b).enhance(CALMER[name])
            b.thumbnail((256,256),Image.LANCZOS);b.save(f'{D}/../art/culture/{kind}/{name}.webp',quality=90)
    json.dump({k:list(v) for k,v in WHICH.items()},open(D+'/../art/culture/list.json','w'))
