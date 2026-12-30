// Trades: each treaty is a sheet of paper with the badge of the other side. Those that wait for an answer lie at the left, the running ones carry the turns that are left.
// Turn 29 has only two: they lie there large, under the banner of the other side. Turn 246 has five.
import {html,css,part,cx,go,signed,useState} from '../../ui/base.js'
import {Button} from '../../ui/button.js'
import {Nation,Good} from '../../ui/disc.js'
import {Thing} from '../../ui/thing.js'
import {Bar} from '../../ui/control.js'
import {Banner} from '../../ui/banner.js'
import {trades} from '../../data/empire.js'
import {nations} from '../../data/game.js'
css`
.sheet{position:absolute;z-index:1;color:#2c2115;transition:left .3s}.sheet .paper{position:absolute;inset:0;background:url(art/empire/paper.webp) center/100% 100%;filter:drop-shadow(0 9px 10px #000b)}
.sheet .btn{color:var(--text)}.sheet .part{position:absolute;left:30px;right:26px}.sheet .head2{font-size:15px;letter-spacing:.09em;text-transform:uppercase;font-weight:600;color:#75582f;border-bottom:1.5px solid #75582f66;padding-bottom:5px;margin-bottom:10px}
.sheet .item2{display:flex;align-items:center;gap:13px;height:60px;font-size:19px;font-weight:500}.sheet .item2 small{display:block;font-size:16px;font-weight:400;color:#6a5434;margin-top:1px}
.sheet.large .part{left:46px;right:44px}.sheet.large .item2{height:76px;font-size:23px;gap:18px}
.group2{position:absolute;top:18px;font-size:17px;transition:left .3s}
`
export const title='Trades', hasLate=true, desk='wood'
/** Something that is given: a resource, a treaty, or gold */
const Item=({it:[kind,name,words,more],size})=>html`<div class="item2">${kind=='gold'||kind=='money'?html`<${Good} of="gold" size=${size-6} style="margin:0 3px"/>`:html`<${Thing} kind=${kind} name=${name} size=${size}/>`}<span>${words}${more&&html`<small>${more}</small>`}</span></div>`
/** kind = running | offer (they wait for you) | sent (you wait for them). large: on turn 29 */
const Sheet=part(import.meta.url,'Sheet',({t,x,kind,large,turn=0,onAway,onAccept})=>{const n=nations[t.with],edge=large?46:28,s=large?64:50;return html`<div class=${cx('sheet',large&&'large')} style=${`left:${x}px;top:64px;width:${large?486:286}px;height:${large?668:650}px`}><div class="paper" style=${`transform:rotate(${turn}deg)`}/>
  <div class="abs row" style=${`left:${edge}px;top:${large?38:30}px;gap:18px`}><${Nation} of=${t.with} size=${large?84:66}/><div style=${`font-size:${large?32:25}px;font-weight:600`}>${n.name}</div></div>
  <div class="part" style=${`top:${large?150:122}px`}><div class="head2">You get</div>${t.they.map(i=>html`<${Item} it=${i} size=${s}/>`)}</div><div class="part" style=${`top:${large?288:300}px`}><div class="head2">You give</div>${t.you.map(i=>html`<${Item} it=${i} size=${s}/>`)}</div>
  ${kind=='running'?html`<div class="abs" style=${`left:${edge+2}px;right:${edge}px;bottom:${large?64:46}px`}><div style=${`font-size:${large?28:24}px;font-weight:600;margin-bottom:12px`}>${t.turns} turns left</div><${Bar} part=${t.turns/t.of} tone=${t.turns<8?'amber':'blue'}/></div>`
  :kind=='offer'?html`<div class="abs row" style=${`left:${edge}px;right:${edge-2}px;bottom:${large?54:40}px;gap:10px`}><${Button} big=${large} tone="green" style="flex:1" onClick=${onAccept}>Accept<//>${large&&html`<${Button} big tone="dark" onClick=${()=>go('trade/offer')}>Change<//>`}<${Button} big=${large} tone="dark" style=${large?'':'flex:1'} onClick=${onAway}>Refuse<//></div>`
  :html`<div class="abs col" style="left:28px;right:26px;bottom:34px;gap:14px"><div style="font-size:18px">${n.name} answers in its turn</div><${Button} tone="dark" onClick=${onAway}>Take back<//></div>`}</div>`})
export const Side=({state})=>html`<span class="amount gold"><${Good} of="gold" size=22/>${signed(trades[state].each)} each turn from trades</span>`
/** What waits lies at the left. An offer you accept moves over to the running ones, one you refuse or take back is gone */
export const Page=({state})=>{const large=!state,step=large?776:298,[wait,setWait]=useState(trades[state].wait),[run,setRun]=useState(trades[state].run),away=w=>setWait(wait.filter(o=>o!=w)),line=wait.length*step+(wait.length?(large?2:28):0),first=large?262:22,tilt=[-.7,.5,-.5,.6,.4]
  const accept=w=>{away(w);setRun([{...w,turns:30,of:30},...run])}
  return html`<div>${wait.length>0&&html`<div class="group2 caps" style=${`left:${large?290:34}px`}>Waiting for ${large?'your':'an'} answer</div>${!large&&html`<div class="abs" style=${`left:${line}px;top:24px;bottom:24px;width:2px;background:linear-gradient(#a99a7c,#5f513899);box-shadow:1px 0 0 #000`}/>`}`}<div class="group2 caps" style=${`left:${line+(large?290:36)}px`}>Running</div>
  ${large&&[...wait,...run].map((t,i)=>html`<${Banner} of=${t.with} x=${i*step+14} y=${30} h=520/>`)}
  ${wait.map((w,i)=>html`<${Sheet} key=${w.with+w.kind} large=${large} t=${w} kind=${w.kind} x=${first+i*step} turn=${tilt[i]} onAway=${()=>away(w)} onAccept=${()=>accept(w)}/>`)}
  ${run.map((t,i)=>html`<${Sheet} key=${t.with+t.turns} large=${large} t=${t} kind="running" x=${line+first+i*step} turn=${tilt[(i+2)%5]}/>`)}</div>`}
