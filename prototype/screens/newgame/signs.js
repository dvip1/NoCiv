// What the pages of a new game share: the empires, their round signs, large words, and pictures in a row.
import {html,css,part,place,cx} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Thing,pictureOf,reliefOf} from '../../ui/thing.js'
import {rules,find} from '../../data/rules.js'
import {coloursOf} from '../../data/start.js'
css`
.sign{border-radius:50%;flex:none;background:linear-gradient(#a99a7c,#877654 45%,#5f5138 80%,#75664a);box-shadow:0 0 0 1px #05070a,0 4px 9px #000c}
.sign.press{cursor:pointer;transition:filter .12s}.sign.press:hover{filter:brightness(1.22)}
.sign i{position:absolute;border-radius:50%}
.sign .mark{border-radius:0;-webkit-mask:var(--m) center/contain no-repeat;mask:var(--m) center/contain no-repeat}
.sign.on{box-shadow:0 0 0 1.5px #05070a,0 0 0 5px #e4d9c1,0 0 0 6.5px #05070a,0 5px 12px 5px #000a}
.large{font-size:44px;font-weight:500;letter-spacing:.01em;color:var(--on-wood);text-shadow:0 2px 2px #000,0 0 8px #000a;line-height:1}
.says{font-size:18px;line-height:1.3;color:#dcdccf;text-shadow:0 1px 1px #000}
`
/** "The Huns" stands under H */
export const short=name=>name.replace('The ','')
export const empires=rules.nations.filter(n=>!n.cityState&&n.name!='Barbarians').sort((a,b)=>short(a.name)<short(b.name)?-1:1)
const nobody={name:'Random',outer:[60,64,70],inner:[225,222,212],units:[],buildings:[]}
export const empire=name=>name=='Random'?nobody:find(rules.nations,name)

/** The round sign of any empire, in its colours */
export const Sign=part(import.meta.url,'Sign',({of,size=60,on,x,y,tip,onClick,style=''})=>{
  const c=coloursOf(empire(of)),w=size>56?3:2.5
  const at=place({x:x!=null?x-size/2:null,y:y!=null?y-size/2:null,w:size,h:size})
  return html`<div class=${cx('sign',onClick&&'press',on&&'on')} style=${at+style} onClick=${onClick} ...${hover(tip)}>
    <i style=${`inset:${w}px;background:#05080c`}/>
    <i style=${`inset:${w+1.5}px;background:radial-gradient(circle at 50% 20%,#fff2,#0000 60%,#0004),${c.colour};box-shadow:inset 0 0 0 1px #0006`}/>
    <i class="mark" style=${`inset:${size*.2}px;background:${c.ink};--m:url("art/flat/nation/${of}.webp")`}/></div>`})

/** Are there paintings of all of these? things: [kind, name]. If one is missing, the whole row is shown as reliefs */
export const allPainted=things=>things.every(([kind,name])=>!pictureOf(kind,name).relief)
/** One picture of such a row */
export const InRow=part(import.meta.url,'InRow',({painted,kind,name,size,tip})=>painted?html`<${Thing} kind=${kind} name=${name} size=${size} tip=${tip}/>`
  :html`<div class="thing relief" style=${place({w:size,h:size})+`background-image:url("art/${reliefOf(kind,name)}")`} ...${hover(tip)}/>`)
