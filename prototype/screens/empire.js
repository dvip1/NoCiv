// Your empire: eight pages, each in its own file in screens/empire/. The way to the others are the round discs at the left of the head,
// the same ones as on the map (hud/shortcuts.js). Numbers and words: data/empire.js. A state with /late is the same page on turn 246
import {html,css,part,go} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {Disc} from '../ui/disc.js'
import {TopBar} from '../hud/topbar.js'
import {left,right} from '../hud/shortcuts.js'
import {late} from '../data/empire.js'
import * as cities from './empire/cities.js'
import * as units from './empire/units.js'
import * as statistics from './empire/statistics.js'
import * as politics from './empire/politics.js'
import * as trades from './empire/trades.js'
import * as wonders from './empire/wonders.js'
import * as resources from './empire/resources.js'
import * as news from './empire/news.js'
css`.pages{display:flex;gap:9px;align-items:center}.pages .disc{filter:brightness(1.22) contrast(1.06)}.pages .disc.press:hover{filter:brightness(1.45)}
.pages .disc.here{filter:brightness(1.3);box-shadow:0 0 0 1px #05070a,0 0 0 4px #ece1c8,0 0 0 5px #05070a,0 3px 8px #000}.pages .disc.shut{filter:brightness(.5) saturate(.5);cursor:default}`
/** Each file has: title, Page, and when it needs them desk (what it lies on), Side (in the head at the right), hasLate (there is a turn 246 of it) */
const pages={cities,units,statistics,politics,trades,wonders,resources,news}
const discs=[...left,...right]
/** On turn 246 only the pages that show turn 246 can be opened, so that nobody falls back to turn 29 */
const Pages=part(import.meta.url,'Pages',({now,more})=>html`<div class="pages">${Object.keys(pages).map(id=>{const[icon,tone]=discs.find(d=>d[3]=='empire/'+id),shut=more&&!pages[id].hasLate;return html`<${Disc} icon=${icon} tone=${tone} size=42 class=${id==now?'here':shut&&'shut'} tip=${pages[id].title} onClick=${shut?null:()=>go('empire/'+id+(more?'/'+more:''))}/>`})}</div>`)
export default ({state})=>{const[id,more='']=(state||'cities').split('/'),p=pages[id]||cities;return html`<${Screen} title=${p.title} desk=${p.desk||'leather'} keys=${html`<${Pages} now=${id} more=${more}/>`} side=${p.Side&&html`<${p.Side} state=${more}/>`}><${p.Page} key=${state} state=${more}/><//><${TopBar} have=${more?late:{}}/>`}
