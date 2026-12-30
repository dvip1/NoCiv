// What happened since your last turn, newest at the top. The words of one of them are open, the others show them when you point at them.
import {html,part,go} from '../ui/base.js'
import {Note} from '../ui/board.js'
import {Disc} from '../ui/disc.js'
import {news} from '../data/game.js'
export const News=part(import.meta.url,'News',({items=news,open=2})=>html`<div><div class="scroll abs" style=${`left:1574px;top:92px;width:9px;height:${items.length*60+62}px`}/>
  ${items.map((n,i)=>html`<${Disc} icon=${n.icon} tone=${n.tone||'blue'} size=50 x=1548 y=${126+i*60} tip=${i==open?null:n.words} onClick=${()=>n.to&&go(n.to)}/>${i==open&&html`<${Note} r=82 y=${126+i*60-15} h=31 style="line-height:13px;padding:0 5px;white-space:nowrap">${n.words}<//>`}`)}
  <${Disc} icon="more" size=50 x=1548 y=${126+items.length*60} tip="All news" onClick=${()=>go('empire/news')}/></div>`)
