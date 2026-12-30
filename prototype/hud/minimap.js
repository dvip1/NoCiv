// The small map with its shelf: what the map shows, the world map, the map without 3D. The frame is one rendered piece (from the earlier prototype, nociv-wireframe/look/mini.py).
import {html,css,part,useState} from '../ui/base.js'
import {Board,Well,Note} from '../ui/board.js'
import {Disc,Amount} from '../ui/disc.js'
import {world} from '../data/map.js'
import {WorldMap} from './world-map.js'
css`
.minimap .land{position:absolute;left:9px;top:740px;width:308px;height:150px;background:url(art/maps/world-small.jpg) center/100% 100%;cursor:pointer}.minimap .land:after{content:"";position:absolute;inset:0;box-shadow:inset 0 3px 8px #000c,inset 0 0 16px #0008}
.minimap .frame{position:absolute;left:0;top:686px;width:336px;height:214px;background:url(art/pieces/minimap.png) center/100% 100%;pointer-events:none;filter:drop-shadow(0 0 6px #000a)}
.shows .line{display:flex;align-items:center;height:39.2px;gap:14px;padding-left:4px;cursor:pointer;font-size:16.5px;font-weight:500;color:#8d959b}.shows .line.on{color:#f3ead6}.shows .line:hover{filter:brightness(1.18)}
`
const[cx,cy,cw]=world.crop
/** The part of the world you see, as a line. Also used by world-map.js */
export const frameOf=(view,x,y,k)=>'M'+view.map(p=>`${((p[0]-x)*k).toFixed(1)} ${((p[1]-y)*k).toFixed(1)}`).join('L')+'Z'
/** What the map can show, each a setting of the game (MinimapHolder.kt) */
export const kinds=[['yields','Yields'],['worked','Citizens'],['res','Resources'],['impr','Improvements'],['moves','Movement']]
export const MapShows=part(import.meta.url,'MapShows',({shows,onChange})=>html`<${Board} class="shows" x=8 y=466 w=176 h=212><div class="abs" style="left:14px;top:213px;width:16px;height:9px;background:#8a744b;clip-path:polygon(0 0,100% 0,50% 100%)"/>
  ${kinds.map(([k,t],i)=>html`<div class=${'line'+(shows[k]?' on':'')} style=${i?'':'margin-top:8px'} onClick=${()=>onChange({...shows,[k]:!shows[k]})}><${Disc} icon=${'show-'+k} tone=${shows[k]?'on':'off'} size=34/>${t}</div>`)}<//>`)
/** open = shows | world: which of them is lit. turnTo(what) opens or closes it. Without onShows or onFlat (in a city) these two are not there. first: the first turn, almost nothing is known, so there is no world map yet */
export const MiniMap=part(import.meta.url,'MiniMap',({view=0,shows,onShows,open,turnTo,flat,onFlat,tile,first})=>{const[world_,setWorld]=useState(false),toWorld=turnTo?()=>turnTo('world'):()=>setWorld(!world_)
  const shelf=[onShows&&['options','What the map shows',open=='shows',()=>turnTo('shows')],!first&&['world','World map',open=='world'||world_,toWorld],onFlat&&['flat','Flat map, without 3D',flat,onFlat]].filter(Boolean)
  return html`<div class="minimap">${first?html`<div class="land" style="background-image:url(art/moments/first-small.jpg);cursor:default"/>`:html`<div class="land" onClick=${toWorld}><svg width="308" height="150"><path d=${frameOf(world.views[view],cx,cy,308/cw)} fill="#fff3" stroke="#fff" stroke-width="1.6"/></svg></div>`}<div class="frame"/>
  ${shelf.map(([icon,name,on,f],i)=>html`<${Disc} icon=${icon} tone=${on?'on':'blue'} size=36 x=${30+i*46} y=717 tip=${name} onClick=${f}/>`)}
  ${open=='shows'?html`<${MapShows} shows=${shows} onChange=${onShows}/>`:tile&&html`<${Note} x=6 y=634 h=52 style="padding:0 7px;min-width:170px"><div style="margin-top:-1px;font-weight:500">${tile.name}</div><div class="row" style="gap:12px;margin-top:-1px">${Object.entries(tile.gives).map(([g,n])=>html`<${Amount} of=${g} size=19 plain>${n}<//>`)}</div><//>`}
  ${world_&&html`<${WorldMap} onClose=${()=>setWorld(false)}/>`}</div>`})
