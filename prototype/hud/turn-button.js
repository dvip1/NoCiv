// The large button at the bottom right: always the next thing to do, in the game's own order (NextTurnAction).
//   now = build (a city needs something to build) | alert (a unit needs orders) | next (end the turn)
//   waits = what else waits, as small signs at its rim: [[icon,'words',onClick],…]
import {html,css,part,go} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Button} from '../ui/button.js'
import {Note} from '../ui/board.js'
import {Disc,Good} from '../ui/disc.js'
import {empire} from '../data/game.js'
css`
.note.warm{color:#ffe3a0}
.dial{position:absolute;left:1406px;top:703px;width:196px;height:196px;background-size:100% 100%;cursor:pointer;filter:drop-shadow(0 5px 7px #000b);transition:filter .12s}.dial:hover{filter:brightness(1.1) drop-shadow(0 5px 7px #000b)}
/* breathes slowly, only in a golden age */
.dial .glow{position:absolute;inset:39px;border-radius:50%;background:radial-gradient(circle closest-side,#0000 44%,#ffa53a40 49%,#ffb04ae6 54%,#ff9a2e99 60%,#ff8a1e33 72%,#0000 86%);mix-blend-mode:screen;animation:breathe 2.6s ease-in-out infinite}
@keyframes breathe{50%{opacity:.35}}@media(prefers-reduced-motion:reduce){.dial .glow{animation:none}}
`
export const words={build:'Choose production',alert:'Unit needs orders',next:'Next turn'}
export const TurnButton=part(import.meta.url,'TurnButton',({now='next',say=words[now],golden,waits=[],onClick})=>html`<div>
  <${Note} class="blue" x=1414 y=666 w=180 h=36 style="line-height:16px;text-align:center;text-transform:uppercase;letter-spacing:.02em;font-weight:500;font-size:14.5px;white-space:nowrap;padding:0">${say}<//>
  <div class="dial" style=${`background-image:url(art/clock/${golden?'gold-':''}${now}.png)`} onClick=${onClick}>${golden&&html`<div class="glow"/>`}</div>
  ${waits.map(([icon,w,f],i)=>html`<${Disc} icon=${icon} size=38 x=1417 y=${754+i*42} tip=${w} onClick=${f}/>`)}
  <div ...${hover('Happiness saved for the next golden age')} onClick=${()=>go('empire/statistics')}><${Note} x=${golden?1402:1438} y=868 w=${golden?192:132} h=30 class=${golden?'warm':''} style="display:flex;align-items:center;justify-content:center;gap:9px;cursor:pointer;line-height:10px"><${Good} of="sun" size=19/><span class="num" style="font-weight:400;font-size:15px">${golden?`Golden age, ${empire.goldenAge.left} turns`:`${empire.goldenAge.saved} / ${empire.goldenAge.needed}`}</span><//></div></div>`)
