// Trading with an empire. What each side gives lies on a pair of scales, what else it has waits at the outer edges: a click puts it on the scales, or takes it off.
// state = '' (with Egypt) | the key of another empire | "offer": Egypt makes an offer, and you have to answer.
// The scales only tell what the game tells (TradeTable.kt): nobody knows beforehand what the others think, so they swing. After "Suggest a fair deal" they stand level,
// and from then on they lean when you add or take away. The scales and what lies on them are made by make/diplomacy.py.
import {html,css,part,cx,go,back,useState} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Board} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Slider,Scroll} from '../ui/control.js'
import {Row} from '../ui/row.js'
import {Banner} from '../ui/banner.js'
import {Badge,done,atWar} from './diplomacy.js'
import {nations,me,empire,now} from '../data/game.js'
import {goods,table,relations,lasts} from '../data/diplomacy.js'
css`
@property --lean{syntax:'<angle>';inherits:true;initial-value:0deg}
.balance{position:absolute;left:776px;top:104px;width:0;height:0;--lean:0deg;transition:--lean 1.1s cubic-bezier(.3,1.7,.5,1)}.balance.swings{animation:swing 5s ease-in-out infinite}
@keyframes swing{0%,100%{--lean:-1.6deg}50%{--lean:1.6deg}}@media(prefers-reduced-motion:reduce){.balance.swings{animation:none}}
.balance>*{position:absolute}.balance .stand{left:-130px;top:-64px;filter:drop-shadow(14px 12px 12px #000a)}.balance .beam{left:-340px;top:-40px;transform-origin:340px 40px;transform:rotate(var(--lean));filter:drop-shadow(8px 14px 8px #0009)}
.balance .pan{width:330px;height:320px;top:-14px;background:url(art/diplomacy/scales-pan.webp) center/100% 100%;filter:drop-shadow(10px 22px 14px #000b)}.balance .pan.ours{left:-165px;transform:translate(calc(-300px*cos(var(--lean))),calc(-300px*sin(var(--lean))))}.balance .pan.theirs{left:-165px;transform:translate(calc(300px*cos(var(--lean))),calc(300px*sin(var(--lean))))}
.lying{position:absolute;transform:translateX(-50%);cursor:pointer;filter:drop-shadow(0 5px 3px #0009);transition:filter .12s}.lying:hover{filter:brightness(1.18) drop-shadow(0 5px 3px #0009)}
.pack{display:flex;align-items:center;gap:12px;padding:0 6px 0 14px;height:58px}.pack .words{flex:1;min-width:0}.pack .second{font-size:var(--s);color:var(--quiet);margin-top:1px;white-space:nowrap}
.pack+.pack:before{content:"";position:absolute;left:14px;right:14px;height:1px;margin-top:-58px;background:linear-gradient(90deg,#8f816388,#8f816300)}
.pack.gold{height:88px;flex-wrap:wrap;align-content:center;gap:4px 12px}.off{width:30px;height:30px;color:#a7b0b6;cursor:pointer;font-size:20px;display:flex;align-items:center;justify-content:center}.off:hover{color:#fff}
.step{width:34px;height:30px;display:flex!important;align-items:center;justify-content:center;font-size:20px;font-weight:600;line-height:1}.step:hover{filter:brightness(1.3)}
`
const money=g=>g.kind=='gold'||g.kind=='turn'
/** The thing itself, as it lies on the scales. What has none of its own is shown by its picture */
const PILE=n=>n<=120?['coins1',110,80]:n<=280?['coins2',140,110]:['coins3',180,140]
const LOOK={turn:['purse',160,120],war:['sword',210,110],peace:['treaty',170,100],Ivory:['tusks',170,120],Copper:['copper',130,100],Salt:['salt',140,110],Silk:['silk',150,90]}
const lookOf=(g,n)=>g.kind=='gold'?PILE(n):g.name=='Horses'?(n>1?['horseshoe',150,90]:['horseshoe1',90,90]):LOOK[g.kind]||LOOK[g.name]
/** The same thing in a brass rim, for the lists */
const pictureFor=g=>`diplomacy/${g.kind=='gold'?'coins2':g.kind=='war'?'blade':lookOf(g,1)[0]}.webp`
const Lying=part(import.meta.url,'Lying',({g,n,x,size,onClick})=>{const l=lookOf(g,n),tip=`${g.name}${n>1||money(g)?': '+n:''}`;return html`<img class="lying" src=${`art/diplomacy/${l[0]}.webp`} style=${`left:${x}px;bottom:${26-26*size}px;width:${l[1]*size}px;height:${l[2]*size}px`} onClick=${onClick} ...${hover(tip)}/>`})
const Pan=part(import.meta.url,'Pan',({side,on,take})=>{const w=on.map(([g,n])=>lookOf(g,n)[1]),k=Math.min(1.12,300/w.reduce((a,b)=>a+b,1)*1.12);let x=165-w.reduce((a,b)=>a+b,0)*k*.86/2;return html`<div class=${'pan '+side}><div class="abs" style="left:0;right:0;top:0;height:300px">${on.map(([g,n],i)=>{const m=x+w[i]*k*.43;x+=w[i]*k*.86;return html`<${Lying} g=${g} n=${n} x=${m} size=${k} onClick=${()=>take&&take(g)}/>`})}</div></div>`})
/** lean: degrees, minus is down at the left (you give more). null: nobody knows, they swing */
const Scales=part(import.meta.url,'Scales',({lean,ours,theirs,takeOurs,takeTheirs})=>html`<div class=${cx('balance',lean==null&&'swings')} style=${lean!=null?`--lean:${lean}deg`:''}>
  <img class="stand" src="art/diplomacy/scales-stand.webp" width="260" height="500"/><${Pan} side="ours" on=${ours} take=${takeOurs}/><${Pan} side="theirs" on=${theirs} take=${takeTheirs}/><img class="beam" src="art/diplomacy/scales-beam.webp" width="680" height="190"/></div>`)

