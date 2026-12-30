// More of the city screen: the queue, what stands in the city with its specialists, land to buy, and the round buttons under the city.
import {html,css,part,go,cx,useState,useEscape} from '../ui/base.js'
import {wonderArt} from '../data/empire.js'
import {hover} from '../ui/hover.js'
import {Board,Well,Heading,Note} from '../ui/board.js'
import {Button,Close} from '../ui/button.js'
import {Round,Ring} from '../ui/ring.js'
import {Disc,Good,Amount} from '../ui/disc.js'
import {Row} from '../ui/row.js'
import {Thing} from '../ui/thing.js'
import {item,queueMax,standing,kinds,aims,land,middle,corners} from '../data/city.js'
css`
.then{display:flex;align-items:center;gap:7px;cursor:pointer}.then:hover{filter:brightness(1.2)}
.socket{width:28px;height:28px;border-radius:50%;background:radial-gradient(circle at 50% 30%,#07090b,#14181c);box-shadow:inset 0 2px 4px #000,0 0 0 1.5px #7d6d4b,0 0 0 2.5px #0008;flex:none}
.pull{position:absolute;left:10px;width:334px;height:44px;border-radius:4px;transition:top .14s;background:linear-gradient(90deg,#0a121bcc,#0a121b99)}.pull.held{transition:none;z-index:5;background:#16283a;box-shadow:0 7px 14px #000c,0 0 0 1.5px #a08d63}
.pull .item{cursor:grab}.pull.held .item{cursor:grabbing}.grip{width:15px;height:13px;border-top:2px solid #8f8163;border-bottom:2px solid #8f8163;flex:none;opacity:.75}.grip:before{content:"";position:absolute;left:0;right:0;top:3.5px;height:2px;background:#8f8163}
.brings{display:flex;align-items:center;gap:10px}.places{display:flex;gap:5px}
.price{position:absolute;display:flex;align-items:center;gap:6px;height:34px;padding:0 12px 0 5px;border-radius:17px;background:#0d1214e6;box-shadow:0 0 0 1.5px #a08d63,0 0 0 2.5px #000,0 4px 8px #000a;transform:translate(-50%,-50%);font-size:19px;font-weight:600;color:var(--gold);cursor:pointer;transition:filter .12s}
.price:hover{filter:brightness(1.25)}.price.no{color:#8d8570;box-shadow:0 0 0 1px #5c5442,0 0 0 2px #000}.price.no .goodpic{filter:grayscale(.8) brightness(.6)}.price.on{background:linear-gradient(#efe6d2,#cfc3a8);color:#3a2a08}
`
css`.cityline{display:flex;align-items:center;gap:12px;height:46px;padding-left:9px;font-size:17px;font-weight:500;color:var(--on-wood);cursor:pointer;text-shadow:0 1px 1px #000}.cityline:hover{filter:brightness(1.25)}`
// ---------------------------------------------------------------- the queue
const ROW=46,most=5
export const rowsHigh=list=>Math.max(1,Math.min(most,list.length))*ROW+4
/** What follows after what is built now. Closed: small round sockets. Open: lines to pull up and down, the X takes one out. Pulled above the first line, something is built now */
export const Queue=part(import.meta.url,'Queue',({list,open,now,made,setList,first})=>{const[held,setHeld]=useState(null),[from,setFrom]=useState(0)
  const start=Math.min(from,Math.max(0,list.length-most)),shown=list.slice(start,start+most)
  if(!open)return html`<div class="then abs" style="left:14px;top:112px;right:18px;height:30px" onClick=${()=>go('city/queue')} ...${hover(list.length?`Then: ${list.join(', ')}`:'Nothing follows yet. Click something above, and it is built after this')}><span class="caps">Then</span><span class="grow"/>
    ${list.slice(0,list.length>6?5:6).map(n=>html`<${Round} picture=${`pictures/${item(n).picture}.png`} size=32 style="margin:-2px"/>`)}${list.length>6&&html`<b class="num">+${list.length-5}</b>`}${list.length<6&&html`<div class="socket mid"><svg width="12" height="12"><path d="M6 1V11M1 6H11" stroke="#c9b98f" stroke-width="2.2" stroke-linecap="round"/></svg></div>`}${Array.from({length:Math.max(0,3-list.length-1)},()=>html`<div class="socket"/>`)}</div>`
  let done=(now.cost-now.have);const when=list.map(n=>Math.ceil((done+=item(n).cost)/made))
  const grab=(i,e)=>{if(e.target.closest('.disc'))return;const y=e.clientY,k=document.getElementById('stage').getBoundingClientRect().width/1600,to=d=>Math.max(-1,Math.min(list.length-1,Math.round(i+d/ROW)));let d=0
    const m=v=>{d=(v.clientY-y)/k;setHeld({i,d,to:to(d)})},u=()=>{removeEventListener('mousemove',m);removeEventListener('mouseup',u);setHeld(null);const t=to(d);if(t<0)first(i);else if(t!=i){const l=[...list],[x]=l.splice(i,1);l.splice(t,0,x);setList(l)}};addEventListener('mousemove',m);addEventListener('mouseup',u)}
  const place=i=>{if(!held||i==held.i)return i;const j=i>held.i?i-1:i;return j>=Math.max(0,held.to)?j+1:j}
  return html`<div><div class="then abs" style="left:14px;top:112px;right:18px;height:30px" onClick=${()=>go('city')}><span class="caps">Then</span><span class="grow"/><span class="small">${list.length+1} of ${queueMax}</span></div>
    <div style="position:absolute;left:0;top:145px;width:352px" onWheel=${e=>setFrom(Math.max(0,Math.min(list.length-most,start+Math.sign(e.deltaY))))}>
    ${!list.length&&html`<div class="abs mid quiet" style="left:10px;width:334px;height:44px">Nothing follows yet</div>`}
    ${shown.map((n,s)=>{const i=s+start,h=held&&held.i==i;return html`<div key=${n+i} class=${cx('pull',h&&'held')} style=${`top:${(place(i)-start)*ROW+(h?held.d:0)}px`} onMouseDown=${e=>grab(i,e)}><${Row} picture=${`pictures/${item(n).picture}.png`} size=44 name=${n} last=1 style="padding-right:8px;gap:9px"><span class="small" style="margin-right:3px">${when[i]} turns</span><i class="grip"/><${Disc} icon="out" tone="steel" size=25 tip="Take it out" onClick=${()=>setList(list.filter((_,j)=>j!=i))}/><//></div>`})}</div></div>`})

// ---------------------------------------------------------------- what stands in the city
/** Wonders have paintings of their own in art/empire */
const painted=standing.find(g=>g[0]=='Wonders')[1].map(b=>b.name).filter(n=>!['Palace','National College','Ironworks'].includes(n))
const BuildingPicture=({name,...p})=>painted.includes(name)?html`<${Round} picture=${wonderArt[name]||`empire/${name}.webp`} zoom=135 ...${p}/>`:html`<${Thing} kind="building" name=${name} ...${p}/>`
/** What a building brings, and in red what it costs each turn */
const Brings=({b})=>html`<span class="brings">${Object.entries(b.gives||{}).map(([g,n])=>html`<${Amount} of=${g} size=17 plain>+${n}${b.more&&b.more[0]==g?`, ${b.more[1]}`:''}<//>`)}${b.more&&!(b.gives||{})[b.more[0]]&&html`<${Amount} of=${b.more[0]} size=17 plain>${b.more[1]}<//>`}${!!b.keep&&html`<${Amount} of="gold" size=17 plain style="color:#c98478">−${b.keep}<//>`}</span>`
/** Places for specialists: pale, somebody works there; dark, free */
const Places=part(import.meta.url,'Places',({b,at,free,onClick})=>{const k=kinds[b.places],[[g,n]]=Object.entries(k.gives);return html`<div class="places">${Array.from({length:b.n},(_,i)=>html`<${Disc} icon="tile" tone=${i<at?'on':'off'} size=34 onClick=${e=>{e.stopPropagation();onClick(b.places,i<at?-1:1)}} tip=${()=>html`<div class="name">${b.places}</div><div class="wire"/><div class="fact"><${Good} of=${g}/><span class="quiet">Each turn</span><b>+${n}</b></div><div class="fact"><${Thing} kind="unit" name=${k.great} size=22/><span class="quiet">${k.great}</span><b>+3</b></div>${i<at?'':html`<p class=${free?'quiet':'bad'}>${free?'Nobody works here.':'All citizens have work. Take one off a tile first.'}</p>`}`}/>`)}</div>`})
/** What the city aims for: one sign is pale */
export const Aims=part(import.meta.url,'Aims',({aim,onChange})=>html`<div style="height:84px;padding:11px 0 0 13px"><div class="caps">Citizen focus</div><div class="row" style="gap:4px;margin-top:8px">${aims.map(([id,name])=>html`<${Disc} icon=${'focus-'+id} tone=${id==aim?'on':'off'} size=35 tip=${name} onClick=${()=>onChange(id)}/>`)}</div></div>`)
export const Standing=part(import.meta.url,'Standing',({work,free,sold,chosen,choose,onWork})=>{const left={...work};return standing.map(([title,all])=>{const list=all.filter(b=>!sold.includes(b.name));return html`<${Heading}>${title}<//>${list.map((b,i)=>{let at=0;if(b.places){at=Math.min(b.n,left[b.places]);left[b.places]-=at}
  return html`<${Row} name=${b.name} second=${b.words?html`<span class="brings">${b.gives?'':'+40% kept'}<${Brings} b=${b}/></span>`:html`<${Brings} b=${b}/>`} on=${chosen==b.name} last=${i==list.length-1} style="padding:0 8px 0 55px" onClick=${()=>choose(chosen==b.name?null:b.name)} right=${b.places&&html`<${Places} b=${b} at=${at} free=${free} onClick=${onWork}/>`}><${BuildingPicture} name=${b.name} size=46 x=27 y=25/><//>`})}`})})
/** A building that was clicked: what it does, and selling it. It asks once */
export const OneBuilding=part(import.meta.url,'OneBuilding',({name,soldNow,onSell,onClose})=>{const b=standing.flatMap(g=>g[1]).find(b=>b.name==name),[ask,setAsk]=useState(false),wonder=!b.sell
  return html`<${Board} x=986 y=222 w=292 h=${ask?296:268} z=11 screws="bl"><${Close} x=246 y=11 onClick=${onClose}/><${BuildingPicture} name=${name} size=88 x=58 y=62/><div class="title abs" style="left:112px;top:40px;width:140px;line-height:1.1">${name}</div>
    <${Well} x=12 y=116 w=262 h=${wonder?138:92}><div style="padding:9px 14px">${Object.entries(b.gives||{}).map(([g,n])=>html`<div class="row" style="gap:9px;height:25px"><${Good} of=${g}/>+${n} each turn</div>`)}${b.more&&html`<div class="row" style="gap:9px;height:25px"><${Good} of=${b.more[0]}/>${b.more[1]} in this city</div>`}${b.words&&html`<div style="padding-bottom:4px">${b.words}</div>`}${!!b.keep&&html`<div class="row bad" style="gap:9px;height:25px"><${Good} of="gold"/>−${b.keep} each turn to keep it</div>`}</div><//>
    ${wonder?null:ask?html`<div class="abs" style="left:14px;right:22px;top:217px;text-align:center;line-height:1.2;color:var(--on-wood);text-shadow:0 1px 1px #000">This can't be undone.</div><${Button} x=12 y=246 w=150 h=36 tone="red" icon="gold" onClick=${()=>onSell(b)}>Sell for ${b.sell}<//><${Button} x=170 y=246 w=104 h=36 tone="dark" onClick=${()=>setAsk(false)}>Keep it<//>`:html`<${Button} x=12 y=218 w=262 h=36 icon="gold" tone="dark" why=${soldNow&&'Only one building in a city can be sold each turn'} onClick=${()=>setAsk(true)}>Sell for ${b.sell} gold<//>`}<//>`})

// ---------------------------------------------------------------- land
const path=t=>'M'+corners(t).map(p=>p.map(v=>v.toFixed(1)).join(' ')).join('L')+'Z'
/** The prices on the map. One is chosen: white edge, pale plate. What you can't pay is dull. The violet note: culture brings this one */
export const Prices=part(import.meta.url,'Prices',({tiles,gold,price,chosen,choose,mine,turns})=>html`<div class="abs" style="inset:0">
  ${mine.map(t=>html`<div class="abs" style=${`inset:0;backdrop-filter:brightness(1.9) saturate(1.5);clip-path:path('${path(t)}')`}/>`)}
  <svg class="abs" width="1600" height="900" style="pointer-events:none">${mine.map(t=>html`<path d=${path(t)} fill="none" stroke="#ffd24a" stroke-width="5" stroke-linejoin="round"/>`)}${tiles.filter(t=>t.next&&chosen!=t.id).map(t=>html`<path d=${path(t)} fill="#9660cf30" stroke="#c9a4ee" stroke-width="2.5" stroke-dasharray="9 7" stroke-linejoin="round"/>`)}${tiles.filter(t=>chosen==t.id).map(t=>html`<path d=${path(t)} fill="#ffffff1c" stroke="#fff" stroke-width="3" stroke-linejoin="round"/>`)}</svg>
  ${tiles.map(t=>{const[x,y]=middle(t);return html`<div class=${cx('price',price>gold&&'no',chosen==t.id&&'on')} style=${`left:${x}px;top:${Math.max(60,y)}px`} onClick=${()=>choose(t.id)} ...${hover(price>gold?`You have ${gold} gold, it costs ${price}`:t.name)}><${Good} of="gold" size=25/>${price}</div>${t.next&&html`<div class="price" style=${`left:${x}px;top:${y-40}px;height:28px;font-size:15.5px;color:var(--culture);background:#231337e6;padding:0 10px 0 6px;font-weight:500`} ...${hover('The next tile that comes with culture')} onClick=${()=>choose(t.id)}><${Good} of="culture" size=18/>${turns} turns</div>`}`})}</div>`)
const TileRow=({t,on,choose,last,right,off})=>html`<${Row} picture=${`city/land-${t.id}.webp`} name=${t.name} on=${on} off=${off} last=${last} onClick=${()=>choose(t.id)} second=${html`<span class="brings">${['food','production','gold'].filter(g=>t[g]).map(g=>html`<${Amount} of=${g} size=17 plain>${t[g]}<//>`)}</span>`} right=${right} style="padding-right:12px"/>`
/** At the right: which tile culture brings. The others are chosen on the map */
export const LandList=part(import.meta.url,'LandList',({tiles,gold,price,chosen,choose,turns})=>{const c=land.culture,next=tiles.find(t=>t.next);return html`<div style="padding-top:8px"><${Heading}>With culture<//>${next?html`<${TileRow} t=${next} on=${chosen==next.id} choose=${choose} last=1 right=${html`<span class="num culture" ...${hover(`${c.have} of ${c.need} culture`)}>${turns} turns</span>`}/>`:html`<div class="quiet" style="padding:10px 14px">You bought the tile it would have brought.</div>`}
</div>`})
/** The board at the foot: the chosen tile, and the button that buys it */
export const BuyTile=part(import.meta.url,'BuyTile',({tile,gold,price,onBuy})=>html`<${Board} x=0 y=706 w=360 h=176><${Well} x=10 y=12 w=334 h=96>${tile?html`<${Ring} picture=${`city/land-${tile.id}.webp`} size=104 x=54 y=48 part=0/><div class="abs" style="left:118px;top:13px;font-size:20px;font-weight:500;white-space:nowrap">${tile.name}</div><div class="abs row" style="left:118px;top:41px;gap:14px">${['food','production','gold'].filter(g=>tile[g]).map(g=>html`<${Amount} of=${g} plain>${tile[g]}<//>`)}</div><div class=${'abs small'+(price>gold?' bad':'')} style="left:118px;top:67px">${price>gold?`${price-gold} gold missing`:`${gold-price} gold left after that`}</div>`:html`<div class="mid quiet" style="height:96px">No tile chosen</div>`}<//>
  <${Button} x=10 y=116 w=162 h=36 icon="gold" why=${!tile?'Click a tile with a price first':price>gold&&`You have ${gold} gold, it costs ${price}`} onClick=${onBuy}>Buy for ${price}<//><${Button} x=182 y=116 w=162 h=36 onClick=${()=>go('city')}>Back to city<//><//>`)

// ---------------------------------------------------------------- on the map
/** The round buttons under the city. The pale one is open */
export const Orders=part(import.meta.url,'Orders',({state,free})=>{const[more,setMore]=useState(false),quiet=()=>hover('-').onMouseLeave();useEscape(more,()=>setMore(false));const on=k=>k==state
  return html`<div>${[['worked','Citizens on the land','city'],['land','Buy land','city/land'],['specialists','Specialists and buildings','city/specialists']].map(([k,name,to],i)=>html`<${Disc} icon=${k=='worked'&&on(k)?'tile':k} tone=${on(k)?'on':'blue'} size=44 x=${1054+i*50} y=872 tip=${name} onClick=${()=>go(to)}/>`)}<${Disc} icon="more" tone=${more?'on':'blue'} size=44 x=1204 y=872 tip=${more?'':'More'} onClick=${()=>{quiet();setMore(!more)}}/>
    ${more&&html`<${Board} x=1034 y=${free?686:732} w=204 h=106 screws="br"><div style="height:4px"/><div class="cityline" onClick=${()=>go('city/queue')}><${Thing} kind="other" name="Timer" size=38/>Then build …</div><div class="cityline" ...${hover('The game asks for the new name here','left')}><${Thing} kind="other" name="Pencil" size=38/>Rename the city</div><//>`}</div>`})
/** Shown only while somebody has no work */
export const FreeCitizens=part(import.meta.url,'FreeCitizens',({n})=>n>0&&html`<${Note} x=1040 y=800 w=176 h=40 style="display:flex;align-items:center;gap:8px"><div class="row" ...${hover('A citizen without work makes 1 production. Click a dark head to send one there')}><div class="row" style="margin:-6px 8px -6px -4px">${Array.from({length:Math.min(3,n)},(_,i)=>html`<${Disc} icon="tile" tone="off" size=30 style=${i?'margin-left:-13px':''}/>`)}</div><b style="font-weight:500">${n} without work</b></div><//>`)
