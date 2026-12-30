// All screens on one page, like the pages of a design file: one picture each, and its other states as words. Point at a state to see it, click to open it.
// The small pictures are made by make/overview.sh
import {html,css,part,go,useState} from '../ui/base.js'
import {Scroll} from '../ui/control.js'
import {screens} from './index.js'
css`.all{position:absolute;inset:0;background:url(art/pieces/sheet-leather-green.jpg) 0 0/380px 308px}.all h2{margin:26px 0 14px;font-size:24px;font-weight:500;color:var(--on-wood)}.all .in2{padding:6px 34px 50px}.all .cards{display:grid;grid-template-columns:repeat(4,1fr);gap:28px 24px;align-items:start}
.all .shot{position:relative;height:203px;cursor:pointer;background:#0a0c0e center/cover}.all .shot:hover{filter:brightness(1.12)}.all .called{display:flex;align-items:baseline;gap:10px;margin:9px 0 4px;font-size:19px;font-weight:500}.all .called span{font:14px monospace;color:#8f9b8c}
.all .state{display:inline-block;margin:0 14px 3px 0;font-size:15px;color:#b9c3b4;cursor:pointer}.all .state:hover{color:#fff}`
const address=(s,k)=>s.id+(k?'/'+k:'')
const One=part(import.meta.url,'One',({s})=>{const states=Object.entries(s.states),[at,look]=useState(states[0][0]);return html`<div><div class="shot picture" onClick=${()=>go(address(s,at))} style=${`background-image:url("overview/${address(s,at).replace(/\//g,'-')}.jpg")`}/>
  <div class="called">${s.title}<span>${s.file.replace('screens/','')}</span></div>${states.length>1&&states.map(([k,words])=>html`<span class="state" onMouseEnter=${()=>look(k)} onClick=${()=>go(address(s,k))}>${words}</span>`)}</div>`})
export default()=>html`<div class="all"><${Scroll} x=0 y=0 w=1592 h=900><div class="in2">${[...new Set(screens.map(s=>s.group))].filter(g=>g!='About').map(g=>html`<h2>${g}</h2><div class="cards">${screens.filter(s=>s.group==g).map(s=>html`<${One} s=${s}/>`)}</div>`)}</div><//></div>`
