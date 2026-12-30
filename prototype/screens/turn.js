// The start of a turn, with its news opened, and the time while the others move. Words and order: data/moments.js
import {html,css,part,go,useState,useEffect} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Board,Well} from '../ui/board.js'
import {Disc,Nation} from '../ui/disc.js'
import {Thing} from '../ui/thing.js'
import {nations,play,now as today} from '../data/game.js'
import {tileAt,at,battle,camps,newsOf,review,others,ours,promotions,archerHere} from '../data/moments.js'
import {MapView} from '../hud/map-view.js'
import {Mark,Tiles,Troop,Greeks,quiet} from './units.js'
css`
.newsline{position:absolute;left:0;right:0;height:60px;cursor:pointer}.newsline:before{content:"";position:absolute;inset:0 1px;opacity:0;background:linear-gradient(90deg,#fff2,#fff0)}.newsline:hover:before{opacity:1}.newsline .words{position:absolute;left:14px;top:10px;line-height:1.22;white-space:nowrap}.newsline .more{color:#a9b3ba;font-size:15px}.newsline+.newsline:after{content:"";position:absolute;left:14px;right:62px;top:0;height:1px;background:#8f816355}
.newsline.red .name{color:#ffb3a3}.newsline.read .words{opacity:.62}.newsline.on:before{opacity:1;background:linear-gradient(#f3ead3,#d9ccab)}.newsline.on .name{color:var(--on-bone);text-shadow:none}.newsline.on .more{color:#5c4f38;text-shadow:none}.newsline.on.red .name{color:#8f2622}
.fold3{position:absolute;width:16px;height:15px;display:flex;flex-direction:column;justify-content:space-between;cursor:pointer}.fold3 i{height:2px;background:var(--on-wood-quiet);box-shadow:0 1px 1px #000}
`
const Sight=({n,x,y,onClick,tip})=>n.nation||n.city?html`<${Nation} of=${n.nation||n.city} size=48 x=${x} y=${y} tip=${tip} onClick=${onClick}/>`:html`<div style="cursor:pointer" onClick=${onClick}><${Thing} kind=${n.thing[0]} name=${n.thing[1]} size=48 x=${x} y=${y} tip=${tip}/></div>`
/** What happened, the most important first. Each leads to where it was; several of a kind are one line and lead to one after the other. Folded, only the pictures stay */
export const TurnNews=part(import.meta.url,'TurnNews',({items,chosen,read,onPick,open,onFold})=>{const n=items.length;return html`<div>
  ${open?html`<${Board} x=1306 y=90 w=286 h=${n*60+48} screws="tl bl">
    <${Well} x=8 y=6 w=270 h=${n*60}>${items.map((o,i)=>html`<div class=${'newsline '+(o.tone||'')+(i==chosen?' on':read.includes(i)?' read':'')} style=${`top:${i*60}px`} onClick=${()=>onPick(i)}><div class="words"><div class="name">${o.what}</div><div class="more">${o.more}</div></div></div>`)}<//>
    <div class="fold3" style=${`left:16px;top:${n*60+20}px`} ...${hover('Show only the pictures')} onClick=${onFold}><i/><i/><i/></div><div class="caps abs" style=${`left:60px;right:60px;top:${n*60+18}px;text-align:center;cursor:pointer`} onClick=${()=>go('empire/news')}>All news</div><//>`
  :html`<div class="scroll abs" style=${`left:1574px;top:92px;width:9px;height:${n*60+62}px`}/>`}
  ${items.map((o,i)=>html`<${Sight} n=${o} x=1548 y=${126+i*60} tip=${open?null:o.what} onClick=${()=>onPick(i)}/>`)}
  <${Disc} icon="more" size=${open?38:50} x=1548 y=${126+n*60-(open?8:0)} tip=${open?'All news':'Read the news'} onClick=${open?()=>go('empire/news'):onFold}/></div>`})
const Camp=({tile})=>{const[x,y]=at(tile);return html`<div class="soldiers" style=${`left:${x-70}px;top:${y-76}px;width:140px;height:140px;background-image:url(art/moments/camp.png)`}/>`}
/** The people on the map this turn, with the marks of the war */
const People=()=>{const w=battle.warrior,a=battle.archer;return html`<div>${camps.map(t=>html`<${Camp} tile=${t}/>`)}<${Troop} kind="worker" tile=${[1,2]} tip="Worker"/>
  <${Troop} kind="warrior" tile=${w.at} health=${w.health} tip="Warrior"/><${Greeks}/>${play.passed==1&&html`<${Troop} kind="archer" picture="moments/archer.png" tile=${promotions.at} health=${ours.archer.health} tip="Archer" onClick=${()=>go('units/promote')}/>`}</div>`}
const Start=()=>{const[open,setOpen]=useState(true),[chosen,setChosen]=useState(newsOf()[0].at?0:null),[step,setStep]=useState(0),[read,setRead]=useState([]),news=newsOf(),ask=review(),n=news[chosen],spot=n&&n.at&&n.at[step%n.at.length]
  const pick=i=>{const o=news[i];if(o.to)return go(o.to);setStep(i==chosen?step+1:0);setChosen(i);setRead([...read,i])}
  const items=news.map((o,i)=>i==chosen&&o.at&&o.at.length>1?{...o,more:`${o.more}  ·  ${step%o.at.length+1} of ${o.at.length}`}:o)
  return html`<${MapView} list=${[]} also=${play.passed==1?[archerHere()]:[]} tile=${spot?tileAt(spot):null} turn=${{...ask,onClick:()=>go(ask.to)}} news=${html`<${TurnNews} items=${items} chosen=${chosen} read=${read} onPick=${pick} open=${open} onFold=${()=>{quiet();setOpen(!open)}}/>`}>
    ${spot&&html`<${Mark} tile=${spot} tone=${n.tone=='red'?'#ff9a85':'#fff'} fill=${n.tone=='red'?'#7c20202e':'#ffffff14'}/>`}<${People}/><//>`}

/** The clock while the others move: whose turn it is lies in the glass, and the ring fills up, one piece for each of them */
export const Waiting=part(import.meta.url,'Waiting',({order,now})=>{const C=[1504,801],R=57,gap=.09,N=order.length,P=t=>`${(R+4+R*Math.cos(t)).toFixed(1)} ${(R+4+R*Math.sin(t)).toFixed(1)}`,who=order[now]
  const card=()=>html`${order.map((o,i)=>html`<div class="row" style=${`gap:9px;height:34px;opacity:${i==now?1:.62}`}>${o?html`<${Nation} of=${o} size=26/>`:html`<${Disc} icon="more" size=26/>`}<span>${o?nations[o].name:'Everybody else'}</span><span class="grow"/><span class="small quiet">${i<now?'done':i==now?'moves':''}</span></div>`)}`
  return html`<div><div class="abs" ...${hover(card,'left')} style=${`left:${C[0]-65}px;top:${C[1]-65}px;width:130px;height:130px;border-radius:50%;background:radial-gradient(circle at 50% 35%,#23384a,#0c1620 72%);box-shadow:inset 0 3px 8px #000`}/>
  <svg class="abs" width=${2*R+8} height=${2*R+8} style=${`pointer-events:none;left:${C[0]-R-4}px;top:${C[1]-R-4}px`}>${order.map((o,i)=>{const a=-Math.PI/2+i*2*Math.PI/N+gap,b=-Math.PI/2+(i+1)*2*Math.PI/N-gap,m=(a+b)/2,arc=(t,c)=>html`<path d=${`M${P(a)}A${R} ${R} 0 0 1 ${P(t)}`} fill="none" stroke=${c} stroke-width="5" stroke-linecap="round"/>`;return html`${arc(b,'#0009')}${i<now&&arc(b,'#d9c491')}${i==now&&arc(m,'#d9c491')}`})}</svg>
  <div style="pointer-events:none">${who?html`<${Nation} of=${who} size=78 x=${C[0]} y=${C[1]}/>`:html`<${Disc} icon="more" size=78 x=${C[0]} y=${C[1]}/>`}</div></div>`})
/** A new turn begins. When Bronze Working is learned, that comes first */
const endTurn=()=>{play.passed++;go(today().research.turns?'turn':'event')}
const Others=()=>{const[now,setNow]=useState(location.search.includes('still')?2:0),[tile,setTile]=useState(null),who=others[now]
  // the pictures of make/shot.sh stand still
  useEffect(()=>{if(location.search.includes('still'))return;const t=setTimeout(()=>now+1<others.length?setNow(now+1):endTurn(),1500);return()=>clearTimeout(t)},[now])
  return html`<${MapView} list=${[]} tile=${tile&&tileAt(tile)} news=${null} turn=${{now:'next',say:who?`${nations[who].name} moves`:'The others move',onClick:()=>{}}} above=${html`<${Waiting} order=${others} now=${now}/>`}>
    ${tile&&html`<${Mark} tile=${tile} tone="#f6eedb" fill="none"/>`}<${Tiles} onPoint=${setTile}/><${People}/><//>`}
export default ({state})=>state=='wait'?html`<${Others}/>`:html`<${Start}/>`