const when=g=>g.kind=='turn'||g.kind=='luxury'||g.kind=='strategic'?`For ${lasts} turns`:g.kind=='gold'?'At once':g.kind=='peace'?'10 turns for certain':'At once'
/** One line of what a side gives. Gold has a rail and two keys */
const keep=(g,n)=>g.have>n||money(g)?`You keep ${g.have-n}`:g.kind=='luxury'?'You keep none: −4 happiness':'You keep none'
const Pack=part(import.meta.url,'Pack',({g,n,set,own})=>{const step=g.kind=='gold'?10:1,left=own!=null&&(g.kind=='peace'?null:own);if(money(g)&&set)return html`<div class="pack gold"><div class="words"><span class="name gold">${n}${g.kind=='turn'?' gold each turn':' gold'}</span></div><span class="small">of ${g.have}</span><i class="off" style="font-style:normal" onClick=${()=>set(0)} ...${hover('Take it off')}>✕</i>
    <div style="flex-basis:100%"/><button class="key step" onClick=${()=>set(Math.max(step,n-step))}>−</button><${Slider} w=218 value=${n} min=${1} max=${g.have} onChange=${set}/><button class="key step" onClick=${()=>set(Math.min(g.have,n+step))}>+</button></div>`
  return html`<div class="pack"><div class="words"><div class=${'name'+(money(g)?' gold':'')}>${money(g)?`${n} gold${g.kind=='turn'?' each turn':''}`:`${g.name}`}</div><div class="second">${g.kind=='strategic'||g.kind=='luxury'?n+', for '+lasts+' turns':when(g)}${left?`. ${left}`:''}</div></div>${set&&g.kind!='peace'&&html`<i class="off" style="font-style:normal" onClick=${()=>set(0)} ...${hover('Take it off')}>✕</i>`}</div>`})
/** What a side gives, in words, straight on the table under its pan */
const Gives=part(import.meta.url,'Gives',({x,title,list,high,children})=>html`<div class="abs" style=${`left:${x}px;top:450px;width:352px`}><div class="caps" style="padding:0 14px 7px">${title}</div><div class="wire" style="margin:0 14px"/><${Scroll} w=352 h=${high}>${list.length?list:html`<div class="quiet" style="padding:12px 14px">${children}</div>`}<//></div>`)
/** What a side has and doesn't give yet */
const Has=part(import.meta.url,'Has',({who,x,list,put})=>{const high=Math.min(560,58*list.length);return html`<${Board} class="own" x=${x} y=16 w=254 h=${82+high}><div class="row abs" style="left:14px;top:13px;gap:12px"><${Badge} of=${who} size=48/><span class="title">${nations[who].name}</span></div>
  <${Scroll} x=10 y=70 w=236 h=${high}>${list.map(([g,n],i)=>{const no=n<1;return html`<${Row} picture=${pictureFor(g)} size=58 off=${no} last=${i==list.length-1} side=${x>700?'left':'right'} name=${g.name} second=${no?'All on the scales':money(g)?`${n}${g.kind=='turn'?' to give':''}`:g.kind=='war'?`${nations[who].name} joins in`:`${n} to give`} onClick=${()=>!no&&put(g)}
    card=${()=>html`<div class="name">${g.name}</div><div class="small">${when(g)}</div>${g.news&&html`<p class="good">${g.news}</p>`}${g.warn&&html`<p>${g.warn}</p>`}`}/>`})}<//><//>`})

