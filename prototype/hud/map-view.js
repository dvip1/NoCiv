// The map with everything round it: used by screens/map.js, units.js and turn.js, so that nothing jumps from one to the other.
//   children  what happens on the ground      above  what lies over it, for example the panel of a unit
//   turn      what TurnButton takes           tile   the land you point at, shown over the small map
//   news      something else instead of the news at the right, or null
//   also      units besides those of data/game.js, for the flat map
//   start     what is open at the beginning: shows | more | world
import {html,css,part,go,useState,useEffect,useEscape} from '../ui/base.js'
import {Scene} from './scene.js'
import {FlatMap} from './flat-map.js'
import {TopBar} from './topbar.js'
import {Shortcuts} from './shortcuts.js'
import {Nations} from './nations.js'
import {Tracker} from './tracker.js'
import {News} from './news.js'
import {More} from './more.js'
import {MiniMap} from './minimap.js'
import {WorldMap} from './world-map.js'
import {TurnButton} from './turn-button.js'
import {CityLabel} from '../ui/city-label.js'
import {washington,units} from '../data/game.js'
css`/* late sun over the land, only in a golden age */
.goldenlight{position:absolute;inset:0;pointer-events:none;background:radial-gradient(ellipse 80% 90% at 86% 92%,#ffb54a8c,#0000 66%),radial-gradient(ellipse 90% 80% at 50% 45%,#ffcf7a40 30%,#ff9d2e73 100%);mix-blend-mode:soft-light}.goldenlight:after{content:"";position:absolute;inset:0;box-shadow:inset 0 0 170px #ffae3d80}`
export const MapView=part(import.meta.url,'MapView',({list=units,tile={name:'Grassland, forest',gives:{food:1,production:1}},turn={now:'alert',say:'Next unit'},news=html`<${News}/>`,start=null,chosen,onUnit,also,children,above})=>{
  const[open,setOpen]=useState(start),[flat,setFlat]=useState(false),[shows,setShows]=useState({res:1,impr:1,...(start=='shows'?{yields:1,worked:1}:{})}),turnTo=what=>setOpen(open==what?null:what)
  useEffect(()=>setOpen(start),[start]);useEscape(open,()=>setOpen(null))
  return html`<div>${flat?html`<${FlatMap} shows=${shows} also=${also}/>`:html`<${Scene} shows=${shows} list=${list} chosen=${chosen} onUnit=${onUnit}>${children}<//>`}
  ${turn.golden&&html`<div class="goldenlight"/>`}<${CityLabel} city=${washington} onClick=${()=>go('city')} tip="Open the city"/>
  <${Shortcuts} more=${open=='more'} onMore=${()=>turnTo('more')}/><${Nations}/><${Tracker}/>${open=='more'?html`<${More}/>`:news}
  <${MiniMap} shows=${shows} onShows=${setShows} open=${open} turnTo=${turnTo} flat=${flat} onFlat=${()=>setFlat(!flat)} tile=${tile}/>
  <${TurnButton} onClick=${()=>go('map/unit')} ...${turn}/>${above}${open=='world'&&html`<${WorldMap} onClose=${()=>setOpen(null)}/>`}<${TopBar}/></div>`})
