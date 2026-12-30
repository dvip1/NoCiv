// The edit mode. Press E: point at anything and see its name and its file. Click it to move it, change its words, hide it or leave a note.
// Everything is kept in data/edits.json (by server.py), and shown to everybody, until somebody writes it into the file named there:
//   "map/Tracker": {"file":"hud/tracker.js","move":[4,-2],"size":[10,0],"words":[["Next policy","Policy"]],"hide":true,"note":"too wide"}
// The key is the screen and the parts from outside to inside; ":2" is the second one with this name.
import {html,css,useState,useEffect,useRef} from './base.js'
import {screens} from '../screens/index.js'
css`
.editbox{position:absolute;z-index:98;pointer-events:none;border:2px solid #ffd98a;box-shadow:0 0 0 1px #000,inset 0 0 0 1px #000}.editbox.over{border:1.5px dashed #ffd98acc;box-shadow:none}.editbox.edited{border:1.5px solid #7fd0ff}
.editpin{position:absolute;z-index:98;pointer-events:none;width:24px;height:24px;margin:-12px;border-radius:50% 50% 50% 3px;background:#ffd35a;color:#2b2010;font-weight:700;font-size:14.5px;box-shadow:0 0 0 1.5px #000,0 2px 5px #000}
.editbar{position:absolute;z-index:99;left:50%;transform:translateX(-50%);min-width:640px;max-width:1100px;padding:7px 14px 9px;font-size:16px;filter:var(--lift);line-height:1.5}.editbar code{font-size:15px;color:#bfe3f8;user-select:text;cursor:pointer}.editbar .crumb{cursor:pointer;color:#cfd6da}.editbar .crumb.on{color:#ffd98a;font-weight:600}
.editbar .do{display:inline-block;margin-right:16px;cursor:pointer;color:#e6d3ad}.editbar .do:hover{color:#fff}.editbar .noteline{min-height:24px;outline:none;user-select:text;border-bottom:1px solid #8f8163;margin:2px 0 6px;padding:2px 4px;cursor:text}.editbar .noteline:empty:before{content:"Note for whoever changes this";color:#8d959b}
[contenteditable="plaintext-only"]{outline:2px solid #ffd98a;user-select:text!important;cursor:text}
`
const stage=()=>document.getElementById('stage'),screen=()=>(location.hash.slice(1)||'map').split('/')[0]
const up=e=>e&&e.parentElement&&e.parentElement.closest('[data-part]')
const inEdit=e=>e.closest&&e.closest('.editbar,.editbox,.editpin')
/** The file in which it was placed: not the part itself (ui/…), but the panel or screen that uses it */
const placed=e=>{for(let x=e;x;x=up(x))if(!x.dataset.file.startsWith('ui/'))return x.dataset.file;return(screens.find(s=>s.id==screen())||{file:e.dataset.file}).file}
/** Who an element is: from the outermost part to itself */
const keyOf=e=>{const p=[];for(let x=e;x;x=up(x)){const o=up(x),same=[...(o||stage()).querySelectorAll(`[data-part="${x.dataset.part}"]`)].filter(y=>up(y)==o);p.unshift(x.dataset.part+(same.indexOf(x)?':'+(same.indexOf(x)+1):''))}return screen()+'/'+p.join('/')}
const find=key=>{const[s,...p]=key.split('/');if(s!=screen())return null;let e=null;for(const q of p){const[n,i=1]=q.split(':'),same=[...(e||stage()).querySelectorAll(`[data-part="${n}"]`)].filter(y=>up(y)==e);e=same[i-1];if(!e)return null}return e}
const words=e=>{const out=[],w=document.createTreeWalker(e,NodeFilter.SHOW_TEXT);while(w.nextNode())if(w.currentNode.data.trim()&&w.currentNode.parentElement.closest('[data-part]')==e)out.push(w.currentNode);return out}
let edits={},watch
const apply=()=>{watch&&watch.disconnect();document.querySelectorAll('[data-edited]').forEach(e=>{e.style.translate='';e.style.visibility='';e.removeAttribute('data-edited')})
  for(const[k,v]of Object.entries(edits)){const e=find(k);if(!e)continue;e.dataset.edited=1;if(v.move)e.style.translate=v.move.map(n=>n+'px').join(' ');if(v.size){if(!e.dataset.w){e.dataset.w=e.offsetWidth;e.dataset.h=e.offsetHeight}e.style.width=+e.dataset.w+v.size[0]+'px';e.style.height=+e.dataset.h+v.size[1]+'px'}if(v.hide)e.style.visibility='hidden';for(const[a,b]of v.words||[])for(const t of words(e))if(t.data==a)t.data=b}
  watch&&watch.observe(stage(),{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['style','class']})}
