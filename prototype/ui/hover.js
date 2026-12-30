// What appears when you point at something: a short name, or a card with more.
//   <${Disc} tip="Research"/>            any part takes tip=
//   <div ...${hover(() => html`...`)}>   anything else, also with a card
import {html,css,part,useState,useEffect,useRef} from './base.js'
css`
.tip{position:absolute;z-index:90;pointer-events:none;padding:3px 9px 4px;white-space:nowrap;font-size:var(--m);filter:var(--lift)}
.card{position:absolute;z-index:90;pointer-events:none;width:280px;padding:10px 12px 12px;filter:var(--lift)}
.card .fact{display:flex;align-items:center;gap:8px;height:26px}.card .fact b{margin-left:auto;font-weight:500}.card p{margin:8px 0 0;line-height:1.3}.card .wire{margin:7px 0 8px}
`
let show=()=>{}
/** side: where the card goes, 'left' | 'right' | 'below'. Without it: below, or above in the lower part of the screen */
export const hover=(what,side)=>what?{onMouseEnter:e=>show({what,side,at:e.currentTarget}),onMouseLeave:()=>show(null)}:{}
export const Hover=()=>{const[t,set]=useState(null),box=useRef();show=set
  useEffect(()=>{const e=box.current;if(!t||!e)return;const s=document.getElementById('stage').getBoundingClientRect(),k=s.width/1600,a=t.at.getBoundingClientRect(),l=(a.left-s.left)/k,o=(a.top-s.top)/k,w=a.width/k,h=a.height/k,W=e.offsetWidth,H=e.offsetHeight
    let side=t.side;if(side=='left'&&l-W-10<6)side='right';if(side=='right'&&l+w+10+W>1594)side='left'
    let x=l+w/2-W/2,y=o+h+(o<90?3:9);if(side=='left'){x=l-W-10;y=o-8}else if(side=='right'){x=l+w+10;y=o-8}else if(o>560)y=o-H-9
    e.style.left=Math.max(6,Math.min(1594-W,x))+'px';e.style.top=Math.max(6,Math.min(894-H,y))+'px'},[t])
  useEffect(()=>{const f=()=>set(null);addEventListener('hashchange',f);const t=setInterval(()=>set(t=>t&&!t.at.isConnected?null:t),150);return()=>{removeEventListener('hashchange',f);clearInterval(t)}},[])   // gone when the thing under it is gone
  if(!t)return null;const c=typeof t.what=='function'?t.what():t.what;return typeof c=='string'?html`<div ref=${box} class="tip key" data-part="Tip" data-file="ui/hover.js">${c}</div>`:html`<div ref=${box} class="card key" data-part="Card" data-file="ui/hover.js">${c}</div>`}
