// The Civilopedia: an open book. A page for every thing in data/rules.json, its links open the next one; typing anywhere searches.
// states: '' a unit, 'tech' a technology, 'search' searching, and every page by its address: civilopedia/building/University
// In screens/civilopedia/: book.js what stands in it, entry.js the page of one thing, pages.js contents and index, search.js the results, picture.js the pictures
import {html,css,useState,useEffect} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {Button,Keys} from '../ui/button.js'
import {find,chapter,groupsOf,plain} from './civilopedia/book.js'
import {Entry} from './civilopedia/entry.js'
import {Contents,Index} from './civilopedia/pages.js'
import {Seek,Results} from './civilopedia/search.js'
css`
.book{position:absolute;left:0;right:0;top:16px;height:767px;background:url(art/outside/book.webp) center/1556px 767px;color:#2d2418;filter:drop-shadow(0 6px 10px #000a)}
.book .page{position:absolute;top:44px;width:636px;height:650px}.book .page.left{left:76px}.book .page.right{left:846px}
.book .kindline{font-size:15.5px;letter-spacing:.1em;text-transform:uppercase;font-weight:500;color:#745f3d}
.book h1{margin:2px 0 0;font-size:44px;line-height:1.08;font-weight:600;letter-spacing:.01em}
.book h2{margin:0 0 8px;font-size:15.5px;letter-spacing:.1em;text-transform:uppercase;font-weight:600;color:#745f3d;border-bottom:1.5px solid #7a643f66;padding-bottom:4px}
`
// Where the book is open: {contents} | {chapter:kind} | {kind,name} an entry | {title,list,of} a list of links, and the entry it belongs to
const OPEN={'':{kind:'unit',name:'Swordsman'},tech:{kind:'tech',name:'Iron Working'},search:{kind:'unit',name:'Swordsman'}}
const opened=state=>{const[kind,name]=state.split('/'),e=name&&find(kind,name);return OPEN[state]||(e?{kind:e.kind,name:e.name}:OPEN[''])}
const titleOf=p=>p.contents?'Contents':p.list?p.title:p.chapter?chapter(p.chapter).title:plain(p.name)

export default ({state})=>{
  const[trail,setTrail]=useState([opened(state)]),[words,setWords]=useState(null)     // words: what is searched, null = nothing
  useEffect(()=>{setTrail([opened(state)]);setWords(state=='search'?'horse':null)},[state])
  const here=trail[trail.length-1],last=trail[trail.length-2],searching=words!=null
  const turnTo=place=>{setWords(null);setTrail([...trail.slice(-30),place])}
  const back=()=>searching?setWords(null):last&&setTrail(trail.slice(0,-1))
  /** Opens an entry, or a list of links when there is no kind */
  const open=(kind,name)=>{if(!kind)return turnTo({...name,of:here});const e=find(kind,name);e&&turnTo({kind:e.kind,name:e.name})}

  // typing anywhere searches, Backspace takes a letter or goes back, Escape ends the search first
  useEffect(()=>{
    const f=e=>{
      if(e.ctrlKey||e.metaKey||e.altKey||e.target.isContentEditable)return
      if(e.key=='Escape'&&searching)setWords(null)
      else if(e.key=='Backspace')words?setWords(words.slice(0,-1)||null):back()
      else if(e.key.length==1&&(searching||e.key!=' '))setWords(((words||'')+e.key).slice(0,22))
      else return
      e.stopImmediatePropagation()}
    addEventListener('keydown',f,true);return()=>removeEventListener('keydown',f,true)})

  const entry=here.kind&&find(here.kind,here.name),c=chapter(here.chapter||(here.of||here).kind)
  const keys=html`<${Keys} options=${[['contents','Contents'],c&&['chapter',c.title]].filter(Boolean)} value=${searching?null:here.contents?'contents':here.chapter?'chapter':null}
      onChange=${id=>turnTo(id=='contents'?{contents:true}:{chapter:c.kind})}/>
    ${(last||searching)&&html`<${Button} tone="dark" onClick=${back}>◀ ${titleOf(searching?here:last)}<//>`}`
  return html`<${Screen} title="Civilopedia" desk="wood" full keys=${keys} side=${html`<${Seek} words=${words} onClick=${()=>setWords(words||'')}/>`}><div class="book">
    ${searching?html`<${Results} words=${words} open=${open}/>`
      :here.list?html`<${Index} key=${here.title} groups=${[[here.title,here.list]]} open=${open}/>`
      :here.chapter?html`<${Index} key=${c.kind} groups=${groupsOf(c)} open=${open}/>`
      :entry?html`<${Entry} entry=${entry} open=${open}/>`
      :html`<${Contents} openChapter=${kind=>turnTo({chapter:kind})}/>`}</div><//>`}
