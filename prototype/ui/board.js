// Surfaces: what everything lies on.
//   Board      a walnut board with a brass edge
//   Well       leather or enamel let into it: kind = leather | leather-green | leather-violet | leather-red | leather-brown | enamel-blue | enamel-violet | enamel-red | enamel-green | bone.
//              Larger pieces of leather have a seam, plain leaves it out
//   Note       a small dark plate for a few words
//   Nameplate  a brass plate with engraved words
//   Heading    a strip above a group in a list. open = true | false shows + or −
//   Picture    a painting in a brass moulding
import {html,css,part,place,cx,art} from './base.js'
import {hover} from './hover.js'
css`
.board{border-radius:7px;filter:var(--lift)}
.board .screw{position:absolute;width:10px;height:10px;background:url(art/pieces/screw.png) center/100%;z-index:1}
.well{border-radius:5px;box-shadow:inset 0 3px 7px #000c,inset 0 0 14px #0005}
.note{filter:var(--lift);font-size:var(--m);text-shadow:0 1px 1px #000}
.nameplate{color:var(--on-bone);font-weight:600;text-align:center;letter-spacing:.06em;text-shadow:0 1px 0 #ffe9b855;filter:var(--lift)}
.nameplate>.nail{position:absolute;top:50%;width:11px;height:11px;margin-top:-5.5px;background:url(art/pieces/screw.png) center/100%;filter:grayscale(1) brightness(2.6)}
.heading{display:flex;align-items:center;gap:10px;height:30px;padding:0 12px;text-transform:uppercase;letter-spacing:.09em;font-weight:500;font-size:var(--s);color:#e6dcc4;text-shadow:0 1px 1px #000}
.heading i{font-style:normal;font-size:18px;width:12px;color:#c9b98f}
.picture{background-size:cover;background-position:center;background-color:#0a0d10}
`
// each board shows another part of the same plank, never its end
const spot=p=>{const x=Math.abs((p.x||p.r||0)*1.3+(p.y||0)*.7),y=Math.abs((p.y||p.b||0)*1.1+(p.x||0)*.4);return`--wx:${-(x%Math.max(1,1600-(p.w||900)))}px;--wy:${-(y%Math.max(1,900-(p.h||500)))}px;`}
/** screws: any of tl tr bl br, in one string */
export const Board=part(import.meta.url,'Board',({children,screws='',class:c,style='',...p})=>html`<div class=${cx('board wood edge',c)} style=${place(p)+spot(p)+style} onClick=${p.onClick}>${children}
  ${screws.split(' ').filter(Boolean).map(s=>html`<i class="screw" style=${`${s[0]=='t'?'top':'bottom'}:5px;${s[1]=='l'?'left':'right'}:5px`}/>`)}</div>`)
export const Well=part(import.meta.url,'Well',({kind='leather',children,class:c,style='',tip,onClick,plain,...p})=>html`<div class=${cx('well inlay',kind,!plain&&kind.startsWith('leather')&&p.w>=170&&p.h>=76&&'seam',c)} style=${place(p)+(onClick?'cursor:pointer;':'')+style} onClick=${onClick} ...${hover(tip)}>${children}</div>`)
export const Note=part(import.meta.url,'Note',({children,class:c,style='',...p})=>html`<div class=${cx('note key',c)} style=${place(p)+style}>${children}</div>`)
export const Nameplate=part(import.meta.url,'Nameplate',({children,class:c,style='',...p})=>html`<div class=${cx('nameplate',c)} style=${place(p)+style}><i class="nail" style="left:-18px"/><i class="nail" style="right:-18px"/>${children}</div>`)
export const Heading=part(import.meta.url,'Heading',({children,open,onClick,style='',...p})=>html`<div class="heading strip" style=${place(p)+(onClick?'cursor:pointer;':'')+style} onClick=${onClick}>${open!=null&&html`<i>${open?'−':'+'}</i>`}${children}</div>`)
export const Picture=part(import.meta.url,'Picture',({src,at='center',size='cover',children,class:c,style='',...p})=>html`<div class=${cx('picture',c)} style=${place(p)+`background-image:${art(src)};background-position:${at};background-size:${size};`+style}>${children}</div>`)
