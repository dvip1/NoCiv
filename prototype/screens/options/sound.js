// Options, sound: four dials. What you set is played when you let go.
import {html,useState,useEffect,useRef} from '../../ui/base.js'
import {Board,Picture,Nameplate} from '../../ui/board.js'
import {Thing} from '../../ui/thing.js'
import {Dial,Rail,Groove,Meaning,Low} from './instruments.js'

export const ids=['music','effects','cities','voices','pause']

/** What is heard and what is seen for each of them */
const HEARD={effects:'moveMarch1.ogg',cities:'cityAncient.ogg'}
const CITY='moments/nile.jpg',SEEN={effects:'outside/views/soldiers.jpg',cities:'outside/views/greece.jpg'}

/** The piece of music that is played now, with its two buttons */
const Track=()=>{const[paused,setPaused]=useState(false);return html`
  <div class="row abs" style="left:1132px;top:436px;transform:translateX(-50%);gap:10px;filter:var(--lift)">
    <${Nameplate} w=348 h=50 style="font-size:19px;line-height:34px">${paused?'Paused':'Thatched Villagers'}<//>
    <${Thing} kind="other" name=${paused?'Resume':'Pause'} size=50 tip=${paused?'Go on':'Pause'} onClick=${()=>setPaused(!paused)}/>
    <${Thing} kind="other" name="ForwardArrow" size=50 tip="Next piece" onClick=${()=>setPaused(false)}/>
  </div>`}

export const Page=p=>{
  const playing=useRef(),stop=()=>playing.current&&playing.current.pause()
  const heard=id=>{if(!HEARD[id])return;stop();const a=playing.current=new Audio('art/outside/sounds/'+HEARD[id]);a.volume=p.now[id]/100;a.play().catch(()=>{});setTimeout(()=>a.pause(),4000)}
  useEffect(()=>stop,[])
  return html`<${Board} x=36 y=32 w=684 h=734 screws="tl tr bl br">
      <${Dial} id="music" x=214 y=194 size=292 heard=${heard} ...${p}/><${Dial} id="effects" x=526 y=138 size=188 heard=${heard} ...${p}/>
      <${Dial} id="cities" x=526 y=386 size=188 heard=${heard} ...${p}/><${Dial} id="voices" x=214 y=446 size=104 off ...${p}/>
      <${Groove} y=552/>
      <${Rail} id="pause" x=56 y=604 w=568 min=0 max=60 say=${v=>v+' seconds'} ...${p}/>
    <//>
    <${Picture} src=${SEEN[p.at]||CITY} x=744 y=32 w=776 h=437/><${Track}/><${Meaning} id=${p.at} y=528/><${Low} p=${p}/>`}
