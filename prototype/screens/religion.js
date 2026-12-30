// Religion. Beliefs and signs are medals in a tray: you pick one up, its hollow stays empty, and it lies on the walnut until you say yes.
//   ''  a pantheon belief     found  a religion: its sign and its beliefs     world  the religions side by side
import {html,css,part,cx,go,useState,useEscape} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Board,Well,Heading,Nameplate} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Across} from '../ui/control.js'
import {Round} from '../ui/ring.js'
import {Amount,Nation} from '../ui/disc.js'
import {rules,find} from '../data/rules.js'
import {empire,nations,me,late} from '../data/game.js'
import {pantheon,founding,religions,without,prophetAt,picture,inWords} from '../data/culture.js'
import {ChoiceBar,Words,effectsOf} from '../ui/choice.js'
import {Medal,Sign} from '../ui/medal.js'
css`
.altar .spot{position:absolute;text-align:center;width:240px;top:0;bottom:0;cursor:pointer}.altar .spot.fixed{cursor:default}.altar .caps{position:absolute;left:0;right:0;top:16px}.altar .spot .name{position:absolute;left:0;right:0;top:152px}.altar .spot .effect{position:absolute;left:12px;right:12px;top:177px;font-size:15.5px;line-height:1.2;text-wrap:balance;color:#e3dccd;text-shadow:0 1px 1px #000}
.hollow.fills{box-shadow:inset 0 5px 9px #000,0 0 0 3.5px #d9cfb6,0 0 0 5px #000}
.faithrow{display:flex;gap:18px;align-items:center;height:83px}.faithrow .second{font-size:17px;line-height:1.2;margin-top:2px;color:#e0d8c8;text-shadow:0 1px 1px #000}
.faithrow .kind{font-size:15.5px;color:var(--on-wood-quiet);text-shadow:0 1px 1px #000}.smallfaith{cursor:pointer}.smallfaith:hover .well{filter:brightness(1.18)}
.beliefpic{flex:1;display:flex;flex-direction:column;align-items:center;gap:9px;text-align:center;font-size:16px;line-height:1.15;text-shadow:0 1px 1px #000}
.share{display:flex;align-items:center;gap:12px;padding:0 14px;font-size:20px;font-weight:500;text-shadow:0 1px 2px #000}
`
const belief=n=>find(rules.beliefs,n),of=type=>rules.beliefs.filter(b=>b.type==type)
const short=n=>effectsOf(inWords(belief(n)))
const Belief=part(import.meta.url,'Belief',({name,size})=>html`<${Round} picture=${picture('belief',name)} size=${size}/>`)
// ---------------------------------------------------------------- the tray
/** All medals of one kind in two rows. More than fit: the brass rail */
const Tray=part(import.meta.url,'Tray',({y,h,list,held,taken={},onPick,signs,size,w=310})=>{const per=Math.ceil(list.length/2),fits=per*w<=1552,pad=fits?(1552-per*w)/2:0,row=(h-(fits?10:26))/2;return html`<${Across} key=${list[0]+list.length} x=0 y=${y} w=1552 h=${h}><div style=${`position:relative;height:${h-18}px;width:${Math.max(1552,per*w)}px`}>
  ${list.map((n,i)=>{const r=i<per?0:1,c=r?i-per:i,late=r&&list.length%2?w/2*fits:0;return html`<${Medal} x=${pad+c*w+late} y=${18+r*row} w=${w} size=${size} name=${n} lines=${signs?[]:short(n)} by=${taken[n]} held=${held.includes(n)} onPick=${onPick}><${signs?Sign:Belief} name=${n} size=${size}/><//>`})}</div><//>`})
// ---------------------------------------------------------------- a pantheon
const Pantheon=()=>{const[held,hold]=useState(null);return html`<${Screen} title="Choose a pantheon" desk="leather-brown" side=${html`<${Amount} of="faith" size=22>${empire.faith}, it costs ${pantheon.cost}<//>`}>
  <${Tray} y=0 h=${660} size=${160} list=${of('Pantheon').map(b=>b.name)} taken=${pantheon.taken} held=${[held]} onPick=${hold}/>
  <${ChoiceBar} left=6 file=${held&&picture('belief',held)} name=${held} lines=${held?short(held):[]} empty="One belief for all your cities" button="Follow" tone="blue" why=${held?null:'Choose a belief first'} onDo=${()=>go('map')}/><//><${TopBar}/>`}
// ---------------------------------------------------------------- founding a religion
/** A hollow in the walnut that waits for a medal, or has it */
const Spot=part(import.meta.url,'Spot',({x,title,name,fixed,next,onClick})=>html`<div class=${cx('spot',fixed&&'fixed')} style=${`left:${x}px`} onClick=${onClick}><div class="caps">${title}</div><div class=${cx('hollow',next&&'fills')} style="left:69px;top:42px;width:102px;height:102px"/>${name&&html`<div class="abs" style="left:74px;top:47px"><${Belief} name=${name} size=92/></div><div class="name">${name}</div><div class="effect">${short(name).map(l=>html`<div><${Words} size=17>${l}<//></div>`)}</div>`}</div>`)
const STEPS=[['sign','Its sign'],['Founder','What it gives you'],['Follower','What it gives its cities']]
const Found=()=>{const[has,set]=useState({}),[at,goTo]=useState('sign'),[{called,edits},setName]=useState({edits:0}),call=n=>setName(o=>({called:n,edits:o.edits+1})),missing=STEPS.map(s=>s[0]).find(s=>!has[s])
  const pick=n=>{const h={...has,[at]:n};set(h);if(at=='sign')call(null);const next=STEPS.map(s=>s[0]).find(s=>!h[s]);if(n&&next)goTo(next)},name=called||has.sign
  // the brass plate is engraved anew: Enter, Escape or a click elsewhere ends it, changing to another window doesn't
  const rename=c=>{const e=c.currentTarget.parentElement.querySelector('.engraved');e.contentEditable='plaintext-only';e.focus();getSelection().selectAllChildren(e)}
  const finish=e=>{if(e.contentEditable=='false')return;e.contentEditable='false';call(e.textContent.trim().slice(0,18)||null)},typed=k=>{k.stopPropagation();if(k.key=='Enter'||k.key=='Escape'){k.preventDefault();finish(k.currentTarget)}}
  return html`<${Screen} title="Found a religion" desk="leather-brown">
  <${Board} class="altar" x=14 y=508 w=1524 h=244 screws="tl bl">
    <div class="spot" style="left:20px;width:200px" onClick=${()=>goTo('sign')} ...${hover(has.sign?'Another sign':null)}><div class=${cx('hollow',at=='sign'&&'fills')} style="left:18px;top:38px;width:166px;height:166px"/>${has.sign&&html`<${Sign} name=${has.sign} size=${154} x=${101} y=${121}/>`}</div>
    ${name?html`<${Nameplate} x=232 y=76 w=236 h=48><div key=${edits} class="mid engraved" style="height:32px;font-size:20px;outline:none;white-space:nowrap;user-select:text;-webkit-user-select:text;cursor:text" onKeyDown=${typed} onBlur=${e=>document.hasFocus()&&finish(e.currentTarget)}>${name}</div><//><${Button} x=232 y=136 w=236 tone="dark" onClick=${rename}>Another name<//>`:html`<${Nameplate} x=232 y=76 w=236 h=48/>`}<div class="caps abs" style="left:232px;width:236px;top:48px;text-align:center">Its name</div>
    <${Spot} x=496 title="Your pantheon" name=${founding.pantheon} fixed/>${STEPS.slice(1).map(([k,t],i)=>html`<${Spot} x=${746+i*250} title=${t} name=${has[k]} next=${at==k} onClick=${()=>goTo(k)}/>`)}
    <${Button} r=20 b=20 w=236 h=48 big why=${missing=='sign'?'Choose its sign first':missing?'Choose all beliefs first':null} onClick=${()=>go('map')}>${name?`Found ${name}`:'Found the religion'}<//><//>
  <${Heading} x=0 y=0 w=1552 style="justify-content:center">${STEPS.find(s=>s[0]==at)[1]}<//>
  ${at=='sign'?html`<${Tray} y=${32} h=${466} list=${rules.religions} signs size=${146} w=${246} taken=${founding.signs} held=${[has.sign]} onPick=${pick}/>`:html`<${Tray} y=${32} h=${466} list=${of(at).map(b=>b.name)} size=${104} taken=${founding.taken} held=${[has[at]]} onPick=${pick}/>`}<//><${TopBar} have=${founding.have}/>`}
// ---------------------------------------------------------------- the religions of the world
const everybody=religions.reduce((a,r)=>a+r.followers,without.followers),cities=r=>r.where.reduce((a,w)=>a+w[1],0)
/** How the people of the world are divided */
const Shares=part(import.meta.url,'Shares',({x,y,w})=>html`<${Board} x=${x} y=${y} w=${w} h=76>${(()=>{let at=9;const full=w-18-3*6;return[...religions,{followers:without.followers}].map(r=>{const v=full*r.followers/everybody,p=Math.round(r.followers/everybody*100),e=html`<${Well} class="share" kind=${r.enamel||'leather'} x=${at} y=9 w=${v} h=58 tip=${`${r.name||'No religion'}: ${r.followers} of ${everybody} people`} style=${r.name?'':'padding:0;justify-content:center'}>${r.name&&html`<${Sign} name=${r.name} size=${42}/>`}<span>${p}%</span><//>`;at+=v+6;return e})})()}<//>`)
const KINDS={Pantheon:'Its pantheon',Founder:'For its founder',Follower:'For its cities',Enhancer:'For spreading it'}
const who=r=>r.by==me?'Yours':nations[r.by].name,holy=r=>r.holy?`Holy city ${r.holy}`:'You have not seen its holy city',idOf=name=>name=='Your cities'?me:Object.keys(nations).find(n=>nations[n].name==name)
/** The one that is open: its beliefs in words, straight on the walnut, and whose cities follow it */
const Open=part(import.meta.url,'Open',({r,x,y,w,h})=>html`<${Board} x=${x} y=${y} w=${w} h=${h}><${Well} kind=${r.enamel} x=9 y=9 w=${w-18} h=142>
    <${Sign} name=${r.name} size=118 x=78 y=71/><div class="abs" style="left:156px;top:22px;font-size:33px;font-weight:500;text-shadow:0 1px 2px #000">${r.name}</div>
    <div class="row abs" style="left:156px;top:76px;gap:12px"><${Nation} of=${r.by} size=42/><div style="line-height:1.25"><div style="font-size:18px">${who(r)}</div><div class="small" style="color:#d5dadd">${holy(r)}</div></div></div>
    <div class="row abs" style="right:34px;top:0;height:142px;gap:40px;text-align:center;font-size:17px;text-shadow:0 1px 2px #000">${[[cities(r),'cities'],[r.followers,'followers']].map(([n,t])=>html`<div><div style="font-size:40px;font-weight:500;line-height:1.05">${n}</div>${t}</div>`)}</div><//>
  <div class="abs" style=${`left:26px;right:30px;top:161px`}>${r.beliefs.map(n=>{const b=belief(n);return html`<div class="faithrow"><${Belief} name=${n} size=70/><div class="grow"><div class="name" style="color:var(--on-wood)">${n}</div><div class="second"><${Words} size=19>${short(n).join(', ')}<//></div></div><div class="kind">${KINDS[b.type]}</div></div>`})}
    ${r.beliefs.length<5&&html`<div class="faithrow" style="color:var(--on-wood-quiet)"><i class="hollow" style="position:relative;width:64px;height:64px;margin:0 3px;flex:none"/>Two more with its next Great Prophet</div>`}</div>
  <div class="wire abs" style="left:26px;right:26px;bottom:62px"/><div class="row abs" style="left:26px;right:26px;bottom:9px;height:52px;gap:30px;font-size:17px;text-shadow:0 1px 1px #000">${r.where.map(([name,n])=>html`<div class="row" style="gap:9px">${idOf(name)&&html`<${Nation} of=${idOf(name)} size=32/>`}<span>${name}</span><b style="font-weight:600">${n}</b></div>`)}</div><//>`)
/** One of the others: its beliefs as pictures. A click opens it */
const Small=part(import.meta.url,'Small',({r,x,y,w,h,onClick})=>html`<div class="smallfaith" onClick=${onClick}><${Board} x=${x} y=${y} w=${w} h=${h}><${Well} kind=${r.enamel} x=9 y=9 w=${w-18} h=112>
    <${Sign} name=${r.name} size=90 x=60 y=56/><div class="abs" style="left:120px;top:16px;font-size:24px;font-weight:500;text-shadow:0 1px 2px #000">${r.name}</div>
    <div class="row abs" style="left:120px;top:58px;gap:10px"><${Nation} of=${r.by} size=34/><span style="font-size:17px;text-shadow:0 1px 1px #000">${who(r)}</span></div>
    <div class="abs" style="right:22px;top:26px;text-align:right;line-height:1.5;font-size:17px;text-shadow:0 1px 2px #000"><div><b style="font-size:20px;font-weight:500">${cities(r)}</b> cities</div><div><b style="font-size:20px;font-weight:500">${r.followers}</b> followers</div></div><//>
  <div class="abs" style="left:12px;right:12px;top:144px;display:flex">${[0,1,2,3,4].map(i=>{const n=r.beliefs[i];return html`<div class="beliefpic" ...${hover(n&&(()=>html`<div class="name">${n}</div><div class="wire"/>${short(n).map(l=>html`<p><${Words}>${l}<//></p>`)}`))}>${n?html`<${Belief} name=${n} size=76/><div>${n}</div>`:html`<i class="hollow" style="position:relative;width:70px;height:70px;margin:3px"/>`}</div>`})}</div><//></div>`)
const World=()=>{const[at,open]=useState(religions[0].name),r=religions.find(r=>r.name==at),others=religions.filter(o=>o!=r);useEscape(at!=religions[0].name,()=>open(religions[0].name))
  return html`<${Screen} title="The religions of the world" desk="leather-brown" side=${html`<${Amount} of="faith" size=22 tip=${`You have ${late.faith}, and ${late.faithPerTurn} more each turn`}>Great Prophet at ${prophetAt}<//>`}>
  <${Shares} x=14 y=14 w=1524/><${Open} r=${r} x=14 y=102 w=952 h=650/>${others.map((o,i)=>html`<${Small} key=${o.name} r=${o} x=980 y=${102+i*332} w=558 h=318 onClick=${()=>open(o.name)}/>`)}<//><${TopBar} have=${late}/>`}
export default ({state})=>state=='found'?html`<${Found}/>`:state=='world'?html`<${World}/>`:html`<${Pantheon}/>`
