// Units: hung on brass rails by their kind. Who needs orders hangs first and has the blue sign, whoever is hurt shows its health.
// On the board below: how many units the empire can feed (UnitSupplyTable.kt), and who can become something better.
import {html,css,part,cx,go,useState} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Board,Nameplate} from '../../ui/board.js'
import {Button} from '../../ui/button.js'
import {Bar} from '../../ui/control.js'
import {Symbol,Good} from '../../ui/disc.js'
import {Thing} from '../../ui/thing.js'
import {Relief} from './relief.js'
import {army,supply} from '../../data/empire.js'
import {empire,late} from '../../data/game.js'
css`
.rail2{position:absolute;height:12px;border-radius:6px;background:linear-gradient(#e2cf9f,#a48c5c 45%,#5c4a2b);box-shadow:0 5px 8px #000b,inset 0 0 0 1px #0004}
.hung{position:absolute;text-align:center;transition:filter .12s;text-shadow:0 1px 2px #000,0 0 5px #000}.hung.press{cursor:pointer}.hung:hover{filter:brightness(1.18)}
.hung .cord{position:absolute;left:50%;width:2.5px;margin-left:-1.25px;top:-2px;background:linear-gradient(90deg,#d9c391,#6b5836);box-shadow:1px 2px 2px #000a}.hung .muted{filter:saturate(.62) sepia(.14) brightness(.94)}
.hung .words{position:absolute;left:0;right:0;line-height:1.25}.hung .values{display:flex;justify-content:center;gap:20px;margin-top:12px;font-size:17px}.hung .values span{display:flex;align-items:center;gap:7px}
.pegs{display:flex;flex-wrap:wrap;gap:7px}.pegs i{width:17px;height:17px;border-radius:50%;background:radial-gradient(circle at 50% 30%,#1d242b,#080b0e);box-shadow:inset 0 2px 3px #000,0 0 0 1px #6a5c41}.pegs i.on{background:radial-gradient(circle at 50% 25%,#fff8e6,#cdbf9f 60%,#94866a);box-shadow:0 0 0 1px #0008,0 2px 3px #000a}
.better{position:absolute;display:flex;align-items:center;gap:14px;width:270px;text-shadow:0 1px 2px #000,0 0 5px #000}.better .small,.feed .second{color:var(--on-wood-quiet)}
`
export const title='Units', hasLate=true
const all=s=>army[s].flatMap(g=>g[1])
export const Side=({state})=>{const n=all(state).filter(u=>u.waits).length;return html`<span class="num" style="color:var(--on-wood)">${n==1?'1 needs orders':n+' need orders'}</span>`}
const About=({u})=>html`<div class="name">${u.name}</div><div class="small">${u.where}</div><div class="wire"/>
  ${u.strength&&html`<div class="fact"><${Symbol} icon="shield" size=20/><span class="quiet">Strength</span><b>${u.strength}</b></div>`}<div class="fact"><${Symbol} icon="steps" size=20/><span class="quiet">Moves left</span><b>${u.moves}</b></div><div class="fact"><${Good} of="heart" size=20/><span class="quiet">Health</span><b>${u.health}</b></div>
  ${u.upgrade&&html`<p>${u.upgrade[1]?`Can become ${u.upgrade[0]} for ${u.upgrade[1]} gold.`:`Can become ${u.upgrade[0]} later. ${u.upgrade[2]}.`}</p>`}`
/** One unit on its cord. more: turn 246, with reliefs, because not every late unit has a painting */
const Hung=part(import.meta.url,'Hung',({u,x,w,size,more})=>{const k=more?22:46;return html`<div class=${cx('hung',!more&&'press')} style=${`left:${x}px;top:0;width:${w}px;height:${k+size+(more?100:140)}px`} ...${hover(()=>html`<${About} u=${u}/>`,'right')} onClick=${more?null:()=>go(u.to||'map')}>
  <div class="cord" style=${`height:${k+4}px`}/>${more?html`<${Relief} kind="unit" name=${u.name} size=${size} x=${w/2} y=${k+size/2}/>`:html`<div class="muted abs" style=${`left:${w/2-size/2}px;top:${k}px`}><${Thing} kind="unit" name=${u.name} size=${size}/></div>`}
  ${u.waits&&html`<div class="disc" style=${`position:absolute;left:${w/2+size*.22}px;top:${k-8}px;width:34px;height:34px;background-image:url(art/discs/alert-blue.png)`}/>`}${u.health<100&&html`<${Bar} x=${w/2-size*.36} y=${k+size+4} w=${size*.72} part=${u.health/100} tone=${u.health>60?'green':u.health>30?'amber':'red'}/>`}
  <div class="words" style=${`top:${k+size+18}px`}><div class="name" style=${more?'':'font-size:19px'}>${u.name}</div><div style=${u.waits?'color:var(--science);font-weight:500':''}>${u.does}</div><div class="small">${u.where}</div>
  ${!more&&html`<div class="values">${u.strength&&html`<span><${Symbol} icon="shield" size=18/>${u.strength}</span>`}<span><${Symbol} icon="steps" size=18/>${u.moves}</span></div>`}</div></div>`})
