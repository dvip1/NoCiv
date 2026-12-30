// What you do with units: the first turn, moving, attacking, building, promoting, several at once.
// What stands round the map is that of screens/map.js, at the same places. Words and numbers: data/moments.js
import {html,css,part,go,useState,useEscape} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Scene,Yields} from '../hud/scene.js'
import {TopBar} from '../hud/topbar.js'
import {Shortcuts} from '../hud/shortcuts.js'
import {MapView} from '../hud/map-view.js'
import {MiniMap} from '../hud/minimap.js'
import {UnitPanel} from '../hud/unit-panel.js'
import {TurnButton} from '../hud/turn-button.js'
import {CityLabel} from '../ui/city-label.js'
import {Badge} from '../ui/unit.js'
import {Board,Well,Note} from '../ui/board.js'
import {Button,Close} from '../ui/button.js'
import {Disc,Good,Amount,Nation} from '../ui/disc.js'
import {Ring} from '../ui/ring.js'
import {Row} from '../ui/row.js'
import {pictureOf} from '../ui/thing.js'
import {washington,units,play} from '../data/game.js'
import {item} from '../data/city.js'
import {at,corners,outline,tiles,tileAt,ways,same,ours,first,battle,fight,building,promotions,archerHere,group,intruder} from '../data/moments.js'
css`
.marks{position:absolute;left:0;top:0;pointer-events:none}.marks path{fill:none;stroke-linecap:round;stroke-linejoin:round}.marks .hit{pointer-events:all;fill:#0000;cursor:pointer}
.marks .edge{stroke:#f6eedb;stroke-width:2.6;opacity:.92}.marks .dark{stroke:#0b0f08;stroke-width:5;opacity:.34}
.marks .way{stroke:#f6eedb;stroke-width:4.4}.marks .waydark{stroke:#12100a;stroke-width:8;opacity:.42}
.bead{position:absolute;width:15px;height:15px;margin:-7.5px;border-radius:50%;background:radial-gradient(circle at 40% 25%,#fffaf0,#cfc4aa 70%,#8d8168);box-shadow:0 0 0 1.5px #14110b,0 2px 4px #000a}
.flagnote{position:absolute;transform:translate(-50%,-100%);padding:0 8px;line-height:15px;font-weight:500;white-space:nowrap;pointer-events:none}
.soldiers{position:absolute;background-size:100% 100%;pointer-events:none}
`
/** Takes the words away when the thing you point at is gone */
export const quiet=()=>hover('-').onMouseLeave()
export const line=pts=>pts.map((p,i)=>(i?'L':'M')+p[0].toFixed(1)+' '+p[1].toFixed(1)).join('')
/** Soldiers on a tile, with their badge. picture: a file in art/, when it isn't the one of art/units */
export const Troop=part(import.meta.url,'Troop',({kind,picture=`units/${kind}.png`,owner='america',foe,tile,view,health,size,tip,onClick})=>{const[x,y]=at(tile,view),s=size||88+(y-205)*.032;return html`<div>
  <div class="soldiers" style=${`left:${x-s*.9}px;top:${y+5-s*.9}px;width:${s*1.8}px;height:${s*1.8}px;background-image:url(art/${picture})`}/><${Badge} kind=${kind} owner=${owner} foe=${foe} health=${health} x=${x} y=${y-s*.52} tip=${tip} onClick=${onClick}/></div>`})
