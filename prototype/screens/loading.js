// Waiting. Loading a game: the world on the desk from close up, and something somebody once said. It goes on by itself, or on any key or click.
// ready: several people play at one computer. The next one sits down, and until then nothing of the map can be seen.
//   load()                                       the game you left, then the map
//   load({turn:61,to:'map',saved:'Egypt'})       a saved game, then the map
//   load({turn:1,to:'units',chosen:'Egypt'})     a new game, then its first turn
// With ?still in the address it stands still, for pictures.
import {html,css,part,go,cx,useEffect,useState} from '../ui/base.js'
import {Button} from '../ui/button.js'
import {Bar} from '../ui/control.js'
import {Banner} from '../ui/banner.js'
import {rules,find} from '../data/rules.js'
import {nations} from '../data/game.js'
import {quoteOf,lastGame,handOver} from '../data/start.js'
const SECONDS=1.5,still=location.search.includes('still')
css`
.loading{position:absolute;inset:0;cursor:pointer;background:url(art/start/near.jpg) center/100% 100%}
.loading:before{content:"";position:absolute;inset:0;background:linear-gradient(0deg,#070b08f2,#070b08cc 24%,#0000 52%)}
.loading.runs .bar i{animation:loading ${SECONDS}s linear both}@keyframes loading{from{width:0}}
.loading .quote{position:absolute;left:160px;right:160px;bottom:128px;text-align:center;font-size:29px;line-height:1.35;color:var(--on-wood);text-shadow:0 2px 3px #000}
.loading .by{font-size:18px;color:var(--on-wood-quiet);margin-top:12px}
.loading .which{position:absolute;left:0;right:0;top:842px;text-align:center;line-height:1.35;color:var(--on-wood-quiet)}
.handover{position:absolute;inset:0;cursor:pointer}
.handover:after{content:"";position:absolute;inset:0;background:radial-gradient(ellipse 70% 80% at 38% 42%,#0000 30%,#000b);pointer-events:none}
.handover .who{font-size:76px;font-weight:500;line-height:1;color:var(--on-wood);text-shadow:0 3px 4px #000}
.handover .turn{font-size:34px;margin-top:14px;color:var(--on-wood-quiet);text-shadow:0 2px 2px #000}
`
let coming=null
export const load=(game=null)=>{coming=game;go('loading')}

/** Calls f on a key. A key still held down from the screen before doesn't count */
const useKey=(f,only)=>useEffect(()=>{const k=e=>!e.repeat&&(!only||only.includes(e.key))&&f();addEventListener('keydown',k);return()=>removeEventListener('keydown',k)},[])
/** "'Words.' - Somebody" from the game, taken apart */
const said=q=>{const i=q.lastIndexOf(' - ');return[q.slice(0,i).replace(/^'|'$/g,''),q.slice(i+3)]}
const Quote=part(import.meta.url,'Quote',({of})=>{const[words,who]=said(find(rules.techs,of).quote);return html`<div class="quote">“${words}”<div class="by">${who}</div></div>`})

const Loading=part(import.meta.url,'Loading',()=>{
  const last=lastGame(),name=nations[last.of].name
  const [game]=useState(()=>coming||{turn:last.turn,to:'map'}),on=()=>go(game.to)
  useKey(on)
  useEffect(()=>{coming=null;if(still)return;const t=setTimeout(on,SECONDS*1000);return()=>clearTimeout(t)},[])
  return html`<div class=${cx('loading',!still&&'runs')} onClick=${on}><${Quote} of=${quoteOf}/><${Bar} x=600 y=822 w=400 part=${still?.62:1} tone="amber"/>
    <div class="which small">${game.saved||name}, turn ${game.turn}
      ${game.saved&&(game.saved!=name||game.turn!=last.turn)&&html`<div>The example always goes on with ${name} on turn ${last.turn}.</div>`}
      ${game.chosen&&game.chosen!=name&&html`<div>You chose ${game.chosen}. The example always plays ${name}.</div>`}</div></div>`})

const HandOver=part(import.meta.url,'HandOver',()=>{
  const n=nations[handOver],{turn,year}=lastGame(),on=()=>go('map')
  useKey(on,['Enter',' '])
  return html`<div class="handover leather-green" onClick=${on}><${Banner} of=${n.name} x=330 y=60 h=780/>
    <div class="abs" style="left:880px;top:292px;z-index:1"><div class="who">${n.name}</div><div class="turn">Your turn</div>
      <${Button} x=0 y=176 w=320 h=66 style="font-size:25px">I’m ready<//>
      <div class="small" style="position:absolute;top:262px;font-size:17px;white-space:nowrap">Turn ${turn}, ${year}</div></div></div>`})

export default ({state})=>state=='ready'?html`<${HandOver}/>`:html`<${Loading}/>`
