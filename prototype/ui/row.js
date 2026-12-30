// A line in a list: a round picture, a name, a second line, and something at the right.
//   picture = a file in art/, or thing = [kind,name] as for Thing
//   off: can't be chosen now (grey). on: chosen (blue behind it). last: no brass line under it
import {html,css,part,place,cx} from './base.js'
import {hover} from './hover.js'
import {Round} from './ring.js'
import {Thing} from './thing.js'
css`
.item{display:flex;align-items:center;gap:8px;height:50px;padding:0 10px 0 3px;cursor:pointer}.item:before{content:"";position:absolute;inset:0 0 1px;background:linear-gradient(90deg,#2a689ccc,#1b476e99 60%,#1b476e22);opacity:0;transition:opacity .12s}.item:not(.no):hover:before{opacity:.75}.item.on:before{opacity:1}
.item>*{position:relative}.item .words{flex:1;min-width:0;line-height:1.16}.item .words .name{white-space:nowrap}.item .words .second{font-size:var(--s);color:#a9b3ba;white-space:nowrap}
.item .line{position:absolute;left:52px;right:0;bottom:0;height:1px;background:linear-gradient(90deg,#8f8163aa,#8f816300)}.item.no{cursor:default}.item.no .name,.item.no .second{color:var(--off)}
`
export const Row=part(import.meta.url,'Row',({picture,thing,name,second,right,off,on,last,card,side='left',onClick,size=50,style='',children,...p})=>html`<div class=${cx('item',off&&'no',on&&'on')} style=${place(p)+(p.h?'':`height:${size}px;`)+style} onClick=${onClick} ...${hover(card,side)}>
  ${thing?html`<${Thing} kind=${thing[0]} name=${thing[1]} size=${size-4} off=${off}/>`:picture&&html`<${Round} picture=${picture} size=${size} off=${off}/>`}<div class="words"><div class="name">${name}</div>${second!=null&&html`<div class="second">${second}</div>`}</div>${right}${children}${!last&&html`<i class="line"/>`}</div>`)
