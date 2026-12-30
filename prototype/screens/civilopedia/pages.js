// The pages with many entries: the contents with the twelve chapters, and the index of one chapter. And the corners that turn a page.
import {html,css,part,useState,useEffect} from '../../ui/base.js'
import {CHAPTERS,plain} from './book.js'
import {Sign,asReliefs} from './picture.js'
css`
.corner{position:absolute;bottom:42px;display:flex;align-items:center;gap:9px;font-size:16.5px;font-weight:500;color:#5a482c;cursor:pointer;height:30px}.corner:hover{color:#1d4468}.corner i{font-style:normal;font-size:14.5px}
.chapter{position:absolute;width:200px;text-align:center;cursor:pointer}.chapter b{display:block;font-size:20px;font-weight:600;margin-top:9px}.chapter span{font-size:15.5px;color:#745f3d}
.entry{position:absolute;display:flex;align-items:center;gap:10px;height:56px;width:206px;cursor:pointer}.entry b{font-weight:500;font-size:16.5px;line-height:1.08}
.chapter:hover b,.entry:hover b{color:#1d4468;text-decoration:underline;text-underline-offset:3px}
.group{position:absolute;width:206px;height:56px;display:flex;align-items:flex-end;padding-bottom:9px;font-size:15.5px;letter-spacing:.1em;text-transform:uppercase;font-weight:600;color:#745f3d}
.group:after{content:"";position:absolute;left:0;right:0;bottom:4px;height:1.5px;background:#7a643f66}
`
/** Where the left and the right page begin */
const PAGE=[76,846]

/** The lower corners: words of the page before and the page after */
export const Corners=part(import.meta.url,'Corners',({before,after,onBefore,onAfter})=>html`<div>
  ${before&&html`<div class="corner" style="left:76px" onClick=${onBefore}><i>◀</i>${before}</div>`}
  ${after&&html`<div class="corner" style="right:76px" onClick=${onAfter}>${after}<i>▶</i></div>`}</div>`)
/** Turning pages: which one is open, the wheel, and the corners. It starts anew when what changes */
export const useTurning=(pages,what)=>{
  const[p,set]=useState(0),at=Math.min(p,pages-1),turn=by=>set(Math.max(0,Math.min(pages-1,at+by)));useEffect(()=>set(0),[what])
  return{at,wheel:{onWheel:w=>turn(Math.sign(w.deltaY))},
    corners:html`<${Corners} before=${at>0&&'Page '+at} after=${at<pages-1&&'Page '+(at+2)} onBefore=${()=>turn(-1)} onAfter=${()=>turn(1)}/>`}}

export const Contents=part(import.meta.url,'Contents',({openChapter})=>html`<div>${CHAPTERS.map((c,i)=>{
  const page=i<6?0:1,k=i%6,[kind,name]=c.sign
  return html`<div class="chapter" style=${`left:${PAGE[page]+k%3*218}px;top:${k<3?100:396}px`} onClick=${()=>openChapter(c.kind)}>
    <div class="mid">${typeof c.sign=='string'?html`<${Sign} file=${c.sign} size=164/>`:html`<${Sign} kind=${kind} name=${name} size=164/>`}</div><b>${c.title}</b><span>${c.list.length}</span></div>`})}</div>`)

const ROWS=11,COLUMNS=6,STEP=57.5
/** Many entries over both pages, in groups, with as many pages as they need. groups = [[title, entries], …] */
export const Index=part(import.meta.url,'Index',({groups,open})=>{
  // every place in the columns: an entry, the title of a group, or null for an empty one. A title is never the last in its column
  const places=[];groups.forEach(([title,list])=>{while(places.length%ROWS>ROWS-2)places.push(null);places.push({title},...list)})
  const per=ROWS*COLUMNS,{at,wheel,corners}=useTurning(Math.ceil(places.length/per),groups.map(g=>g[0]).join()),relief=asReliefs(groups.flatMap(g=>g[1]))
  return html`<div class="abs" style="inset:0" ...${wheel}>${places.slice(at*per,(at+1)*per).map((s,i)=>{
    const column=Math.floor(i/ROWS),where=`left:${PAGE[column<3?0:1]+column%3*217}px;top:${46+i%ROWS*STEP}px`
    if(!s)return null
    if(s.title)return html`<div class="group" style=${where}>${s.title}</div>`
    return html`<div class="entry" style=${where} onClick=${()=>open(s.kind,s.name)}><${Sign} kind=${s.kind} name=${s.name} size=46 relief=${relief}/><b>${plain(s.name)}</b></div>`})}${corners}</div>`})