/** The tile somebody stands on, or the one that is meant. tone: a colour */
export const Mark=part(import.meta.url,'Mark',({tile,view,tone='#fff',fill='#ffffff12'})=>html`<svg class="marks" width="1600" height="900" style=${`filter:drop-shadow(0 0 5px ${tone}99)`}><path d=${line(corners(tile,view))+'Z'} style=${`fill:${fill}`} stroke=${tone} stroke-width="3"/></svg>`)
/** Invisible tiles that can be pointed at and clicked */
export const Tiles=part(import.meta.url,'Tiles',({list=tiles,onPoint=()=>{},onClick=()=>{}})=>html`<svg class="marks" width="1600" height="900">${list.map(t=>html`<path class="hit" d=${line(corners(t))+'Z'} onMouseEnter=${()=>onPoint(t)} onClick=${()=>onClick(t)}/>`)}</svg>`)
/** The two Greek archers: the one in the forest shot at your warrior, the other stands in your land. Click one to see how a fight would end */
export const Greeks=({health,onClick=()=>go('units/attack')})=>[battle.archer.at,intruder].map((t,i)=>html`<${Troop} kind="archer" picture="moments/archer-greek.png" owner="greece" foe tile=${t} health=${i?100:health??battle.archer.health} tip="Greek archer" onClick=${i?()=>{}:onClick}/>`)
const taken=t=>same(t,intruder)||same(t,battle.archer.at)

// ---- the first turn
/** The place for the first city: what its land will bring, and the one thing to do */
const Founding=part(import.meta.url,'Founding',({on,onFound})=>{const[x]=at(first.settler,'first'),ring=first.land.map(l=>l[0]);return html`<div>
  <svg class="marks" width="1600" height="900"><path class="dark" d=${outline(ring,'first')}/><path class="edge" d=${outline(ring,'first')}/></svg>
  ${first.land.filter(l=>!same(l[0],first.settler)).map(([t,gives])=>{const[a,b]=at(t,'first');return html`<${Yields} x=${a} y=${b+(same(t,first.warrior)?34:-12)} gives=${gives}/>`})}
  ${on&&html`<${Mark} tile=${first.settler} view="first"/>`}
  <${Board} x=${x-134} y=112 w=268 h=74 z=3><${Button} big x=10 y=10 w=248 h=54 style="font-size:22px" onClick=${onFound}>Found ${first.city}<//><div class="abs" style="left:124px;top:75px;width:20px;height:11px;background:#8a744b;clip-path:polygon(0 0,100% 0,50% 100%)"/><//></div>`})
const FirstTurn=()=>{const[done,setDone]=useState(play.founded),[who,setWho]=useState(done?play.first&&'warrior':'settler'),[spent,setSpent]=useState(false)
  const ring=first.land.map(l=>l[0]),city={...washington,people:1,growsIn:8,grown:0,strength:8,buildsPicture:play.first?item(play.first).picture:null,done:0,next:0,turns:null},land=who=='settler'?{land:'Grassland, river',gives:{food:2,gold:1}}:{land:'Grassland',gives:{food:2}},W=ours.warrior,unit=who&&{...ours[who],health:100,moves:who=='warrior'&&spent?'0 / 2':'2 / 2',...land,...(who=='warrior'?{orders:W.orders.slice(0,-1)}:{})}
  const found=()=>{quiet();play.founded=true;setDone(true);setWho(null)},turn=()=>{quiet();setWho(done?'warrior':who=='settler'?'warrior':'settler')}
  // the panel goes on to turn 29 after an order: stay on the first turn
  const order=o=>{if(o.includes('found'))return found();queueMicrotask(()=>go('units'));setSpent(true);setWho(done?null:'settler')},next=!done?'alert':!play.first?'build':spent?'next':'alert'
  return html`<${Scene} picture="../moments/first" list=${[]}>
    ${who=='warrior'&&html`<${Mark} tile=${first.warrior} view="first"/>`}
    ${done?html`<svg class="marks" width="1600" height="900"><path d=${outline(ring,'first')} stroke="#33206e" stroke-width="16" opacity=".45"/><path d=${outline(ring,'first')} stroke="#1a1408" stroke-width="7" opacity=".5"/><path d=${outline(ring,'first')} stroke="#f7c142" stroke-width="4.4"/></svg><div class="abs" style="left:562px;top:302px;width:147px;height:130px;background:url(art/moments/city.png) center/100% 100%"/>`
      :html`<${Founding} on=${who=='settler'} onFound=${found}/><${Troop} kind="settler" picture="moments/settler.png" tile=${first.settler} view="first" size=112 tip="Settler" onClick=${()=>setWho('settler')}/>`}
    <${Troop} kind="warrior" tile=${first.warrior} view="first" size=116 tip="Warrior" onClick=${()=>setWho('warrior')}/><//>
  ${done&&html`<${CityLabel} city=${city} x=627 y=262 onClick=${()=>go('city/first')} tip="Open the city"/>`}
  <${Shortcuts}/><${Nation} of="america" size=68 x=1266 y=68 tip="America, your empire" onClick=${()=>go('empire/statistics')}/>
  <${MiniMap} first tile=${{name:land.land,gives:land.gives}}/>
  ${unit&&html`<${UnitPanel} unit=${unit} onOrder=${order}/>${[['The unit before',1184],['The next unit',1343]].map(([t,x])=>html`<div class="abs" style=${`left:${x}px;top:750px;width:24px;height:26px;cursor:pointer;z-index:2`} onClick=${turn} ...${hover(t)}/>`)}`}
  <${TurnButton} now=${next} onClick=${next=='build'?()=>go('city/first'):next=='next'?()=>go('map'):turn}/>
  <${Note} x=1438 y=868 w=132 h=30 style="display:flex;align-items:center;justify-content:center;gap:9px;line-height:10px"><${Good} of="sun" size=19/><span class="num" style="font-weight:400;font-size:15px">0 / ${done?505:500}</span><//>
  <${TopBar} have=${done?{...first.have,...first.founded}:first.have}/>`}

