// Policies. Branches you can go on with are large and let into the desk, those that are closed or complete are a quiet row below: a click opens one of them.
// Pale rims are adopted, violet ones can be adopted now, brass ones once there is enough culture, dark ones later. The chosen one has its name on a pale key.
// A click only takes a policy down to the walnut bar. The violet button there adopts it, because it can't be given back.
import {html,css,part,cx,useState,useEscape} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Board,Well} from '../ui/board.js'
import {Round} from '../ui/ring.js'
import {Bar} from '../ui/control.js'
import {Amount} from '../ui/disc.js'
import {rules} from '../data/rules.js'
import {late,now} from '../data/game.js'
import {ChoiceBar,Words,effectsOf} from '../ui/choice.js'
import {policies,eras,closedBy,costOf,picture,inWords} from '../data/culture.js'
const H=548,GAP=14,widthOf=n=>Math.min(499,(1524-(n-1)*GAP)/n)   // the large branches: how high, and how wide when there are n of them
/** Where things hang in a branch of width w: x of a column, y of a row, size of a picture. Three rows are closer together than two */
const layout=(b,w)=>{const wide=w>400,three=b.policies.some(p=>p.row==3),size=wide?(three?70:78):62,dx=Math.min(88,(w-12)/6);return{wide,size,dx,beam:wide?112:98,x:c=>w/2+(c-3)*dx,y:r=>wide?(three?160+(r-1)*123:182+(r-1)*158):(three?162+(r-1)*132:172+(r-1)*170)}}
css`
.branch{overflow:visible}.branch .top{position:absolute;left:0;top:0;right:0;cursor:pointer}.branch .top:hover{filter:brightness(1.12)}.branch .top .words{position:absolute;display:flex;flex-direction:column;align-items:flex-start;gap:3px}
.branch .state{font-size:16px;white-space:nowrap;text-shadow:0 1px 1px #000}
.branch .all{position:absolute;left:18px;right:18px;bottom:13px;text-align:center;font-size:15.5px;line-height:1.3;color:#cfd3d8;text-shadow:0 1px 1px #000}
.pol{position:absolute;cursor:pointer;transition:filter .12s}.pol:hover{filter:brightness(1.25)}
.pol>.rim2{position:absolute;inset:-4px;border-radius:50%}
.pol.later{filter:grayscale(.6) brightness(.8)}.pol.later:hover{filter:grayscale(.3) brightness(.95)}
.pol.known>.rim2{background:linear-gradient(#fbf5e6,#cfc3a6 55%,#8d8269);box-shadow:0 2px 5px #000a}.pol.now>.rim2{background:linear-gradient(#e3c6ff,#a468ea 45%,#6a34ad);box-shadow:0 2px 5px #000a}
.polname{white-space:pre-line;position:absolute;text-align:center;cursor:pointer;line-height:1.12;font-size:16.5px;text-shadow:0 1px 1px #000,0 0 4px #000}.polname.later{color:#a3a9b3}.polname>span,.branch .title>span{display:inline-block}
.polname>.key,.branch .title>.key{margin:-9px -13px;padding:0 4px;color:var(--on-bone);text-shadow:none;font-weight:600}
.quietone{position:absolute;display:flex;align-items:center;gap:13px;height:84px;cursor:pointer}.quietone .state{margin-top:5px}.quietone:hover{filter:brightness(1.2)}.quietone .state{font-size:15.5px;color:#a9a6b6;white-space:nowrap;text-shadow:0 1px 1px #000}.quietone.shut .name{color:#c3c3cc}.quietone.shut .pol{filter:grayscale(.55) brightness(.75)}.quietone .pol{position:relative;flex:none}
.quietone .name>.key{margin:-9px -13px;padding:0 4px;color:var(--on-bone);text-shadow:none;font-weight:600;display:inline-block}
`
// ---------------------------------------------------------------- the rules
const branches=rules.policies,find=n=>{for(const b of branches){if(b.name==n)return{b,p:b,head:true};const p=b.policies.find(p=>p.name==n);if(p)return{b,p}}}
/** Why a branch is shut, or null */
const shut=(b,g)=>{const by=(closedBy[b.name]||[]).find(n=>g.adopted.includes(n));return by?`Closed by ${by}`:eras.indexOf(b.era)>eras.indexOf(g.era)?`From the ${b.era} era`:null}
/** Why this can't be adopted, or null. culture: also ask whether there is enough */
const why=(n,g,culture=true)=>{const{b,p,head}=find(n);if(g.adopted.includes(n))return'You have it';if(shut(b,g))return shut(b,g);const miss=head?null:[b.name,...p.requires].find(r=>!g.adopted.includes(r));if(miss)return`Adopt ${miss} first`
  return culture&&g.saved<g.need?`${Math.ceil((g.need-g.saved)/g.each)} more turns`:null}
