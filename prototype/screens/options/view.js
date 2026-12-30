// The small picture beside the options: a close cut of the map, which changes with them.
// Only for the size of everything and of the text it is a corner of the interface, in its real size.
import {html,css,part} from '../../ui/base.js'
import {Picture,Note} from '../../ui/board.js'
import {Button} from '../../ui/button.js'
import {Thing} from '../../ui/thing.js'
import {Scene} from '../../hud/scene.js'
import {FlatMap} from '../../hud/flat-map.js'
import {TopBar} from '../../hud/topbar.js'
import {Tracker} from '../../hud/tracker.js'
import {MiniMap} from '../../hud/minimap.js'
import {TurnButton} from '../../hud/turn-button.js'
css`
.gamecut{position:absolute;left:0;top:0;width:1600px;height:900px;transform-origin:0 0;pointer-events:none;transition:transform .3s}
.gamecut .hudpart{position:absolute;inset:0}.gamecut .badge{opacity:var(--icons)}
`
const [W,H]=[776,437]                       // the picture
const SIZE=[.72,.88,1,1.22,1.45,1.7]        // how large the interface is at each step of "Size of everything"
/** Which part of the screen is shown for an option: its middle, and how close */
const CORNER={topleft:[388,218,1],bottomleft:[388,682,1],bottomright:[1212,682,1]}
const CUTS={
  size:CORNER.topleft,text:CORNER.topleft,minimap:CORNER.bottomleft,zoomButtons:CORNER.bottomleft,
  idle:CORNER.bottomright,confirm:CORNER.bottomright,autosave:CORNER.bottomright,
  res:[900,215,1.15],sites:[1000,560,.95],arrows:[850,520,.85],
}
const MAP=[760,300,.92]
const FLAT=['tiles','figures','pixel']      // these are about the flat map

/** Where the warrior can go, on the picture of the map */
const REACH=[[540,315],[540,194],[668,255],[801,318],[808,448],[675,513],[539,443]]
/** What the options of the page "Game" draw on the map */
const Orders=({now})=>html`
  <svg class="abs" width="1600" height="900" style="filter:drop-shadow(0 2px 2px #0009)">
    ${REACH.map(([x,y])=>now.circles
      ?html`<circle cx=${x} cy=${y} r="15" fill="#ffffffcc"/>`
      :html`<path d="M-51 -65H40L92 -1L55 72H-41L-91 2Z" transform=${`translate(${x} ${y}) scale(${.7+.0004*y})`} fill="#ffffff2c" stroke="#fffb" stroke-width="3"/>`)}
    ${now.arrows&&html`<g fill="none" stroke="#f2ead6" stroke-width="8" stroke-linecap="round" stroke-linejoin="round">
      <path d="M560 560 L650 430 M622 440 L652 428 L655 462"/><path d="M1130 560 L985 660 M994 632 L982 662 L1014 663"/></g>`}
  </svg>
  ${now.sites&&[[1160,590],[876,660]].map(([x,y])=>html`<${Thing} kind="other" name="Cities" size=62 x=${x} y=${y}/>`)}`

/** The question before the turn ends */
const EndTurn=()=>html`<${Note} x=1130 y=742 w=262 h=106 style="padding:8px;text-align:center;font-size:21px">End the turn?
  <div class="row" style="justify-content:center;gap:12px;margin-top:12px"><${Button} w=100>Yes<//><${Button} tone="dark" w=100>No<//></div><//>`

/** now: how the options stand. at: the one that is pointed at. orders: show where units can go */
export const GameView=part(import.meta.url,'GameView',({now,at,orders,y=32})=>{
  const[mx,my,k]=CUTS[at]||MAP,cut=CUTS[at],flat=!now.map3d||FLAT.includes(at),large=SIZE[now.size]
  const shows={yields:now.yields,worked:now.worked,res:now.res}
  const text=[['s',14.5],['m',16],['l',18]].map(([n,v])=>`--${n}:${v*now.text/100}px`).join(';')
  const move=`transform:translate(${W/2-mx*k}px,${H/2-my*k}px) scale(${k})`
  const grow=corner=>`transform-origin:${corner};transform:scale(${large})`
  return html`<${Picture} src="maps/world-small.jpg" x=744 y=${y} w=${W} h=${H} style="overflow:hidden">
    <div class="gamecut" style=${`${move};--icons:${now.icons/10};${text}`}>
      ${flat?html`<${FlatMap} shows=${shows} set=${now.tiles}/>`:html`<${Scene} shows=${shows}/>`}
      ${orders&&!Object.values(CORNER).includes(cut)&&html`<${Orders} now=${now}/>`}
      ${cut==CORNER.topleft&&html`<div class="hudpart" style=${grow('0 0')}><${Tracker} y=40/><${TopBar}/></div>`}
      ${cut==CORNER.bottomleft&&now.minimap&&html`<div class="hudpart" style=${grow('0 100%')}><${MiniMap} onShows=${()=>{}} onFlat=${()=>{}}/></div>`}
      ${cut==CORNER.bottomright&&html`<div class="hudpart" style=${grow('100% 100%')}>
        <${TurnButton} now=${orders&&!now.idle?'next':'alert'}/>${now.confirm&&!now.idle&&html`<${EndTurn}/>`}</div>`}
    </div><//>`})
