// The whole world: the small map made large (the game's own "maximize" of the small map).
import {html,css,part} from '../ui/base.js'
import {Close} from '../ui/button.js'
import {world} from '../data/map.js'
import {frameOf} from './minimap.js'
import {Screen} from '../ui/screen.js'
css`.worldmap .land{position:absolute;inset:0;background:url(art/maps/world.jpg) center/100% 100%;cursor:pointer}.worldmap .land:after{content:"";position:absolute;inset:0;box-shadow:inset 0 5px 14px #000b,inset 0 0 30px #0007;pointer-events:none}
.worldmap .place{position:absolute;transform:translate(-50%,-100%);padding:0 6px;line-height:12px;font-weight:600;font-size:var(--m)}`
export const WorldMap=part(import.meta.url,'WorldMap',({onClose})=>{const k=1550/world.size[0],ky=787/world.size[1];return html`<${Screen} title="World map" class="worldmap" onClose=${onClose}>
  <div class="land" onClick=${onClose}><svg width="100%" height="100%" viewBox="0 0 ${world.size[0]} ${world.size[1]}" preserveAspectRatio="none"><path d=${frameOf(world.views[0],0,0,1)} fill="#ffffff1c" stroke="#fff" stroke-width="4"/></svg>
  ${Object.entries(world.cities).map(([n,[x,y]])=>html`<div class="place key" style=${`left:${x/world.size[0]*100}%;top:${y/world.size[1]*100-1.6}%`}>${n}</div>`)}</div><//>`})
