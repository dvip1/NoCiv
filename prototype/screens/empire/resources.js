// Resources: they stand on two shelves. The number is what is left for you, its name is on the edge of the shelf. What you lack is one dim row, with the badge of whoever has it.
// Turn 29: horses and two luxuries, large, with a few words. Turn 246 (late): the strategic ones on the upper shelf, the luxuries on the lower one.
import {html,css,part,cx,go} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Nameplate} from '../../ui/board.js'
import {Thing} from '../../ui/thing.js'
import {Relief} from './relief.js'
import {Nation,Good} from '../../ui/disc.js'
import {resources} from '../../data/empire.js'
import {nations} from '../../data/game.js'
import {cityStates} from '../../data/diplomacy.js'
css`
.goodshelf{position:absolute;left:0;width:1556px;height:44px;background:url(art/outside/shelf.webp) center/100% 100%;filter:drop-shadow(0 9px 9px #000b)}.goodshelf .nameplate{border-width:8px 16px;font-size:16px;line-height:15px;white-space:nowrap;letter-spacing:.02em}.goodshelf .nail{width:8px;height:8px;margin-top:-4px;transform:translateX(9px)}.goodshelf .nail+.nail{transform:translateX(-9px)}
.standing2{position:absolute;color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000;transition:filter .12s}.standing2:hover{filter:brightness(1.16)}.standing2.press{cursor:pointer}.standing2 .count{font-weight:500;line-height:1;text-shadow:0 2px 3px #000}.standing2 .thing,.standing2 .round{filter:drop-shadow(7px 7px 6px #000a)}
.standing2 .sub{color:var(--on-wood-quiet);line-height:1.3}
`
export const title='Resources', hasLate=true, desk='wood'
const sum=u=>(u||[]).reduce((a,x)=>a+x[0],0),got=r=>r.got?r.got[0]:0,given=r=>r.given?r.given[0]:0,left=r=>r.own+got(r)-given(r)-sum(r.used),minus=n=>(n<0?'−':'')+Math.abs(n)
export const Side=({state})=>{const n=resources[state].luxuries.length;return html`<span class="amount happiness"><${Good} of="happiness" size=22/>+${n*4} from ${n} luxuries</span>`}
const About=({r,luxury})=>html`<div class="name">${r.name}</div><div class="wire"/>${[['From your land',r.own],r.got&&['From '+nations[r.got[1]].name,got(r)],r.given&&['To '+nations[r.given[1]].name,-given(r)],...(r.used||[]).map(([n,w])=>[w,-n])].filter(Boolean).map(([w,n])=>html`<div class="fact"><span class="quiet">${w}</span><b>${minus(n)}</b></div>`)}<div class="wire"/><div class="fact"><span>Left</span><b>${minus(left(r))}</b></div>${luxury&&html`<p>+4 happiness. ${left(r)>1?`You need only one: ${left(r)-1} to trade.`:'More of it brings nothing.'}</p>`}${r.trouble&&html`<p class="bad">${r.trouble}.</p>`}`
/** Whoever you trade it with, at the edge of the picture */
const Deal=({r,size,at})=>{const d=r.got||r.given;return d&&html`<div class="abs" style=${`left:${at-size*.62}px;top:${-size*.12}px`}><${Nation} of=${d[1]} size=${size}/></div>`}
/** One resource on its shelf. size: of the picture. children: a few words beside it */
const Standing=part(import.meta.url,'Standing',({r,x,w,size,number,luxury,onClick,children})=>html`<div class=${cx('standing2',onClick&&'press')} style=${`left:${x}px;bottom:0;width:${w}px;height:${size}px`} onClick=${onClick} ...${hover(()=>html`<${About} r=${r} luxury=${luxury}/>`,x>900?'left':'right')}><${Relief} kind="resource" name=${r.name} size=${size}/><${Deal} r=${r} size=${Math.max(32,size*.27)} at=${size}/>
  <div class="abs" style=${`left:${size+size*.11}px;right:0;top:0;bottom:0;display:flex;flex-direction:column;justify-content:center`}><div class=${'count'+(left(r)<0?' bad':'')} style=${`font-size:${number}px`}>${minus(left(r))}</div>${children}</div></div>`)
