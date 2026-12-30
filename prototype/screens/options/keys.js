// Options, keys: a keyboard. Pale keys do something, their word stands on them. Click one, then press the key you want instead: they swap.
import {html,css,part,cx,useState,useEffect,useEscape} from '../../ui/base.js'
import {Board,Nameplate} from '../../ui/board.js'
import {Keys,Button} from '../../ui/button.js'
import {keyGroups} from '../../data/outside.js'
import {Switch,Rail,Groove,Meaning,Low} from './instruments.js'
import {GameView} from './view.js'
css`
.cap{position:absolute;padding:4px 7px;cursor:default;line-height:1;transition:transform .08s}
.cap b{font-weight:500;font-size:17px;color:#7f8a92;text-shadow:0 1px 1px #000}
.cap span{position:absolute;left:3px;right:0;bottom:1px;font-size:14.5px;line-height:14px;color:#4a3d2a;font-weight:500;letter-spacing:-.025em}
.cap.pale{cursor:pointer}.cap.pale b{color:var(--on-bone);text-shadow:none;font-weight:600}.cap.pale:hover{filter:brightness(1.1)}
.cap.ctrl{cursor:pointer}.cap.ctrl b{color:#dfe6ea}.cap.pushed{transform:translateY(2px)}.cap.pushed b{color:var(--on-bone);text-shadow:none;font-weight:600}
.cap.wait{animation:wait 1s infinite}@keyframes wait{50%{filter:brightness(.72)}}
`
/** The options of the part "Mouse" */
export const ids=['edge','pan','zoom','long','double']

// ---- where the keys lie. A name, or [name, how wide]; nothing = a gap
const ROWS=[
  ['Esc',,'F1','F2','F3','F4','F5','F6','F7','F8','F9','F10','F11','F12'],
  ['`','1','2','3','4','5','6','7','8','9','0','-','=',['⌫',2]],
  [['Tab',1.5],'Q','W','E','R','T','Y','U','I','O','P','[',']',['\\',1.5]],
  [['Caps',1.8],'A','S','D','F','G','H','J','K','L',';',"'",['Enter',2.2]],
  [['Shift',2.4],'Z','X','C','V','B','N','M',',','.','/',['Shift',2.6]],
  [['Ctrl',1.6],['Alt',1.4],['Space',8],['Alt',1.4],['Ctrl',2.6]],
]
const SIDE=[['Home',0,1],['PgUp',1,1],['Del',0,2],['PgDn',1,2],['↑',1,4],['←',0,5],['↓',1,5],['→',2,5]]   // name, column, row
const U=81,caps=[]                          // U: from one key to the next
ROWS.forEach((row,y)=>{
  let x=0
  for(const key of [...row]){
    if(key==null){x++;continue}
    const[n,w]=Array.isArray(key)?key:[key,1],gap=y==0&&x>5?U*(x>9?1:.5):0     // the F keys stand in groups of four
    caps.push({n,w,x:x*U+gap,y:y*U+(y?14:0)});x+=w}})
SIDE.forEach(([n,x,y])=>caps.push({n,w:1,x:15*U+22+x*U,y:y*U+14}))

/** list: what the keys do. ctrl: Ctrl is held. wait: the key that is being changed */
const Keyboard=part(import.meta.url,'Keyboard',({list,ctrl,setCtrl,point,wait,onPick})=>html`<${Board} x=24 y=84 w=1508 h=528 screws="tl tr bl br">${caps.map(c=>{
  const does=list.find(k=>k[0]==(ctrl?'^':'')+c.n),isCtrl=c.n=='Ctrl'
  return html`<div class=${cx('cap key',(does||isCtrl&&ctrl)&&'pale',isCtrl&&'ctrl',isCtrl&&ctrl&&'pushed',does&&wait==does[0]&&'wait')}
    style=${`left:${c.x+14}px;top:${c.y+14}px;width:${c.w*U-4}px;height:${U-4}px`}
    onMouseEnter=${()=>point(does||null)} onMouseLeave=${()=>point(null)} onClick=${()=>isCtrl?setCtrl(!ctrl):does&&onPick(does)}>
    <b>${c.n}</b>${does&&html`<span>${does[1]}</span>`}</div>`})}<//>`)

