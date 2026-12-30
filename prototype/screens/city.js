// A city: its land stays bright, the rest steps back. The panel at the right is hud/city-panel.js, what the states add is hud/city-extra.js, the numbers are in data/city.js
// '' what it can build. newyork, first: a city that needs something to build, on turn 29 and on turn 1. buy. queue: several things in a row. land: buying tiles. specialists: what stands in it, on turn 246
import {html,part,go,back,signed,useState,useEffect,useRef} from '../ui/base.js'
import {Scene,Yields} from '../hud/scene.js'
import {TopBar} from '../hud/topbar.js'
import {Shortcuts} from '../hud/shortcuts.js'
import {Tracker} from '../hud/tracker.js'
import {MiniMap} from '../hud/minimap.js'
import {CityPanel,BuildList,Building} from '../hud/city-panel.js'
import {Orders,FreeCitizens,Prices,LandList,BuyTile,Aims,Standing,OneBuilding,rowsHigh} from '../hud/city-extra.js'
import {hover} from '../ui/hover.js'
import {CityLabel} from '../ui/city-label.js'
import {Note} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Disc} from '../ui/disc.js'
import {WorldMap} from '../hud/world-map.js'
import {Troop,line} from './units.js'
import {late,play,now as today} from '../data/game.js'
import {first,at,corners,outline} from '../data/moments.js'
import {canBuild,item,young,tiles29,city29,queueExample,queueMax,nowBuilt,land,freeTiles,middle,tiles246,atWork246,city246,now246,aims,arrange,standing,sum} from '../data/city.js'
const units=[{kind:'warrior',owner:'america',x:378,y:816,size:122,flag:752},{kind:'archer',picture:'moments/archer-greek.png',owner:'greece',foe:true,x:981,y:520,size:112,flag:458}]
/** Escape closes the smallest open thing first, then the city. steps = [[is it open, how to close it], …]. Gives back the small map, because the world map is one of these things */
const useLeave=(steps,home,view=1)=>{const[world,setWorld]=useState(false),now=useRef();now.current=[[world,()=>setWorld(false)],...steps]
  useEffect(()=>{const k=e=>{if(e.key!='Escape'||e.target.isContentEditable)return;const s=now.current.find(s=>s[0]);s?s[1]():back(home)};addEventListener('keydown',k);return()=>removeEventListener('keydown',k)},[])
  return html`<${MiniMap} view=${view} open=${world?'world':null} turnTo=${()=>setWorld(!world)}/>${world&&html`<${WorldMap} onClose=${()=>setWorld(false)}/>`}`}
/** A tile with its citizen: pale means somebody works there, dark means it is free. The padlock: he stays there. Click: off or on. Twice: lock */
const WorkedTile=part(import.meta.url,'WorkedTile',({t,free,onClick,onLock})=>{const s=t.on?21:17,groups=['food','production','gold'].filter(g=>t[g]);let w=groups.map(g=>t[g]*s+6),x=t.x-(w.reduce((a,b)=>a+b)+4*(w.length-1))/2
  return html`<div onDblClick=${onLock}><${Disc} icon="tile" tone=${t.on?'on':'off'} size=${t.on?40:32} x=${t.x} y=${t.y-7-(t.on?20:16)} onClick=${onClick} tip=${t.on?t.locked?'This citizen stays here. Click twice to let him go':'A citizen works here. Click twice, and he always stays':free?'Send a citizen here':'Nobody works here, and nobody is free'}/>${t.locked&&t.on&&html`<img src="art/city/lock.png" width="20" height="20" class="abs" style=${`left:${t.x+8}px;top:${t.y-22}px;pointer-events:none`}/>`}${groups.map((g,i)=>{const at=x+w[i]/2;x+=w[i]+4;return html`<${Yields} x=${at} y=${t.y-3} size=${s} dim=${!t.on} gives=${Array(t[g]).fill(g)}/>`})}</div>`})
