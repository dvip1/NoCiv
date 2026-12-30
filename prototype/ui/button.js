// Things to press that aren't round.
//   Button  tone = blue (normal) | red (can't be undone, war) | dark (second choice) | green | violet. icon = a Good. why = the reason it can't be pressed: it is dark then and says so
//   Close   the red X, always at the top right of what it closes
//   Keys    a row of keys, one of them pushed in and pale: tabs and choices. options = [[id,'Words'],…]
import {html,css,part,place,cx} from './base.js'
import {hover} from './hover.js'
import {Good} from './disc.js'
css`
.btn{display:inline-flex!important;align-items:center;justify-content:center;gap:9px;min-height:34px;padding:0 12px;font-size:17px;font-weight:500;white-space:nowrap;text-shadow:0 1px 1px #000;transition:filter .12s}
.btn:hover{filter:brightness(1.22)}.btn:active{filter:brightness(.85)}.btn.big{min-height:46px;font-size:20px;padding:0 24px}.btn.no{color:var(--off);cursor:default;filter:none}
.close{width:28px;height:28px;border-radius:50%;background:radial-gradient(circle at 50% 110%,#a33c32,#6b1b18 60%,#40100f);box-shadow:0 0 0 1.5px #a08d63,0 0 0 2.5px #000,inset 0 2px 3px #0009;cursor:pointer;z-index:3}.close:hover{filter:brightness(1.3)}
.close:before,.close:after{content:"";position:absolute;left:7px;top:13px;width:14px;height:2.4px;border-radius:1px;background:#f1e4da;transform:rotate(45deg);box-shadow:0 1px 1px #0008}.close:after{transform:rotate(-45deg);box-shadow:none}
.keys{display:flex}.keys>button{display:flex!important;align-items:center;justify-content:center;gap:8px;min-height:36px;padding:0 13px;margin-right:-3px;font-weight:500;color:#c3cbd0;text-shadow:0 1px 1px #000;white-space:nowrap}
.keys>button:hover{color:#fff}.keys>button.pale{color:var(--on-bone);text-shadow:none;font-weight:600}.keys>button.no{color:var(--off)}
.keys.fill>button{flex:1}
`
export const Button=part(import.meta.url,'Button',({tone='blue',icon,big,why,tip,children,onClick,class:c,style='',...p})=>html`<button class=${cx('btn key',!why&&tone!='dark'&&tone,big&&'big',why&&'no',c)} style=${place(p)+style} onClick=${why?null:onClick} ...${hover(why||tip)}>${icon&&html`<${Good} of=${icon} size=${big?26:22} style=${why?'opacity:.45':''}/>`}${children}</button>`)
export const Close=part(import.meta.url,'Close',({onClick,...p})=>html`<div class="close" style=${place({x:null,...p})} onClick=${onClick} ...${hover('Close')}/>`)
export const Keys=part(import.meta.url,'Keys',({options,value,onChange,fill,style='',...p})=>html`<div class=${cx('keys',fill&&'fill')} style=${place(p)+style}>${options.map(([id,words,o={}])=>html`<button class=${cx('key',id===value&&'pale',o.why&&'no')} onClick=${()=>!o.why&&onChange&&onChange(id)} ...${hover(o.why||o.tip)}>${o.icon&&html`<${Good} of=${o.icon} size=20/>`}${words}</button>`)}</div>`)
