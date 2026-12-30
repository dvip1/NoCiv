// Talking to an empire or a city-state. Its banner hangs at the left, beside it what its leader says, how they feel about you and why, and what you can do.
// state = the key of an empire (data/game.js) or city-state (data/diplomacy.js), "war" (declaring war on Japan), "citystate" or "nobody"
import {html,css,part,cx,go,useState,useEscape,art,signed as minus} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Banner} from '../ui/banner.js'
import {Screen} from '../ui/screen.js'
import {TopBar} from '../hud/topbar.js'
import {Board,Well,Nameplate} from '../ui/board.js'
import {Button} from '../ui/button.js'
import {Bar} from '../ui/control.js'
import {Nation,Amount,Good,Disc} from '../ui/disc.js'
import {Round} from '../ui/ring.js'
import {Thing,flatOf} from '../ui/thing.js'
import {nations,met,empire,now as today} from '../data/game.js'
import {rules,find} from '../data/rules.js'
import {relations,levels,demands,cityStates,friendAt,allyAt,gifts,tribute} from '../data/diplomacy.js'
css`
.court{position:absolute;inset:0;background:radial-gradient(ellipse 520px 560px at 300px 250px,#8a6a3a4d,#0000 100%)}
.speech{position:absolute;font-size:38px;line-height:1.16;font-weight:400;color:#f3ead6;text-shadow:0 2px 3px #000;text-wrap:balance}.speech.long{font-size:31px}.said{display:flex;align-items:center}
.badges{position:absolute;left:0;top:0;width:92px;height:767px}
.badges .tab{position:absolute;left:5px;width:92px;height:74px}
.citybadge{position:absolute;border-radius:50%;background:#14171c;cursor:pointer;box-shadow:inset 0 0 0 2.5px #877654,0 0 0 1px #05070a,0 4px 9px #000c}.citybadge i{position:absolute;inset:21%;-webkit-mask:var(--m) center/contain no-repeat;mask:var(--m) center/contain no-repeat}
.citybadge .mood{inset:auto auto 0 1px;width:14px;height:14px;border-radius:50%;border:1.5px solid #877654;-webkit-mask:none;mask:none}
.reason{display:flex;align-items:center;gap:16px;height:54px;font-size:18.5px}.reason .key{width:64px;height:40px;font-size:20px;font-weight:600;display:flex;align-items:center;justify-content:center;flex:none;text-shadow:0 1px 1px #000}
.reason+.reason:before{content:"";position:absolute;left:80px;right:14px;height:1px;margin-top:-54px;background:linear-gradient(90deg,#8f816388,#8f816300)}
/* our own things in a brass rim lie on paler leather, or iron would be lost in it */
.own .round .in{background-color:#54452f!important}
.seamline{position:absolute;width:2px;background:linear-gradient(#0000,#8f8163 12%,#8f8163 88%,#0000);box-shadow:1px 0 0 #0009}
.gauge .fillup{position:absolute;top:0;height:8px;border-radius:3px;box-shadow:inset 0 1px 0 #fff4}.gauge b{position:absolute;top:15px;transform:translateX(-50%);font-weight:500;font-size:var(--s);color:var(--quiet);white-space:nowrap}.gauge b.here{color:var(--text)}
.gauge i.mark{position:absolute;top:-4px;width:2px;height:16px;background:#cdb98c;box-shadow:0 0 0 1px #0008}.gauge .knob{position:absolute;top:-10px;width:28px;height:28px;margin-left:-14px;background:url(art/pieces/knob.png) center/100%;filter:drop-shadow(0 3px 3px #000a);transition:left .3s}
.treaty{display:flex;align-items:center;gap:14px;height:70px}.treaty .second{color:var(--quiet);font-size:15px;margin-top:2px}
.follows{display:flex;align-items:center;gap:18px;height:68px;font-size:18px}.follows .pic{width:56px;display:flex;justify-content:center;flex:none}.follows .second{color:#d6bdb4;font-size:16px;margin-top:2px}
`
/** What was done while the page is open: war declared, offers sent, what was said last, the offer of Egypt accepted. What it costs goes off `empire`, so that the strip shows it on every screen */
export const done={war:{},asked:{},influence:{},pledged:{},words:null,deal:false}
export const atWar=id=>done.war[id]??(relations[id]||{}).war
const opinionOf=id=>done.war[id]&&!relations[id].war?[[-20,'You declared war on us!'],...relations[id].opinion.filter(o=>!/Years|friendship/.test(o[1])),...(relations[id].friendship?[[-40,'Your so-called “friendship” is worth nothing.']]:[])]:relations[id].opinion
const influenceOf=id=>atWar(id)?-60:cityStates[id].influence+(done.influence[id]||0)
const lampOf=id=>atWar(id)?'war':cityStates[id]?'neutral':nations[id].mood
const nameOf=id=>(nations[id]||cityStates[id]).name
const betweenOf=id=>atWar(id)&&!relations[id].war?[[['own','sword'],'War','You declared it this turn']]:[...relations[id].between,...id=='egypt'&&done.deal?[[['own','tusks'],'They give you ivory','For 2 horses, 30 turns left']]:[]]

