// The name plate of a city on the map: citizens, growth, capital, name, what it builds, and its strength in the tab on top.
// The game has the same parts in CityTable.kt and DefenceTable.kt. Builds nothing: a small ! instead of a picture. city = an entry like `washington` in data/game.js
import {html,css,part} from './base.js'
import {hover} from './hover.js'
import {nations} from '../data/game.js'
css`
.citylabel{position:absolute;width:226px;height:30px;filter:drop-shadow(0 3px 4px #000c);text-shadow:0 1px 1px #000}.citylabel.press{cursor:pointer}.citylabel.press:hover{filter:brightness(1.12) drop-shadow(0 3px 4px #000c)}
.citylabel>*{position:absolute}.citylabel b{font-weight:500;transform:translate(-50%,-50%);white-space:nowrap;line-height:1}
`
/** Light, middle and dark of an empire's colour */
const shades=hex=>{const c=[1,3,5].map(i=>parseInt(hex.slice(i,i+2),16)),to=(k,w)=>`rgb(${c.map(v=>Math.round(v*k+w))})`;return[to(.88,58),to(1.08,2),to(.76,0)]}
const star=['',''];for(let i=0;i<5;i++){const t=(r,k)=>{const g=(i+k)*Math.PI*.4-Math.PI/2;return `${(r*Math.cos(g)).toFixed(2)} ${(r*Math.sin(g)).toFixed(2)}`};star[0]+=`M0 0L${t(9.4,0)}L${t(4,.5)}Z`;star[1]+=`M0 0L${t(9.4,0)}L${t(4,-.5)}Z`}
let n=0
/** x, y: the middle of its upper edge */
export const CityLabel=part(import.meta.url,'CityLabel',({city:o,x=o.x,y=o.y,onClick,tip})=>{const u='c'+n++,w=226,m=113,c=shades(nations[o.owner].colour),pill=`M15 0H${w-15}A15 15 0 0 1 ${w-15} 30H15A15 15 0 0 1 15 0Z`,tab=`M${m-46} 0L${m-29} -7V-14Q${m-29} -19 ${m-24} -19H${m+24}Q${m+29} -19 ${m+29} -14V-7L${m+46} 0Z`,cy=o.capital?m+9:m
  return html`<div class=${'citylabel'+(onClick?' press':'')} style=${`left:${x-m}px;top:${y}px`} onClick=${onClick} ...${hover(tip)}>
  <svg width=${w} height="60" viewBox=${`0 -24 ${w} 60`} style="left:0;top:-24px;overflow:visible"><defs><linearGradient id=${'r'+u} x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e6d8b4"/><stop offset=".5" stop-color="#b09a6c"/><stop offset="1" stop-color="#74603c"/></linearGradient><linearGradient id=${'n'+u} x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color=${c[0]}/><stop offset=".5" stop-color=${c[1]}/><stop offset="1" stop-color=${c[2]}/></linearGradient><linearGradient id=${'d'+u} x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2a2723"/><stop offset="1" stop-color="#12100e"/></linearGradient><clipPath id=${'p'+u}><path d=${pill}/></clipPath></defs>
   <g stroke="#0a0b0d" stroke-width="6.5" stroke-linejoin="round"><path d=${tab}/><path d=${pill}/></g><path d=${tab} fill=${`url(#d${u})`} stroke=${`url(#r${u})`} stroke-width="2.6" stroke-linejoin="round"/><path d=${pill} fill=${`url(#n${u})`} stroke=${`url(#r${u})`} stroke-width="4"/>
   <g clip-path=${`url(#p${u})`}><rect x=${w-34} width="34" height="30" fill=${`url(#d${u})`}/><rect width=${w} height="3" fill="#0006"/><rect y="28.4" width=${w} height="1.6" fill="#fff2"/><rect x="33" width="6" height="30" fill="#07090b"/><rect x="34" y=${30-30*o.grown} width="4" height="30" fill="#7fc04a"/><rect x=${w-40} width="6" height="30" fill="#07090b"/><rect x=${w-39} y=${30-30*o.next} width="4" height="30" fill="#7c4f1c"/><rect x=${w-39} y=${30-30*o.done} width="4" height="30" fill="#e0952f"/></g>
   <g transform=${`translate(${m-13} -9)`}><path d="M0 -7.2C2.2 -5.8 4.4 -5.3 6.4 -5.3C6.6 1 4.6 5.2 0 7.6C-4.6 5.2 -6.6 1 -6.4 -5.3C-4.4 -5.3 -2.2 -5.8 0 -7.2Z" fill="#dcd8cc" stroke="#000a" stroke-width=".8"/><path d="M0 -7.2C2.2 -5.8 4.4 -5.3 6.4 -5.3C6.6 1 4.6 5.2 0 7.6Z" fill="#8f8a7e"/></g></svg>
  <b style=${`left:${m+9}px;top:-9px;font-size:15px`}>${o.strength}</b><b style="left:19px;top:15px;font-size:18px">${o.people}</b><b style="left:46px;top:21px;font-size:13px;color:#c4ea9c">${o.growsIn}</b><b style=${`left:${w-47}px;top:21px;font-size:13px;color:#ffd08a`}>${o.turns}</b>
  <b style=${`left:${cy}px;top:15px;font-size:17px;letter-spacing:.03em`}>${o.capital&&html`<svg width="19" height="19" viewBox="-9.5 -9.5 19 19" style="position:absolute;left:-23px;top:-1px;overflow:visible"><path d=${star[0]+star[1]} stroke="#0a0f22" stroke-width="2.4" stroke-linejoin="round"/><path d=${star[0]} fill="#a9adb3"/><path d=${star[1]} fill="#f3f1e9"/></svg>`}${o.name}</b>
  <i style=${`left:${w-31}px;top:2px;width:26px;height:26px;border-radius:50%;background:url(art/${o.buildsPicture?`pictures/${o.buildsPicture}`:'discs/alert-blue'}.png) center/100%`}/></div>`})
