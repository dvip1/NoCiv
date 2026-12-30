"""Takes the game's own rules (technologies, policies, buildings, units, nations ...) into data/rules.json, so that every name, price and effect in the prototype is a real one.
    python3 make/rules.py [path of the game's repository]"""
import json,re,sys,os
D=os.path.dirname(os.path.abspath(__file__));G=(sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))+'/android/assets/jsons/Civ V - Gods & Kings/'
def load(n):
    s=open(G+n+'.json',encoding='utf-8-sig').read();o='';i=0;q=False
    while i<len(s):
        c=s[i]
        if q:
            o+=c
            if c=='\\': o+=s[i+1];i+=1
            elif c=='"': q=False
        elif c=='"': q=True;o+=c
        elif s[i:i+2]=='//': i=s.find('\n',i);i=len(s) if i<0 else i;continue
        elif s[i:i+2]=='/*': i=s.index('*/',i)+2;continue
        else: o+=c
        i+=1
    return json.loads(re.sub(r',(\s*[}\]])',r'\1',o))
HIDE=('weight to this choice','Will not be displayed','hidden from users','Only available','Starting tech','Comment','AI ')
def say(us):
    """The rules' sentences as a player reads them: without brackets, without notes for the computer players"""
    r=[]
    for u in us or []:
        if any(h in u for h in HIDE): continue
        u=re.sub(r'\s*<hidden from users>','',u);u=re.sub(r'[\[\]<>]','',u);u=re.sub(r'\s+',' ',u).strip();r.append(u[0].upper()+u[1:] if u else u)
    return r
YIELDS=('food','production','gold','science','culture','faith','happiness')
T=[];B={b['name']:b for b in load('Buildings')};U={u['name']:u for u in load('Units')};I=load('TileImprovements');Rs=load('TileResources')
for c in load('Techs'):
    for t in c['techs']:
        n=t['name'];u=[dict(kind='unit',name=x['name'],nation=x.get('uniqueTo')) for x in U.values() if x.get('requiredTech')==n]+[dict(kind='wonder' if b.get('isWonder') else 'project' if b.get('isNationalWonder') else 'building',name=b['name'],nation=b.get('uniqueTo')) for b in B.values() if b.get('requiredTech')==n]+[dict(kind='improvement',name=i['name'],nation=i.get('uniqueTo')) for i in I if i.get('techRequired')==n]+[dict(kind='resource',name=r['name']) for r in Rs if r.get('revealedBy')==n]
        T.append(dict(name=n,era=c['era'].replace(' era',''),column=c['columnNumber'],row=t['row'],cost=t.get('cost',c['techCost']),requires=t.get('prerequisites',[]),unlocks=u,effects=say(t.get('uniques')),quote=t.get('quote','')))
P=[dict(name=b['name'],era=b.get('era','').replace(' era',''),effects=say(b.get('uniques')),policies=[dict(name=p['name'],row=p.get('row'),column=p.get('column'),requires=p.get('requires',[]),effects=say(p.get('uniques'))) for p in b['policies']]) for b in load('Policies')]
# a building without a cost of its own takes the one of its column in the tree
column={t['name']:c for c in load('Techs') for t in c['techs']}
def cost(b):
    c=column.get(b.get('requiredTech'));return {'cost':c['wonderCost' if b.get('isWonder') else 'buildingCost']} if c and 'cost' not in b else {}
percent=lambda x:[f'+{n}% {y.capitalize()} in this city' for y,n in (x.get('percentStatBonus') or {}).items()]
item=lambda x,*k:{**{q:x[q] for q in k if q in x},'effects':percent(x)+say(x.get('uniques'))}
R=dict(techs=T,policies=P,
 buildings=[{**item(b,'name','cost','maintenance','requiredTech','requiredBuilding','uniqueTo','replaces','cityStrength','cityHealth','specialistSlots','greatPersonPoints','quote',*YIELDS),**cost(b),'wonder':bool(b.get('isWonder')),'national':bool(b.get('isNationalWonder'))} for b in B.values()],
 units=[item(u,'name','unitType','cost','movement','strength','rangedStrength','range','requiredTech','upgradesTo','uniqueTo','replaces','requiredResource','promotions') for u in U.values()],
 beliefs=[item(b,'name','type') for b in load('Beliefs')],religions=load('Religions'),
 nations=[dict(name=n['name'],leader=n.get('leaderName'),outer=n.get('outerColor'),inner=n.get('innerColor'),ability=n.get('uniqueName'),effects=say(n.get('uniques')),cityState=n.get('cityStateType'),cities=(n.get('cities') or [])[:12],hello=n.get('introduction'),neutral=n.get('neutralHello'),hate=n.get('hateHello'),war=n.get('declaringWar'),attacked=n.get('attacked'),defeated=n.get('defeated'),units=[u['name'] for u in U.values() if u.get('uniqueTo')==n['name']],buildings=[b['name'] for b in B.values() if b.get('uniqueTo')==n['name']]) for n in load('Nations') if n['name'] not in('Spectator',)],
 promotions=[item(p,'name','prerequisites','unitTypes') for p in load('UnitPromotions')],improvements=[item(i,'name','techRequired','turnsToBuild','terrainsCanBeBuiltOn',*YIELDS) for i in I],resources=[item(r,'name','resourceType','revealedBy','improvement','terrainsCanBeFoundOn',*YIELDS) for r in Rs],terrains=[item(t,'name','type','movementCost','defenceBonus',*YIELDS) for t in load('Terrains')],
 eras=[e['name'].replace(' era','') for e in load('Eras')],difficulties=[d['name'] for d in load('Difficulties')],speeds=[s['name'] for s in load('Speeds')],victories=[dict(name=v['name'],title=v.get('victoryScreenHeader'),steps=v.get('milestones'),won=v.get('victoryString'),lost=v.get('defeatString')) for v in load('VictoryTypes')],ruins=load('Ruins'),quests=load('Quests'),specialists=load('Specialists'),cityStateTypes=load('CityStateTypes'))
o=D+'/../data/rules.json';json.dump(R,open(o,'w'),ensure_ascii=False,separators=(',',':'));print({k:len(v) for k,v in R.items()},os.path.getsize(o)//1024,'KB')