const Land=({tiles,setTiles,free})=>tiles.map(t=>html`<${WorkedTile} key=${t.id} t=${t} free=${free} onClick=${()=>{if(t.on||free>0)setTiles(l=>l.map(u=>u.id==t.id?{...u,on:!t.on,locked:false}:u))}} onLock=${()=>setTiles(l=>l.map(u=>u.id==t.id&&(t.on||free>0)?{...u,on:true,locked:!t.locked}:u))}/>`)
/** Turn 29: building, buying, the queue, land */
const Early=({state})=>{const[tiles,setTiles]=useState(tiles29),[list,setList]=useState(state=='queue'?queueExample:[]),[now,setNow]=useState(nowBuilt),[gold,setGold]=useState(today().gold),[said,say]=useState(null)
  const[mine,setMine]=useState([]),[chosen,choose]=useState('se'),price=land.price+mine.length*land.more,forSale=freeTiles.filter(t=>!mine.includes(t)),turns=Math.ceil((land.culture.need-land.culture.have)/land.culture.each)
  const city=city29(tiles),buying=state=='buy',full=list.length+1>=queueMax,past=useRef({Monument:nowBuilt.have})
  const tell=t=>{say(t);setTimeout(()=>say(s=>s==t?null:s),2600)},once=n=>!item(n).unit
  const add=n=>full?tell('Ten things in a row, that is the most'):once(n)&&list.includes(n)?tell(n+' already follows'):setList([...list,n])
  const first=i=>{const n=list[i];past.current[now.name]=now.have;setNow({...item(n),have:past.current[n]||0});setList(list.map((x,j)=>j==i?now.name:x))}
  const queue={list,setList,add,first,open:state=='queue'},foot=state=='queue'?206+rowsHigh(list):206
  const buyTile=()=>{const t=freeTiles.find(t=>t.id==chosen),[x,y]=middle(t);setGold(gold-price);setMine([...mine,t]);setTiles([...tiles,{food:0,production:0,gold:0,...t,x:Math.round(x),y:Math.round(y)+12,on:false}]);choose(null)}
  const small=useLeave([[state=='land'&&chosen,()=>choose(null)],[state,()=>go('city')]],'map'),other=['New York','city/newyork']
  return html`<${Scene} picture="city" list=${units}/>${state=='land'&&html`<${Prices} tiles=${forSale} gold=${gold} price=${price} chosen=${chosen} choose=${choose} mine=${mine} turns=${turns}/>`}
  <${Land} tiles=${tiles} setTiles=${setTiles} free=${city.free}/><${CityLabel} city=${{...city,turns:Math.ceil((now.cost-now.have)/city.made),buildsPicture:now.picture}} x=627 y=291/>
  <${Shortcuts}/>${state!='land'&&html`<${Tracker}/>`}${small}<${Orders} state=${state} free=${city.free}/><${FreeCitizens} n=${city.free}/>${said&&html`<${Note} x=640 y=846 h=38 style="transform:translateX(-50%);display:flex;align-items:center;white-space:nowrap">${said}<//>`}
  ${state=='land'?html`<${CityPanel} city=${city} other=${other} high=100 below=${html`<${BuyTile} tile=${forSale.find(t=>t.id==chosen)} gold=${gold} price=${price} onBuy=${buyTile}/>`}><${LandList} tiles=${forSale} gold=${gold} price=${price} chosen=${chosen} choose=${choose} turns=${turns}/><//>`
  :html`<${CityPanel} city=${city} other=${other} foot=${foot} below=${html`<${Building} now=${now} made=${city.made} buying=${buying} queue=${queue}/>`}><${BuildList} groups=${canBuild([now.name])} made=${city.made} buying=${buying} have=${gold} queue=${queue} onBuy=${l=>{setGold(gold-l.gold);tell(`${l.name} bought for ${l.gold} gold`)}}/><//>`}<${TopBar} have=${{gold}}/>`}
/** On turn 1 the city stands on the picture of the first turn: seven tiles are yours, the rest steps back */
const ring=first.land.map(l=>l[0]),firstTiles=first.land.slice(1).map(([t,g],i)=>{const[x,y]=at(t,'first'),n=k=>g.filter(v=>v==k).length;return{id:i,x,y:y+(t[0]==1&&t[1]==-2?66:t[1]==-3&&!t[0]?-22:8),food:n('food'),production:n('production'),gold:n('gold'),on:!i}})
/** New York stands on the same picture, in a mirror and 144 points to the left (art/maps/newyork.jpg): x becomes 1456 − x */
const mirrored=1456,yorkTiles=firstTiles.map(t=>({...t,x:mirrored-t.x}))
const SevenTiles=({york})=>html`<${Scene} picture=${york?'newyork':'../moments/first'} list=${[]}><svg class="marks" width="1600" height="900"><g transform=${york?`matrix(-1 0 0 1 ${mirrored} 0)`:''}><mask id="mine"><rect x="-200" width="200" height="900" fill="#fff"/><rect width="1600" height="900" fill="#fff"/>${ring.map(t=>html`<path d=${line(corners(t,'first'))+'Z'} style="fill:#000;stroke:#000"/>`)}</mask><rect x="-200" width="1800" height="900" fill="#05080a" opacity=".5" mask="url(#mine)"/>
  <path d=${outline(ring,'first')} stroke="#33206e" stroke-width="16" opacity=".45"/><path d=${outline(ring,'first')} stroke="#1a1408" stroke-width="7" opacity=".5"/><path d=${outline(ring,'first')} stroke="#f7c142" stroke-width="4.4"/></g></svg>${york?html`<div class="abs" style="left:764px;top:316px;width:112px;height:99px;background:url(art/moments/city.png) center/100% 100%"/>`:html`<div class="abs" style="left:562px;top:302px;width:147px;height:130px;background:url(art/moments/city.png) center/100% 100%"/><${Troop} kind="warrior" tile=${first.warrior} view="first" size=116 tip="Warrior"/>`}<//>`
/** A city that waits: one citizen, and nothing is built yet. The first thing you click is built. which = newyork | first, the numbers are in `young` */
const Young=({which})=>{const start=which=='first',Y=young[which],building=n=>n?{...item(n),have:0}:null
  const[now,setNow]=useState(building(start?play.first:play.newYork)),[buying,setBuying]=useState(false),[gold,setGold]=useState(start?first.have.gold:today().gold),[tiles,setTiles]=useState(start?firstTiles:yorkTiles),small=useLeave([[buying,()=>setBuying(false)]],start?'units':'map',start?0:2)
  const on=tiles.filter(t=>t.on),people=Y.city.people,free=people-on.length,food=Y.base.food+sum(on,'food')-2*people,made=Y.base.production+sum(on,'production')+free,home=start?'units':now?'map/unit':'map'
  const city={...Y.city,free,food,made,growsIn:food>0?Math.ceil((Y.city.foodNeed-Y.city.foodHave)/food):0,yields:{food:signed(food),production:''+made,science:Y.city.yields.science,gold:''+(Y.base.gold+sum(on,'gold')),culture:Y.city.yields.culture,faith:Y.city.yields.faith}}
  const have=start?{...first.have,science:+city.yields.science,culture:+city.yields.culture,goldPerTurn:+city.yields.gold}:{gold},build=n=>{hover('-').onMouseLeave();if(start){play.founded=true;play.first=n}else play.newYork=n;setNow(building(n))}
  return html`<${SevenTiles} york=${!start}/><${Land} tiles=${tiles} setTiles=${setTiles} free=${free}/><${CityLabel} city=${{...city,turns:now?Math.ceil(now.cost/made):'',buildsPicture:now?now.picture:null,done:0,next:now?made/now.cost:0}} x=${start?627:820} y=262/>
  <${Shortcuts}/>${!start&&html`<${Tracker}/>`}${start?html`<${MiniMap} first/>`:small}<${FreeCitizens} n=${free}/>
  <${CityPanel} city=${city} home=${start?'units':'map'} other=${!start&&['Washington','city']} below=${html`<${Building} now=${now} made=${made} back=${home} buttons=${html`<${Button} x=10 y=116 w=162 h=36 icon=${buying?'production':'gold'} onClick=${()=>setBuying(!buying)}>${buying?'Build':'Buy'}<//>`}/>`}><${BuildList} groups=${canBuild([...Y.city.has,...(now?[now.name]:[])],Y.known)} people=${people} made=${made} buying=${buying} have=${gold} queue=${{add:build}} onBuy=${l=>setGold(gold-l.gold)}/><//><${TopBar} have=${have}/>`}
/** Turn 246: what stands in the city, and who works in it */
const Late=({state})=>{const[tiles,setTiles]=useState(tiles246),[work,setWork]=useState(atWork246),[sold,setSold]=useState([]),[chosen,choose]=useState(null),[aim,setAim]=useState('default'),[gold,setGold]=useState(late.gold)
  const city=city246(tiles,work,sold),aimFor=id=>{const a=id=='default'?{tiles:tiles246,work:atWork246}:arrange(tiles,sold,aims.find(x=>x[0]==id)[2]);setAim(id);setTiles(a.tiles);setWork(a.work)}
  const sell=b=>{setSold([...sold,b.name]);setGold(gold+b.sell);choose(null)
    if(b.places){const places=sum(standing[0][1].filter(x=>x.places==b.places&&x!=b&&!sold.includes(x.name)),'n');setWork({...work,[b.places]:Math.min(work[b.places],places)})}}
  const small=useLeave([[chosen,()=>choose(null)]],'map')
  return html`<${Scene} picture="city" list=${[]}/><${Land} tiles=${tiles} setTiles=${setTiles} free=${city.free}/><${CityLabel} city=${{...city,turns:Math.ceil((now246.cost-now246.have)/city.made),done:now246.have/now246.cost,next:.76,buildsPicture:'../city/cristo-redentor'}} x=627 y=291/>
  <${Shortcuts}/>${small}<${Orders} state=${state} free=${city.free}/><${FreeCitizens} n=${city.free}/>
  ${chosen&&html`<${OneBuilding} key=${chosen} name=${chosen} soldNow=${sold.length>0} onSell=${sell} onClose=${()=>choose(null)}/>`}
  <${CityPanel} city=${city} below=${html`<${Building} now=${now246} made=${city.made} buttons=${html`<${Button} x=10 y=116 w=162 h=36 icon="gold" why="Wonders can only be built, not bought">Buy<//>`}/>`}><${Aims} aim=${aim} onChange=${aimFor}/><${Standing} work=${work} free=${city.free} sold=${sold} chosen=${chosen} choose=${choose} onWork=${(k,d)=>{if(d<0||city.free>0)setWork({...work,[k]:work[k]+d})}}/><//><${TopBar} have=${{...late,gold}}/>`}
export default ({state})=>state=='specialists'?html`<${Late} state=${state}/>`:young[state]?html`<${Young} key=${state} which=${state}/>`:html`<${Early} state=${state}/>`
