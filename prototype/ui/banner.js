// The banner of an empire or a city-state: it stands for whoever you talk to, because there are no portraits.
//   <${Banner} of="egypt" x=126 y=0 h=600/>     of = any empire of the game, geneva, sidon or random. h: its height with the cords
// All are rendered by make/diplomacy.py. make/banners.sh makes those of all empires, with their colours.
import {html,css,part,place,art} from './base.js'
css`.banner{background:center/100% 100% no-repeat;filter:drop-shadow(15px 19px 14px #000b);pointer-events:none}`
export const Banner=part(import.meta.url,'Banner',({of,x,y=x==null?null:0,h=600})=>html`<div class="banner" style=${place({x,y,w:h*340/600,h})+`background-image:${art(`diplomacy/banner-${of.toLowerCase()}.webp`)}`}/>`)
