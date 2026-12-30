// New game, second page: the world. The kinds of map at the left, a large example in the middle, its settings at the right.
import {html,css,part,useState,useEscape} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Board} from '../../ui/board.js'
import {Button,Keys,Close} from '../../ui/button.js'
import {Slider,Lever} from '../../ui/control.js'
import {kinds,sizes,sea,age,warmth,riches} from '../../data/start.js'
import {World} from './world-painter.js'
import './signs.js'
css`
.kindsofmap{position:absolute;display:grid;grid-template-columns:repeat(3,130px);grid-auto-rows:135px}
.kindsofmap>div{display:flex;flex-direction:column;align-items:center;gap:3px;font-size:14.5px;line-height:1.05;text-align:center;
  color:#cfd3c4;text-shadow:0 1px 1px #000;cursor:pointer;transition:filter .12s}
.kindsofmap>div:hover{filter:brightness(1.2)}
.kindsofmap canvas{filter:drop-shadow(0 3px 4px #000b) brightness(.92) saturate(.9)}
.kindsofmap .on{color:#fff;font-weight:500}
.kindsofmap .on canvas{filter:drop-shadow(0 0 1px #f3e8d4) drop-shadow(0 0 1.5px #f3e8d4) drop-shadow(0 5px 6px #000b)}
.setting{position:absolute;font-size:18px;font-weight:500;text-shadow:0 1px 1px #000}
.setting .now{position:absolute;right:0;top:0;color:var(--on-wood)}
.moreworld .line{position:absolute;left:24px;right:24px;font-size:18px;color:var(--on-wood);text-shadow:0 1px 1px #000}
`
const Kinds=part(import.meta.url,'Kinds',({value,onChange})=>html`<div class="kindsofmap" style="left:18px;top:20px">
  ${kinds.map(k=>html`<div class=${k.name==value?'on':''} onClick=${()=>onChange(k.name)} ...${hover(k.says)}>
    <${World} kind=${k} radius=7 seed=4 plain w=90 h=101 k=2/>${k.name}</div>`)}</div>`)

/** One thing about the world: what it is now, and a rail to change it */
const Setting=part(import.meta.url,'Setting',({name,steps,value,onChange,y,w=404,x=0})=>html`<div class="setting" style=${`left:${x}px;top:${y}px;width:${w}px`}>
  ${name}<span class="now">${steps[value]}</span><${Slider} x=8 y=26 w=${w-16} steps=${steps} value=${value} onChange=${onChange}/></div>`)

/** What you rarely change */
const More=part(import.meta.url,'More',({o,set,onClose})=>html`<${Board} class="moreworld" x=1112 y=330 w=428 h=352 z=5 screws="tl bl br"><${Close} r=12 y=12 onClick=${onClose}/>
  ${[['ruins','Ancient ruins'],['wonders','Natural wonders'],['wrap','Sail around the world']].map(([k,name],i)=>html`<div class="line row" style=${`top:${56+i*56}px`}>
    ${name}<span class="grow"/><${Lever} w=36 h=52 on=${o[k]} onChange=${v=>set({[k]:v})}/></div>`)}
  <div class="line" style="top:232px">Resources</div>
  <${Keys} fill x=24 y=264 w=380 value=${o.riches} onChange=${v=>set({riches:v})} options=${riches.map((n,i)=>[i,n=='Default'?'Normal':n])}/><//>`)

const HEIGHT=[480,545,605,645,672]   // of the example, for each size
export const TheWorld=part(import.meta.url,'TheWorld',({o,set})=>{
  const [more,setMore]=useState(false);useEscape(more,()=>setMore(false))
  const kind=kinds.find(k=>k.name==o.kind),h=HEIGHT[o.size],w=h*.885
  return html`<div><${Kinds} value=${o.kind} onChange=${kind=>set({kind})}/>
    <${World} kind=${kind} radius=${sizes[o.size][1]} sea=${o.sea} age=${o.age} warmth=${o.warmth} seed=${o.seed} w=${w} h=${h}
      style=${`position:absolute;left:${756-w/2}px;top:${352-h/2}px;filter:drop-shadow(0 16px 18px #000c)`}/>
    <div class="abs" style="left:1116px;top:34px;width:410px"><div class="large" style=${kind.name.length>16?'font-size:36px':''}>${kind.name}</div>
      <div class="says" style="margin-top:14px">${kind.says}</div></div>
    <div class="abs" style="left:1116px;top:178px;width:404px">
      <${Keys} fill x=0 y=0 w=407 value=${o.size} onChange=${v=>set({size:v})} options=${sizes.map(([n,r],i)=>[i,n,{tip:`${1+3*r*(r+1)} tiles`}])}/>
      <${Setting} name="Sea" steps=${sea} value=${o.sea} onChange=${v=>set({sea:v})} y=72/>
      <${Setting} name="Mountains" steps=${age} value=${o.age} onChange=${v=>set({age:v})} y=158/>
      <${Setting} name="Climate" steps=${warmth} value=${o.warmth} onChange=${v=>set({warmth:v})} y=244/>
      <${Button} tone="dark" x=0 y=344 w=196 h=44 why=${o.kind=='Random'&&'Random shows no example'} onClick=${()=>set({seed:o.seed+1})}>New example<//>
      <${Button} tone="dark" x=208 y=344 w=196 h=44 onClick=${()=>setMore(true)}>More<//></div>
    ${more&&html`<${More} o=${o} set=${set} onClose=${()=>setMore(false)}/>`}</div>`})
