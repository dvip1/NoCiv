// Statistics: the scales from the trades. In the left pan stand weights of brass for what brings gold (or science, culture …), in the right one weights of iron for what costs it.
// They lean to the heavier side: so you see at once whether the gold grows or falls. Under each pan stands what its weights are.
import {html,css,part,cx,go,signed,useState} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Board} from '../../ui/board.js'
import {Good} from '../../ui/disc.js'
import {Ring} from '../../ui/ring.js'
import {statistics} from '../../data/empire.js'
import {empire,play,now} from '../../data/game.js'
css`
@property --tip{syntax:'<angle>';inherits:true;initial-value:0deg}
.sums{position:absolute;width:0;height:0;transition:--tip .9s cubic-bezier(.3,1.6,.5,1)}.sums>*{position:absolute}.sums .foot{left:-130px;top:-64px;filter:drop-shadow(14px 12px 12px #000a)}.sums .arm{left:-340px;top:-40px;transform-origin:340px 40px;transform:rotate(var(--tip));filter:drop-shadow(8px 14px 8px #0009)}
.sums .dish{left:-165px;top:-14px;width:330px;height:320px;background:url(art/diplomacy/scales-pan.webp) center/100% 100%;filter:drop-shadow(10px 22px 14px #000b)}.sums .dish.l{transform:translate(calc(-300px*cos(var(--tip))),calc(-300px*sin(var(--tip))))}.sums .dish.r{transform:translate(calc(300px*cos(var(--tip))),calc(300px*sin(var(--tip))))}
.weight{position:absolute;transform:translateX(-50%);cursor:pointer;background:center/100% 100%;filter:drop-shadow(0 5px 3px #0009);transition:filter .12s}.weight:hover{filter:brightness(1.2) drop-shadow(0 5px 3px #0009)}.weight b{position:absolute;left:0;right:0;text-align:center;line-height:1;font-weight:600}
.weight.brass{background-image:url(art/empire/weight-brass.webp)}.weight.brass b{color:#fff3d2;text-shadow:0 0 3px #1c1003,0 1px 2px #1c1003,0 -1px 1px #1c1003}.weight.iron{background-image:url(art/empire/weight-iron.webp)}.weight.iron b{color:#e9edf0;text-shadow:0 -1px 0 #000}
.what{position:absolute;width:330px}.what .line{display:flex;justify-content:space-between;align-items:baseline;height:38px;font-size:19px;cursor:pointer;text-shadow:0 1px 2px #000}.what .line:hover{color:#fff;filter:brightness(1.3)}.what .line b{font-weight:500;font-size:21px}
.pickgood{position:absolute;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:8px;font-size:23px;font-weight:500;cursor:pointer;text-shadow:0 1px 1px #000}.pickgood:hover{filter:brightness(1.2)}.pickgood.key{display:flex!important;color:var(--on-bone);text-shadow:none}
`
export const title='Statistics', desk='leather-brown'
const NAMES={gold:'Gold',science:'Science',culture:'Culture',faith:'Faith',happiness:'Happiness'},add=l=>l.reduce((a,x)=>a+x[1],0)
const total=g=>add(statistics[g].brings)-add(statistics[g].costs),CX=722
/** Four times as heavy is less than twice as wide, as with real weights */
const wide=n=>128*Math.cbrt(n/9)
const Dish=part(import.meta.url,'Dish',({list,side})=>{const w=list.map(x=>wide(x[1])),k=Math.min(1,262/(w.reduce((a,b)=>a+b,0)||1));let x=165-w.reduce((a,b)=>a+b,0)*k/2;return html`<div class=${'dish '+side}>${list.map(([name,n,more,to],i)=>{const s=w[i]*k,m=x+s/2;x+=s;return html`<div class=${'weight '+(side=='l'?'brass':'iron')} style=${`left:${m}px;bottom:${22-26*s/130+10*(i%2)}px;width:${s}px;height:${s*150/130}px`} onClick=${()=>to&&go(to)} ...${hover(name)}><b style=${`top:${s*.60}px;font-size:${Math.max(16,s*.29)}px`}>${n}</b></div>`})}</div>`})
const What=part(import.meta.url,'What',({x,title,list,sign,empty})=>html`<div class="what" style=${`left:${x}px;top:462px`}><div class="caps" style="margin-bottom:6px">${title}</div><div class="wire" style="margin-bottom:6px"/>${list.length?list.map(([w,n,more,to])=>html`<div class="line" onClick=${()=>to&&go(to)} ...${hover(more)}><span>${w}</span><b class=${sign<0?'bad':''}>${signed(sign*n)}</b></div>`):html`<div class="quiet" style="margin-top:10px">${empty}</div>`}</div>`)
const Scales=part(import.meta.url,'Scales',({of})=>{const s=statistics[of],a=add(s.brings),b=add(s.costs),n=a-b,d=now(),have={gold:d.gold,faith:d.faith,culture:d.policy.have}[of]
  return html`<div><div class="sums" style=${`left:${CX}px;top:84px;--tip:${Math.max(-7,Math.min(7,(b-a)/(a+b)*7))}deg`}><img class="foot" src="art/diplomacy/scales-stand.webp" width="260" height="500"/><${Dish} side="l" list=${s.brings}/><${Dish} side="r" list=${s.costs}/><img class="arm" src="art/diplomacy/scales-beam.webp" width="680" height="190"/></div>
  <${What} x=${CX-465} title="Comes in" list=${s.brings} sign=${1}/><${What} x=${CX+135} title="Goes out" list=${s.costs} sign=${-1} empty=${s.free}/>
  <div class="abs col" style=${`left:${CX-130}px;width:260px;top:548px;align-items:center;text-align:center`}><div class="row" style="gap:14px"><${Good} of=${of} size=46/><span style=${`font-size:54px;font-weight:500;line-height:1;text-shadow:0 2px 3px #000;color:${n<0?'var(--bad)':'#f4ecd8'}`}>${of=='happiness'?n:signed(n)}</span></div><div style="font-size:18px;margin-top:10px">${of=='happiness'?n<0?'unhappy':'more than you need':'each turn'}</div>${s.say&&html`<div class="quiet" style="margin-top:8px">${have!=null&&html`<b style="font-weight:500;color:var(--text)">${have}</b> `}${s.say}</div>`}</div></div>`})
/** Happiness that is left over is saved for the next golden age */
const GoldenAge=part(import.meta.url,'GoldenAge',()=>{const{needed}=empire.goldenAge,saved=empire.goldenAge.saved+play.passed*empire.happiness,turns=Math.ceil((needed-saved)/empire.happiness);return html`<${Board} x=1284 y=20 w=254 h=727 screws="tl tr bl br"><div class="caps abs" style="left:0;right:0;top:30px;text-align:center">Next golden age</div><${Ring} size=196 x=127 y=184 part=${saved/needed} tone="gold" back="radial-gradient(circle,#4a3616,#17120b)"><${Good} of="sun" size=98 x=98 y=98/><//>
  <div class="abs" style="left:20px;right:20px;top:312px;text-align:center;color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000"><div style="font-size:32px;font-weight:500">${turns} turns</div><div style="margin-top:4px;color:var(--on-wood-quiet)">if you stay as happy</div>
  <div style="margin-top:38px;font-size:18px">${saved} of ${needed} saved</div><div class="happiness" style="margin-top:4px;font-size:18px">${signed(empire.happiness)} each turn</div>
  <div class="wire" style="margin:34px 0 28px"/><div style="color:var(--on-wood-quiet)">It lasts 10 turns</div><div style="margin-top:8px;font-size:18px;line-height:1.35">20% more production, and 1 more gold from land that brings gold</div></div><//>`})
export const Page=()=>{const[of,set]=useState('gold');return html`<div>${Object.keys(statistics).map((g,i)=>html`<div class=${cx('pickgood',g==of&&'key pale')} style=${`left:22px;top:${24+i*146}px;width:118px;height:132px`} onClick=${()=>set(g)} ...${hover(NAMES[g],'right')}><${Good} of=${g} size=48/>${g=='happiness'?total(g):signed(total(g))}</div>`)}<${Scales} of=${of}/><${GoldenAge}/></div>`}
