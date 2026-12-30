// A new game, on three pages: your empire, the world, the rules. Everything has a good value already, so "Start the game" is always there.
//   screens/newgame/empire.js   the signs, the banner, what the chosen empire can do
//   screens/newgame/world.js    the kinds of map and their settings. world-painter.js paints the examples
//   screens/newgame/rules.js    level, speed, start, barbarians, who plays, how to win
//   screens/newgame/signs.js    the round sign of an empire, and what the pages share
// Words and numbers: data/start.js
import {html,css,part,go,useState} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {Board} from '../ui/board.js'
import {Button,Keys} from '../ui/button.js'
import {Thing} from '../ui/thing.js'
import {kinds,sizes,preset} from '../data/start.js'
import {Sign,empire,short} from './newgame/signs.js'
import {World} from './newgame/world-painter.js'
import {YourEmpire} from './newgame/empire.js'
import {TheWorld} from './newgame/world.js'
import {TheRules,levelNames} from './newgame/rules.js'
import {load} from './loading.js'
css`
.startboard .what{position:absolute;top:0;bottom:0;display:flex;align-items:center;gap:14px;cursor:pointer;transition:filter .12s}
.startboard .what:hover{filter:brightness(1.2)}
.startboard .what b{display:block;font-weight:500;font-size:19px;color:var(--on-wood);text-shadow:0 1px 1px #000,0 0 5px #000a}
.startboard .what small{font-size:15px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000,0 0 5px #000a}
`
/** One part of what will be played: its picture, two lines, and the way back to its page */
const What=part(import.meta.url,'What',({x,to,name,more,children})=>html`<div class="what" style=${`left:${x}px`} onClick=${()=>go(to)}>
  ${children}<div><b>${name}</b><small>${more}</small></div></div>`)

/** What will be played, and the large key. The same on all three pages */
const Start=part(import.meta.url,'Start',({o})=>{
  const start=()=>load({turn:1,to:'units',chosen:o.nation=='Random'?null:short(o.nation)})
  return html`<${Board} class="startboard" x=2 y=700 w=1548 h=97>
    <${What} x=24 to="newgame" name=${short(o.nation)} more=${empire(o.nation).leader||'Whoever you get'}><${Sign} of=${o.nation} size=62/><//>
    <${What} x=350 to="newgame/world" name=${o.kind} more=${sizes[o.size][0]}>
      <${World} kind=${kinds.find(k=>k.name==o.kind)} radius=7 seed=4 plain w=62 h=70 k=2 style="filter:drop-shadow(0 3px 3px #000b)"/><//>
    <${What} x=700 to="newgame/rules" name=${levelNames[o.level]} more=${`${o.speed}, ${o.players.length+1} empires`}><${Thing} kind="tech" name="Theology" size=62/><//>
    <${Button} x=1224 y=17 w=300 h=63 style="font-size:25px" onClick=${start}>Start the game<//><//>`})

export default ({state})=>{
  const [o,change]=useState(preset),set=v=>change({...o,...v})
  // nobody else can have the empire you take
  const take=nation=>set({nation,players:o.players.map(p=>p.nation==nation?{...p,nation:null}:p)})
  const pages=html`<${Keys} value=${state} onChange=${s=>go('newgame'+(s&&'/'+s))} options=${[['','Your empire'],['world','The world'],['rules','Rules']]}/>`
  return html`<${Screen} full title="New game" desk="leather-green" home="title" keys=${pages}>
    ${state=='world'?html`<${TheWorld} o=${o} set=${set}/>`
     :state=='rules'?html`<${TheRules} o=${o} set=${set}/>`
     :html`<${YourEmpire} value=${o.nation} onChange=${take}/>`}
    <${Start} o=${o}/><//>`}
