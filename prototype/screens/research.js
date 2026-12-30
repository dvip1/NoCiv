// The technology tree. Pale tiles are known, blue is being researched, bright ones can be chosen now, dark ones come later.
// Click one that can be chosen: it is researched. Click a later one: the way there lights up, with its order.
import {html,css,part,cx,useState} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Across} from '../ui/control.js'
import {Thing,Flat} from '../ui/thing.js'
import {Good,Amount} from '../ui/disc.js'
import {rules,find} from '../data/rules.js'
import {empire,nations,me,now as today,play} from '../data/game.js'
const W=204,H=60,DX=253,DY=71,X0=34,Y0=46   // a tile, and how far apart they are
css`
.tech{position:absolute;width:${W}px;height:${H}px;cursor:pointer;filter:drop-shadow(0 3px 4px #000a);transition:filter .12s}.tech:hover{filter:brightness(1.2) drop-shadow(0 3px 4px #000a)}
.tech .label{position:absolute;left:50px;right:0;top:-1px;font-size:16.5px;font-weight:500;white-space:nowrap;text-shadow:0 1px 1px #000}.tech .time{display:flex;align-items:center;gap:4px;position:absolute;right:0;bottom:-2px;font-size:var(--s);font-weight:500;color:var(--quiet)}
.tech .gives{position:absolute;left:50px;top:21px;display:flex;gap:9px;align-items:center}
.tech.known{color:var(--on-bone)}.tech.known .label{text-shadow:none;font-weight:600;top:10px}
.tech.later:not(.blue) .label{color:#9aa4ab}.tech.later:not(.blue){filter:brightness(.86)}.tech.blue .time{color:var(--science)}.tech.now .time{color:var(--science)}
.tech .step{position:absolute;right:-16px;top:-16px;width:26px;height:26px;border-radius:50%;background:radial-gradient(circle at 50% 20%,#ffe9b0,#c99a3c 60%,#7c5a1c);color:#2b2010;font-weight:700;font-size:15px;box-shadow:0 0 0 1.5px #0a0b0d,0 2px 4px #000}
.era{position:absolute;top:0;height:30px;text-align:center;line-height:22px;text-transform:uppercase;letter-spacing:.14em;font-weight:500;font-size:var(--s);color:#e6dcc4;text-shadow:0 1px 1px #000}
.tree .divide{position:absolute;top:30px;bottom:0;width:2px;background:linear-gradient(#8f8163,#8f816322)}
`
const techs=rules.techs,at=t=>({x:X0+t.column*DX,y:Y0+(t.row-1)*DY})
const turns=t=>Math.ceil(t.cost/empire.science)
const mine=t=>t.unlocks.filter(u=>!u.nation||u.nation==nations[me].name)
/** Everything still missing for a technology, in the order it has to be learned */
const way=(name,known)=>{const out=[],go=n=>{if(known.includes(n)||out.includes(n))return;find(techs,n).requires.forEach(go);out.push(n)};go(name);return out}
const About=({t,state,steps})=>html`<div class="name">${t.name}</div><div class="small">${state=='known'?'You know this':state=='now'?`${today().research.turns} turns left`:steps.length>1?`${steps.length} technologies, ${steps.reduce((a,n)=>a+turns(find(techs,n)),0)} turns`:`${turns(t)} turns`}</div><div class="wire"/>
  ${mine(t).map(u=>html`<div class="fact"><${Flat} kind=${u.kind} name=${u.name} size=20/><span>${u.name}</span>${u.kind=='wonder'&&html`<b class="small">Wonder</b>`}${u.kind=='resource'&&html`<b class="small">becomes visible</b>`}</div>`)}
  ${t.effects.slice(0,3).map(e=>html`<p>${e}</p>`)}`