const peace={kind:'peace',name:'Peace treaty',have:1,worth:0}
/** Declarations of war one side could be asked for: on everybody both know and it isn't at war with */
const wars=(who,other)=>Object.keys(relations).filter(id=>id!=who&&id!=other&&!atWar(id)).map(id=>({kind:'war',name:'War on '+nations[id].name,have:1,worth:1e6,warn:'It starts with the deal, and nobody can take it back.'}))
/** What a side has. Yours is what the strip at the top says, and an offer that was accepted counts */
const haveOf=(who,g)=>who==me?(g.kind=='gold'?now().gold:g.name=='Horses'?empire.horses:g.have):who=='egypt'&&done.deal?g.have+(g.kind=='gold'?table.offer.ours.Gold:g.name=='Ivory'?-1:0):g.have
const listOf=(who,other)=>[...goods[who].map(g=>({...g,have:haveOf(who,g)})).filter(g=>g.have>0),...atWar(who==me?other:who)?[peace]:[],...wars(who,other)]
let from=null   // the offer you want to change: the table starts with it
export default ({state})=>{const offer=state=='offer',start=table[state]||{who:state,ours:{},theirs:{}},who=start.who,them=nations[who].name,war=atWar(who),begin=()=>{const s=!offer&&from||start,p=war?{[peace.name]:1}:{},fit=(l,w,o)=>offer?l:Object.fromEntries(listOf(w,o).filter(g=>l[g.name]).map(g=>[g.name,Math.min(l[g.name],g.have)]));from=null;return{ours:{...fit(s.ours,me,who),...p},theirs:{...fit(s.theirs,who,me),...p}}}
  const[deal,setDeal]=useState(begin),[fair,setFair]=useState(null),[none,setNone]=useState(false),[sent,setSent]=useState(false),[answer,setAnswer]=useState(offer&&done.deal),[was,setWas]=useState(state)
  const reset=()=>{setDeal(begin());setFair(null);setNone(false);setSent(false);setAnswer(offer&&done.deal)};if(was!=state){setWas(state);reset()}
  const all=offer?{ours:goods[me],theirs:goods[who]}:{ours:listOf(me,who),theirs:listOf(who,me)},on=side=>all[side].filter(g=>deal[side][g.name]).map(g=>[g,deal[side][g.name]]),left=side=>all[side].filter(g=>g.kind!='peace').map(g=>[g,g.have-(deal[side][g.name]||0)])
  const set=(side,g,n)=>{setDeal(d=>{const l={...d[side],[g.name]:n};if(!n)delete l[g.name];return{...d,[side]:l}});setNone(false);setSent(false)}
  const put=side=>g=>set(side,g,Math.min(g.have,(deal[side][g.name]||0)+(g.kind=='gold'?50:1))),take=side=>g=>g.kind!='peace'&&set(side,g,0)
  const ours=on('ours'),theirs=on('theirs'),worth=l=>l.reduce((a,[g,n])=>a+g.worth*n,0),real=l=>l.filter(([g])=>g.kind!='peace'),empty=!real(ours).length&&!real(theirs).length&&!war
  // what they still lean by: only against the last fair deal, and only if the same things lie there
  const same=fair&&['ours','theirs'].every(s=>[...new Set([...Object.keys(deal[s]),...Object.keys(fair[s])])].every(n=>/^Gold/.test(n)||deal[s][n]==fair[s][n])),off=same?(worth(ours)-worth(theirs)):null
  const lean=empty?0:!real(ours).length&&real(theirs).length?7:real(ours).length&&!real(theirs).length?-7:same?-Math.max(-7,Math.min(7,off/22)):null
  /** "Suggest a fair deal" (TradeFairDealAssistant.kt): it leaves the things alone and changes the gold */
  const suggest=()=>{const d={ours:{...deal.ours},theirs:{...deal.theirs}};delete d.ours.Gold;delete d.ours['Gold each turn'];if(!real(theirs).length||!real(ours).length&&!Object.keys(d.theirs).length)return setNone(true)
    const sum=s=>all[s].reduce((a,g)=>a+(d[s][g.name]||0)*g.worth,0);let gap=sum('theirs')-sum('ours');const side=gap>0?'ours':'theirs',purse=all[side].find(g=>g.kind=='gold'),turn=all[side].find(g=>g.kind=='turn');gap=Math.abs(gap);if(side=='theirs')gap=Math.floor(gap*.85)
    const has=purse.have-(d[side].Gold||0),now=Math.min(has,gap),later=Math.ceil((gap-now)/24);if(later>turn.have||later<0)return setNone(true);if(now)d[side].Gold=(d[side].Gold||0)+now;if(later)d[side]['Gold each turn']=(d[side]['Gold each turn']||0)+later;setDeal(d);setFair(d);setNone(false);setSent(false)}
  const says=sent?html`Offered<br/>${them} decides on its turn`:none?'No fair deal can be found with these things':empty?'Nothing lies on the scales yet':lean==-7&&!same?`A gift: you get nothing for it`:lean==7&&!same?'You give nothing for it':same?(Math.abs(off)<8?'A fair deal':off>0?'You give more than is fair':'You give less than is fair'):`${them} decides on its turn`
  const pack=(side,g,n)=>html`<${Pack} key=${g.name} g=${g} n=${n} own=${side=='ours'?(g.kind=='strategic'||g.kind=='luxury')&&keep(g,n):g.news} set=${v=>set(side,g,v)}/>`,high=Math.min(262,Math.max(...[ours,theirs].map(l=>l.reduce((a,[g])=>a+(money(g)?88:58),0)),58))
  /** The offer is accepted: gold goes at once, horses and ivory for as long as the deal lasts. The strip at the top follows on every screen */
  const accept=()=>{empire.gold-=deal.ours.Gold;empire.horses-=deal.ours.Horses;empire.happiness+=4;done.deal=true;setAnswer(true)}
  if(offer)return html`<${Screen} title="${them} makes an offer" desk="leather-brown"><${Banner} of=${me} x=8 h=468/><${Banner} of=${who} x=1279 h=468/>
    <${Scales} lean=${null} ours=${ours} theirs=${theirs}/>
    ${answer?html`<div class="speech" style="left:276px;width:1000px;top:540px;text-align:center">“Excellent!”</div><div class="abs quiet" style="left:276px;width:1000px;top:596px;text-align:center;font-size:18px">${deal.ours.Gold} gold are paid. The horses and the ivory change hands for ${lasts} turns.</div><${Button} big x=676 y=650 w=200 onClick=${()=>back()}>Farewell<//>`
    :html`<${Gives} x=300 title="You give" high=${high} list=${ours.map(([g,n])=>html`<${Pack} g=${g} n=${n} own=${`You keep ${n<haveOf(me,g)?haveOf(me,g)-n:'none'}`}/>`)}/><${Gives} x=900 title="You get" high=${high} list=${theirs.map(([g,n])=>html`<${Pack} g=${g} n=${n} own=${g.news}/>`)}/>
    <div class="speech long" style="left:276px;width:1000px;top:620px;text-align:center">“${relations[who].asks}”</div>
    <${Button} big x=300 y=690 w=220 tone="dark" tip="It asks again before you end the turn" onClick=${()=>back()}>Decide later<//><${Button} big x=534 y=690 w=220 tone="dark" onClick=${()=>back()}>Refuse<//><${Button} big x=768 y=690 w=250 tone="dark" onClick=${()=>{from=table.offer;go('trade/'+who)}}>Offer something else<//><${Button} big x=1032 y=690 w=220 tone="green" why=${haveOf(me,{kind:'gold'})<deal.ours.Gold&&'Not enough gold'} onClick=${accept}>Accept<//>`}<//><${TopBar}/>`
  return html`<${Screen} title=${`Trade with ${them}`} desk="leather-brown" home=${'diplomacy/'+who}>
    <${Has} who=${me} x=16 list=${left('ours')} put=${put('ours')}/><${Has} who=${who} x=1282 list=${left('theirs')} put=${put('theirs')}/>
    <${Scales} lean=${lean} ours=${ours} theirs=${theirs} takeOurs=${take('ours')} takeTheirs=${take('theirs')}/>
    <${Gives} x=300 title="You give" list=${ours.map(([g,n])=>pack('ours',g,n))} high=${high}>Nothing yet<//><${Gives} x=900 title="You get" list=${theirs.map(([g,n])=>pack('theirs',g,n))} high=${high}>Nothing yet<//>
    <div class=${'abs '+(same&&Math.abs(off)<8?'good':'')} style="left:656px;width:240px;top:566px;height:50px;text-align:center;font-size:18px;font-weight:500;line-height:1.25;display:flex;align-items:center;justify-content:center">${says}</div>
    <${Button} tone="dark" x=656 y=630 w=240 h=44 why=${empty&&'Add something to the trade first'} onClick=${suggest}>Suggest a fair deal<//><${Button} big x=1290 y=692 w=238 h=54 why=${empty&&'Add something to the trade first'} onClick=${()=>setSent(!sent)}>${sent?'Take it back':'Offer trade'}<//><//><${TopBar}/>`}