// ---- moving
/** The way to a tile: bright as far as it comes this turn, a bead where each turn ends, and how long it takes */
export const Way=part(import.meta.url,'Way',({way,short,plain})=>{const w=way.way.map(t=>at(t)),to=w[w.length-1],reach=short!=null?short:w.length-1,now=w.slice(0,reach+1),rest=w.slice(reach);return html`<div>
  <svg class="marks" width="1600" height="900"><path class="waydark" d=${line(w)}/>${rest.length>1&&html`<path class="way" d=${line(rest)} stroke-dasharray="1 11"/>`}<path class="way" d=${line(now)}/></svg>
  ${reach>0&&reach<w.length-1&&html`<i class="bead" style=${`left:${w[reach][0]}px;top:${w[reach][1]}px`}/>`}${!plain&&html`<i class="bead" style=${`left:${to[0]}px;top:${to[1]}px`}/><${Note} class="flagnote" style=${`position:absolute;left:${to[0]}px;top:${to[1]-15}px`}>${way.turn==1?'This turn':way.turn+' turns'}<//>`}</div>`})
/** A quiet light line round the land a unit reaches this turn */
export const Reach=part(import.meta.url,'Reach',({list})=>html`<svg class="marks" width="1600" height="900"><path class="dark" d=${outline(list)}/><path class="edge" d=${outline(list)}/></svg>`)
const Moving=()=>{const[here,setHere]=useState([-1,0]),[left,setLeft]=useState(2),[to,setTo]=useState([2,2]),W=ways(here,left),A=at(here),others=units.filter(u=>u.kind!='warrior')
  const reach=tiles.filter(t=>W[t.join()]&&W[t.join()].turn==1),way=!same(to,here)&&!taken(to)&&W[to.join()],n=way?Math.max(0,way.way.findLastIndex(t=>W[t.join()].turn==1)):0
  const move=t=>{const w=W[t.join()];if(!w||same(t,here)||taken(t))return;const i=w.way.findLastIndex(t=>W[t.join()].turn==1);if(i>0){setLeft(W[w.way[i].join()].left);setHere(w.way[i])}}
  const U={...ours.warrior,moves:`${left} / 2`,land:tileAt(here).name,gives:tileAt(here).gives}
  return html`<${MapView} list=${[]} tile=${tileAt(to)} above=${html`<${UnitPanel} unit=${U}/>`}>
    <${Mark} tile=${here}/>${left>0&&html`<${Reach} list=${reach}/>`}${way&&html`<${Way} way=${way} short=${n}/>`}
    <${Troop} kind="worker" tile=${[1,2]} tip="Worker"/><${Greeks}/><${Troop} kind="warrior" tile=${here} health=${ours.warrior.health} tip="Warrior"/><${Tiles} onPoint=${setTo} onClick=${move}/><//>`}

// ---- attacking
css`
.fighter{position:absolute;top:0;width:290px;height:214px}.fighter>*{position:absolute;white-space:nowrap}.fighter .power{top:50px;font-size:40px;font-weight:500;line-height:1;text-shadow:0 2px 2px #000}
.lifebar{left:20px;right:20px;top:140px;height:15px;display:flex;overflow:hidden;border-radius:4px;background:#0a0d10;box-shadow:0 0 0 1.5px #a08d63,0 0 0 2.5px #000,inset 0 2px 3px #000}.lifebar i{height:100%;box-shadow:inset 0 2px 0 #fff3,inset 0 -3px 4px #0005}
`
/** Health now and afterwards: green is safe, amber may be lost, red will be lost. The other side is drawn the other way round */
const LifeBar=part(import.meta.url,'LifeBar',({now,left:[low,high],flip})=>html`<div class="lifebar" style=${flip?'flex-direction:row-reverse':''}><i style=${`width:${low}%;background:linear-gradient(#93cf5d,#4f8c2c)`}/><i style=${`width:${high-low}%;background:linear-gradient(#f0b45a,#b3701c)`}/><i style=${`width:${now-high}%;background:linear-gradient(#a04434,#5e1d14)`}/></div>`)
const Fighter=part(import.meta.url,'Fighter',({u,flip,strength,left:[low,high]})=>{const side=flip?'right':'left',o=(v,t)=>`${side}:${v}px;top:${t}px;text-align:${side}`,lost=[u.health-high,u.health-low];return html`<div class="fighter" style=${side+':0'}>
  <${Ring} picture=${u.picture} size=108 x=${flip?224:66} y=70 part=${u.health/100} tone=${flip?'red':'green'}/>
  <div class="title" style=${o(134,18)}>${u.name}</div><div class="power" style=${side+':134px'} ...${hover('Strength')}>${strength}</div>
  <div class="small" style=${o(134,96)+';color:#d3c7ad'}>${u.adds.map(([w,v])=>`+${v}% in the ${w.toLowerCase()}`)}</div>
  <${LifeBar} now=${u.health} left=${[low,high]} flip=${flip}/><div style=${o(20,166)+';font-weight:500'}>${flip?'It':'You'} ${high<=0?(flip?'dies':'die'):`${flip?'loses':'lose'} ${lost[0]==lost[1]?lost[0]:lost[0]+' to '+lost[1]} health`}</div></div>`})
/** What will probably happen, before you click. While it is open the panel of your unit is away, and it stands far from the turn button, so that nobody attacks by clicking on */
export const Battle=part(import.meta.url,'Battle',({us,them,onAttack,onClose})=>{const f=fight(us,them);useEscape(true,onClose);return html`<${Board} class="battle" x=466 y=680 w=800 h=214 z=4 screws="tl bl br">
  <${Fighter} u=${us} strength=${f.ours} left=${f.yours}/><${Fighter} u=${them} flip strength=${f.theirs} left=${f.them}/>
  <div class="title abs" style="left:300px;width:200px;top:52px;text-align:center;font-size:23px;white-space:nowrap">${f.word}</div>
  <${Button} big tone="red" x=315 y=112 w=170 h=54 style="font-size:22px" onClick=${onAttack}>Attack<//><${Close} r=-9 y=-9 onClick=${onClose}/><//>`})
const Attacking=()=>{const[open,setOpen]=useState(true),[after,setAfter]=useState(null),{warrior:a,archer:d}=battle,f=fight(a,d),mid=r=>Math.round((r[0]+r[1])/2),p=at(a.at),q=at(d.at),k=.27
  const A=[p[0]+(q[0]-p[0])*k,p[1]-6+(q[1]-p[1])*k],B=[p[0]+(q[0]-p[0])*(1-k),p[1]-6+(q[1]-p[1])*(1-k)],health=after?after[0]:a.health,U={...ours.warrior,health,moves:after?'0 / 2':'2 / 2',...{land:tileAt(a.at).name,gives:tileAt(a.at).gives}}
  return html`<${MapView} list=${[]} tile=${tileAt(d.at)} above=${html`${(!open||after)&&html`<${UnitPanel} unit=${U}/>`}${open&&!after&&html`<${Battle} us=${a} them=${d} onAttack=${()=>quiet()||setAfter([mid(f.yours),mid(f.them)])} onClose=${()=>{quiet();setOpen(false)}}/>`}`}>
    <${Mark} tile=${a.at}/>${!after&&html`<${Mark} tile=${d.at} tone="#ff9a85" fill="#7c20202e"/>`}
    <${Troop} kind="worker" tile=${[1,2]} tip="Worker"/>
    <${Troop} kind="warrior" tile=${a.at} health=${health} tip="Warrior"/><${Greeks} health=${after?after[1]:d.health} onClick=${()=>setOpen(true)}/>
    ${open&&!after&&html`<svg class="marks" width="1600" height="900"><path class="waydark" d=${line([A,B])}/><path d=${line([A,B])} stroke="#f0785f" stroke-width="5"/><path d=${(([x,y],t)=>`M${x+15*Math.cos(t+2.6)} ${y+15*Math.sin(t+2.6)}L${x} ${y}L${x+15*Math.cos(t-2.6)} ${y+15*Math.sin(t-2.6)}`)(B,Math.atan2(B[1]-A[1],B[0]-A[0]))} stroke="#f0785f" stroke-width="5"/></svg>`}<//>`}

css`.drawer .item.on:before{background:linear-gradient(#f3ead3,#d9ccab)}.drawer .item.on .name{color:var(--on-bone);text-shadow:none}.drawer .item.on .second{color:#5c4f38}`
// ---- choosing: what a worker builds, what a promotion brings. One drawer over the panel of the unit
export const Drawer=part(import.meta.url,'Drawer',({title,h,children,onClose})=>{useEscape(true,()=>{quiet();onClose()});return html`<${Board} class="drawer" x=1070 y=${686-h} w=304 h=${h} z=4 screws="tl"><div class="title abs" style="left:0;right:0;top:7px;text-align:center;font-size:19px">${title}</div><${Close} r=8 y=6 onClick=${()=>{quiet();onClose()}}/>
  <div class="abs" style="left:8px;right:8px;top:40px;bottom:8px">${children}</div><//>`})
const Change=({of:c})=>html`<span class="row" style="gap:13px">${Object.entries(c).map(([g,n])=>html`<${Amount} of=${g} size=17 plain><span class=${n<0?'bad':'good'}>${n<0?'−':'+'}${Math.abs(n)}</span><//>`)}</span>`
const Building=()=>{const[open,setOpen]=useState(true),[job,setJob]=useState(null),[over,setOver]=useState(null),t=tileAt(building.at),p=at(building.at),U={...ours.worker,land:t.name,gives:t.gives}
  // while you point at a line, the tile already shows what it would bring
  const then=over&&!over.needs?Object.fromEntries(Object.entries({...t.gives,...Object.fromEntries(Object.entries(over.change).map(([g,n])=>[g,(t.gives[g]||0)+n]))}).filter(e=>e[1]>0)):t.gives
  return html`<${MapView} list=${[]} tile=${t} turn=${{now:'alert',say:'Next unit',onClick:()=>go('units/move')}} above=${html`<${UnitPanel} unit=${U} onOrder=${o=>o=='build'&&setOpen(!open)}/>${open&&html`<${Disc} icon="show-impr" tone="on" size=44 x=1122 y=718 tip="Build something here" onClick=${()=>setOpen(false)}/>
    <${Drawer} title="Build" h=${52+building.list.length*62} onClose=${()=>setOpen(false)}><${Well} x=0 y=0 w=288 h=${building.list.length*62+4} style="padding:2px 0">
      ${building.list.map((b,i)=>html`<div onMouseEnter=${()=>setOver(b)} onMouseLeave=${()=>setOver(null)}><${Row} size=62 picture=${pictureOf('improvement',b.thing).file} name=${b.name} second=${b.needs?`Learn ${b.needs} first`:html`<${Change} of=${b.change}/>`} off=${b.needs} on=${job==b} last=${i==building.list.length-1} right=${html`<span class="num quiet">${b.turns} turns</span>`}
        card=${()=>html`<div class="name">${b.name}</div><div class="wire"/><${Change} of=${b.change}/><p>${b.words}</p>`} onClick=${()=>b.needs?go('research'):(quiet(),setJob(b),setOpen(false),setOver(null))}/></div>`)}<//><//>`}`}>
    <${Mark} tile=${building.at}/>${!open&&!job?null:html`<${Yields} x=${p[0]} y=${p[1]+26} gives=${Object.entries(then).flatMap(([g,n])=>Array(n).fill(g))}/>`}
    <${Troop} kind="warrior" tile=${[-1,0]} health=${ours.warrior.health} tip="Warrior" onClick=${()=>go('units/move')}/><${Greeks}/><${Troop} kind="worker" tile=${building.at} tip="Worker"/>
    ${job&&html`<${Note} class="flagnote" style=${`position:absolute;left:${p[0]}px;top:${p[1]-76}px`}>${job.name}, ${job.turns} turns<//>`}<//>`}
const Promoting=()=>{const[open,setOpen]=useState(true),[pick,setPick]=useState(null),[has,setHas]=useState(null),A=ours.archer,here=tileAt(promotions.at),heal=has&&has.name.startsWith('Heal'),U={...A,health:heal?100:A.health,orders:has?A.orders.slice(1):A.orders,land:here.name,gives:here.gives},n=promotions.list.length
  return html`<${MapView} list=${[]} also=${[archerHere()]} tile=${here} above=${html`<${UnitPanel} unit=${U} onOrder=${o=>o.includes('promote')&&setOpen(!open)}/>${open&&!has&&html`
    <${Drawer} title="Promotion" h=${104+n*62} onClose=${()=>setOpen(false)}><${Well} x=0 y=0 w=288 h=${n*62+4} style="padding:2px 0">
      ${promotions.list.map((b,i)=>html`<${Row} size=62 name=${b.name} second=${b.words} on=${pick==b} last=${i==n-1} style="padding-left:62px" card=${()=>html`<div class="name">${b.name}</div><div class="wire"/><p style="margin:0">${b.words}.</p>${b.next.length>0&&html`<p class="quiet">Leads to ${b.next.join(', ')}</p>`}`} onClick=${()=>setPick(b)}/>`)}
      ${promotions.list.map((b,i)=>html`<div style="pointer-events:none"><div class="thing relief abs" style=${`left:7px;top:${10+i*62}px;width:46px;height:46px;background-image:url('art/${b.sign}')`}/></div>`)}<//>
      <${Button} x=0 y=${n*62+11} w=288 h=40 why=${!pick&&'Choose one first. It can’t be changed later'} onClick=${()=>{quiet();setHas(pick);setOpen(false)}}>${pick?'Take '+pick.name:'Promote'}<//><//>`}`}>
    <${Mark} tile=${promotions.at}/><${Troop} kind="warrior" tile=${[-1,0]} health=${ours.warrior.health} tip="Warrior" onClick=${()=>go('units/move')}/><${Troop} kind="worker" tile=${[1,2]} tip="Worker"/><${Greeks}/>
    <${Troop} kind="archer" picture="moments/archer.png" tile=${promotions.at} health=${U.health} tip="Archer"/><//>`}

// ---- several units
/** The chosen units, where otherwise one unit is. Click one to have only that */
const GroupPanel=part(import.meta.url,'GroupPanel',({list,onOne})=>html`<${Board} x=1070 y=746 w=304 h=148 screws="tr br"><div class="title abs" style="left:0;right:0;top:7px;text-align:center;font-size:19px">${list.length} units</div>
  <${Well} x=8 y=36 w=288 h=104>${list.map(([k,,left=2],i)=>{const u=ours[k];return html`<${Ring} picture=${u.picture} size=74 x=${54+i*90} y=42 part=${u.health/100} tone="green" tip=${`Only the ${u.name.toLowerCase()}`} onClick=${()=>onOne(k)}/><div class="abs small" style=${`left:${9+i*90}px;width:90px;top:80px;text-align:center`}>${left} of 2 moves</div>`})}<//><//>`)
/** Where one of them ends up: its badge, pale, so that you know who goes where */
const Goes=({way,kind})=>{const[x,y]=at(way.way[way.way.length-1]);return html`<div><div style="opacity:.8"><${Badge} kind=${kind} owner="america" x=${x} y=${y}/></div>${way.turn>1&&html`<${Note} class="flagnote" style=${`position:absolute;left:${x}px;top:${y-22}px`}>${way.turn} turns<//>`}</div>`}
const Several=()=>{const[to,setTo]=useState(group.to),[units,setUnits]=useState(group.units),[one,setOne]=useState(null)
  // each goes to a tile of its own next to the one you point at (GroupMovementPlanner)
  const used=[],list=one?units.filter(u=>u[0]==one):units,rest=units.filter(u=>!list.includes(u)),turns=u=>{const w=ways(u[1],u[2]??2)[to.join()];return w?w.turn*100-w.left:1e6},plan=!to?[]:[...list].sort((a,b)=>turns(a)-turns(b)).map(([k,t,left=2])=>{const W=ways(t,left),free=tiles.filter(x=>W[x.join()]&&!used.some(y=>same(x,y))&&!same(x,[1,2])&&!taken(x)&&!rest.some(u=>same(x,u[1]))),far=x=>{const a=at(x),b=at(to);return Math.hypot(a[0]-b[0],(a[1]-b[1])*1.3)*1e3+W[x.join()].turn*50+W[x.join()].way.length};const best=free.sort((a,b)=>far(a)-far(b))[0];used.push(best);return{k,W,way:W[best.join()],n:Math.max(0,W[best.join()].way.findLastIndex(x=>W[x.join()].turn==1))}})
  return html`<${MapView} list=${[]} tile=${to&&tileAt(to)} above=${one?html`<${UnitPanel} unit=${{...ours[one],moves:`${list[0][2]??2} / 2`,land:tileAt(list[0][1]).name,gives:tileAt(list[0][1]).gives}}/>`:html`<${GroupPanel} list=${units} onOne=${k=>{quiet();setOne(k)}}/>`}>
    ${list.map(u=>html`<${Mark} tile=${u[1]}/>`)}${plan.filter(p=>p.way.way.length>1).map(p=>html`<${Way} way=${p.way} short=${p.n} plain/><${Goes} way=${p.way} kind=${p.k}/>`)}
    <${Troop} kind="worker" tile=${[1,2]} tip="Worker"/><${Greeks}/>${units.map(([k,t])=>html`<${Troop} kind=${k} picture=${k=='warrior'?undefined:`moments/${k}.png`} tile=${t} health=${ours[k].health} tip=${ours[k].name}/>`)}
    <${Tiles} onPoint=${setTo} onClick=${()=>to&&(setTo(null),setUnits(units.map(u=>{const p=plan.find(p=>p.k==u[0]);return p&&p.n>0?[u[0],p.way.way[p.n],p.W[p.way.way[p.n].join()].left]:u})))}/><//>`}

const states={'':FirstTurn,move:Moving,attack:Attacking,build:Building,promote:Promoting,group:Several}
export default ({state})=>{const S=states[state]||FirstTurn;return html`<${S} key=${state}/>`}
