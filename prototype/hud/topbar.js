// The black strip at the top: what you have, the turn, help and the menu.
import {html,css,part,go,signed} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Amount} from '../ui/disc.js'
import {now} from '../data/game.js'
css`
.topbar{position:absolute;left:0;top:0;width:1600px;height:33px;z-index:20;background:#000;border-bottom:2px solid;border-image:linear-gradient(90deg,#6a5c41,#8f8163 50%,#6a5c41) 1;box-shadow:0 1px 0 #000;display:flex;align-items:center;gap:20px;padding:0 14px 0 10px;font-size:15.5px}
.topbar .menu{width:22px;height:20px;display:flex;flex-direction:column;justify-content:space-evenly;cursor:pointer}.topbar .menu i{height:2px;background:var(--text)}.topbar .help{font-size:20px;font-weight:600;cursor:pointer}
`
/** have: other numbers than those of turn 29, for screens from later in the game */
export const TopBar=part(import.meta.url,'TopBar',({have={}})=>{const d={...now(),...have};return html`<div class="topbar">
  <${Amount} of="science" size=22 tip="Science each turn">${signed(d.science)}<//>
  <${Amount} of="culture" size=22 tip="Culture each turn">${signed(d.culture)}<//>
  <${Amount} of="faith" size=22 tip="Faith you have, and each turn">${d.faith} (${signed(d.faithPerTurn)})<//>
  <${Amount} of="gold" size=22 tip="Gold you have, and each turn">${d.gold} (${signed(d.goldPerTurn)})<//>
  <${Amount} of="happiness" size=22 tip="Happiness">${d.happiness}<//>
  <${Amount} of="horses" size=22 plain tip="Horses you can use">${d.horses}<//>
  <span class="grow"/><span style="color:#d8d3c2">Turn ${d.turn} / ${d.turns}</span><span class="quiet">${d.year}</span>
  <span class="help" ...${hover('Civilopedia')} onClick=${()=>go('civilopedia')}>?</span><span class="menu" ...${hover('Menu')} onClick=${()=>go('menu')}><i/><i/><i/></span></div>`})