/** The round sign of an empire or a city-state, wherever one of them is named */
export const Badge=part(import.meta.url,'Badge',({of,size=52,x,y,mood,tip,onClick})=>{if(nations[of])return html`<${Nation} of=${of} size=${size} x=${x} y=${y} mood=${mood} tip=${tip} onClick=${onClick}/>`
  const LAMP={war:'#e8745c,#7c1f17',neutral:'#8fd46a,#2f6b23'};return html`<div class="citybadge" style=${(x!=null?`left:${x-size/2}px;top:${y-size/2}px;`:'position:relative;flex:none;')+`width:${size}px;height:${size}px`} onClick=${onClick} ...${hover(tip,'right')}><i style=${`background:${cityStates[of].colour};--m:url(art/${flatOf('citystate',cityStates[of].type)})`}/>${mood&&html`<i class="mood" style=${`background:radial-gradient(circle at 50% 20%,${LAMP[mood]})`}/>`}</div>`})
/** Everybody you know. The one you talk to lies on bone */
const Known=part(import.meta.url,'Known',({now})=>{const states=Object.keys(cityStates),at=(i,s)=>58+i*82+(s?met.length*82+14:0);return html`<${Board} class="badges">
  ${[...met,...states].map((id,i)=>{const s=i>=met.length,y=at(s?i-met.length:i,s);return html`${id==now&&html`<${Well} kind="bone" class="tab" y=${y-37}/>`}<${Badge} of=${id} size=${s?50:58} x=46 y=${y} mood=${lampOf(id)} tip=${`${nameOf(id)}, ${s?cityStates[id].type+' city-state, ':''}${atWar(id)?'at war with you':'at peace'}`} onClick=${()=>go('diplomacy/'+id)}/>`})}
  <div class="wire abs" style=${`left:14px;width:64px;top:${at(0,true)-49}px`}/><//>`})
/** What the leader says, always at the same place next to the banner */
const Speech=part(import.meta.url,'Speech',({children})=>html`<div class=${cx('speech said',children.length>60&&'long')} style="left:496px;top:44px;width:1020px;height:116px">“${children}”</div>`)

/** How much they like you, or your influence: a brass rail with a knob. marks = [[value,'Word'],…] */
const Gauge=part(import.meta.url,'Gauge',({x,y,w,value,then,min,max,marks})=>{const at=v=>Math.max(0,Math.min(1,(v-min)/(max-min)))*w,z=at(Math.max(min,0)),v=at(value);return html`<div class="gauge rail abs" style=${`left:${x}px;top:${y}px;width:${w}px;height:10px`}>
  ${then!=null&&html`<div class="fillup" style=${`left:${Math.min(v,at(then))-4}px;width:${Math.abs(at(then)-v)}px;top:-3px;background:linear-gradient(#e9f7cf,#a9d67f)`}/>`}
  <div class="fillup" style=${`left:${Math.min(z,v)-4}px;width:${Math.abs(v-z)}px;top:-3px;background:linear-gradient(${value<0?'#e0705a,#96301f':'#93cf5d,#4f8c2c'})`}/>
  ${marks.map(([m,word,here])=>html`${word!==''&&html`<b class=${here?'here':''} style=${`left:${at(m)-4}px`}>${word}</b>`}`)}${marks.filter(m=>m[2]!==undefined&&m[3]!==false).map(([m])=>html`<i class="mark" style=${`left:${at(m)-5}px`}/>`)}
  <div class="knob" style=${`left:${v-4}px`}/></div>`})
