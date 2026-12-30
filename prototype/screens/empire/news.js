// News: the log book. This turn is on the left page, the turns before it on the right one, newest first. Click a line to go to the place. The corners turn the page.
import {html,css,part,go,useState} from '../../ui/base.js'
import {Nation} from '../../ui/disc.js'
import {Thing} from '../../ui/thing.js'
import {log} from '../../data/empire.js'
css`
.book{position:absolute;left:40px;top:18px;width:1476px;height:731px;border-radius:12px;background:url(art/pieces/sheet-leather-red.jpg) 0 0/380px 308px;box-shadow:0 14px 22px #000c,inset 0 0 0 2px #0006,inset 0 2px 0 #ffffff1c}
.leaf{position:absolute;top:13px;width:728px;height:705px;background:url(art/empire/paper.webp) center/100% 100%;color:#2c2115}.leaf:after{content:"";position:absolute;inset:4px 0;pointer-events:none}.leaf.l:after{background:linear-gradient(270deg,#3a210caa,#3a210c33 6%,#0000 16%)}.leaf.r:after{background:linear-gradient(90deg,#3a210caa,#3a210c33 6%,#0000 16%)}.leaf>*{z-index:1}
.entry{display:flex;align-items:center;cursor:pointer;border-radius:5px;transition:background .12s}.entry:hover{background:#7a562322}
.leaf .day{display:flex;align-items:baseline;gap:12px;border-bottom:1.5px solid #75582f66;padding-bottom:5px}.leaf .day b{font-weight:600}.leaf .day span{color:#7b6339}
.corner{position:absolute;bottom:22px;font-size:17px;font-weight:600;color:#6a4c22;cursor:pointer}.corner:hover{color:#2c2115}
`
export const title='News', desk='wood'
const Sign=({e,size})=>e.kind=='nation'?html`<${Nation} of=${e.name} size=${size}/>`:html`<div style=${`position:relative;width:${size}px;height:${size}px`}><${Thing} kind=${e.kind} name=${e.name} size=${size}/>${e.who&&html`<div class="abs" style="right:-7px;bottom:-5px"><${Nation} of=${e.who} size=${size*.42}/></div>`}</div>`
/** What happened this turn, large */
const Today=part(import.meta.url,'Today',({t})=>html`<div class="abs" style="left:52px;right:64px;top:44px"><div class="day" style="padding-bottom:12px"><b style="font-size:36px">Turn ${t.turn}</b><span style="font-size:20px">${t.year}</span></div>${t.events.map(e=>html`<div class="entry" style="gap:28px;height:158px;padding:0 10px" onClick=${()=>go(e.to)}><${Sign} e=${e} size=104/><div><div style="font-size:24px;font-weight:600;line-height:1.2">${e.words}</div><div style="font-size:18px;color:#6a5434;margin-top:6px">${e.more}</div></div></div>`)}</div>`)
const Before=part(import.meta.url,'Before',({t})=>html`<div style="margin-bottom:17px"><div class="day"><b style="font-size:19px">Turn ${t.turn}</b><span>${t.year}</span></div>${t.events.map(e=>html`<div class="entry" style="gap:16px;height:62px;padding:0 8px" onClick=${()=>go(e.to)}><${Sign} e=${e} size=46/><div><div style="font-size:18px;font-weight:500">${e.words}</div>${e.more&&html`<div style="font-size:15px;color:#6a5434">${e.more}</div>`}</div></div>`)}</div>`)
/** As many turns as fit on a page */
const fill=list=>{const pages=[[]];let h=0;for(const t of list){const need=48+t.events.length*62;if(h+need>585){pages.push([]);h=0}pages[pages.length-1].push(t);h+=need}return pages}
export const Page=()=>{const[at,set]=useState(0),leaves=[null,...fill(log.slice(1))],[a,b]=[leaves[at*2],leaves[at*2+1]],more=at*2+2<leaves.length
  const Leaf=({l,side})=>html`<div class=${'leaf '+side} style=${side=='l'?'left:12px':'right:12px'}>${l?html`<div class="abs" style=${`left:${side=='l'?52:64}px;right:${side=='l'?64:50}px;top:44px`}>${l.map(t=>html`<${Before} t=${t}/>`)}</div>`:side=='l'&&at==0&&html`<${Today} t=${log[0]}/>`}
    ${side=='l'&&at>0&&html`<div class="corner" style="left:52px" onClick=${()=>set(at-1)}>◀ Later</div>`}${side=='r'&&more&&html`<div class="corner" style="right:52px" onClick=${()=>set(at+1)}>Earlier ▶</div>`}</div>`
  return html`<div class="book"><${Leaf} l=${a} side="l"/><${Leaf} l=${b} side="r"/></div>`}
