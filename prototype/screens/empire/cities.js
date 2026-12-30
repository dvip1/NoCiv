// Cities: one board for each, with a view of it, one line of what it brings, and what it builds. Click it to open it, click the sign of a good to sort by it.
import {html,css,part,cx,go,useState} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Board,Picture} from '../../ui/board.js'
import {Button} from '../../ui/button.js'
import {Scroll} from '../../ui/control.js'
import {Good} from '../../ui/disc.js'
import {Ring} from '../../ui/ring.js'
import {CityLabel} from '../../ui/city-label.js'
import {cities} from '../../data/empire.js'
css`
.citypiece{cursor:pointer;transition:filter .12s}.citypiece:hover{filter:brightness(1.1) var(--lift)}.citypiece .onwood{color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000}
.brings{display:flex;gap:2px}.brings>div{display:flex;align-items:center;justify-content:center;gap:9px;width:92px;height:56px;font-size:26px;font-weight:500;cursor:pointer;border-radius:6px}.brings>div:hover{filter:brightness(1.25)}.brings>div.key{color:var(--on-bone);text-shadow:none}
`
export const title='Cities'
const NAMES={food:'Food left over each turn',production:'Production each turn',science:'Science each turn',gold:'Gold each turn',culture:'Culture each turn',faith:'Faith each turn'}
export const Side=()=>html`<span class="num" style="color:var(--on-wood)">${cities.length} cities, ${cities.reduce((a,c)=>a+c.people,0)} citizens</span>`
/** What it builds now, or that it stands idle */
const Work=({c})=>c.builds?html`<div class="row" style="gap:22px"><${Ring} picture=${`pictures/${c.buildsPicture}.png`} size=128 part=${c.done} tone="amber"/><div><div style="font-size:23px;font-weight:500">${c.builds}</div><div class="production" style="font-size:18px;margin-top:5px">${c.turns} turns left</div></div></div>`
  :html`<div class="col" style="gap:16px;align-items:center"><div class="production" style="font-size:21px;font-weight:500">${c.trouble[0]}</div><${Button} big onClick=${e=>{e.stopPropagation();go(c.trouble[2])}}>${c.trouble[1]}<//></div>`
const CityPiece=part(import.meta.url,'CityPiece',({c,y,h,sort,onSort})=>html`<${Board} class="citypiece" x=18 y=${y} w=1514 h=${h} screws="tr br" onClick=${()=>go(c.to)}>
  <${Picture} src=${`empire/${c.view}.webp`} at="50% 60%" x=14 y=14 w=600 h=${h-28}/><${CityLabel} city=${c} x=314 y=52/>
  <div class="abs onwood" style=${`left:636px;top:${h/2-62}px`}><div style="margin-left:18px;font-size:18px">${c.note}</div>
    <div class="brings" style="margin:14px 0 14px">${Object.entries(c.yields).map(([g,v])=>html`<div class=${cx(sort==g&&'key pale')} ...${hover(NAMES[g])} onClick=${e=>{e.stopPropagation();onSort(sort==g?null:g)}}><${Good} of=${g} size=36/>${v}</div>`)}</div></div>
  <div class="abs mid onwood" style="left:1212px;right:26px;top:0;bottom:0"><${Work} c=${c}/></div><//>`)
export const Page=()=>{const[sort,setSort]=useState(null),list=sort?[...cities].sort((a,b)=>b.yields[sort]-a.yields[sort]):cities,h=Math.max(240,Math.min(352,(767-18)/cities.length-18));return html`<${Scroll} x=0 y=0 w=1556 h=767><div style=${`position:relative;height:${18+list.length*(h+18)}px`}>${list.map((c,i)=>html`<${CityPiece} key=${c.name} c=${c} y=${18+i*(h+18)} h=${h} sort=${sort} onSort=${setSort}/>`)}</div><//>`}
