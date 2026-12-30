// What opens behind the three dots at the top right: the large screens you need less often.
import {html,css,part,go} from '../ui/base.js'
import {Board} from '../ui/board.js'
import {Thing} from '../ui/thing.js'
css`.more .line{display:flex;align-items:center;gap:13px;height:50px;padding-left:9px;font-size:17px;font-weight:500;color:var(--on-wood);cursor:pointer;text-shadow:0 1px 1px #000}.more .line:hover{filter:brightness(1.25)}.more .line+.line:before{content:"";position:absolute;left:62px;right:12px;height:1px;margin-top:-50px;background:linear-gradient(90deg,#8f8163aa,#8f816311)}`
const list=[['Victory','victory',['victory','Victory']],['Great people','people',['unit','Great Artist']],['Spies','spies',['other','Spy_White']],['World map','map/world',['tech','Globalization']]]
export const More=part(import.meta.url,'More',()=>html`<${Board} class="more" x=1378 y=94 w=214 h=${list.length*50+12} screws="br"><div style="height:6px"/>${list.map(([name,to,[k,n]])=>html`<div class="line" onClick=${()=>go(to)}><${Thing} kind=${k} name=${n} size=40/>${name}</div>`)}<//>`)
