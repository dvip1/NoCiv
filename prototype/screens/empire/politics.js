// Politics: everybody you know, and wires between those who are at war, are friends or have denounced each other (GlobalPoliticsDiagramGroup.kt). No wire: peace.
// Point at somebody to see only their wires, click to read them at the right, click there to talk.
import {html,css,part,cx,go,useState} from '../../ui/base.js'
import {Board} from '../../ui/board.js'
import {Button} from '../../ui/button.js'
import {Nation} from '../../ui/disc.js'
import {Thing} from '../../ui/thing.js'
import {hover} from '../../ui/hover.js'
import {ring,relations,kinds} from '../../data/empire.js'
import {nations,me} from '../../data/game.js'
import {cityStates} from '../../data/diplomacy.js'
css`
.seat{position:absolute;cursor:pointer;transition:filter .15s}.seat:hover{filter:brightness(1.2)}.seat.away{filter:brightness(.5) saturate(.6)}.seat .label{position:absolute;white-space:nowrap;transform:translate(-50%,-50%);font-size:20px;font-weight:500;text-shadow:0 1px 2px #000,0 0 6px #000}
.sample{width:44px;height:6px;border-radius:3px;box-shadow:0 2px 2px #000a,inset 0 1px 0 #fff3}
.theirs{color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000}.theirs .line{display:flex;align-items:center;gap:16px;height:72px;cursor:pointer}.theirs .line:hover{filter:brightness(1.25)}.theirs .second{color:var(--on-wood-quiet);font-size:15.5px;margin-top:2px}.theirs .kind{font-weight:600;filter:brightness(1.4)}
`
export const title='Politics', desk='leather-brown'
const nameOf=id=>id==me?'You':nations[id]?nations[id].name:cityStates[id].name
const CX=560,CY=378,RX=348,RY=272
const seat=i=>{const a=Math.PI/2+i*2*Math.PI/ring.length;return{x:CX+RX*Math.cos(a),y:CY+RY*Math.sin(a),a}}
const between=(a,b)=>relations.find(r=>(r[0]==a&&r[1]==b)||(r[1]==a&&r[0]==b)),wires=relations.filter(r=>r[2]!='peace'),wired=(a,b)=>wires.includes(between(a,b))
/** The round badge of an empire, or the sign of the kind of a city-state */
const Who=({id,size,tip})=>nations[id]?html`<${Nation} of=${id} size=${size} tip=${tip}/>`:html`<${Thing} kind="citystate" name=${cityStates[id].type} size=${size} tip=${tip}/>`
const Seat=part(import.meta.url,'Seat',({id,i,away,chosen,onPoint,onClick})=>{const p=seat(i),size=id==me?112:nations[id]?96:70;return html`<div class=${cx('seat',away&&'away')} style=${`left:${p.x-size/2}px;top:${p.y-size/2}px;width:${size}px;height:${size}px`} onMouseEnter=${()=>onPoint(id)} onMouseLeave=${()=>onPoint(null)} onClick=${onClick}>${chosen&&html`<div class="abs" style="inset:-5px;border-radius:50%;box-shadow:0 0 0 3.5px #ece1c8,0 0 0 5px #05070a"/>`}<${Who} id=${id} size=${size}/><div class="label" style=${`left:50%;top:${Math.sin(p.a)<-.1?-22:size+22}px${nations[id]?'':';font-size:18px'}`}>${nameOf(id)}</div></div>`})
/** War lies on top */
const Wires=part(import.meta.url,'Wires',({show,only})=>html`<svg class="abs" width="1556" height="767" style="pointer-events:none"><g fill="none" stroke-linecap="round" style="filter:drop-shadow(0 4px 3px #000a)">${[...wires].sort((a,b)=>(a[2]=='war')-(b[2]=='war')).map(([a,b,k])=>{const p=seat(ring.indexOf(a)),q=seat(ring.indexOf(b)),d=`M${p.x} ${p.y}L${q.x} ${q.y}`,seen=(!show||show==a||show==b)&&(!only||only==k||(only=='friend'&&k=='ally'));return html`<g opacity=${seen?1:.12} style="transition:opacity .15s"><path d=${d} stroke="#140d06" stroke-width="10"/><path d=${d} stroke=${kinds[k][1]} stroke-width="6.5"/><path d=${d} stroke="#fff" stroke-opacity=".2" stroke-width="1.6"/></g>`})}</g></svg>`)
/** What one of them has to do with the others. Peace is one line of badges */
const Theirs=part(import.meta.url,'Theirs',({id,onPick})=>{const all=ring.filter(o=>o!=id).map(o=>[o,between(id,o)]).filter(([,r])=>r),l=all.filter(([,r])=>r[2]!='peace').sort((a,b)=>Object.keys(kinds).indexOf(a[1][2])-Object.keys(kinds).indexOf(b[1][2])),calm=all.filter(([,r])=>r[2]=='peace'),n=nations[id],h=Math.max(300,150+l.length*72+(calm.length?116:0)+(id==me?-34:78))
  return html`<${Board} class="theirs" x=1074 y=22 w=460 h=${h} screws="tl tr bl br"><div class="abs row" style="left:28px;top:26px;gap:20px"><${Who} id=${id} size=92/><div><div style="font-size:28px;font-weight:500">${n?n.name:cityStates[id].name}</div><div class="second" style="font-size:17px">${n?n.leader:cityStates[id].type+' city-state'}</div></div></div>
  <div class="abs" style="left:28px;right:28px;top:142px">${l.map(([o,r])=>html`<div class="line" onClick=${()=>onPick(o)}><${Who} id=${o} size=48/><div class="grow"><div style="font-weight:500;font-size:18px">${nameOf(o)}</div>${r[3]&&html`<div class="second">${r[3]}</div>`}</div><span class="kind" style=${`color:${kinds[r[2]][1]}`}>${kinds[r[2]][0]}</span></div>`)}
  ${calm.length>0&&html`<div class="wire" style="margin:12px 0 16px"/><div class="row" style="gap:12px"><span class="grow second" style="font-size:17px">Peace with</span>${calm.map(([o])=>html`<div style="cursor:pointer" onClick=${()=>onPick(o)}><${Who} id=${o} size=44 tip=${nameOf(o)}/></div>`)}</div>`}</div>
  ${id!=me&&html`<${Button} big x=28 y=${h-70} w=404 onClick=${()=>go('diplomacy/'+id)}>Talk to ${nameOf(id)}<//>`}<//>`})
export const Page=()=>{const[point,setPoint]=useState(null),[who,setWho]=useState(me),[only,setOnly]=useState(null),show=point||(who!=me?who:null)
  return html`<div onClick=${()=>setWho(me)} style="position:absolute;inset:0"><${Wires} show=${show} only=${only}/>${ring.map((id,i)=>html`<${Seat} id=${id} i=${i} chosen=${id==who&&who!=me} away=${show&&id!=show&&!wired(id,show)} onPoint=${setPoint} onClick=${e=>{e.stopPropagation();setWho(id)}}/>`)}</div>
  <div class="abs col" style="left:30px;top:28px;gap:17px">${['war','bad','friend'].map(k=>html`<div class="row" style="gap:12px;cursor:pointer" onMouseEnter=${()=>setOnly(k)} onMouseLeave=${()=>setOnly(null)}><div class="sample" style=${`background:${kinds[k][1]}`}/><span>${kinds[k][0]}</span></div>`)}</div>
  <${Theirs} id=${who} onPick=${setWho}/>`}
