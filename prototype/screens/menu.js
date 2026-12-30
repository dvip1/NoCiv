// The menu in the game. The map steps back, and a walnut board lies over it. Going on is the largest, then saving and loading,
// then three things to look something up. What leaves the game stands at the bottom, only as words.
import {html,css,part,go,back,useEffect} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Board} from '../ui/board.js'
import {Button,Close} from '../ui/button.js'
import {Nation} from '../ui/disc.js'
import '../ui/thing.js'   // the look of a relief
import {Scene} from '../hud/scene.js'
import {TopBar} from '../hud/topbar.js'
import {nations} from '../data/game.js'
import {inGame,lastGame} from '../data/start.js'
import {Word} from './title.js'
css`
.behind{position:absolute;inset:-14px;filter:blur(5px) brightness(.42) saturate(.7)}
.gamemenu .way{display:flex;align-items:center;color:var(--on-wood);cursor:pointer;text-shadow:0 1px 1px #000,0 0 5px #000a;transition:filter .12s}
.gamemenu .way:hover{filter:brightness(1.22)}
.gamemenu .way.beside{gap:14px;font-size:20px;font-weight:500}
.gamemenu .way.under{flex-direction:column;gap:7px;width:120px;font-size:17px}
.gamemenu .leave{position:absolute;left:0;right:0;bottom:19px;display:flex;justify-content:center;gap:42px;font-size:17px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000,0 0 5px #000a}
`
/** Which game this is, so that you know what you save */
const Whose=part(import.meta.url,'Whose',()=>{const g=lastGame();return html`<div><${Nation} of=${g.of} size=78 x=72 y=66/>
  <div class="abs" style="left:126px;top:31px"><div class="title" style="font-size:29px">${nations[g.of].name}</div>
    <div style="font-size:16.5px;color:var(--on-wood-quiet);margin-top:3px;text-shadow:0 1px 1px #000">Turn ${g.turn}, ${g.level}, ${g.speed}</div></div></div>`})
/** A sign with its name beside it or under it. All of them reliefs, so that they look like one set */
const Way=part(import.meta.url,'Way',({name,to,picture,keys,size,place})=>html`<div class=${'way '+place} onClick=${()=>go(to)} ...${hover(keys)}>
  <div class="thing relief" style=${`width:${size}px;height:${size}px;background-image:url("art/relief/${picture}.webp")`}/>${name}</div>`)

export default ()=>{
  const close=()=>back()
  useEffect(()=>{const f=e=>e.key=='Escape'&&close();addEventListener('keydown',f);return()=>removeEventListener('keydown',f)},[])
  return html`<div class="behind"><${Scene}/></div>
  <${Board} class="gamemenu" x=550 y=186 w=500 h=494 screws="tl bl br"><${Close} r=16 y=16 onClick=${close}/><${Whose}/>
    <${Button} x=26 y=128 w=448 h=64 style="font-size:24px" tip="Esc" onClick=${close}>Resume<//>
    <div class="abs" style="left:34px;right:26px;top:216px;display:grid;grid-template-columns:1fr 1fr">
      ${inGame.main.map(([name,to,picture,keys])=>html`<${Way} place="beside" size=70 name=${name} to=${to} picture=${picture} keys=${keys}/>`)}</div>
    <div class="abs" style="left:26px;right:26px;top:318px;display:flex;justify-content:space-around">
      ${inGame.look.map(([name,to,picture,keys])=>html`<${Way} place="under" size=56 name=${name} to=${to} picture=${picture} keys=${keys}/>`)}</div>
    <div class="wire abs" style="left:40px;right:40px;bottom:62px"/>
    <div class="leave">${inGame.leave.map(([name,to,tip])=>html`<${Word} name=${name} to=${to} tip=${tip}/>`)}</div><//><${TopBar}/>`}
