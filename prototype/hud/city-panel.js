// The panel at the right of a city: who it is, what it brings, then a list (what it can build, or something else: children), and what it builds now.
import {html,css,part,go,back,useState} from '../ui/base.js'
import {Board,Well,Heading} from '../ui/board.js'
import {Button,Close} from '../ui/button.js'
import {Scroll} from '../ui/control.js'
import {Ring} from '../ui/ring.js'
import {Amount,Good,Disc} from '../ui/disc.js'
import {hover} from '../ui/hover.js'
import {Row} from '../ui/row.js'
import {Queue,rowsHigh} from './city-extra.js'
import {washington,empire} from '../data/game.js'
import {nowBuilt,canBuild} from '../data/city.js'
css`
.citypanel{position:absolute;left:1248px;top:32px;width:352px;height:868px;z-index:12;filter:drop-shadow(-4px 0 10px #000a)}
.citypanel .list{position:absolute;left:44px;top:170px;width:312px;background:linear-gradient(90deg,#0a121bf2,#0a121be0);border-left:4px solid;border-image:linear-gradient(90deg,#5e5138,#a08d63 40%,#4b402b) 1}
.citypanel .yields2{display:flex;height:33px}.citypanel .yields2>span{flex:1;justify-content:center;border-left:1.5px solid #6a5c41}.citypanel .yields2>span:first-child{border:0}
.citypanel .add{opacity:0;transition:opacity .12s}.citypanel .item:hover .add{opacity:1}
`
css`.turnto{position:absolute;top:10px;width:32px;height:32px;display:flex;align-items:center;justify-content:center;font-size:13px;color:var(--on-wood);cursor:pointer;text-shadow:0 1px 1px #000;z-index:2}.turnto:hover{filter:brightness(1.4)}`
const TIPS={food:'Food left over each turn',production:'Production each turn',science:'Science each turn',gold:'Gold each turn',culture:'Culture each turn',faith:'Faith each turn'}
/** The card beside a line of the list */
const About=({item:{name,gold,cost,facts,words,people:needs},buying,have,people})=>html`<div class="name">${name}</div><div class="wire"/>
  <div class="fact"><${Good} of="production"/><span class="quiet">Cost</span><b>${cost}</b></div>${facts.map(([k,v,g])=>html`<div class="fact">${g?html`<${Good} of=${g}/>`:html`<span style="width:20px"/>`}<span class="quiet">${k}</span><b>${v}</b></div>`)}
  ${words&&html`<p>${words}</p>`}${needs>people&&html`<p class="bad">This city needs ${needs} citizens for it, it has ${people}.</p>`}${buying&&(!gold?html`<p class="bad">Wonders can only be built, not bought.</p>`:gold>have&&html`<p class="bad">Not enough gold: you have ${have}, it costs ${gold}.</p>`)}`
