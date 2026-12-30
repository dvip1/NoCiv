// Spies. Before the first one ('', turn 29): a sealed letter on a dark desk, and what they will be able to do.
// late (turn 246): each one is a sealed letter, with where he is, what he does and for how long. Choose one, and at the right are the cities he can go to:
// where there is something to steal, city-states to win, and your own to guard. Numbers: data/empire.js
import {html,css,part,cx,useState} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Well,Heading} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Bar} from '../ui/control.js'
import {Nation} from '../ui/disc.js'
import {Thing} from '../ui/thing.js'
import {nations} from '../data/game.js'
import {spies,targets,before,late} from '../data/empire.js'
css`
.letter{position:absolute;background:url(art/empire/letter.webp) center/100% 100%;filter:drop-shadow(0 7px 7px #000b)}
.spyrow{position:absolute;left:18px;width:616px;height:170px;cursor:pointer;color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000}.spyrow:not(.pale):hover{filter:brightness(1.18)}.spyrow.pale{color:var(--on-bone);text-shadow:none}
.spyrow .second{color:var(--on-wood-quiet)}.spyrow.pale .second{color:inherit;opacity:.75}.spyrow .free{color:var(--science);font-weight:500}.spyrow.pale .free{color:#1d5078;font-weight:600}
.stars{display:flex;gap:4px}.stars i{width:20px;height:20px;background:url(art/flat/other/Star.webp) center/contain no-repeat;-webkit-mask:url(art/flat/other/Star.webp) center/contain no-repeat;mask:url(art/flat/other/Star.webp) center/contain no-repeat}
.target{position:relative;display:flex;align-items:center;gap:14px;height:54px;padding:0 16px 0 14px;cursor:pointer}.target.key{display:flex!important;text-align:left;color:var(--on-bone);text-shadow:none;margin:0 4px;padding:0 3px 0 1px;font-weight:400}.target.key .quiet,.target.key b,.target.key .num{color:inherit!important;text-shadow:none}.target:not(.no):not(.key):hover{background:#ffffff12}.target.no{cursor:default}
.firstspy{color:var(--on-wood);text-shadow:0 1px 3px #000,0 0 10px #000}.can{display:flex;align-items:center;gap:20px;font-size:21px;font-weight:500;height:86px}
`
/** Bronze for one star, silver for two, gold for three, as in the game */
const Rank=({n,on})=>html`<div class="stars" ...${hover('Rank '+n+' of 3. A higher rank works faster and is caught less often')}>${Array.from({length:n},()=>html`<i style=${`background:${(on?['#8a4f1e','#6d757c','#93690f']:['#b9793f','#c9ced2','#f0c552'])[n-1]}`}/>`)}</div>`
/** The badge of an empire, or the sign of a kind of city-state */
const Owner=({of,size=40})=>of[0]==of[0].toUpperCase()?html`<${Thing} kind="citystate" name=${of} size=${size}/>`:html`<${Nation} of=${of} size=${size}/>`
const SpyLetter=part(import.meta.url,'SpyLetter',({s,y,on,onClick})=>html`<div class=${cx('spyrow',on&&'key pale')} style=${`top:${y}px`} onClick=${onClick}><div class="letter" style=${`left:${on?7:16}px;top:${on?5:14}px;width:216px;height:142px;transform:rotate(${on?-2.5:0}deg);transition:transform .2s`}>${s.at&&html`<div class="abs" style="right:9px;top:9px"><${Owner} of=${targets.flatMap(g=>g[1]).find(t=>t.name==s.at).owner} size=42/></div>`}</div>
  <div class="abs" style=${`left:${on?253:262}px;right:${on?17:26}px;top:0;bottom:0;display:flex;flex-direction:column;justify-content:center;text-align:left;font-weight:400`}><div class="row" style="justify-content:space-between"><span style="font-size:25px;font-weight:500">${s.name}</span><${Rank} n=${s.rank} on=${on}/></div>
  <div class=${s.at?'':'free'} style="margin-top:7px;font-size:18px">${s.does}</div><div class="second" style="margin-top:3px;font-size:16px">${!s.at?'In the hideout':(s.part===0?'To ':'In ')+s.at}</div>${s.turns>0&&html`<div class="row" style="gap:14px;margin-top:11px;font-size:16px"><${Bar} part=${s.part} tone="blue" w=200/><span class="num">${s.turns} ${s.turns==1?'turn':'turns'}</span></div>`}</div></div>`)
