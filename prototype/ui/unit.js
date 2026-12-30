// A unit on the map: its soldiers as the game draws them (art/units), and the badge over them.
// unit.picture: another picture in art/ than units/<kind>.png
// Your own units and friends have a round badge, enemies a five-cornered one.
import {html,css,part,place} from './base.js'
import {hover} from './hover.js'
import {nations} from '../data/game.js'
css`.troop{position:absolute;background-size:100% 100%;pointer-events:none}.badge{position:absolute;width:38px;height:38px;filter:drop-shadow(0 3px 4px #000a);cursor:pointer}.badge i{position:absolute;inset:0}
.badge .life{position:absolute;left:-1px;top:40px;width:40px;height:6px;border-radius:3px;background:#0b0f12;box-shadow:0 0 0 1px #b09a6c}.badge .life i{inset:1px auto 1px 1px;border-radius:2px}`
/** health: 0 … 100, only shown when hurt */
export const Badge=part(import.meta.url,'Badge',({kind,owner,foe,x,y,health=100,tip,onClick})=>{const n=nations[owner],s=foe?'polygon(50% 0,100% 38%,82% 100%,18% 100%,0 38%)':'circle(50%)';return html`<div class="badge" style=${`left:${x-19}px;top:${y-19}px`} onClick=${onClick} ...${hover(tip)}><i style=${`background:${n.ink};clip-path:${s}`}/><i style=${`inset:2.5px;background:${n.colour};clip-path:${s}`}/><i style=${`inset:${foe?8:6}px 6px ${foe?4:6}px;background:url(art/symbols/unit-${kind}.png) center/contain no-repeat`}/>${health<100&&html`<div class="life"><i style=${`width:${38*health/100}px;background:${health>60?'#7fc04a':health>30?'#e0a53a':'#d2513f'}`}/></div>`}</div>`})
export const Unit=part(import.meta.url,'Unit',({unit:u,onClick,tip})=>html`<div><div class="troop" style=${place({x:u.x-u.size*.9,y:u.y-u.size*.9,w:u.size*1.8,h:u.size*1.8})+`background-image:url("art/${u.picture||`units/${u.kind}.png`}")`}/><${Badge} ...${u} y=${u.flag} tip=${tip} onClick=${onClick}/></div>`)
