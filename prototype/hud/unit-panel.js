// The chosen unit: who it is, how far it can still go, its health, the land it stands on, and its orders above. unit = one of `ours` in data/moments.js, with the land it stands on
import {html,css,part,go,useState,useEscape} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Board,Well} from '../ui/board.js'
import {Ring} from '../ui/ring.js'
import {Disc,Symbol,Good,Amount} from '../ui/disc.js'
import {ours} from '../data/moments.js'
css`.unitpanel .arrow{position:absolute;top:11px;font-size:11px;color:var(--on-wood-quiet);cursor:pointer}.unitpanel .arrow:hover{color:#fff}.other{position:absolute;left:14px;right:14px;height:35px;line-height:35px;font-weight:500;color:var(--on-wood);cursor:pointer;text-shadow:0 1px 1px #000}.other:hover{color:#fff}`
/** Where an order leads, when the screen doesn't say something else */
const LEADS={build:'units/build',promote:'units/promote'},orderOf=icon=>icon.split('/').pop()
const MORE=[['Sleep until healed','map/next'],['Look it up in the Civilopedia','civilopedia'],['Disband unit','map/next']]
export const UnitPanel=part(import.meta.url,'UnitPanel',({unit:u=ours.worker,onOrder=()=>{}})=>{const[more,setMore]=useState(false),give=icon=>{const o=orderOf(icon);if(o=='more')return setMore(!more);onOrder(icon);if(LEADS[o]?!location.hash.endsWith(LEADS[o]):o!='found')go(LEADS[o]||'map/next')},turn=()=>go(u.name=='Worker'?'units/move':'map/unit');useEscape(more,()=>setMore(false))
  return html`<div>
  ${u.orders.map(([icon,name],i)=>html`<${Disc} icon=${icon} tone="steel" size=44 x=${1122+i*50} y=718 tip=${name} onClick=${()=>give(icon)}/>`)}
  ${more&&html`<${Board} x=1130 y=574 w=244 h=116 z=6>${MORE.map(([name,to],i)=>html`<div class="other" style=${`top:${5+i*35}px`} onClick=${()=>go(to)}>${name}</div>`)}<//>`}
  <${Board} class="unitpanel" x=1070 y=746 w=304 h=148 screws="tr br"><div class="title abs" style="left:112px;right:6px;top:7px;text-align:center;font-size:19px">${u.name}</div><span class="arrow" style="left:121px" onClick=${turn} ...${hover('The unit before')}>◀</span><span class="arrow" style="right:15px" onClick=${turn} ...${hover('The next unit')}>▶</span>
    <${Ring} picture=${u.picture} size=102 x=56 y=76 part=${u.health/100} tone="green"/>
    <${Well} x=112 y=35 w=88 h=34 tip="Movement left this turn"><div class="mid" style="height:34px;gap:8px"><${Symbol} icon="steps" size=20/><span class="num">${u.moves}</span></div><//><${Well} x=206 y=35 w=88 h=34 tip="Health"><div class="mid" style="height:34px;gap:8px"><${Good} of="heart" size=20/><span class="num">${u.health}</span></div><//>
    <${Well} x=112 y=76 w=182 h=62><div style="padding:9px 12px;font-weight:500">${u.land||'Plains'}<div class="row" style="gap:14px;margin-top:3px">${Object.entries(u.gives||{food:1,production:1}).map(([g,n])=>html`<${Amount} of=${g} plain>${n}<//>`)}</div></div><//><//></div>`})