let later;const save=()=>{clearTimeout(later);later=setTimeout(()=>fetch('edits',{method:'POST',body:JSON.stringify(edits)}),300)}
const clean=()=>{for(const k in edits){const v=edits[k];if(v.move&&!v.move[0]&&!v.move[1])delete v.move;if(v.size&&!v.size[0]&&!v.size[1])delete v.size;if(!v.note)delete v.note;if(!v.hide)delete v.hide;if(!Object.keys(v).some(x=>x!='file'))delete edits[k]}}
const start=fetch('edits').then(r=>r.json()).then(d=>{edits=d;watch=new MutationObserver(()=>{watch.disconnect();requestAnimationFrame(apply)});apply()}).catch(()=>{})
/** A part that only holds others together has no size of its own: then it is as large as all of them */
const sizeOf=e=>{const b=e.getBoundingClientRect();if(b.width>1&&b.height>1)return b;const r=[...e.querySelectorAll('*')].map(x=>x.getBoundingClientRect()).filter(x=>x.width>1&&x.height>1);if(!r.length)return b;const l=Math.min(...r.map(x=>x.left)),t=Math.min(...r.map(x=>x.top));return{left:l,top:t,width:Math.max(...r.map(x=>x.right))-l,height:Math.max(...r.map(x=>x.bottom))-t}}
const boxOf=e=>{const s=stage().getBoundingClientRect(),k=s.width/1600,b=sizeOf(e);return{x:(b.left-s.left)/k,y:(b.top-s.top)/k,w:b.width/k,h:b.height/k}}
const css4=b=>`left:${b.x-2}px;top:${b.y-2}px;width:${b.w+4}px;height:${b.h+4}px`
export const Edit=()=>{const[on,setOn]=useState(false),[over,setOver]=useState(null),[pick,setPick]=useState(null),[,redraw]=useState(0),past=useRef([]),again=()=>{apply();redraw(n=>n+1)}
  const change=(e,f)=>{const k=keyOf(e);past.current.push(JSON.stringify(edits));const v=edits[k]=edits[k]||{file:placed(e)};f(v);clean();save();again()}
  useEffect(()=>{start.then(()=>redraw(n=>n+1))
    const key=v=>{if(v.target.isContentEditable){if(v.key=='Escape'||v.key=='Enter'){v.target.blur();v.preventDefault()}v.stopImmediatePropagation();return}
      if(v.key=='e'||v.key=='E'){if(!v.ctrlKey&&!v.metaKey){setOn(o=>!o);setPick(null);setOver(null)}return}
      if(!document.body.classList.contains('editing'))return;const p=document.querySelector('[data-picked]')
      if(v.key=='Escape'){v.stopImmediatePropagation();setPick(null);return}if(v.key=='z'&&(v.ctrlKey||v.metaKey)){if(past.current.length){edits=JSON.parse(past.current.pop());save();again()}return}
      const d={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]}[v.key];if(d&&p){v.preventDefault();v.stopImmediatePropagation();const m=v.shiftKey?10:1;change(p,e=>{const what=v.altKey?'size':'move',o=e[what]||[0,0];e[what]=[o[0]+d[0]*m,o[1]+d[1]*m]})}}
    addEventListener('keydown',key,true);return()=>removeEventListener('keydown',key,true)},[])
  useEffect(()=>{document.body.classList.toggle('editing',on);if(!on)return;const s=stage(),part=v=>inEdit(v.target)?null:v.target.closest('[data-part]');let drag=null
    const move=v=>{if(drag){const k=s.getBoundingClientRect().width/1600,m=[Math.round((v.clientX-drag.x)/k),Math.round((v.clientY-drag.y)/k)];if(drag.on||Math.abs(m[0])+Math.abs(m[1])>3){drag.on=true;drag.e.style.translate=`${drag.o[0]+m[0]}px ${drag.o[1]+m[1]}px`;drag.m=m;redraw(n=>n+1)}return}setOver(part(v))}
    const down=v=>{if(inEdit(v.target)||v.target.isContentEditable)return;v.stopPropagation();const e=part(v);if(!e)return;const p=document.querySelector('[data-picked]'),t=p&&p.contains(e)?p:e;drag={e:t,x:v.clientX,y:v.clientY,o:(edits[keyOf(t)]||{}).move||[0,0],inner:e};v.preventDefault()}
    const release=v=>{if(!drag)return;const d=drag;drag=null;if(d.on)change(d.e,e=>{e.move=[d.o[0]+d.m[0],d.o[1]+d.m[1]]});else setPick(p=>p==d.inner?up(p)||p:d.inner)}
    const stop=v=>{if(!inEdit(v.target)&&!v.target.isContentEditable){v.stopPropagation();v.preventDefault()}}
    const twice=v=>{if(inEdit(v.target))return;v.stopPropagation();const p=part(v),t=words(p).map(n=>n.parentElement).find(n=>n==v.target||v.target.contains(n));if(!t)return;const n=words(p).find(n=>n.parentElement==t),was=n.data,old=((edits[keyOf(p)]||{}).words||[]).find(w=>w[1]==was);t.contentEditable='plaintext-only';t.focus();t.onblur=()=>{const now=t.textContent;t.contentEditable='inherit';t.onblur=null;n.data=was;if(now!=was)change(p,e=>{const from=old?old[0]:was;e.words=(e.words||[]).filter(w=>w[0]!=from);if(now!=from)e.words.push([from,now])})}}
    s.addEventListener('mousemove',move,true);s.addEventListener('mousedown',down,true);addEventListener('mouseup',release,true);s.addEventListener('click',stop,true);s.addEventListener('dblclick',twice,true)
    return()=>{s.removeEventListener('mousemove',move,true);s.removeEventListener('mousedown',down,true);removeEventListener('mouseup',release,true);s.removeEventListener('click',stop,true);s.removeEventListener('dblclick',twice,true)}},[on])
  useEffect(()=>{document.querySelectorAll('[data-picked]').forEach(e=>e.removeAttribute('data-picked'));if(pick)pick.dataset.picked=1},[pick])
  useEffect(()=>{const f=()=>{setPick(null);setOver(null);setTimeout(again,400)};addEventListener('hashchange',f);return()=>removeEventListener('hashchange',f)},[])
  if(!on)return null
  const all=Object.entries(edits),here=all.map(([k,v])=>[find(k),v]).filter(x=>x[0]),p=pick&&pick.isConnected?pick:null,v=p&&edits[keyOf(p)],b=p&&boxOf(p),crumbs=[];for(let x=p;x;x=up(x))crumbs.unshift(x)
  return html`${here.filter(([e])=>e!=p).map(([e])=>html`<div class="editbox edited" style=${css4(boxOf(e))}/>`)}${over&&over!=p&&over.isConnected&&html`<div class="editbox over" style=${css4(boxOf(over))}/>`}${p&&html`<div class="editbox" style=${css4(b)}/>`}
  ${here.filter(x=>x[1].note).map(([e,v],i)=>{const q=boxOf(e);return html`<div class="editpin mid" style=${`left:${Math.min(1580,q.x+q.w)}px;top:${Math.max(16,q.y)}px`}>${i+1}</div>`})}
  <div class="editbar key" style=${b&&b.y>560?'top:44px':'bottom:14px'}>${p?html`<div>${crumbs.map((c,i)=>html`${i?' › ':''}<span class=${'crumb'+(c==p?' on':'')} onClick=${()=>setPick(c)}>${c.dataset.part}</span>`)} <span class="quiet" style="margin-left:14px">stands in</span> <code title="Click to copy" onClick=${()=>navigator.clipboard&&navigator.clipboard.writeText(placed(p))}>${placed(p)}</code>${placed(p)!=p.dataset.file&&html`<span class="quiet">, all look like</span> <code onClick=${()=>navigator.clipboard&&navigator.clipboard.writeText(p.dataset.file)}>${p.dataset.file}</code>`} <span class="quiet" style="margin-left:14px">${Math.round(b.x)}, ${Math.round(b.y)} · ${Math.round(b.w)} × ${Math.round(b.h)}${v&&v.move?` · moved ${v.move.join(', ')}`:''}${v&&v.size?` · larger by ${v.size.join(', ')}`:''}</span></div>
    <div class="noteline" key=${keyOf(p)} contenteditable="plaintext-only" onBlur=${e=>{const t=e.target.textContent.trim();if(t!=((v&&v.note)||''))change(p,x=>{x.note=t})}}>${(v&&v.note)||''}</div>
    <span class="do" onClick=${()=>change(p,x=>{x.hide=!x.hide})}>${v&&v.hide?'Show':'Hide'}</span>${v&&html`<span class="do" onClick=${()=>{change(p,x=>{for(const k in x)if(k!='file')delete x[k]});location.reload()}}>As it was</span>`}<span class="quiet">Pull or arrow keys: move. Shift: 10 points. Alt: size. Double click: words. Ctrl Z: back</span>`
   :html`<b style="font-weight:600;color:#ffd98a">Edit</b> <span style="margin-left:10px">Point at something and click it. Click again for what is round it.</span> <span class="quiet" style="margin-left:12px">${all.length?`${all.length} changed, ${all.filter(x=>x[1].note).length} with a note, in data/edits.json. `:''}E closes this</span>`}</div>`}
