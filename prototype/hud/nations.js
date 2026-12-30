// The empires you have met, and your own, larger. The small lamp: green a friend, grey at peace, red at war.
import {html,part,go} from '../ui/base.js'
import {Nation} from '../ui/disc.js'
import {nations,met,me} from '../data/game.js'
export const Nations=part(import.meta.url,'Nations',({own=true})=>html`<div>
  ${met.map((n,i)=>html`<${Nation} of=${n} mood=${nations[n].mood} x=${1006+i*60} y=${62} tip=${`${nations[n].name}, ${nations[n].mood=='war'?'at war with you':nations[n].mood=='friend'?'your friend':'at peace'}`} onClick=${()=>go('diplomacy/'+n)}/>`)}
  ${own&&html`<${Nation} of=${me} size=68 x=1266 y=68 tip="America, your empire" onClick=${()=>go('empire/statistics')}/>`}</div>`)
