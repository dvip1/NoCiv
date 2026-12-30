// Wonders: a wall with paintings. Walk along it with the wheel.
// Turn 29: the one that can be built hangs first and large, after it those the next technologies bring. Turn 246 (late): yours, those being built, those still free, and those others have built;
// the keys in the head jump to each. The paintings are made from the game's own models: make/empire.py
import {html,css,part,cx,go,useState,useEffect} from '../../ui/base.js'
import {Nameplate,Picture} from '../../ui/board.js'
import {Button,Keys} from '../../ui/button.js'
import {Across,Bar} from '../../ui/control.js'
import {Nation} from '../../ui/disc.js'
import {hover} from '../../ui/hover.js'
import {Words,effectsOf} from '../../ui/choice.js'
import {wonders,wondersNow,wonderArt} from '../../data/empire.js'
import {rules,find} from '../../data/rules.js'
css`
.wall29,.wonderwall{position:relative;height:749px;background:linear-gradient(#0008,#0000 26%,#0000 70%,#0007)}
.painting{position:absolute;transition:filter .12s}.painting.press{cursor:pointer}.painting.press:hover{filter:brightness(1.12)}.painting .picture{filter:drop-shadow(0 12px 12px #000c)}.painting.sketch .picture{filter:grayscale(.8) brightness(.62) contrast(.92) drop-shadow(0 12px 12px #000c)}
.painting .under{position:absolute;left:-20px;right:-20px;text-align:center;line-height:1.2}.painting .owner{position:absolute;right:-13px;top:-13px}
.room{position:absolute;top:14px;font-size:22px;font-weight:500;color:var(--on-wood);text-shadow:0 1px 2px #000}
`
export const title='Wonders', hasLate=true, desk='leather-green'
const GOODS=['happiness','culture','science','gold','faith','food'],wonder=n=>find(rules.buildings,n)||{effects:[]}
/** What it does, as short lines */
const does=n=>{const w=wonder(n);return[...GOODS.filter(g=>w[g]).map(g=>`+${w[g]} ${g[0].toUpperCase()+g.slice(1)}`),...effectsOf(w).map(e=>e.replace(/ Suppress warning.*/,''))]}
const about=(name,words)=>()=>html`<div class="name">${name}</div><div class="small">${words}</div><div class="wire"/>${does(name).slice(0,5).map(e=>html`<p><${Words}>${e}<//></p>`)}`
const Painting=part(import.meta.url,'Painting',({name,x,y,w,words,sketch,plate,by,part:done,onClick})=>{const h=Math.round(w*.74);return html`<div class=${cx('painting',sketch&&'sketch',onClick&&'press')} style=${`left:${x}px;top:${y}px;width:${w}px;height:${h}px`} onClick=${onClick} ...${hover(about(name,words),'right')}>
  <${Picture} src=${wonderArt[name]||`empire/${name}.webp`} at="57% 50%" w=${w} h=${h}/>${by&&html`<div class="owner"><${Nation} of=${by} size=42/></div>`}
  ${plate?html`<div class="abs mid" style=${`left:-10px;right:-10px;top:${h-8}px`}><${Nameplate} h=38><div class="mid" style="height:22px;white-space:nowrap;letter-spacing:.02em;font-size:16px">${name}</div><//></div><div class="under small" style=${`top:${h+35}px`}>${words}</div>`
  :html`<div class="under" style=${`top:${h+9}px`}>${done!=null&&html`<${Bar} part=${done} tone="amber" w=${w} style="margin:0 20px 8px"/>`}<div style="font-size:17px;font-weight:500">${name}</div><div class="small">${words}</div></div>`}</div>`})
const Room=({x,children})=>html`<div class="room" style=${`left:${x}px`}>${children}</div>`
const Divide=({x})=>html`<div class="abs" style=${`left:${x-42}px;top:0;bottom:0;width:2px;background:linear-gradient(#a99a7c,#5f513866);box-shadow:1px 0 0 #0008`}/>`
const cell=(i,rows,s,x,y)=>({x:x+Math.floor(i/rows)*s.dx,y:y+(i%rows)*s.dy,w:s.w})

// ---- turn 29
const First=()=>{const{now:[name,turns],next,city}=wondersNow,S={w:262,dx:306,dy:326},X=764;return html`<${Across} x=0 y=0 w=1556 h=767><div class="wonderwall" style=${`width:${X+Math.ceil(next.length/2)*S.dx+10}px`}>
  <${Room} x=46>You can build it now<//><${Painting} name=${name} words=${`${turns} turns in ${city}`} plate x=46 y=66 w=628 onClick=${()=>go('city')}/>
  <div class="abs row" style="left:46px;width:628px;top:610px;gap:26px"><div class="grow" style="font-size:18px;line-height:1.5;text-shadow:0 1px 2px #000">${does(name).slice(0,3).map(e=>html`<div><${Words}>${e.replace('when constructing','for').replace(' units in this city',' units here')}<//></div>`)}</div><${Button} big onClick=${()=>go('city')}>Open ${city}<//></div>
  <${Divide} x=${X}/><${Room} x=${X}>They need a technology first<//>${next.map((n,i)=>html`<${Painting} name=${n} words=${wonder(n).requiredTech} ...${cell(i,2,S,X,66)} sketch onClick=${()=>go('research')}/>`)}</div><//>`}

// ---- turn 246: how wide each room of the wall is, and where it begins
const {yours,building,free,taken}=wonders
const A={w:292,dx:338,dy:348},B={w:238,dx:284,dy:348},C={w:204,dx:250,dy:232}
const cols=(n,rows)=>Math.ceil(n/rows),X1=46,X2=X1+cols(yours.length,2)*A.dx+40,X3=X2+B.dx+40,X4=X3+cols(free.length,2)*B.dx+40,WIDE=X4+cols(taken.length,3)*C.dx+20
let jump=()=>{}
export const Side=({state})=>{const[at,set]=useState('yours');return state&&html`<${Keys} value=${at} onChange=${v=>{set(v);jump({yours:0,building:X2-46,free:X3-46,taken:X4-46}[v])}} options=${[['yours','Yours, '+yours.length],['building','Being built, '+building.length],['free','Still free, '+free.length],['taken','Lost, '+taken.length]]}/>`}
const Late=()=>{const[at,set]=useState(0),open=()=>go('city/specialists');useEffect(()=>{jump=x=>set(x==at?x+.1:x)});return html`<${Across} x=0 y=0 w=1556 h=767 at=${at}><div class="wonderwall" style=${`width:${WIDE}px`}>
  <${Room} x=${X1}>Yours<//>${yours.map(([n,city,turn],i)=>html`<${Painting} name=${n} words=${`${city}, turn ${turn}`} plate ...${cell(i,2,A,X1,66)} onClick=${city=='Washington'?open:null}/>`)}
  <${Divide} x=${X2}/><${Room} x=${X2}>Being built<//>${building.map(([n,city,turns,p],i)=>html`<${Painting} name=${n} words=${`${city}, ${turns} turns left`} part=${p} ...${cell(i,2,B,X2,66)} onClick=${city=='Washington'?open:null}/>`)}
  <${Divide} x=${X3}/><${Room} x=${X3}>Still free<//>${free.map(([n,turns,why],i)=>html`<${Painting} name=${n} sketch words=${turns?`${turns} turns in Washington`:why} ...${cell(i,2,B,X3,66)}/>`)}
  <${Divide} x=${X4}/><${Room} x=${X4}>Lost to others<//>${taken.map(([n,by,city,turn],i)=>html`<${Painting} name=${n} by=${by} words=${by?`${city}, turn ${turn}`:'Somebody you haven’t met'} ...${cell(i,3,C,X4,60)}/>`)}</div><//>`}
export const Page=({state})=>state?html`<${Late}/>`:html`<${First}/>`
