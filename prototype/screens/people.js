// Great people. The large one at the top is who comes next, or whoever you click. The rings fill until the next is born.
//   ''  turn 29, what brings the first ones     late  turn 246, who comes next     choose  a free one: medals in a tray, as in religion.js
import {html,css,part,cx,go,useState} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Board,Well,Heading} from '../ui/board.js'
import {Ring,Round} from '../ui/ring.js'
import {late} from '../data/game.js'
import {people,early,born,needed,free,picture} from '../data/culture.js'
import {ChoiceBar,Words} from '../ui/choice.js'
import {Medal,Sign} from '../ui/medal.js'
css`
.deed{display:flex;align-items:center;gap:16px}.deed .second{font-size:16px;color:#c3cad0;margin-top:3px;line-height:1.25;text-shadow:0 1px 1px #000}
.person{position:absolute;top:0;bottom:0;text-align:center;cursor:pointer}.person:hover{filter:brightness(1.12)}.person .name{position:absolute;left:0;right:0;top:230px;font-size:19px}.person.big .name{color:var(--gold)}.person .count{position:absolute;left:0;right:0;top:260px;font-size:17px;text-shadow:0 1px 1px #000}.person .more{position:absolute;left:0;right:0;top:285px}
.source{display:flex;align-items:baseline;gap:10px;height:25px;font-size:17px;text-shadow:0 1px 1px #000}.source b{margin-left:auto;font-weight:500}
.halves{position:absolute;left:0;right:0;top:236px;display:flex;flex-direction:column;gap:14px;align-items:center}
`
const next=people[0],soon=early[6],need=p=>p.need||needed,turns=p=>Math.ceil((need(p)-p.have)/p.each),unit=p=>p.faith?'faith':'points'
/** Something a great person can do: a picture, a few words, and what it brings */
const Deed=part(import.meta.url,'Deed',({deed:[kind,name,words,brings],size=74,w})=>html`<div class="deed" style=${w?`width:${w}px`:''}>${kind=='religion'?html`<${Sign} name=${name} size=${size}/>`:html`<${Round} picture=${picture(kind,name)} size=${size}/>`}<div style="flex:1"><div class="name">${words}</div><div class="second"><${Words}>${brings}<//></div></div></div>`)
/** The large one at the top */
const Coming=part(import.meta.url,'Coming',({p})=>html`<${Board} x=14 y=14 w=1524 h=322 screws="tl tr bl br">
  <${Ring} picture=${picture('person',p.name)} size=${262} x=${164} y=${161} part=${p.have/need(p)} tone=${p.tone}/>
  <div class="abs" style="left:326px;top:58px;width:330px"><div style="font-size:32px;font-weight:500;color:var(--on-wood);text-shadow:0 1px 2px #000">${p.name}</div>
    ${p==next?html`<div style="font-size:46px;font-weight:500;margin:10px 0 12px;line-height:1.1;text-shadow:0 2px 3px #000">${turns(p)} turns</div>`:html`<div style="height:22px"/>`}
    <div style="font-size:19px;text-shadow:0 1px 1px #000">${p.have} of ${need(p)} ${unit(p)}</div><div style="font-size:17px;margin-top:5px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000">${p.each?`+${p.each} each turn`:p.how}</div></div>
  <${Well} x=668 y=20 w=${p.from?442:p.first?406:836} h=282><div class="col" style="height:282px;justify-content:center;gap:34px;padding:0 24px">${p.does.map(d=>html`<${Deed} deed=${d} size=${92}/>`)}</div><//>
  ${p.from&&html`<${Well} x=1122 y=20 w=382 h=282 style="padding:18px 20px"><div class="caps" style="margin-bottom:10px">Where it comes from</div>
    ${p.from.map(([city,n,why])=>html`<div style="margin-bottom:14px"><div class="source"><span>${city}</span><b>+${n}</b></div><div class="small" style="font-size:15.5px;line-height:1.25">${why}</div></div>`)}
    <div class="small abs" style="left:20px;right:20px;bottom:16px;font-size:15.5px;line-height:1.25">After the next one all four need ${(needed*2).toLocaleString('en')} points</div><//>`}
  ${p.first&&html`<${Well} x=1086 y=20 w=418 h=282 style="padding:18px 20px"><div class="caps" style="margin-bottom:8px">What brings one</div><div class="col" style=${`gap:${p.first.length>2?6:18}px`}>
    ${p.first.map(([kind,name,brings,when])=>html`<div class="deed" style="gap:14px"><${Round} picture=${picture(kind,name)} size=${68}/><div style="flex:1"><div style="font-size:18px">${name}</div><div class="second" style="margin-top:0"><${Words}>${brings}<//></div><div class="small" style="font-size:15.5px;line-height:1.25">${when}</div></div></div>`)}</div><//>`}<//>`)
/** One of the others: its ring, and how far it is */
const Person=part(import.meta.url,'Person',({p,x,w,big,onClick})=>html`<div class=${cx('person',big&&'big')} style=${`left:${x}px;width:${w}px`} onClick=${onClick}><${Ring} picture=${picture('person',p.name)} size=${184} x=${w/2} y=${120} part=${p.have/need(p)} tone=${p.tone}/>
  <div class="name">${p.name}</div><div class="count">${p.have} of ${need(p)}${p.faith?' faith':''}</div>${p.each&&html`<div class="more quiet">+${p.each} each turn</div>`}</div>`)
const GROUPS=[['Specialists and wonders',0,4],['Fighting',4,6],['Faith',6,7]],CW=1552/7
const Next=({list,first,have,side})=>{const[p,show]=useState(first);return html`<${Screen} title="Great people" desk="leather-green" side=${html`<span class="on-wood">${side}</span>`}>
  <${Coming} p=${p}/>
  <div class="abs" style="left:0;top:352px;width:1552px;height:414px">${GROUPS.map(([t,a,b],i)=>html`<${Heading} x=${a*CW} y=0 w=${(b-a)*CW} style="justify-content:center">${t}<//>${i>0&&html`<i class="abs" style=${`left:${a*CW-1}px;top:30px;bottom:0;width:2px;background:linear-gradient(#8f8163,#8f816322)`}/>`}`)}
    <div class="abs" style="left:0;right:0;top:44px;bottom:0">${list.map((q,i)=>html`<${Person} p=${q} x=${i*CW} w=${CW} big=${q==p} onClick=${()=>show(q)}/>`)}</div></div><//><${TopBar} have=${have}/>`}
/** A free one: pick up a medal */
const Choose=()=>{const[held,hold]=useState(null),p=people.find(p=>p.name==held);return html`<${Screen} title="A free great person" desk="leather-green">
  <div class="abs" style="left:0;top:0;width:1552px;height:660px">${people.map((q,i)=>html`<${Medal} x=${i*CW} y=${40} w=${CW} size=${176} name=${q.name} held=${held==q.name} onPick=${hold}><${Round} picture=${picture('person',q.name)} size=${176}/><//>
    <div class="abs" style=${`left:${i*CW}px;top:40px;width:${CW}px;height:560px;pointer-events:none`}><div class="halves" style="top:246px">${q.does.map(([kind,n,words,brings])=>html`<div style="text-align:center;padding:0 12px;height:160px"><div style="width:64px;margin:0 auto 8px">${kind=='religion'?html`<${Sign} name=${n} size=${64}/>`:html`<${Round} picture=${picture(kind,n)} size=${64}/>`}</div><div style="font-size:16px;line-height:1.25;text-wrap:balance">${words}</div><div class="small" style="font-size:15px;line-height:1.25;margin-top:3px;text-wrap:balance"><${Words} size=${16}>${brings}<//></div></div>`)}</div></div>`)}</div>
  <${ChoiceBar} left=6 file=${p&&picture('person',held)} name=${held} lines=${p?p.does.map(d=>`${d[2]}: ${d[3]}`):[]} empty=${free.why} button=${p?'Choose '+held:'Choose'} tone="blue" why=${p?null:'Choose one first'} onDo=${()=>go('map')}/><//><${TopBar} have=${late}/>`}
export default ({state})=>state=='choose'?html`<${Choose}/>`:state=='late'?html`<${Next} key=late list=${people} first=${next} have=${late} side=${born+' born so far'}/>`:html`<${Next} key=early list=${early} first=${soon} side="None born yet"/>`
