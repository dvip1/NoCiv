// The few moments that stop the player: a technology, a wonder, an era, a captured city, ruins, a choice.
// One board for all of them: a painting, its name in brass, a few words, what it brings, and one button. Words: data/moments.js
import {html,css,part,go,useState} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Scene} from '../hud/scene.js'
import {TopBar} from '../hud/topbar.js'
import {Board,Nameplate,Picture} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Nation} from '../ui/disc.js'
import {Flat} from '../ui/thing.js'
import {play} from '../data/game.js'
import {events} from '../data/moments.js'
css`
.behind{position:absolute;inset:-12px;filter:blur(5px) saturate(.7) brightness(.42)}
.moment .plate{height:auto;padding:7px 30px 9px;line-height:1.1;min-width:360px;position:absolute;left:50%;transform:translateX(-50%);white-space:nowrap}.moment .plate small{display:block;font-size:15px;font-weight:500;letter-spacing:.03em;margin-bottom:2px}.moment .plate b{font-size:29px;font-weight:600;letter-spacing:.05em}
.moment .quote{text-align:center;padding:0 60px;line-height:1.36;font-size:17.5px;color:#e9dfc8;text-wrap:balance}.moment .quote i{display:block;font-style:normal;color:#b8a988;font-size:16px;margin-top:3px}
.moment .brings{display:flex;justify-content:center;gap:12px;margin-top:20px}.moment .brings>div{width:204px;text-align:center;line-height:1.22}.moment .brings .small{color:#c9bda2}.moment .sight{margin:0 auto 9px}
.sight{border-radius:50%;background:center/100% 100%;box-shadow:0 0 0 1px #05070a,0 4px 8px #000b;flex:none}.sight.painted{box-shadow:0 0 0 2px #a08d63,0 0 0 3.5px #000,0 4px 8px #000b}
.moment .picks{display:flex;justify-content:center;gap:14px;margin-top:22px}.pick{flex:1;max-width:260px;text-align:center;cursor:pointer;line-height:1.26}.pick .coin{display:inline-block;border-radius:50%;transition:transform .14s,filter .14s;filter:drop-shadow(0 6px 5px #000a)}.pick:hover .coin{transform:translateY(-4px);filter:brightness(1.12) drop-shadow(0 11px 8px #000b)}
.pick .sight{margin:0}.pick .title{display:inline-block;margin:9px 0 3px;padding:1px 14px 3px;font-size:20px;border-radius:4px}.pick .small{color:#d3c7ad;padding:0 8px;text-wrap:balance}
.pick.on .coin{box-shadow:0 0 0 5px #efe5cb,0 0 0 6.5px #000}.pick.on .title{color:var(--on-bone);text-shadow:none;background:linear-gradient(#f3ead3,#d9ccab);box-shadow:0 0 0 1px #000,0 2px 4px #0009}
.moment .ask{text-align:center;margin-top:18px;color:#e6dcc4}.moment .ask+.picks{margin-top:12px}
`
/** A round picture: file = one of art/, or the sign of an empire */
const Sight=({file,nation,size})=>nation?html`<div class="sight" style=${`width:${size}px;height:${size}px`}><${Nation} of=${nation} size=${size}/></div>`:html`<div class=${'sight'+(file.startsWith('painted')?' painted':'')} style=${`width:${size}px;height:${size}px;background-image:url("art/${file}")`}/>`
/** What it brings: a picture, its name, a few words */
export const Brings=part(import.meta.url,'Brings',({list})=>html`<div class="brings">${list.map(([file,name,words])=>html`<div><${Sight} file=${file} size=62/><div class="name">${name}</div><div class="small">${words}</div></div>`)}</div>`)
/** Several to choose from, large medals on the wood. Nothing is chosen in advance, the chosen one is pale */
export const Picks=part(import.meta.url,'Picks',({list,value,onChange,size=104})=>html`<div class="picks">${list.map(c=>html`<div class=${'pick'+(value==c?' on':'')} onClick=${()=>onChange(value==c?null:c)} ...${hover(c.card||c.tip)}><div class="coin"><${Sight} ...${c} size=${size}/></div><div><span class="title">${c.name}</span></div><div class="small">${c.words}</div></div>`)}</div>`)
/** The board itself. button: [words, tone, what it does, why it can't be pressed] */
export const Moment=part(import.meta.url,'Moment',({event:e,button:[words,tone,press,why],children})=>html`<${Board} class="moment" style="left:366px;width:868px;top:466px;transform:translateY(-50%);padding:14px 14px 18px" screws="tl tr bl br">
  <${Picture} src=${e.art} style=${`position:relative;height:${e.next?306:394}px`}/><${Nameplate} class="plate" style=${`position:absolute;top:${e.next?276:364}px`}><small>${e.kind}</small><b>${e.name}</b><//>
  <div style="margin-top:50px">${e.quote&&html`<div class="quote">${e.quote[0]}<i>${e.quote[1]}</i></div>`}${e.facts&&html`<div class="quote">${e.facts}</div>`}${e.brings&&html`<${Brings} list=${e.brings}/>`}${children}
  <div style="text-align:center;margin-top:20px"><${Button} big tone=${tone} why=${why} style="min-width:300px;height:50px" onClick=${press}>${words}<//></div></div><//>`)
const Learned=({e})=>{const[pick,setPick]=useState(null),list=useState(()=>e.next.map(t=>({...t,file:`relief/tech/${t.name}.webp`,words:`${t.turns} turns`,card:()=>html`<div class="name">${t.name}</div><div class="wire"/>${t.gives.map(([k,n])=>html`<div class="row" style="gap:10px;height:32px"><${Flat} kind=${k} name=${n} size=22/>${n}</div>`)}`})))[0]
  return html`<${Moment} event=${e} button=${pick?['Research '+pick.name,'blue',()=>{play.passed=Math.max(3,play.passed);play.research={name:pick.name,turns:pick.turns,part:0};go('map')}]:['Decide later','dark',()=>go('research')]}><div class="ask title">What next?</div><${Picks} size=${66} list=${list} value=${pick} onChange=${setPick}/><//>`}
const doing={Puppet:['Make it a puppet','blue'],Annex:['Annex Sparta','blue'],Raze:['Raze Sparta','red'],'Return it to Egypt':['Return the settler','blue'],'Keep it':['Keep the settler','blue']}
const Choice=({e})=>{const[pick,setPick]=useState(null),[w,t]=pick?doing[pick.name]:['Choose first'];return html`<${Moment} event=${e} button=${[w,t,()=>go('map'),!pick&&'Choose one of them. It can’t be changed later']}><${Picks} list=${e.choices} value=${pick} onChange=${setPick}/><//>`}
export default ({state})=>{const e=events[state]||events[''];return html`<div key=${state}><div class="behind"><${Scene}/></div>${e.next?html`<${Learned} e=${e}/>`:e.choices?html`<${Choice} e=${e}/>`:html`<${Moment} event=${e} button=${[e.button[0],'blue',()=>go(e.button[1])]}/>`}<${TopBar} have=${e.have}/></div>`}