const Reason=part(import.meta.url,'Reason',({n,words})=>html`<div class="reason"><span class=${'key '+(n>0?'green':'red')}>${minus(n)}</span><span>${words}</span></div>`)
const Own=({name,size})=>html`<span class="own"><${Round} picture=${`diplomacy/${{sword:'blade',horseshoe:'horseshoe1'}[name]||name}.webp`} size=${size} zoom=${name=='horseshoe'?104:88}/></span>`
const Between=part(import.meta.url,'Between',({picture:[kind,name],title,second})=>html`<div class="treaty">${kind=='nation'?html`<${Badge} of=${name} size=46/>`:html`<${Own} name=${name} size=52/>`}<div><div class="name">${title}</div><div class="second">${second}</div></div></div>`)

/** How an empire feels about you and why, and what is agreed between you. The words stand straight on the walnut, and the board is the same for everybody */
const Feelings=part(import.meta.url,'Feelings',({id})=>{const list=[...opinionOf(id)].sort((a,b)=>Math.abs(b[0])-Math.abs(a[0])),sum=list.reduce((a,o)=>a+o[0],0),war=atWar(id),between=betweenOf(id)
  const level=(levels.find(([to],i)=>i<3?sum<=to:sum<to)||levels[6])[1],word=war&&sum>-80?'Enemy':level
  return html`<${Board} x=500 y=180 w=1026 h=456 screws="tl tr bl br"><div class="abs" style="left:30px;top:22px;font-size:28px;font-weight:500">${word}</div><div class=${'abs num '+(sum<0?'bad':'good')} style="left:560px;width:86px;text-align:right;top:22px;font-size:28px">${minus(sum)}</div>
    <${Gauge} x=34 y=78 w=608 value=${sum} min=-100 max=100 marks=${[[-80,'Unforgivable'],[-40,'Enemy',0],[0,'Neutral'],[40,'Friend',0],[80,'Ally',0]]}/>
    <div class="abs" style="left:30px;width:616px;top:142px">${list.map(([n,w])=>html`<${Reason} n=${n} words=${w}/>`)}</div>
    ${war&&html`<div class="abs small" style="left:32px;bottom:24px">At war they stay an enemy, whatever the number.</div>`}
    <i class="seamline" style="left:678px;top:24px;bottom:24px"/>
    <div class="caps abs" style="left:708px;top:29px">Between you</div><div class="abs" style="left:704px;right:16px;top:62px">${between.map(([p,t,s])=>html`<${Between} picture=${p} title=${t} second=${s}/>`)}${!between.length&&html`<div class="quiet" style="margin:6px 4px">Peace. Nothing is agreed yet.</div>`}</div>
    ${relations[id].capitalSeen&&html`<div class="abs row" style="left:706px;bottom:24px;gap:14px;cursor:pointer" onClick=${()=>go('map')} ...${hover('Go to '+find(rules.nations,nameOf(id)).cities[0])}><${Disc} icon="world" size=48/><span class="name">Show on the map</span></div>`}<//>`})
