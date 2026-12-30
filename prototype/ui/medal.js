// Things to pick up from a tray.
//   Medal  a round thing in its hollow, with its name and what it does. held: it was taken, only the hollow is left. by: the empire that has it already
//   Sign   the sign of a religion as a relief
import {html,css,part,cx} from './base.js'
import {hover} from './hover.js'
import {Words} from './choice.js'
import {nations} from '../data/game.js'
css`
.hollow{position:absolute;border-radius:50%;background:radial-gradient(circle at 50% 35%,#050608,#0d0b0a 70%,#1a1512);box-shadow:inset 0 5px 9px #000,inset 0 0 0 1px #000,0 1px 0 #ffffff1c,0 0 0 1.5px #5d5038}
.hollow.next{box-shadow:inset 0 5px 9px #000,0 0 0 3px #d9a93a,0 0 0 4px #000}
.medal{position:absolute;text-align:center;cursor:pointer}.medal .coin{position:absolute;transition:transform .14s,filter .14s;filter:drop-shadow(0 5px 5px #000b)}.medal:not(.gone):not(.held):hover .coin{transform:translateY(-5px);filter:brightness(1.14) drop-shadow(0 10px 8px #000b)}
.medal .name{position:absolute;left:0;right:0}.medal .effect{position:absolute;left:16px;right:16px;font-size:16px;line-height:1.25;text-wrap:balance;color:#d5dadd;text-shadow:0 1px 1px #000}
.medal.gone{cursor:default}.medal.gone .coin{filter:grayscale(.9) brightness(.45)}.medal.gone .name,.medal.gone .effect{color:var(--off)}.medal.held .name{color:var(--gold)}
`
/** The sign of a religion, always as a relief, so that all look like one set */
export const Sign=part(import.meta.url,'Sign',({name,size,x,y})=>html`<div class="thing relief" style=${(x!=null?`position:absolute;left:${x-size/2}px;top:${y-size/2}px;`:'')+`width:${size}px;height:${size}px;background-image:url("art/relief/religion/${name}.webp")`}/>`)
/** One thing to pick up. by: the empire that already has it. held: it lies on the walnut, only its hollow is here */
export const Medal=part(import.meta.url,'Medal',({x,y,w:W,size:S,name,children,lines=[],by,why:no=by&&`${nations[by].name} has it`,held,onPick})=>{const w=+W,size=+S;return html`<div class=${cx('medal',no&&'gone',held&&'held')} style=${`left:${x}px;top:${y}px;width:${w}px;height:${size+110}px`} onClick=${()=>!no&&onPick(held?null:name)} ...${hover(no)}>
  <div class="hollow" style=${`left:${(w-size-10)/2}px;top:0;width:${size+10}px;height:${size+10}px`}/>${!held&&html`<div class="coin" style=${`left:${(w-size)/2}px;top:5px`}>${children}</div>`}
  <div class="name" style=${`top:${size+20}px`}>${name}</div><div class="effect" style=${`top:${size+46}px`}>${lines.map(l=>html`<div><${Words}>${l}<//></div>`)}</div></div>`})
