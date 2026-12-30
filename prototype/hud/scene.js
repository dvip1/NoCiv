// The map itself: the game's 3D map as a picture, with the units and what the player asked to see on it.
import {html,css,part} from '../ui/base.js'
import {Unit} from '../ui/unit.js'
import {Disc,Good} from '../ui/disc.js'
import {units} from '../data/game.js'
import {tiles} from '../data/map.js'
css`
.scene{position:absolute;inset:0;background-size:100% 100%}.scene:before{content:"";position:absolute;inset:0;background:linear-gradient(#000a,#0000 13%),linear-gradient(0deg,#0009,#0000 16%),radial-gradient(ellipse 75% 80% at 50% 48%,#0000 60%,#0008)}
.yields{position:absolute;display:flex;padding:2px 3px;border-radius:13px;background:#0d1214cc;box-shadow:0 0 0 1px #0006,0 1px 3px #0008;transform:translateX(-50%)}
`
/** What a tile brings, one sign for each point, on a dark plate so that it can be read on any ground */
export const Yields=part(import.meta.url,'Yields',({x,y,gives,size=17,dim})=>html`<div class="yields" style=${`left:${x}px;top:${y}px`}>${gives.map(g=>html`<${Good} of=${g} size=${size} style=${dim?'opacity:.72':''}/>`)}</div>`)
export const TILE='M912 596 L1003 596 L1055 660 L1018 733 L922 733 L872 663 Z'   // the edge of the chosen tile
export const Scene=part(import.meta.url,'Scene',({shows={},chosen,picture='map',list=units,children,onUnit})=>html`<div class="scene" style=${`background-image:url(art/maps/${picture}.jpg)`}>
  ${chosen&&html`<svg class="abs" width="1600" height="900" style="filter:drop-shadow(0 0 5px #fff9)"><path d=${TILE} fill="#ffffff12" stroke="#fff" stroke-width="3" stroke-linejoin="round"/></svg>`}
  ${shows.moves&&html`<svg class="abs" width="1600" height="900" style="filter:drop-shadow(0 2px 2px #0009)"><g fill="none" stroke="#f2ead6" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" opacity=".92"><path d="M668 255 L660 318 M649 306 L660 320 L673 309"/><path d="M929 257 L939 384 L960 603 M947 592 L961 606 L972 590"/></g></svg>`}
  ${shows.yields&&tiles.map(t=>html`<${Yields} x=${t.x} y=${t.y+8+(t.low?24:0)} gives=${t.gives}/>`)}
  ${shows.worked&&tiles.filter(t=>t.on).map(t=>html`<${Disc} icon="tile" tone="on" size=32 x=${t.x} y=${t.y-11}/>`)}
  ${shows.res&&html`<div class="mid" style="position:absolute;left:966px;top:122px;width:28px;height:28px;border-radius:50%;background:radial-gradient(circle at 50% 30%,#3b4a3a,#1a2119);box-shadow:0 0 0 1.5px #b09a6c,0 0 0 2.5px #000,0 3px 5px #000a"><${Good} of="horses" size=21/></div>`}
  ${list.map(u=>html`<${Unit} unit=${u} onClick=${()=>onUnit&&onUnit(u)}/>`)}${children}</div>`)