const Shelf=part(import.meta.url,'Shelf',({y,plates,children})=>html`<div><div class="abs" style=${`left:0;top:${y-240}px;width:1556px;height:${240}px`}>${children}</div><div class="goodshelf" style=${`top:${y}px`}>${plates.map(([words,x,w])=>html`<${Nameplate} x=${x} y=5 w=${w} h=33>${words}<//>`)}</div></div>`)
const whose=id=>nations[id]||cityStates[id],Owner=({id,size})=>nations[id]?html`<${Nation} of=${id} size=${size}/>`:html`<${Thing} kind="citystate" name=${cityStates[id].type} size=${size}/>`
const Early=({d})=>{const all=[...d.strategic,...d.luxuries],P=500;return html`<${Shelf} y=338 plates=${all.map((r,i)=>[r.name,50+i*P,210])}>${all.map((r,i)=>{const lux=d.luxuries.includes(r);return html`<${Standing} r=${r} luxury=${lux} x=${50+i*P} w=430 size=210 number=76 onClick=${()=>go(lux?'trade':r.given?'diplomacy/'+r.given[1]:'trade')}><div style="font-size:19px;margin-top:12px">${lux?'+4 happiness':r.used.length?'':'Nothing uses them yet'}</div>${r.given&&html`<div class="sub" style="font-size:17px;margin-top:3px">${r.given[0]} more go to ${nations[r.given[1]].name}</div>`}<//>`})}<//>
  <div class="caps abs" style="left:52px;top:418px">Others have these</div>
  <${Shelf} y=636 plates=${d.missing.map(([n],i)=>[n,50+i*P,150])}>${d.missing.map(([n,by],i)=>html`<div class="standing2 press" style=${`left:${50+i*P}px;bottom:0;width:430px;height:150px`} onClick=${()=>go(nations[by]?'trade/'+by:'diplomacy/'+by)}><div style="filter:grayscale(.5) brightness(.72)"><${Relief} kind="resource" name=${n} size=150/></div><div class="abs row" style="left:172px;top:0;bottom:0;gap:14px"><${Owner} id=${by} size=52/><div><div style="font-size:18px">${whose(by).name} has it</div><div class="sub" style="margin-top:2px">${nations[by]?'+4 happiness for you':'Yours as its ally'}</div></div></div></div>`)}<//>`}
const Late=({d})=>{const P=252,Q=151;return html`<${Shelf} y=202 plates=${d.strategic.map((r,i)=>[r.name,36+i*P,124])}>${d.strategic.map((r,i)=>html`<${Standing} r=${r} x=${36+i*P} w=${P-14} size=124 number=48><div class=${r.trouble?'bad':'sub'} style="font-size:15px;margin-top:6px;line-height:1.2">${r.trouble?'Units that need it are weaker':r.used.length?r.used.map(([n,w])=>n+' '+w).join(', '):''}</div><//>`)}<//>
  <${Shelf} y=426 plates=${d.luxuries.map((r,i)=>[r.name,28+i*Q,138])}>${d.luxuries.map((r,i)=>html`<${Standing} r=${r} luxury x=${34+i*Q} w=${Q-8} size=92 number=32/>`)}<//>
  <div class="caps abs" style="left:36px;top:530px">You have none of these</div>
  ${d.missing.map(([n,by],i)=>html`<div class="abs" style=${`left:${36+i*168}px;top:576px;width:140px;text-align:center`} ...${hover(by?`${whose(by).name} could trade it`:'You have not seen anybody who has it')}><div class="mid" style="position:relative;height:80px"><${Relief} kind="resource" name=${n} size=80 off/>${by&&html`<div class="abs" style="left:88px;top:-6px"><${Nation} of=${by} size=36/></div>`}</div><div style="margin-top:11px;color:var(--on-wood-quiet);opacity:.8;text-shadow:0 1px 2px #000">${n}</div></div>`)}`}
export const Page=({state})=>html`<div class="abs" style="inset:0;background:linear-gradient(#0007,#0000 14%,#0002 60%,#0005)"/>${state?html`<${Late} d=${resources[state]}/>`:html`<${Early} d=${resources[state]}/>`}`