/** What there is to do in a city: the technologies to steal, or the election */
const Prize=({t})=>t.techs?t.techs.length?html`<div class="row" style="gap:8px">${t.techs.map(n=>html`<${Thing} kind="tech" name=${n} size=42 tip=${n}/>`)}</div><span class="num" style="width:104px;text-align:right">${t.each} turns each</span>`:html`<span class="quiet">Knows nothing new</span>`
  :t.election?html`<span class="quiet">${t.coup?html`${nations[t.ally].name} is its ally. A coup succeeds with <b style="font-weight:500;color:var(--text)">${t.coup}%</b>`:html`Election in <b style="font-weight:500;color:var(--text)">${t.election} turns</b>`}</span>`:html`<span class="quiet">${t.say||''}</span>`
const Target=part(import.meta.url,'Target',({t,on,there,mine,onClick})=>html`<div class=${cx('target',on&&'key pale',there&&!mine&&'no')} onClick=${there&&!mine?null:onClick} ...${hover(there&&!mine&&there.name+' is already there')}><${Owner} of=${t.owner}/><span style="width:130px;font-size:18px;font-weight:500">${t.name}</span><span class="grow"/>${there?html`<span class="row" style="gap:10px"><div style="width:44px;height:29px;background:url(art/empire/letter.webp) center/100% 100%;filter:drop-shadow(0 2px 2px #000a)"/>${there.name}</span>`:html`<${Prize} t=${t}/>`}</div>`)
const None=part(import.meta.url,'None',()=>html`<div class="abs firstspy" style="inset:0;background:url(art/empire/desk.webp) center/cover"><div class="abs" style="left:968px;top:304px;width:540px"><div style="font-size:30px;font-weight:500;line-height:1.3">${before.when}</div>
  <div style="margin-top:30px">${before.can.map(([k,n,w])=>html`<div class="can"><${Thing} kind=${k} name=${n} size=66/>${w}</div>`)}</div></div></div>`)
const Work=()=>{const[list,setList]=useState(spies),[who,setWho]=useState(0),[to,setTo]=useState('Paris'),s=list[who],at=n=>list.find(x=>x.at==n)
  const pick=i=>{setWho(i);setTo(null)},send=(name,does,turns)=>{setList(list.map((x,i)=>i==who?{...x,at:name,does,turns,part:0}:x));setTo(null)}
  return html`<div>${list.map((x,i)=>html`<${SpyLetter} s=${x} y=${18+i*187} on=${i==who} onClick=${()=>pick(i)}/>`)}
  <${Well} x=662 y=18 w=876 h=646 style="overflow:hidden">${targets.map(([title,l])=>html`<${Heading}>${title}<//>${l.map(t=>html`<${Target} t=${t} on=${to==t.name} there=${at(t.name)} mine=${s.at==t.name} onClick=${()=>s.at!=t.name&&setTo(t.name)}/>`)}`)}<//>
  <${Button} x=662 y=690 w=250 h=54 tone="dark" why=${!s.at&&s.name+' is in the hideout'} onClick=${()=>send(null,'Waits for you',0)}>Call ${s.name} back<//>
  <${Button} big x=1138 y=690 w=400 h=54 why=${!to&&'Choose a city first'} tip="1 turn on the way. In a foreign city 3 more to find helpers" onClick=${()=>send(to,'On the way',1)}>${to?`Send ${s.name} to ${to}`:`Send ${s.name}`}<//></div>`}
export default ({state})=>state=='late'?html`<${Screen} title="Spies" desk="wood"><${Work}/><//><${TopBar} have=${late}/>`:html`<${Screen} title="Spies"><${None}/><//><${TopBar}/>`