const Tech=part(import.meta.url,'Tech',({t,state,step,steps,onClick})=>{const p=at(t),gives=mine(t),dark=state=='known'?'#4a4133':state=='later'&&!step?'#7d8a93':'#c3d3de';return html`<div class=${cx('tech key',state,state=='known'?'pale':(state=='now'||step)&&'blue')} style=${`left:${p.x}px;top:${p.y}px`} onClick=${onClick} ...${hover(()=>html`<${About} t=${t} state=${state} steps=${steps}/>`,'right')}>
  <${Thing} kind="tech" name=${t.name} size=62 x=15 y=21 off=${state=='later'&&!step}/><div class="label">${t.name}</div>
  ${state!='known'&&html`<div class="gives">${gives.slice(0,gives.length>3?2:3).map(u=>html`<${Flat} kind=${u.kind} name=${u.name} size=20 color=${dark}/>`)}${gives.length>3&&html`<span style=${`color:${dark};font-weight:700;letter-spacing:.1em;line-height:10px`}>···</span>`}</div>`}
  ${state!='known'&&html`<div class="time"><${Flat} kind="other" name="Timer" size=15 color="currentColor"/>${state=='now'?today().research.turns||turns(t):turns(t)}</div>`}${step&&html`<div class="step mid">${step}</div>`}</div>`})
const Wires=part(import.meta.url,'Wires',({state,steps})=>html`<svg class="abs" width=${X0+18*DX} height="780" style="left:0;top:0;filter:drop-shadow(0 2px 1px #000b)">${techs.flatMap(t=>t.requires.map(r=>{const a=at(find(techs,r)),b=at(t),x1=a.x+W-4,y1=a.y+H/2,x2=b.x+2,y2=b.y+H/2,m=x2-24,r2=Math.min(9,Math.abs(y2-y1)/2),s=Math.sign(y2-y1),lit=state(r)=='known'&&state(t.name)!='later',on=steps.includes(t.name)
  return {on,lit,p:html`<path d=${y1==y2?`M${x1} ${y1}H${x2}`:`M${x1} ${y1}H${m-r2}Q${m} ${y1} ${m} ${y1+s*r2}V${y2-s*r2}Q${m} ${y2} ${m+r2} ${y2}H${x2}`} fill="none" stroke=${on?'#ffd98a':lit?'#c9b283':'#6b5d42'} stroke-width=${on?3.4:2.4}/>`}})).sort((a,b)=>(a.on-b.on)||(a.lit-b.lit)).map(w=>w.p)}</svg>`)
export default ({state})=>{const known=play.passed>=3?[...empire.known,empire.research.name]:empire.known,[now,setNow]=useState(today().research.name),[goal,setGoal]=useState(state=='path'?'Education':null)
  const of=n=>known.includes(n)?'known':n==now?'now':find(techs,n).requires.every(r=>known.includes(r))?'open':'later',steps=goal?way(goal,known):[]
  const eras=rules.eras.map(e=>{const c=techs.filter(t=>t.era==e).map(t=>t.column);return{e,from:Math.min(...c),to:Math.max(...c)}}).filter(e=>e.from<99)
  return html`<${Screen} title="Research" side=${html`<${Amount} of="science" size=22>+${empire.science} each turn<//>`}>
  <${Across} x=0 y=0 w=1556 h=767 at=${goal?DX*1.4:0}><div class="tree" style=${`position:relative;height:749px;width:${X0+18*DX}px`}>
    ${eras.map((e,i)=>html`<div class="era strip" style=${`left:${i?X0+e.from*DX-28:0}px;width:${(e.to+1-e.from)*DX+(i?0:6)}px`}>${e.e} era</div>${i>0&&html`<div class="divide" style=${`left:${X0+e.from*DX-29}px`}/>`}`)}
    <${Wires} state=${of} steps=${steps}/>
    ${techs.map(t=>{const s=of(t.name);return html`<${Tech} t=${t} state=${s} steps=${way(t.name,known)} step=${steps.length>1&&steps.includes(t.name)?steps.indexOf(t.name)+1:null} onClick=${()=>{if(s=='open'){setNow(t.name);setGoal(null);if(play.passed>=3)play.research={name:t.name,turns:turns(t),part:0}}else if(s=='later')setGoal(goal==t.name?null:t.name)}}/>`})}</div><//><//><${TopBar}/>`}
