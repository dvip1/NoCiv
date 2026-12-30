// Round pictures.
//   Round  a picture in a brass rim: picture = a file in art/
//   Ring   the same with a channel round it that fills: part = 0 … 1, tone = blue | violet | green | amber | gold | red | pale
import {html,css,part,place,cx,art} from './base.js'
import {hover} from './hover.js'
css`
.round,.ring{flex:none}.round>i,.ring>i{position:absolute;border-radius:50%}
.round .in{inset:6%;box-shadow:inset 0 2px 5px #000b}.round .rim{inset:0;background:url(art/pieces/rim.png) center/104.5% 104.5%}
.ring .in{inset:13.5%;box-shadow:inset 0 2px 5px #000b}.ring .rim{inset:0;background:url(art/pieces/ring.png) center/104% 104%;filter:drop-shadow(0 2px 4px #0009)}
`
const TONE={blue:['#3f9fd6','#8fd3fa'],violet:['#9660cf','#d3adff'],green:['#5fae3c','#a9dc7c'],amber:['#cf8527','#f0bb62'],gold:['#d9a93a','#ffe08a'],red:['#b8402f','#ef8a72'],pale:['#b9b3a3','#f4f0e4']}
const spot=({x,y,size,...p})=>place({...p,x:x!=null?x-size/2:null,y:y!=null?y-size/2:null,w:size,h:size})
export const Round=part(import.meta.url,'Round',({picture,size=50,at='center',zoom=100,off,tip,style='',onClick,...p})=>html`<div class="round" style=${spot({...p,size})+(onClick?'cursor:pointer;':'')+style} onClick=${onClick} ...${hover(tip)}>
  <i class="in" style=${`background:${art(picture)} ${at}/${zoom}% no-repeat #191713;filter:${off?'grayscale(1) brightness(.5)':'brightness(1.18) contrast(1.05)'}`}/><i class="rim" style=${off?'filter:brightness(.55)':''}/></div>`)
export const Ring=part(import.meta.url,'Ring',({picture,size=82,part:full=1,tone='blue',at='center',zoom=100,back,children,tip,style='',onClick,...p})=>{const[a,b]=TONE[tone],k=size/104,i=39.3*k,o=46.6*k;return html`<div class="ring" style=${spot({...p,size})+(onClick?'cursor:pointer;':'')+style} onClick=${onClick} ...${hover(tip)}>
  <i class="in" style=${`background:${back||''} ${picture?art(picture):''} ${picture?`${at}/${zoom}%`:''}`}/>${children}<i class="rim"/>
  <i style=${`inset:${size/2-o}px;background:radial-gradient(circle,#0000 ${i}px,#0006 ${i+1}px,#fff3 ${(i+o)/2}px,#0006 ${o}px),conic-gradient(${b},${a} ${full*100}%,#0000 0);-webkit-mask:radial-gradient(circle,#0000 ${i}px,#000 ${i+.8}px);mask:radial-gradient(circle,#0000 ${i}px,#000 ${i+.8}px)`}/></div>`})