const stateOf=(n,g)=>g.adopted.includes(n)?'known':why(n,g,false)?'later':why(n,g)?'open':'now'
const lines=p=>effectsOf(inWords(p)),own=b=>b.policies.filter(p=>p.row),have=(b,g)=>own(b).filter(p=>g.adopted.includes(p.name)).length
// ---------------------------------------------------------------- what lies on the desk
/** What all five bring together, without the title of the leader */
const together=b=>lines(b.policies.at(-1)).filter(e=>!e.startsWith('You are called'))
/** The game's rules have this one name misspelled, and saved games depend on it: only what is shown is right */
const written=n=>n=='Philantropy'?'Philanthropy':n
const About=({n,g,all})=>{const{b,p,head}=find(n),no=why(n,g);return html`<div class="name">${written(n)}</div>${no&&html`<div class=${g.adopted.includes(n)?'small':'small bad'}>${no}</div>`}<div class="wire"/>
  ${lines(p).map(e=>html`<p><${Words}>${e}<//></p>`)}${head&&all&&html`<div class="caps" style="margin-top:12px">With all five</div>${together(b).map(e=>html`<p><${Words}>${e}<//></p>`)}`}`}
/** Words that lie on a pale key when their thing is chosen */
const Named=({on,children})=>html`<span class=${on?'key pale':''}>${children}</span>`
/** One policy, or the picture of a branch: the rim says what can be done with it. label: the room for its name below. all: a narrow branch, its names stand in two lines */
const Policy=part(import.meta.url,'Policy',({n,g,chosen,onChoose,size,x,y,label,all})=>{const s=stateOf(n,g),is=chosen==n,pick=e=>{e.stopPropagation();hover('.').onMouseLeave();onChoose(is?null:n)}   // the card goes: the bar says the same now
  return html`<div data-policy=${n}><div class=${cx('pol',s)} style=${`left:${x-size/2}px;top:${y-size/2}px;width:${size}px;height:${size}px`} onClick=${pick} ...${hover(!is&&(()=>html`<${About} n=${n} g=${g} all=${all}/>`),x>150?'left':'right')}><i class="rim2"/><${Round} picture=${picture('policy',n)} size=${size} /></div>
    ${label&&html`<div class=${cx('polname',!is&&s)} style=${`left:${x-label/2}px;width:${label}px;top:${y+size/2+10}px`} onClick=${pick}><${Named} on=${is}>${all?written(n).replace(' ','\n'):written(n)}<//></div>`}</div>`})
/** The brass wires: every policy hangs on the beam under the name, or below the names of those it needs */
const Wires=part(import.meta.url,'Wires',({b,g,w,h,at})=>{const on=n=>g.adopted.includes(n),line=[],top=y=>y-at.size/2-4,foot=q=>at.y(q.row)+at.size/2+16+18.5*(!at.wide&&q.name.includes(' ')?2:1)
  for(const p of own(b)){const x=at.x(p.column),y=top(at.y(p.row));if(!p.requires.length)line.push([`M${x} ${at.beam}V${y}`,on(b.name)]);for(const r of p.requires){const q=own(b).find(o=>o.name==r),a=at.x(q.column),c=foot(q),m=y-13,s=Math.sign(x-a);line.push([a==x?`M${a} ${c}V${y}`:`M${a} ${c}V${m-7}Q${a} ${m} ${a+7*s} ${m}H${x-7*s}Q${x} ${m} ${x} ${m+7}V${y}`,on(r)])}}
  return html`<svg class="abs" width=${w} height=${h} style="left:0;top:0;filter:drop-shadow(0 2px 1px #000b);pointer-events:none"><path d=${`M18 ${at.beam}H${w-18}`} stroke=${on(b.name)?'#c9b283':'#85744f'} stroke-width="2.4"/>${line.sort((a,b)=>a[1]-b[1]).map(([d,lit])=>html`<path d=${d} fill="none" stroke=${lit?'#c9b283':'#85744f'} stroke-width="2.4"/>`)}</svg>`})
/** A branch in full */
const Branch=part(import.meta.url,'Branch',({b,g,x,y,w,h,...on})=>{const at=layout(b,w),n=have(b,g),open=g.adopted.includes(b.name),s=at.wide?84:70,m=at.beam/2
  return html`<${Well} class="branch" plain kind=${open?'enamel-violet':'leather-violet'} x=${x} y=${y} w=${w} h=${h}>
    <div class="top" style=${`height:${at.beam}px`} onClick=${()=>on.onChoose(on.chosen==b.name?null:b.name)}><div class="words" style=${`left:${s+34}px;top:0;height:${at.beam-4}px;justify-content:center`}><div class="title" style=${`font-size:${at.wide?25:21}px`}><${Named} on=${on.chosen==b.name}>${b.name}<//></div><div class=${cx('state',open?'culture':'quiet')}>${shut(b,g)||(n==5?'Complete':open?`${n} of 5`:'Not opened yet')}</div></div></div>
    <${Wires} b=${b} g=${g} w=${w} h=${h} at=${at}/><${Policy} n=${b.name} g=${g} ...${on} all=${!at.wide} size=${s} x=${s/2+16} y=${m}/>${own(b).map(p=>html`<${Policy} n=${p.name} g=${g} ...${on} all=${!at.wide} size=${at.size} x=${at.x(p.column)} y=${at.y(p.row)} label=${at.dx*2-4}/>`)}
    ${at.wide&&html`<div class="all"><div class="caps" style="margin-bottom:2px">With all five</div>${together(b).map((e,i)=>html`${i>0&&' · '}<${Words}>${e}<//>`)}</div>`}<//>`})
/** A closed or complete branch, or one there was no room for: picture, name, and how it stands */
const Quiet=part(import.meta.url,'Quiet',({b,g,x,w,open,onClick})=>{const no=shut(b,g);return html`<div class=${cx('quietone',no&&'shut')} style=${`left:${x}px;top:574px;width:${w}px`} onClick=${onClick}><div class=${cx('pol',!no&&stateOf(b.name,g))} style="width:62px;height:62px;margin-left:4px"><i class="rim2"/><${Round} picture=${picture('policy',b.name)} size=62/></div>
  <div><div class="name"><${Named} on=${open}>${b.name}<//></div><div class="state">${no?no.replace('From the ',''):have(b,g)==5?'Complete':g.adopted.includes(b.name)?`${have(b,g)} of 5`:'Not opened yet'}</div></div></div>`})
/** state: '' | ready | later, see data/culture.js */
const Policies=({state})=>{const[g,setG]=useState(()=>state?policies[state]:{...policies[''],saved:now().policy.have}),[chosen,choose]=useState(null),[look,lookAt]=useState(null)
  const adopt=()=>{const adopted=[...g.adopted,chosen];setG({...g,adopted,saved:g.saved-g.need,need:costOf(adopted,g.cities)});choose(null)},turns=Math.ceil((g.need-g.saved)/g.each)
  const going=branches.filter(b=>!shut(b,g)&&have(b,g)<5),begun=b=>g.adopted.includes(b.name),most=[...going.filter(begun),...going.filter(b=>!begun(b))].slice(0,5),large=branches.filter(b=>most.includes(b)),   // five have room for their names. Are there more, those not opened yet wait below
    quiet=branches.filter(b=>!large.includes(b)),w=widthOf(large.length),left=(1552-large.length*w-(large.length-1)*GAP)/2,q=Math.min(260,1524/quiet.length),start=(1552-quiet.length*q)/2
  const seen=quiet.findIndex(b=>b.name==look),show=n=>{lookAt(n);choose(null)};useEscape(seen>=0||!!chosen,()=>show(null))
  return html`<${Screen} title="Policies" desk="leather-violet" side=${html`<${Amount} of="culture" size=22>+${g.each} each turn<//>`}>
    ${large.map((b,i)=>html`<${Branch} key=${b.name} b=${b} g=${g} x=${left+i*(w+GAP)} y=14 w=${w} h=${H} chosen=${chosen} onChoose=${choose}/>`)}
    ${quiet.map((b,i)=>html`<${Quiet} b=${b} g=${g} x=${start+i*q} w=${q} open=${i==seen} onClick=${()=>show(i==seen?null:b.name)}/>`)}
    ${seen>=0&&html`<div class="abs" style="left:0;right:0;top:0;height:570px;background:#04050a99" onClick=${()=>show(null)}/><${Board} x=${Math.max(14,Math.min(1552-14-517,start+(seen+.5)*q-258))} y=2 w=517 h=568><${Branch} b=${quiet[seen]} g=${g} x=9 y=9 w=499 h=550 chosen=${chosen} onChoose=${choose}/><//>`}
    <${ChoiceBar} left=236 file=${chosen&&picture('policy',chosen)} name=${chosen} lines=${chosen?lines(find(chosen).p):[]} empty=${turns>0?`The next policy in ${turns} turns`:'Choose a policy'} button="Adopt" why=${chosen?why(chosen,g):turns>0?`The next policy in ${turns} turns`:'Choose a policy first'} onDo=${adopt}>
      <div class="abs" style="left:24px;top:17px"><${Amount} of="culture" size=24 plain style="font-size:18px">${g.saved.toLocaleString('en')} of ${g.need.toLocaleString('en')}<//></div><${Bar} x=24 y=52 w=186 part=${Math.min(1,g.saved/g.need)} tone="violet"/><//><//><${TopBar} have=${state=='later'?late:g.turn||{}}/>`}
export default ({state})=>html`<${Policies} key=${state} state=${state}/>`
