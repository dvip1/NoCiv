// New game, third page: the rules. How hard, how long and with what it begins at the left, who plays and how to win at the right.
import {html,css,part,go,cx,useState,useEscape} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Board} from '../../ui/board.js'
import {Button,Keys,Close} from '../../ui/button.js'
import {Slider} from '../../ui/control.js'
import {Thing} from '../../ui/thing.js'
import {rules} from '../../data/rules.js'
import {levels,speeds,starts,victories,barbarians,barbariansSay} from '../../data/start.js'
import {Sign,empires,short,allPainted,InRow} from './signs.js'
css`
.win{display:flex;flex-direction:column;align-items:center;gap:8px;font-size:17px;font-weight:500;cursor:pointer;color:#8f978d;text-shadow:0 1px 1px #000;transition:filter .12s}
.win.on{color:#fff}.win:hover{filter:brightness(1.18)}
.win .how{font-size:15px;font-weight:400;line-height:1.2;text-align:center;padding:0 10px;color:#b4bcae}
.therules .says{color:var(--on-wood-quiet)}
.therules .title,.therules .name{color:var(--on-wood);text-shadow:0 1px 1px #000,0 0 5px #000a}
.therules .arrow{cursor:pointer;font-size:12px;padding:6px}.therules .arrow:hover{color:#fff}
`
export const levelNames=Object.keys(levels)
const eraNames=Object.keys(starts)

// --- at the left, on the walnut
const Level=part(import.meta.url,'Level',({o,set})=>html`<div class="abs" style="left:32px;top:30px;width:576px">
  <div class="large">${levelNames[o.level]}</div><div class="says" style="margin-top:12px">${levels[levelNames[o.level]]}</div>
  <${Slider} x=10 y=92 w=556 steps=${levelNames} value=${o.level} onChange=${v=>set({level:v})}/>
  <div class="abs row small" style="left:0;right:0;top:124px;justify-content:space-between;color:var(--on-wood-quiet)"><span>Easy</span><span>Hard</span></div></div>`)

const Speed=part(import.meta.url,'Speed',({o,set})=>html`<div class="abs" style="left:32px;top:214px;width:576px">
  <${Keys} fill x=0 y=0 w=579 value=${o.speed} onChange=${v=>set({speed:v})} options=${Object.keys(speeds).map(s=>[s,s])}/>
  <div class="says" style="position:absolute;top:50px">${speeds[o.speed][0]} turns. ${speeds[o.speed][1]}</div></div>`)

/** When the game begins, and what everybody has then */
const Beginning=part(import.meta.url,'Beginning',({o,set})=>{
  const era=eraNames[o.era],[settlers,workers,soldiers,soldier]=starts[era]
  const groups=[[settlers,'Settler'],[workers,'Worker'],[soldiers,soldier]].filter(g=>g[0])
  const have=groups.flatMap(([n,unit])=>Array(n).fill(unit))
  const painted=allPainted(groups.map(g=>['unit',g[1]]))
  const step=d=>()=>set({era:(o.era+d+eraNames.length)%eraNames.length})
  const size=have.length>9?52:have.length>7?58:78,gap=have.length>8?-1:have.length>7?6:12
  return html`<div class="abs" style="left:32px;top:324px;width:576px"><div class="wire"/>
    <div class="title abs" style="left:0;top:18px">You begin with</div>
    <div class="row abs" style="right:0;top:17px;gap:12px;font-size:19px;font-weight:500">
      <span class="arrow" onClick=${step(-1)}>◀</span><span style="min-width:150px;text-align:center">${era} era</span><span class="arrow" onClick=${step(1)}>▶</span></div>
    <div class="row abs" style=${`left:0;top:62px;height:78px;gap:${gap}px`}>
      ${have.map(unit=>html`<${InRow} painted=${painted} kind="unit" name=${unit} size=${size} tip=${unit}/>`)}
      ${have.length<4&&html`<span style="font-size:18px;margin-left:6px">${groups.map(([n,unit])=>`${n} ${unit}${n>1?'s':''}`).join(', ')}</span>`}</div></div>`})

const Barbarians=part(import.meta.url,'Barbarians',({o,set})=>html`<div class="abs" style="left:32px;top:488px;width:576px"><div class="wire"/>
  <${Thing} kind="improvement" name="Barbarian encampment" size=100 x=50 y=83 off=${o.barbarians=='none'}/>
  <div class="title abs" style="left:122px;top:28px">Barbarians</div>
  <div class="small abs" style="right:0;top:33px;color:var(--on-wood-quiet)">${barbariansSay[o.barbarians]}</div>
  <${Keys} fill x=122 y=76 w=457 h=44 value=${o.barbarians} onChange=${v=>set({barbarians:v})} options=${barbarians}/></div>`)