/** The names of keys as they stand on the keyboard */
const NAMES={' ':'Space',Escape:'Esc',ArrowUp:'↑',ArrowDown:'↓',ArrowLeft:'←',ArrowRight:'→',PageUp:'PgUp',PageDown:'PgDn',Delete:'Del',Backspace:'⌫'}
const keyOf=e=>NAMES[e.key]||(e.key.length==1?e.key.toUpperCase():e.key)
const withCtrl=k=>k.length>1&&k[0]=='^'
const written=k=>withCtrl(k)?'Ctrl + '+k.slice(1):k
/** The same list with one key changed. Whatever lay on the new key gets the old one */
const swap=(list,one,to)=>list.map(k=>k==one?[to,...k.slice(1)]:k[0]==to?[one[0],...k.slice(1)]:k)

const Mouse=p=>html`
  <${Board} x=36 y=84 w=684 h=682 screws="tl tr bl br">
    <${Switch} id="edge" x=150 y=36 w=230 large ...${p}/><${Rail} id="pan" x=324 y=86 w=300 min=1 max=25 say=${String} ...${p}/>
    <${Groove} y=248/><${Rail} id="zoom" x=56 y=288 w=568 words=${[2,3,4,5,6]} ...${p}/>
    <${Groove} y=398/><${Rail} id="long" x=56 y=440 w=568 min=2 max=40 say=${v=>(v/10).toFixed(1)+' seconds'} ...${p}/>
    <${Rail} id="double" x=56 y=550 w=568 min=15 max=100 say=${v=>(v/100).toFixed(2)+' seconds'} ...${p}/>
  <//><${GameView} now=${{...p.now,map3d:true}} at=${p.at} y=84/><${Meaning} id=${p.at} y=546/><${Low} p=${p}/>`

export const Page=p=>{
  const[group,setGroup]=useState('map'),[all,setAll]=useState(()=>Object.fromEntries(Object.entries(keyGroups).map(([id,[,keys]])=>[id,keys])))
  const[ctrl,setCtrl]=useState(false),[at,point]=useState(null),[wait,setWait]=useState(null),list=all[group]||[]
  const put=l=>setAll({...all,[group]:l}),open=id=>{setGroup(id);setCtrl(false);setWait(null);point(null)}
  useEscape(!wait&&ctrl,()=>setCtrl(false))
  // while a key waits, the next one pressed takes its place. Escape changes nothing
  useEffect(()=>{if(!wait)return
    const f=e=>{e.preventDefault();e.stopImmediatePropagation();const n=keyOf(e)
      if(['Control','Shift','Alt','CapsLock'].includes(n))return
      if(n!='Esc'&&caps.some(c=>c.n==n))put(swap(list,wait,(withCtrl(wait[0])?'^':'')+n))
      setWait(null);point(null)}
    addEventListener('keydown',f,true);return()=>removeEventListener('keydown',f,true)})
  const tabs=html`<${Keys} x=${group=='mouse'?36:24} y=26 options=${[...Object.entries(keyGroups).map(([id,[words]])=>[id,words]),['mouse','Mouse']]} value=${group} onChange=${open}/>`
  if(group=='mouse')return html`${tabs}<${Mouse} ...${p}/>`
  const same=list==keyGroups[group][1],small=ctrl?'Click Ctrl again for the other keys':list.some(k=>withCtrl(k[0]))?'Click Ctrl for more':''
  return html`${tabs}<${Keyboard} list=${list} ctrl=${ctrl} setCtrl=${setCtrl} point=${point} wait=${wait&&wait[0]} onPick=${setWait}/>
    ${wait||at?html`<${Nameplate} x=478 y=648 w=600 h=54 style="font-size:20px;line-height:38px">${wait?`${wait[2]}: press the new key`:`${written(at[0])}: ${at[2]}`}<//>`
      :html`<div class="abs mid" style="left:0;right:0;top:660px;font-size:17px;color:var(--on-wood-quiet);text-shadow:0 1px 2px #000">${small}</div>`}
    <${Low} p=${{changed:!same,reset:()=>{put(keyGroups[group][1]);setWait(null)}}}/>`}
