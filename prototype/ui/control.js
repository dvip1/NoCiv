// Setting something, and moving through long lists.
//   Lever   a bat lever: down and dark is off, up and pale is on. 46 x 70 points, h= for another height
//   Slider  a brass knob on a rail: value, min, max. steps = names to stop at
//   Bar     how far something is: part = 0 … 1, tone = blue | green | amber | violet | red
//   Scroll  a list with a brass rail at its right
//   Across  something wide with the rail at its lower edge: turn the wheel or pull the rail. at = where it starts, in points
import {html,css,part,place,cx,useRef,useState,useEffect} from './base.js'
css`
.lever{width:46px;height:70px;background:center/contain no-repeat;cursor:pointer;flex:none;filter:drop-shadow(0 3px 4px #000a)}.lever:hover{filter:brightness(1.15) drop-shadow(0 3px 4px #000a)}
.slider{height:28px;cursor:pointer}.slider .rail{position:absolute;left:0;right:0;top:9px;height:10px}.slider .fill{position:absolute;left:3px;top:11.4px;height:5.4px;border-radius:3px;background:linear-gradient(#5aa5dc,#2d6da4);box-shadow:inset 0 1px 0 #fff4}.slider .knob{position:absolute;top:0;width:28px;height:28px;margin-left:-14px;background:url(art/pieces/knob.png) center/100%;filter:drop-shadow(0 3px 3px #000a)}
.slider .stop{position:absolute;top:21px;width:1.5px;height:7px;background:#8f8163}
.bar{height:10px}.bar i{position:absolute;left:0;top:-1px;bottom:-1px;border-radius:3px;box-shadow:inset 0 1px 0 #fff5}
.scrollbox{overflow:hidden}.scrollbox>.in{position:absolute;inset:0 16px 0 0;overflow-y:scroll;scrollbar-width:none}.scrollbox .scroll{position:absolute;right:1px;top:3px;bottom:3px;width:9px}.scrollbox .slide{position:absolute;right:1px;width:9px;background:url(art/pieces/slide.png) center/144% 105%;border-radius:4px;cursor:grab}
`
const TONE={blue:'#5aa5dc,#2d6da4',green:'#93cf5d,#4f8c2c',amber:'#f0b45a,#b3701c',violet:'#b283e6,#6a3aa6',red:'#e0705a,#96301f',gold:'#f5d67c,#b98d2a'}
export const Lever=part(import.meta.url,'Lever',({on,onChange,style='',...p})=>html`<div class="lever" style=${place(p)+`background-image:url(art/outside/toggle-${on?'on':'off'}.webp);`+style} onClick=${()=>onChange&&onChange(!on)}/>`)
export const Slider=part(import.meta.url,'Slider',({value,min=0,max=100,steps,onChange,style='',...p})=>{const e=useRef();min=+min;max=+max;if(steps){min=0;max=steps.length-1}
  const set=m=>{const b=e.current.getBoundingClientRect(),t=Math.max(0,Math.min(1,(m.clientX-b.left)/b.width));onChange&&onChange(Math.round(min+t*(max-min)))},down=m=>{set(m);const u=()=>{removeEventListener('mousemove',set);removeEventListener('mouseup',u)};addEventListener('mousemove',set);addEventListener('mouseup',u)}
  const t=(value-min)/(max-min)*100;return html`<div ref=${e} class="slider" style=${place(p)+style} onMouseDown=${down}>${steps&&steps.map((_,i)=>html`<i class="stop" style=${`left:${i/(steps.length-1)*100}%`}/>`)}<div class="rail"/><div class="fill" style=${`width:calc(${t}% - 3px)`}/><div class="knob" style=${`left:${t}%`}/></div>`})
export const Bar=part(import.meta.url,'Bar',({part:t,tone='blue',style='',...p})=>html`<div class="bar rail" style=${place(p)+style}><i style=${`width:${t*100}%;background:linear-gradient(${TONE[tone]})`}/></div>`)
export const Scroll=part(import.meta.url,'Scroll',({children,style='',...p})=>{const e=useRef(),[s,set]=useState([0,1]);const look=()=>{const b=e.current;if(b)set([b.scrollTop/b.scrollHeight,b.clientHeight/b.scrollHeight])};useEffect(look,[children])
  const drag=d=>{const b=e.current,y=d.clientY,t=b.scrollTop,k=b.scrollHeight/b.getBoundingClientRect().height,m=v=>b.scrollTop=t+(v.clientY-y)*k,u=()=>{removeEventListener('mousemove',m);removeEventListener('mouseup',u)};addEventListener('mousemove',m);addEventListener('mouseup',u)}
  return html`<div class="scrollbox" style=${place(p)+style}><div class="in" ref=${e} onScroll=${look} style=${s[1]>.999?'right:0':''}>${children}</div>${s[1]<.999&&html`<div class="scroll"/><div class="slide" onMouseDown=${drag} style=${`top:calc(3px + (100% - 6px)*${s[0]});height:calc((100% - 6px)*${s[1]})`}/>`}</div>`})

css`.across{overflow:hidden}.across>.in{position:absolute;inset:0 0 18px;overflow-x:scroll;overflow-y:hidden;scrollbar-width:none}.across .rail{position:absolute;left:4px;right:4px;bottom:3px;height:10px}.across .slide{position:absolute;bottom:3px;height:10px;border-radius:4px;background:linear-gradient(#d8c59c,#8d774f 55%,#54462c);box-shadow:0 1px 3px #000c,inset 0 0 0 1px #0004;cursor:grab}.across .slide:before{content:"";position:absolute;left:50%;top:2px;bottom:2px;width:9px;margin-left:-5px;background:repeating-linear-gradient(90deg,#3a2f1c 0 1px,#0000 1px 4px)}`
export const Across=part(import.meta.url,'Across',({children,at=0,style='',...p})=>{const e=useRef(),[s,set]=useState([0,1]);const look=()=>{const b=e.current;if(b)set([b.scrollLeft/b.scrollWidth,b.clientWidth/b.scrollWidth])};useEffect(()=>{e.current.scrollLeft=at;look()},[at])
  const drag=d=>{const b=e.current,x=d.clientX,t=b.scrollLeft,k=b.scrollWidth/b.getBoundingClientRect().width,m=v=>b.scrollLeft=t+(v.clientX-x)*k,u=()=>{removeEventListener('mousemove',m);removeEventListener('mouseup',u)};addEventListener('mousemove',m);addEventListener('mouseup',u)}
  return html`<div class="across" style=${place(p)+style}><div class="in" ref=${e} onScroll=${look} onWheel=${v=>{e.current.scrollLeft+=v.deltaY+v.deltaX}}>${children}</div>${s[1]<.999&&html`<div class="rail"/><div class="slide" onMouseDown=${drag} style=${`left:calc(4px + (100% - 8px)*${s[0]});width:calc((100% - 8px)*${s[1]})`}/>`}</div>`})
