// What every other file uses. The library is Preact with htm: it works like React, but the browser reads the files as they are. No build step.
import {html as h,render,useState,useEffect,useRef,useMemo} from '../vendor/preact-htm.js'
export {h as html,render,useState,useEffect,useRef,useMemo}

/** The look of a part, written in the same file as the part */
export const css=(s,...v)=>{const e=document.createElement('style');e.textContent=String.raw(s,...v);document.head.append(e)}

/** Every part says which file it comes from, so that the edit mode (key E) can tell you */
const NUMBERS=['x','y','r','b','w','h','z','size','min','max','part','zoom','value','health'] // <Board x=4> gives the word "4": these become numbers
export const part=(url,name,draw)=>{const file=new URL(url).pathname.slice(1),C=p=>{for(const k of NUMBERS)if(typeof p[k]=='string'&&p[k]!==''&&!isNaN(p[k]))p[k]=+p[k];const v=draw(p);if(!v||typeof v!='object'||Array.isArray(v))return v;const as=p.__as||[name,file]
  if(typeof v.type=='string'){v.props['data-part']=as[0];v.props['data-file']=as[1];if(p.__as)v.props['data-made']=name}else if(v.type&&v.type.isPart)v.props.__as=as
  return v};C.displayName=name;C.isPart=true;return C}

/** Where a part sits: <Board x=4 y=87 w=342 h=212>. Points on a screen of 1600 x 900. r and b count from the right and from the bottom */
export const place=({x,y,r,b,w,h,z})=>{let s='';if(x!=null)s+=`left:${+x}px;`;if(r!=null)s+=`right:${+r}px;`;if(y!=null)s+=`top:${+y}px;`;if(b!=null)s+=`bottom:${+b}px;`;if(s)s='position:absolute;'+s;else s='position:relative;';if(w!=null)s+=`width:${+w}px;`;if(h!=null)s+=`height:${+h}px;`;if(z!=null)s+=`z-index:${+z};`;return s}
export const cx=(...a)=>a.filter(Boolean).join(' ')
export const art=n=>`url("art/${n}")`

/** Opens a screen: go('city/buy') */
export const go=to=>{location.hash=to}
/** Where the player came from. The main menu starts anew, waiting screens leave no trace */
const trail=[],idOf=a=>a.split('/')[0],here=()=>decodeURIComponent(location.hash.slice(1))||'map'
const step=()=>{const a=here(),id=idOf(a);if(id=='loading')return;if(id=='title'||id=='turn'&&a!='turn/wait')trail.length=0;const at=trail.findIndex(b=>idOf(b)==id);if(at>=0)trail.length=at;trail.push(a)}
addEventListener('hashchange',step);step()
/** Closes a screen: back to where the player came from. home: where to go when it was opened directly */
export const back=(home='map')=>go(trail.length>1?trail[trail.length-2]:home)
/** +3 or −3, with a real minus */
export const signed=n=>(n<0?'−':'+')+Math.abs(n)
/** Does something when Escape is pressed, before anything under it hears of it. on = false: not now */
export const useEscape=(on,f)=>useEffect(()=>{if(!on)return;const k=e=>{if(e.key=='Escape'&&!e.target.isContentEditable){e.stopImmediatePropagation();f()}};addEventListener('keydown',k,true);return()=>removeEventListener('keydown',k,true)},[on,f])