/** What the city can build or buy. queue = {list, add, full}: a click puts something behind what is built now */
export const BuildList=part(import.meta.url,'BuildList',({groups=canBuild(['Monument']),made=7,people=washington.people,buying,have=empire.gold,queue,onBuy})=>{const[shut,setShut]=useState({})
  return html`<div style="padding-top:8px">${groups.map(([title,items])=>html`<${Heading} open=${!shut[title]} onClick=${()=>setShut({...shut,[title]:!shut[title]})}>${title}<//>
    ${!shut[title]&&[...items].sort((a,b)=>(a.people>people)-(b.people>people)).map((it,i)=>{const{name,picture:pic,gold,cost}=it,few=it.people>people,off=few||buying&&(!gold||gold>have);return html`<${Row} picture=${`pictures/${pic}.png`} name=${name} off=${off} last=${i==items.length-1} card=${()=>html`<${About} item=${it} buying=${buying} have=${have} people=${people}/>`}
      onClick=${()=>buying?!off&&onBuy&&onBuy(it):!off&&queue&&queue.add(name)} right=${!buying&&!off&&queue&&html`<div class="add" style=${queue.open?'opacity:1':''}><${Disc} icon="plus" tone="blue" size=26/></div>`}
      second=${few?`Needs ${it.people} citizens`:!buying?Math.ceil(cost/made)+' turns':gold?html`<${Amount} of="gold" size=17 plain style=${off?'color:#b8645a':'color:var(--gold)'}>${gold}<//>`:'Can only be built'}/>`})}`)}</div>`})
/** What is built now, and what follows. now = {name, picture, have, cost}, or null: nothing yet */
export const Building=part(import.meta.url,'Building',({now=nowBuilt,made=7,buying,queue,buttons,back:to='map'})=>{const h=queue?queue.open?30+rowsHigh(queue.list):30:0
  if(!now)return html`<${Board} x=0 y=706 w=360 h=176><${Well} x=10 y=12 w=334 h=96><${Ring} size=104 x=54 y=48 part=0><${Disc} icon="alert" size=56 x=52 y=52/><//><div class="abs production" style="left:118px;top:24px;font-size:19px;font-weight:500;line-height:1.2">Nothing is<br/>being built</div><//>${buttons}<${Button} x=182 y=116 w=162 h=36 onClick=${()=>go(to)}>Back to map<//><//>`
  return html`<${Board} x=0 y=${706-h} w=360 h=${176+h}>${queue&&html`<${Queue} ...${queue} now=${now} made=${made}/>`}<${Well} x=10 y=12 w=334 h=96><${Ring} picture=${`pictures/${now.picture}${now.picture.includes('.')?'':'.png'}`} size=104 x=54 y=48 part=${now.have/now.cost} tone="amber"/><div class="abs" style="left:118px;top:11px;font-size:20px;font-weight:500">${now.name}</div><div class="abs production" style="left:118px;top:38px">${Math.max(1,Math.ceil((now.cost-now.have)/made))} turns left</div><div class="abs small" style="left:118px;top:62px">${now.have} of ${now.cost} production</div><//>
    ${buttons||html`<${Button} x=10 y=${116+h} w=162 h=36 icon=${buying?'production':'gold'} onClick=${()=>go(buying?'city':'city/buy')}>${buying?'Build':'Buy'}<//>`}<${Button} x=182 y=${116+h} w=162 h=36 onClick=${()=>go(to)}>Back to map<//><//>`})
/** high = how high the list is, without it down to the lower board. foot = how high the lower board is. below = that board */
export const CityPanel=part(import.meta.url,'CityPanel',({city=washington,children,foot=176,high=712-foot+176-170,below,other,home='map'})=>{
  const grows=city.food==null||city.food>0?`Grows in ${city.growsIn} turns`:city.food==0?'Stops growing':'Not enough food: it will shrink'
  return html`<div class="citypanel">
  <div class="list" style=${`height:${high}px`}><${Scroll} x=0 y=0 w=302 h=${high-8}>${children}<//></div>
  <${Board} x=0 y=-4 w=360 h=182><div class="title abs" style="left:0;width:352px;top:12px;text-align:center">${city.name}</div>${other&&[['◀',62],['▶',262]].map(([sign,x])=>html`<div class="turnto" style=${`left:${x}px`} onClick=${()=>go(other[1])} ...${hover(other[0])}>${sign}</div>`)}<${Close} x=314 y=12 onClick=${()=>back(home)}/>
    <${Well} x=10 y=46 w=334 h=84 tip=${city.foodNeed&&`${city.foodHave} of ${city.foodNeed} food for the next citizen`}><${Ring} size=88 x=46 y=42 part=${(city.foodHave??59)/(city.foodNeed??63)} tone="green" back="url(art/nations/america.png) center/62% no-repeat,#26367c"/><div class="abs" style="left:102px;top:18px;font-size:20px;font-weight:500">${city.people} ${city.people==1?'citizen':'citizens'}</div><div class=${'abs '+(city.food<=0?'bad':'good')} style="left:102px;top:45px;font-size:15.5px">${grows}</div><//>
    <${Well} x=10 y=136 w=334 h=34><div class="yields2">${Object.entries(city.yields).map(([g,v])=>html`<${Amount} of=${g} plain=${g=='food'||g=='production'} tip=${TIPS[g]}>${v}<//>`)}</div><//><//>
  ${below}</div>`})
