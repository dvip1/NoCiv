// Choosing something for good.
//   ChoiceBar  the walnut bar at the bottom of a screen: what you hold, what it does, and the one button. Nothing happens before that button is pressed
//   Words      the game's words with signs instead of the names of the yields: "+1 Culture in all cities"
//   effectsOf  the effects of anything in data/rules.json as short lines, ready for Words
import {html,css,part,cx} from './base.js'
import {Board} from './board.js'
import {Button} from './button.js'
import {Round} from './ring.js'
import {Good} from './disc.js'
import {nations,me} from '../data/game.js'
css`
.words .goodpic{display:inline-block;vertical-align:-4px;margin:0 1px 0 3px}.words b{font-weight:600}
.choicebar .pic{position:absolute;left:14px;top:9px;width:66px;height:66px}
.choicebar .effects{position:absolute;display:flex;flex-direction:column;justify-content:center;gap:2px;font-size:16px;line-height:1.22;text-shadow:0 1px 1px #000}
`
const YIELD=/([+−]\d+%?) (Food|Production|Gold|Science|Culture|Faith|Happiness)/
/** The game's words, with signs instead of the names of the yields: "+1 Culture in all cities" */
export const Words=part(import.meta.url,'Words',({children,size=18,style=''})=>html`<span class="words" style=${style}>${String(children).split(new RegExp(YIELD.source+'','g')).reduce((o,s,i)=>{if(i%3==0)o.push(s);else if(i%3==1)o.push(html`<b>${s}</b>`);else o.push(html`<${Good} of=${s.toLowerCase()} size=${size}/>`);return o},[])}</span>`)
/** Tidies the effects: no brackets, a real minus, and "+1 Happiness from every Walls", "… Castle" in one line */
export const effectsOf=t=>{const o=[];for(let e of t.effects){if(/global alert|weight to/.test(e))continue
  e=e.replace(/[{}]/g,'').replace(/(^|\s)-(\d)/g,'$1−$2').replace('a Aqueduct','an Aqueduct').replace('leaderName',nations[me].leader)
  if(/Classical era wonders/.test(e)&&o.length){o[0]=o[0].replace('Ancient era','Ancient and Classical era');continue}
  const m=e.match(/^(.* from every )(.*)$/),i=m?o.findIndex(x=>x.startsWith(m[1])):-1;if(i>=0)o[i]=o[i].replace(/ and /,', ')+' and '+m[2];else o.push(e)}return o}
/** The walnut bar at the bottom of a screen where something is chosen for good: what you hold, and the button. */
export const ChoiceBar=part(import.meta.url,'ChoiceBar',({x=14,y=670,w=1524,h=84,left:l=0,file,name,lines=[],empty,button,why:no,tone='violet',onDo,children})=>{const left=+l;return html`<${Board} class="choicebar" x=${x} y=${y} w=${w} h=${h} screws=${file?'':'tl bl'}>${children}
  ${name?html`<div class="abs" style=${`left:${left}px;top:0`}><div class="pic"><${Round} picture=${file} size=66/></div></div><div class="title abs" style=${`left:${left+98}px;top:0;width:210px;height:${h}px;display:flex;align-items:center;line-height:1.1`}>${name}</div><div class="effects" style=${`left:${left+318}px;top:6px;height:${h-12}px;width:${w-left-318-270}px`}>${lines.map(e=>html`<div><${Words}>${e}<//></div>`)}</div>`
   :html`<div class="abs mid" style=${`left:${left}px;right:270px;top:0;bottom:0;font-size:18px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000`}>${empty}</div>`}
  <${Button} r=20 y=${(h-48)/2} w=226 h=48 big tone=${tone} why=${no} onClick=${onDo}>${button}<//><//>`})