// --- at the right, on the leather
/** Another player: the computer or somebody at this computer, and which empire */
const OnePlayer=part(import.meta.url,'OnePlayer',({y,player,mine,only,onChange,onRemove,onClose})=>html`<${Board} x=690 y=${y} w=640 h=330 z=6 screws="tl bl br"><${Close} r=12 y=12 onClick=${onClose}/>
  <${Keys} x=22 y=16 value=${player.who} onChange=${who=>onChange({who})} options=${[['computer','Computer'],['person','Somebody here']]}/>
  <${Button} tone="dark" x=352 y=17 h=36 onClick=${onRemove} why=${only&&'You need at least one other empire'}>Remove<//>
  <div class="abs" style="left:22px;top:72px;width:600px;display:flex;flex-wrap:wrap;gap:12px 13px">
    ${['Random',...empires.map(n=>n.name).filter(n=>n!=mine)].map(n=>html`<${Sign} of=${n} size=48 on=${n==(player.nation||'Random')} tip=${short(n)}
      onClick=${()=>onChange({nation:n=='Random'?null:n})}/>`)}</div><//>`)

/** A dark place with a plus: one more player */
const Free=part(import.meta.url,'Free',({size})=>html`<div class="sign" style=${`position:relative;width:${size}px;height:${size}px;filter:brightness(.8)`}>
  <i style="inset:3px;background:#141a20"/><i class="mark" style=${`inset:${size*.32}px;background:#cfd6dc;--m:url("art/flat/other/New.webp")`}/></div>`)

/** Who sits at the table: you, the computer, or somebody else at this computer. Click a place to change it */
const Players=part(import.meta.url,'Players',({o,set})=>{
  const [at,setAt]=useState(null);useEscape(at!=null,()=>setAt(null))
  const all=o.players,size=all.length<7?88:all.length<15?66:46,gap=size>80?20:12,named=size>60
  const person=i=>'Person '+(2+all.slice(0,i).filter(p=>p.who=='person').length)
  const nameOf=(p,i)=>p.who=='person'?person(i):p.nation?short(p.nation):'Random'
  return html`<div><div class="title abs" style="left:690px;top:24px">Who plays</div>
    <div class="abs row" style=${`left:690px;top:70px;width:840px;gap:${gap}px;flex-wrap:wrap`}>
      <div class="win on"><${Sign} of=${o.nation} size=${size} on onClick=${()=>go('newgame')} tip=${short(o.nation)}/>${named&&'You'}</div>
      ${all.map((p,i)=>html`<div class="win on" style="font-weight:400" onClick=${()=>setAt(at==i?null:i)}>
        <${Sign} of=${p.nation||'Random'} size=${size} on=${i==at} onClick=${()=>{}} tip=${!named&&(p.nation||'Random')}/>${named&&nameOf(p,i)}</div>`)}
      ${all.length<empires.length-1&&html`<div class="win on" onClick=${()=>set({players:[...all,{who:'computer'}]})} ...${hover('One more')}>
        <${Free} size=${size}/>${named&&html`<span style="visibility:hidden">+</span>`}</div>`}</div>
    ${all[at]&&html`<${OnePlayer} y=${size>80?208:238} player=${all[at]} mine=${o.nation} only=${all.length<2} onClose=${()=>setAt(null)}
      onChange=${v=>set({players:all.map((p,i)=>i==at?{...p,...v}:p)})} onRemove=${()=>{set({players:all.filter((_,i)=>i!=at)});setAt(null)}}/>`}</div>`})

const MOST=rules.nations.filter(n=>n.cityState).length
const CityStates=part(import.meta.url,'CityStates',({o,set})=>html`<div class="abs" style="left:690px;top:234px;width:820px;height:90px">
  <${Thing} kind="other" name="CityState" size=72 x=44 y=44/>
  <div class="name abs" style="left:98px;top:6px;font-size:20px">${o.states||'No'} ${o.states==1?'city-state':'city-states'}</div>
  <${Slider} x=106 y=44 w=640 min=0 max=${MOST} value=${o.states} onChange=${v=>set({states:v})}/></div>`)

/** The ways to win. One of them has to count */
const Victories=part(import.meta.url,'Victories',({o,set})=>{
  const last=Object.values(o.wins).filter(Boolean).length<2
  const says=on=>on&&last?'One has to count':on?'Counts. Click to leave it out':'Does not count'
  return html`<div class="abs" style="left:690px;top:360px;width:836px"><div class="wire"/><div class="title" style="margin:22px 0 24px">How to win</div>
    <div style="display:grid;grid-template-columns:repeat(5,1fr)">${Object.entries(victories).map(([v,how])=>{const on=o.wins[v]
      return html`<div class=${cx('win',on&&'on')} onClick=${()=>!(on&&last)&&set({wins:{...o.wins,[v]:!on}})} ...${hover(says(on))}>
        <${Thing} kind="victory" name=${v} size=112 off=${!on}/>${v}<span class="how">${how}</span></div>`})}</div></div>`})

export const TheRules=part(import.meta.url,'TheRules',p=>html`<div class="therules">
  <${Board} x=22 y=20 w=640 h=660 screws="tl tr bl br"><${Level} ...${p}/><${Speed} ...${p}/><${Beginning} ...${p}/><${Barbarians} ...${p}/><//>
  <${CityStates} ...${p}/><${Victories} ...${p}/><${Players} ...${p}/></div>`)