/** The row of what you can do. ask = asks first, before something that can't be taken back */
const Actions=part(import.meta.url,'Actions',({id,again,open,setOpen})=>{const r=relations[id],war=atWar(id),sent=k=>done.asked[id+k],send=k=>{done.asked[id+k]=true;setOpen(null);again()},wait='Waiting for their answer'
  const fresh=done.war[id]&&!r.war,E=war?1282:1342   // where the row of dark keys ends, the main button follows
  return html`<div>${!war&&html`<${Button} big tone="red" x=500 y=668 w=156 style="padding:0" onClick=${()=>setOpen('war')}>Declare war<//>`}
    <div class="row abs" style=${`right:${1552-E}px;top:668px;gap:10px`}>
    ${!war&&!r.friendship&&html`<${Button} tone="dark" h=46 why=${sent('f')&&wait} tip="Declaration of friendship, 30 turns. They answer on their turn" onClick=${()=>send('f')}>Offer friendship<//>`}
    ${!war&&html`<${Button} tone="dark" h=46 why=${r.friendship?'Both of you have to know Education first':'Needs a declaration of friendship, and both of you have to know Education'}>Research agreement<//>`}
    ${!war&&!r.friendship&&html`<${Button} tone="dark" h=46 why=${sent('d')&&'You have denounced them. It lasts 30 turns'} onClick=${()=>setOpen(open=='denounce'?null:'denounce')}>Denounce<//>`}
    <${Button} tone="dark" h=46 onClick=${()=>setOpen(open=='demands'?null:'demands')}>Demands<//></div>
    ${war?html`<${Button} big x=1296 y=668 w=230 style="padding:0" onClick=${()=>go('trade/'+id)} why=${fresh&&'War was declared recently. Peace can be negotiated in 10 turns'}>Negotiate peace<//>`
      :html`<${Button} big x=1356 y=668 w=170 onClick=${()=>go('trade/'+id)}>Trade<//>`}
    ${open=='demands'&&html`<${Board} x=${E-420} y=446 w=420 h=206>${demands.map(([words],i)=>html`<${Button} tone="dark" x=14 y=${14+i*61} w=392 h=52 style="justify-content:flex-start" why=${sent('q'+i)&&wait} onClick=${()=>send('q'+i)}>“${words}”<//>`)}<//>`}
    ${open=='denounce'&&html`<${Board} x=${E-520} y=506 w=400 h=146><div class="title abs" style="left:20px;top:16px">Denounce ${nameOf(id)}?</div><div class="abs" style="left:20px;top:49px">For 30 turns. They will like you less.</div><${Button} tone="dark" x=16 y=92 w=176 h=40 onClick=${()=>setOpen(null)}>Not now<//><${Button} x=208 y=92 w=176 h=40 onClick=${()=>send('d')}>Denounce<//><//>`}</div>`})

/** What a war would mean, before it is declared (getDeclareWarButtonText in DiplomacyScreen.kt, and DeclareWar.kt) */
const follows=id=>{const r=relations[id],n=nameOf(id),out=[],sword=['own','sword'];if(cityStates[id]){const c=cityStates[id];if(c.ally)out.push([['nation',c.ally],`${nameOf(c.ally)} is its ally`,'It will not like this']);out.push([-60,'Your influence falls to −60','However much it is now'])}
  else{if(r.ally)out.push([['nation',r.ally],`${nameOf(r.ally)} will join them in the war`,`It is the ally of ${n}`]);if(r.friendship)out.push([-40,'You break your declaration of friendship',`−40 with ${n}, −20 with everybody else you know`]);if(r.trade)out.push([['own','horseshoe'],'Your trade ends',`${n} stops paying you ${r.trade}`]);if(id=='egypt'&&done.deal)out.push([['own','tusks'],'Your trade ends',`${n} stops giving you ivory`])
    out.push([-20,`${n} won’t forget it`,'And the years of peace no longer count'])}
  out.push([-5,`Everybody who gets on with ${n}`,'Likes you less, as a warmonger']);out.push([sword,'10 turns of war at least','Before that nobody talks about peace']);return out}
const War=part(import.meta.url,'War',({id,onNo,onYes})=>{const list=follows(id),h=Math.min(82,412/list.length);return html`<div><div class="speech said" style="left:500px;top:44px;height:116px">Declare war on ${nameOf(id)}?</div>
  <${Board} x=500 y=180 w=1026 h=456><${Well} kind="leather-red" x=14 y=14 w=998 h=428><img src="art/diplomacy/blade.webp" width="440" height="330" style="position:absolute;right:26px;top:49px;filter:drop-shadow(8px 12px 8px #000b)"/><div style=${`padding:${(428-h*list.length)/2}px 34px 0`}>${list.map(([p,t,s])=>html`<div class="follows" style=${`height:${h}px`}><div class="pic">${typeof p=='number'?html`<span class="key red mid num" style="width:62px;height:40px;font-size:20px">${minus(p)}</span>`:p[0]=='nation'?html`<${Badge} of=${p[1]} size=54/>`:html`<${Own} name=${p[1]} size=56/>`}</div><div><div style="font-size:20px;font-weight:500">${t}</div><div class="second">${s}</div></div></div>`)}</div><//><//>
  <${Button} big tone="dark" x=500 y=668 w=240 onClick=${onNo}>Not now<//><${Button} big tone="red" x=1286 y=668 w=240 onClick=${onYes}>Declare war<//></div>`})

/** A city-state: your influence, what it brings, what it asks for, gifts */
const CityState=part(import.meta.url,'CityState',({id,again,setOpen})=>{const c=cityStates[id],[look,setLook]=useState(null),now=influenceOf(id),war=atWar(id),gold=today().gold,ally=!c.ally&&now>=allyAt,friend=!ally&&now>=friendAt
  const word=war?'At war':ally?'Ally':friend?'Friend':'Neutral',need=war?'':now<friendAt?`${friendAt-now} more to be its friend`:ally?'':c.ally?`${nameOf(c.ally)} has ${c.allyInfluence}: you need more than that`:`${allyAt-now} more to be its ally`
  const give=([g,i])=>{empire.gold-=g;done.influence[id]=(done.influence[id]||0)+i;setLook(null);again()},pledged=done.pledged[id]
  const Brings=({title,what:[good,words],on,more,x})=>html`<div class="abs" style=${`left:${x}px;top:132px;width:292px`}><div class="caps" style=${on?'color:var(--good)':''}>${title}</div><div class="row" style="gap:11px;margin-top:10px;font-size:19px;font-weight:500">${good?html`<${Good} of=${good} size=30/>`:html`<${Thing} kind="unit" name="Warrior" size=40/>`}${words}</div>${more&&html`<div class="row" style="gap:11px;margin-top:8px">${c.has.map(h=>html`<${Thing} kind="resource" name=${h} size=36/><span>Its ${h.toLowerCase()}</span>`)}</div>`}</div>`
  return html`<div><div class="speech" style="left:500px;top:60px">${c.type} city-state</div><div class="abs" style="left:502px;top:112px;font-size:18px;color:#d9c7a3">${c.personality} by nature. ${c.ally?`Ally of ${nameOf(c.ally)}`:'Nobody’s ally'}${pledged?'. Under your protection':''}</div>
  <${Board} x=500 y=180 w=1026 h=456><div class="abs" style="left:30px;top:20px;font-size:28px;font-weight:500">${word}</div><div class="abs quiet" style="left:152px;top:29px">${need}</div><div class=${'abs num '+(now<0?'bad':'')} style="left:560px;width:86px;text-align:right;top:20px;font-size:28px">${now<0?minus(now):now}</div>
    <${Gauge} x=34 y=72 w=608 value=${now} then=${look&&now+look} min=${now<0?-60:0} max=${now<0?60:Math.max(90,now+20)} marks=${[[0,'0'],[friendAt,'30, friend',0],[allyAt,'60, ally',0]]}/>
    <${Brings} x=30 title="As a friend" what=${c.friend} on=${friend}/><${Brings} x=346 title="As your ally" what=${c.allied} on=${ally} more/><i class="seamline" style="left:678px;top:22px;height:216px"/>
    <div class="caps abs" style="left:708px;top:27px">It asks for</div>${c.quest?html`<div class="abs row" style="left:706px;top:60px;gap:13px"><${Badge} of=${c.quest.who} size=46/><span style="font-size:19px;font-weight:500">${c.quest.title}</span></div><div class="abs" style="left:708px;right:24px;top:120px;line-height:1.35">${c.quest.words}</div>
      <${Bar} x=708 y=202 w=210 part=${c.quest.done/c.quest.of} tone="amber"/><div class="abs num" style="left:934px;top:197px">${c.quest.done} of ${c.quest.of}</div>`:html`<div class="abs quiet" style="left:708px;top:62px">Nothing at the moment.</div>`}
    <${Well} x=14 y=250 w=998 h=192 plain><div class="caps abs" style="left:18px;top:14px">Give it gold</div><div class="abs small" style="right:18px;top:14px">Influence falls by ${c.falls} each turn</div>
      ${gifts.map((g,i)=>{const no=war?'You are at war':g[0]>gold&&`Not enough gold: you have ${gold}, it costs ${g[0]}`;return html`<div class="abs" style=${`left:${18+i*328}px;top:30px;width:306px;height:148px`} onMouseEnter=${()=>!no&&setLook(g[1])} onMouseLeave=${()=>setLook(null)}><img src=${`art/diplomacy/coins${i+1}.webp`} style=${`position:absolute;left:${[24,12,4][i]}px;bottom:28px;height:${[84,104,114][i]}px;${no?'filter:brightness(.5) grayscale(.4)':''}`}/>
        <div class="abs num" style=${`left:166px;top:46px;font-size:19px;${no?'color:var(--off)':'color:var(--good)'}`}>+${g[1]} influence</div><${Button} x=0 y=106 w=306 h=42 icon="gold" why=${no} onClick=${()=>give(g)}>${g[0]}<//></div>`})}<//><//>
  ${!war&&html`<${Button} big tone="red" x=500 y=668 w=156 style="padding:0" onClick=${()=>setOpen('war')}>Declare war<//>`}
  <div class="row abs" style="right:26px;top:668px;gap:12px"><${Button} big tone="dark" why=${war?'You are at war':`They don’t fear you: their willingness is ${minus(tribute.willing)}, it has to be 0`}>Demand ${tribute.gold} gold<//>
  ${war?html`<${Button} big why="War was declared recently. Peace can be negotiated in 10 turns">Negotiate peace<//>`:html`<${Button} big tone="dark" why=${pledged&&'You can revoke your protection in 10 turns'} tip="Who attacks it, angers you. Your influence rests at 10 instead of 0" onClick=${()=>{done.pledged[id]=true;again()}}>${pledged?'Under your protection':'Pledge to protect'}<//>`}</div></div>`})

const Nobody=part(import.meta.url,'Nobody',()=>html`<div><div class="abs" style=${`left:606px;top:0;width:340px;height:210px;background:${art('diplomacy/pole.webp')} top/340px 600px no-repeat`}/><div class="speech" style="left:0;width:1552px;top:322px;text-align:center">You haven’t met anyone yet</div><div class="abs quiet" style="left:0;width:1552px;top:384px;text-align:center;font-size:19px">Empires and city-states hang their banners here once your units have seen them.</div>
  <${Button} big x=666 y=452 w=220 onClick=${()=>go('map/unit')}>Find my scout<//></div>`)
export default ({state})=>{const id=state=='war'?'japan':state=='citystate'?'geneva':state||'egypt',[open,setOpen]=useState(null),[at,setAt]=useState(state),[,draw]=useState(0),again=()=>draw(n=>n+1)
  useEscape(!!open&&open!='no',()=>setOpen(null))
  if(at!=state){setAt(state);setOpen(null)}if(done.words&&done.words[0]!=id)done.words=null
  if(id=='nobody')return html`<${Screen} title="Diplomacy" desk="leather-brown"><${Nobody}/><//><${TopBar}/>`
  const asking=!done.words&&(open=='war'||(state=='war'&&open!='no')),speaks=nations[id]&&find(rules.nations,nameOf(id)),line=speaks&&(done.words?done.words[1]:atWar(id)||opinionOf(id).reduce((a,o)=>a+o[0],0)<=-40?speaks.hate:speaks.neutral)
  const declare=()=>{done.war[id]=true;if((relations[id]||{}).ally)done.war[relations[id].ally]=true;if(speaks)done.words=[id,speaks.attacked];setOpen('no');if(state=='war')go('diplomacy/'+id)}
  return html`<${Screen} title="Diplomacy" desk="leather-brown"><div class="court"/><${Banner} of=${id} x=126/><${Known} now=${id}/>
    <${Nameplate} x=166 y=622 w=260 h=46 style="font-size:19px"><div class="mid" style="height:30px">${nations[id]?nations[id].leader:nameOf(id)}</div><//><div class="abs" style="left:126px;width:340px;top:680px;text-align:center;font-size:18px;color:#d9c7a3">${nations[id]?nameOf(id):''}</div>
    ${asking?html`<${War} id=${id} onNo=${()=>state=='war'?go('diplomacy/'+id):setOpen(null)} onYes=${declare}/>`
      :nations[id]?html`<${Speech}>${line}<//><${Feelings} id=${id}/><${Actions} id=${id} again=${again} open=${open} setOpen=${setOpen}/>`:html`<${CityState} id=${id} again=${again} setOpen=${setOpen}/>`}<//>
    <${TopBar}/>`}
