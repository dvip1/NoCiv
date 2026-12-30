// Round things and signs.
//   Disc    a round button with a relief: icon = a name in art/discs without its colour, tone = blue | sky | violet | slate | brown | red | grey | steel | off | on
//           pale (on) means "on" or "at work", dark (off) means "off" or "free"
//   Symbol  a flat sign in one colour, from art/symbols: only for what something unlocks or who it belongs to
//   Good    food, production, gold, science, culture, faith, happiness, horses, heart, sun: small solid things, from art/goods
//   Amount  a Good with its number
//   Nation  the round badge of an empire
import {html,css,part,place,cx,art} from './base.js'
import {hover} from './hover.js'
import {nations} from '../data/game.js'
css`
.disc{border-radius:50%;background-size:100% 100%;box-shadow:0 0 0 1px #05070a,0 4px 9px #000c,0 1px 2px #000;flex:none}
.disc.press{cursor:pointer;transition:filter .12s}.disc.press:hover{filter:brightness(1.22)}.disc.press:active{filter:brightness(.85)}
.symbol{-webkit-mask-position:center;mask-position:center;-webkit-mask-repeat:no-repeat;mask-repeat:no-repeat;-webkit-mask-size:contain;mask-size:contain;flex:none}
.good{color:inherit}.goodpic{background:center/contain no-repeat;flex:none}
.amount{display:inline-flex;align-items:center;gap:6px;font-weight:500;white-space:nowrap;text-shadow:0 1px 1px #000}
.nation{border-radius:50%;flex:none;background:linear-gradient(#a99a7c,#877654 45%,#5f5138 80%,#75664a);box-shadow:0 0 0 1px #05070a,0 4px 9px #000c}
.nation i{position:absolute;border-radius:50%}
.nation .mood{width:14px;height:14px;left:1px;bottom:0;border:1.5px solid #877654;box-shadow:0 2px 3px #000a}
`
const round=({x,y,size=44,...p})=>place({...p,x:x!=null?x-size/2:null,y:y!=null?y-size/2:null,w:size,h:size})
export const Disc=part(import.meta.url,'Disc',({icon,tone='blue',size=44,tip,onClick,class:c,style='',...p})=>html`<div class=${cx('disc',(onClick||tip)&&'press',c)} style=${round({...p,size})+`background-image:${art(`discs/${icon}-${tone}.png`)};`+style} onClick=${onClick} ...${hover(tip)}/>`)
export const Symbol=part(import.meta.url,'Symbol',({icon,size=24,color='#dfe6ea',tip,style='',...p})=>html`<div class="symbol" style=${round({...p,size})+`background:${color};-webkit-mask-image:${art(`symbols/${icon}.png`)};mask-image:${art(`symbols/${icon}.png`)};`+style} ...${hover(tip)}/>`)
export const Good=part(import.meta.url,'Good',({of,size=20,tip,style='',...p})=>html`<div class="goodpic" style=${round({...p,size})+`background-image:${art(`goods/${of}.png`)};`+style} ...${hover(tip)}/>`)
export const Amount=part(import.meta.url,'Amount',({of,children,size=20,plain,tip,style='',...p})=>html`<span class=${cx('amount',!plain&&of)} style=${(p.x!=null?place(p):'')+style} ...${hover(tip)}><${Good} of=${of} size=${size}/>${children}</span>`)
/** mood: friend | war | neutral, the small lamp at its edge */
const LAMP={friend:'#8fd46a,#2f6b23',war:'#e8745c,#7c1f17',neutral:'#cfd4d8,#6b747b'}
export const Nation=part(import.meta.url,'Nation',({of,size=52,mood,tip,onClick,style='',...p})=>{const n=nations[of],w=size>60?3:2.5;return html`<div class="nation" style=${round({...p,size})+(onClick?'cursor:pointer;':'')+style} onClick=${onClick} ...${hover(tip)}>
  <i style=${`inset:${w}px;background:#05080c`}/><i style=${`inset:${w+1.5}px;background:${n.colour};box-shadow:inset 0 0 0 1px #0006`}/>
  <i style=${`inset:${size*.17}px;border-radius:0;background:${art(`nations/${of}.png`)} center/contain no-repeat`}/>${mood&&html`<i class="mood" style=${`background:radial-gradient(circle at 50% 20%,${LAMP[mood]})`}/>`}</div>`})
