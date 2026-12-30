// Options: one walnut board with levers, rails and dials, and beside it what they do.
// states: '' display, sound, game, keys, language. Names, explanations and how things stand at the start: data/outside.js
// Each page has its own file in screens/options/. Levers, rails and dials: instruments.js. The small picture of the game: view.js
import {html,go,useState,useEffect} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {Keys} from '../ui/button.js'
import {options} from '../data/outside.js'
import * as display from './options/display.js'
import * as sound from './options/sound.js'
import * as game from './options/game.js'
import * as keys from './options/keys.js'
import * as language from './options/language.js'

const PAGES={'':['Display',display],sound:['Sound',sound],game:['Game',game],keys:['Keys',keys],language:['Language',language]}
const START=Object.fromEntries(Object.entries(options).map(([id,[,,start]])=>[id,start]))

export default ({state})=>{
  const[now,setNow]=useState(START),[at,point]=useState(null)
  const[,{Page,ids=[]}]=PAGES[state]||PAGES['']
  useEffect(()=>point(null),[state])
  // what every page gets: how things stand (now), what is pointed at (at), and Reset for its own options only (ids)
  const p={now,at:at||ids[0],point,
    set:(id,v)=>{point(id);setNow(n=>({...n,[id]:v}))},
    changed:ids.some(id=>now[id]!==START[id]),
    reset:()=>setNow(n=>({...n,...Object.fromEntries(ids.map(id=>[id,START[id]]))}))}
  const tabs=html`<${Keys} options=${Object.entries(PAGES).map(([id,[words]])=>[id,words])} value=${state} onChange=${id=>go('options'+(id&&'/'+id))}/>`
  return html`<${Screen} title="Options" desk="wood" class="options" full home="menu" keys=${tabs}><${Page} key=${state} ...${p}/><//>`}
