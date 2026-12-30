// The map without 3D, made of the game's own tiles: the same land as in hud/scene.js. set = Hexarealm | FantasyHex | Minimal, the game's sets of tiles
import {html,css,part} from '../ui/base.js'
import {Badge} from '../ui/unit.js'
import {Disc,Good} from '../ui/disc.js'
import {Yields} from './scene.js'
import {units} from '../data/game.js'
import {tiles} from '../data/map.js'
css`.flatmap{position:absolute;inset:0;background:#6f5d45}.flatmap .hexagon{position:absolute;width:152px;height:133px;background-size:100% 100%}`
/** The middle of a tile, points */
export const flatAt=(q,r)=>({x:801+q*114,y:320+(r+q/2)*131})
const known={};tiles.forEach(t=>known[t.x+','+t.y]=t)
const cells=[];{const raw=(await (await fetch('data/world.json')).json()).tiles,by={};raw.forEach(t=>by[t[4]+','+t[5]]=t);for(let q=-8;q<=8;q++)for(let r=-8;r<=8;r++){const p=flatAt(q,r);if(p.x<-80||p.x>1680||p.y<-70||p.y>970)continue;const t=by[q+','+r],near=Math.max(Math.abs(q),Math.abs(r+2),Math.abs(q+r+2))<3;cells.push({...p,q,r,land:t?t[2]:near?'grass':Math.abs(q)<4&&r+q/2<2?'grass':null,own:t?!!t[3]:near,tile:t&&known[t[0]+','+t[1]]})}}
const own=new Set(cells.filter(c=>c.own).map(c=>c.q+','+c.r)),EDGE=[[1,-1,38,-65.5,76,0],[1,0,76,0,38,65.5],[0,1,38,65.5,-38,65.5],[-1,1,-38,65.5,-76,0],[-1,0,-76,0,-38,-65.5],[0,-1,-38,-65.5,38,-65.5]]
/** What a tile looks like in each of the game's sets of pictures */
const flatTile=n=>`url("art/outside/flat/${n}.webp")`,tileOf=(set,c)=>{const city=c.q==0&&c.r==-2,wood=c.land=='forest';if(set=='Minimal')return `clip-path:polygon(25% 0,75% 0,100% 50%,75% 100%,25% 100%,0 50%);background:${wood?'#3f6b35':c.land=='plains'?'#a8a243':'#6f9c46'}`
  const f=set=='FantasyHex'?'Fantasy ':'';return `background-image:${city?flatTile('City center-Ancient era')+',':wood&&!f?flatTile('ForestG')+',':''}${flatTile(f+(wood&&f?'GrasslandForest':c.land=='plains'?'Plains':'Grassland'))}`}
/** The same land without 3D, made of the game's own tiles. also: units that stand there besides those of data/game.js */
export const FlatMap=part(import.meta.url,'FlatMap',({shows,set,also=[]})=>html`<div class="flatmap">${cells.filter(c=>c.land).map(c=>html`<div class="hexagon" style=${`left:${c.x-76}px;top:${c.y-66}px;${tileOf(set,c)}`}/>`)}
  <svg class="abs" width="1600" height="900"><path d=${cells.filter(c=>c.own).flatMap(c=>EDGE.filter(e=>!own.has((c.q+e[0])+','+(c.r+e[1]))).map(e=>`M${c.x+e[2]} ${c.y+e[3]}L${c.x+e[4]} ${c.y+e[5]}`)).join('')} stroke="#ffd24a" stroke-width="5" stroke-linecap="round" fill="none"/></svg>
  ${shows.yields&&cells.filter(c=>c.tile).map(c=>html`<${Yields} x=${c.x} y=${c.y+18} gives=${c.tile.gives}/>`)}${shows.worked&&cells.filter(c=>c.tile&&c.tile.on).map(c=>html`<${Disc} icon="tile" tone="on" size=32 x=${c.x} y=${c.y-11}/>`)}
  ${shows.res&&html`<div class="mid" style="position:absolute;left:897px;top:104px;width:36px;height:36px;border-radius:50%;background:#1a2119;box-shadow:0 0 0 1.5px #b09a6c"><${Good} of="horses" size=26/></div>`}
  ${[...units,...also].map(u=>({...u,...flatAt(...u.tile)})).map(u=>html`<${Badge} ...${u}/>`)}</div>`)