const Feed=part(import.meta.url,'Feed',({state})=>{const s=supply[state],n=all(state).length;return html`<div class="feed abs" style="left:32px;top:22px;width:500px;text-shadow:0 1px 2px #000,0 0 5px #000"><div class="caps">Supply</div><div class="row" style="gap:28px;margin-top:12px;align-items:center"><div style="font-size:26px;font-weight:500;white-space:nowrap">${n} of ${s.room} units</div><div class="pegs grow">${Array.from({length:s.room},(_,i)=>html`<i class=${i<n?'on':''}/>`)}</div></div>
  <div class="row" style="gap:26px;margin-top:20px">${s.from.map(([w,v])=>html`<span class="second">${w} <b style="font-weight:500;color:var(--on-wood)">${v}</b></span>`)}</div></div>`})
/** What can be made better. gold: what you have */
const Upgrades=part(import.meta.url,'Upgrades',({state,gold,done,set})=>{const list=all(state).map((u,i)=>({...u,i})).filter(u=>u.upgrade),ready=list.filter(u=>u.upgrade[1]),later=list.filter((u,i)=>!u.upgrade[1]&&list.findIndex(o=>o.name==u.name)==i),left=gold-ready.filter(u=>done.includes(u.i)).reduce((a,u)=>a+u.upgrade[1],0),row=[...ready,...later],three=row.length>2,at=i=>`left:${600+(three?i%3*300:i*440)}px;top:${54+(three?Math.floor(i/3)*74:14)}px`
  return html`<div><div class="abs" style="left:564px;top:22px;bottom:22px;width:2px;background:linear-gradient(#a99a7c,#5f513899);box-shadow:1px 0 0 #000"/><div class="caps abs" style="left:600px;top:22px">Upgrades</div>
  ${row.map((u,i)=>{const now=u.upgrade[1]>0,is=done.includes(u.i),S=state?Relief:Thing;return html`<div class="better" style=${at(i)+(three?'':';width:400px')}><${S} kind="unit" name=${u.upgrade[0]} size=${three?56:72} off=${!now}/><div class="grow" style="line-height:1.25"><div class="name">${u.upgrade[0]}</div><div class="small">${is?'Done':now?u.name:u.upgrade[2]}</div></div>${now&&!is&&html`<${Button} icon="gold" why=${u.upgrade[1]>left&&`Not enough gold: you have ${left}`} onClick=${()=>set([...done,u.i])}>${u.upgrade[1]}<//>`}</div>`})}</div>`})
export const Page=({state})=>{const more=!!state,[done,set]=useState([]),units=all(state),now=u=>{if(!done.includes(units.indexOf(u)))return u;const name=u.upgrade[0];return{...u,name,upgrade:null,does:'Upgraded',moves:'0 / 2',strength:units.find(o=>o.name==name).strength}}
  const cell=more?186:288,size=more?96:110,step=258,H=more?212:180,top=more?30:116,row=[0,more?1:0,more?1:0],gap=more?24:18,at={};
  return html`<div>${(more?[0,1]:[0]).map(r=>html`<div class="rail2" style=${`left:18px;width:1520px;top:${top+r*step+15}px`}/>`)}${army[state].map(([t,list],i)=>{const l=list.map(now).sort((a,b)=>(b.waits||0)-(a.waits||0)),x=at[row[i]]??(more?32:28);at[row[i]]=x+list.length*cell+gap;return html`<div class="abs" style=${`left:${x}px;top:${top+row[i]*step}px`}><${Nameplate} x=0 y=0 h=42 z=2><div class="mid" style="height:26px;white-space:nowrap">${t}</div><//><div class="abs" style="left:0;top:26px">${l.map((u,j)=>html`<${Hung} u=${u} x=${j*cell} w=${cell} size=${size} more=${more}/>`)}</div></div>`})}</div>
  <${Board} x=18 y=${767-18-H} w=1520 h=${H} screws="tl tr bl br"><${Feed} state=${state}/><${Upgrades} state=${state} done=${done} set=${set} gold=${more?late.gold:empire.gold}/><//>`}
