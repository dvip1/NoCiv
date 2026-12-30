// The main menu: a captain's desk with the world on it, and at the left a walnut board with the name and what you can do.
// The picture and the name are made by make/start.py. With a saved game "Continue" is what matters, at the very first start "Play a first game".
import {html,css,part,go,cx,useEffect,useState} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Board,Picture} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Nation} from '../ui/disc.js'
import {lastGame,quietly,version} from '../data/start.js'
import {nations} from '../data/game.js'
import {load} from './loading.js'
css`
.titlescreen{position:absolute;inset:0;background:url(art/start/desk.jpg) center/100% 100%}
.titlescreen .castname{position:absolute;left:14px;top:4px;width:364px;height:133px;background:url(art/start/name.png) center/100% 100%;filter:brightness(1.18)}
.titlescreen .game{position:absolute;left:22px;top:140px;width:348px;height:284px;cursor:pointer;transition:filter .12s}
.titlescreen .game:hover{filter:brightness(1.1)}
.titlescreen .view:before{content:"";position:absolute;inset:0;background:linear-gradient(#0000 35%,#000c)}
.titlescreen .view .words{position:absolute;font-size:16.5px;line-height:1.25;text-shadow:0 1px 2px #000}
.titlescreen .quietly{position:absolute;display:grid;grid-template-columns:1fr 1fr;font-size:17px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000,0 0 5px #000a}
.titlescreen .quietly>div{height:38px;line-height:38px}
.quietword{position:relative;cursor:pointer}.quietword:hover{color:#fff}
.quietword .tip{line-height:1.35;color:#fff;bottom:calc(100% + 4px);left:50%;transform:translateX(-50%)}
.quietword .tip.beside{bottom:auto;left:calc(100% + 12px);top:50%;transform:translateY(-50%)}
`
/** A word that leads somewhere. Without `to` it says for a moment, where you clicked, that there is nothing. beside: at its right instead of above */
export const Word=part(import.meta.url,'Word',({name,to,tip,beside})=>{
  const [said,say]=useState(0),point=hover(tip)
  useEffect(()=>{if(!said)return;const t=setTimeout(()=>say(0),2200);return()=>clearTimeout(t)},[said])
  const press=()=>{if(to)return go(to);if(tip)point.onMouseLeave();say(said+1)}
  return html`<span class="quietword" ...${point} onClick=${press}>${name}
    ${!!said&&html`<div class=${cx('tip key',beside&&'beside')}>Not part of the prototype</div>`}</span>`})

/** A picture with the large key under it: the one thing most people came for */
const Main=part(import.meta.url,'Main',({src,at,size,button,onClick,children})=>html`<div class="game" onClick=${onClick}>
  <${Picture} class="view" src=${src} at=${at} size=${size} x=0 y=0 w=348 h=208>${children}<//>
  <${Button} x=0 y=220 w=348 h=62 style="font-size:25px">${button}<//></div>`)
/** The game you left: its map, whose it is, how far it got */
const Continue=part(import.meta.url,'Continue',({onClick})=>{const g=lastGame();return html`<${Main} src=${`outside/views/${g.view}.jpg`} at="50% 0%" size="118%" button="Continue" onClick=${onClick}>
  <${Nation} of=${g.of} size=62 x=46 y=162/>
  <div class="words" style="left:90px;top:134px"><div class="title" style="font-size:24px">${nations[g.of].name}</div>Turn ${g.turn}, ${g.year}</div><//>`})
/** Nothing to continue yet: a first game on an easy level, without any questions */
const FirstGame=part(import.meta.url,'FirstGame',({onClick})=>html`<${Main} src="moments/first.jpg" at="34% 22%" size="190%" button="Play a first game" onClick=${onClick}>
  <div class="words" style="left:18px;right:18px;bottom:13px">Starts at once, on an easy level.</div><//>`)

export default ({state})=>{
  const first=state=='first',play=()=>first?load({turn:1,to:'units'}):load()
  useEffect(()=>{const f=e=>e.key=='Enter'&&play();addEventListener('keydown',f);return()=>removeEventListener('keydown',f)},[state])
  return html`<div class="titlescreen">
    <${Board} x=48 y=100 w=392 h=700 screws="tl tr bl br"><div class="castname"/>
      ${first?html`<${FirstGame} onClick=${play}/>`:html`<${Continue} onClick=${play}/>`}
      <${Button} tone="dark" x=22 y=440 w=${first?348:168} h=52 style="font-size:19px" onClick=${()=>go('newgame')} tip="N">New game<//>
      ${!first&&html`<${Button} tone="dark" x=202 y=440 w=168 h=52 style="font-size:19px" onClick=${()=>go('saves')} tip="L">Load game<//>`}
      <div class="wire abs" style="left:34px;right:34px;top:524px"/>
      <div class="quietly" style="left:34px;top:540px;width:324px">${quietly.map(([name,to,tip])=>html`<div><${Word} name=${name} to=${to} tip=${tip} beside=${name=='Quit'}/></div>`)}</div>
      <div class="abs small" style="left:34px;bottom:16px;color:#b9a581">Version ${version}</div><//></div>`}
