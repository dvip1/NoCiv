// The world tracker: what your science and your culture lead to next.
import {html,css,part,go,useState} from '../ui/base.js'
import {Board,Well} from '../ui/board.js'
import {Ring} from '../ui/ring.js'
import {Amount} from '../ui/disc.js'
import {pictureOf,Flat} from '../ui/thing.js'
import {rules,find} from '../data/rules.js'
import {now,nations,me} from '../data/game.js'
css`
.tracker .line{position:absolute;left:80px;right:14px;top:8px;display:flex;justify-content:space-between;align-items:baseline}
.tracker .fold{position:absolute;left:14px;top:9px;width:16px;height:15px;display:flex;flex-direction:column;justify-content:space-between;cursor:pointer}.tracker .fold i{height:2px;background:var(--on-wood-quiet);box-shadow:0 1px 1px #000}
`
export const Tracker=part(import.meta.url,'Tracker',({x=4,y=90})=>{const[open,set]=useState(true),e=now(),turns=n=>n>1?n+' turns':n==1?'1 turn':'now';return html`<${Board} class="tracker" x=${x} y=${y} w=342 h=${open?210:34} screws=${open?'tr br':''}>
  <div class="fold" onClick=${()=>set(!open)}><i/><i/><i/></div><div class="caps abs" style="left:0;right:0;top:8px;text-align:center">World tracker</div>
  ${open&&html`<${Well} kind="enamel-blue" x=8 y=32 w=326 h=84 onClick=${()=>go('research')}>
    <${Ring} picture=${pictureOf('tech',e.research.name).file} zoom=104 x=38 y=42 size=84 part=${e.research.part} tone="blue"/>
    <div class="line"><span class="name">${e.research.name}</span><span class="num science">${turns(e.research.turns)}</span></div>
    <div class="row abs" style="left:80px;top:43px;gap:16px">${find(rules.techs,e.research.name).unlocks.filter(u=>!u.nation||u.nation==nations[me].name).slice(0,5).map(u=>html`<${Flat} kind=${u.kind} name=${u.name} size=27 color="#b9cfe0" tip=${u.name}/>`)}</div><//>
  <${Well} kind="enamel-violet" x=8 y=122 w=326 h=80 onClick=${()=>go('policies')}>
    <${Ring} picture="discs/policies-violet.png" zoom=122 x=38 y=40 size=84 part=${Math.min(1,e.policy.have/e.policy.need)} tone="violet"/>
    <div class="line"><span class="name">Next policy</span><span class="num culture">${turns(e.policy.turns)}</span></div>
    <div class="row abs" style="left:80px;top:41px;gap:14px"><${Amount} of="culture" size=22 plain>${e.policy.have} / ${e.policy.need}<//><span class="num culture">+${e.culture}</span></div><//>`}<//>`})
