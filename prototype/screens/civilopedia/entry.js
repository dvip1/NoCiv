// A page of the Civilopedia. Left: picture, numbers, a unit through the ages, a quote. Right: what it does, and links to other pages.
import {html,css,part,cx} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Good} from '../../ui/disc.js'
import {chapter,plain,numbers,effects,links,under,quote,ages,ONE} from './book.js'
import {Sign,LargePicture,asReliefs} from './picture.js'
import {Corners} from './pages.js'
css`
.number{display:flex;align-items:center;gap:11px;height:43px;font-size:17px;border-bottom:1px solid #7a643f44}.number b{margin-left:auto;font-size:24px;font-weight:600}
.does{font-size:18px;line-height:1.34;margin:0 0 7px;padding-left:20px;position:relative}
.does:before{content:"";position:absolute;left:3px;top:10px;width:7px;height:7px;border-radius:50%;background:radial-gradient(circle at 40% 30%,#c9a868,#6f5529)}
.quote{font-size:17.5px;line-height:1.42;font-style:italic;color:#4f4026}.quote span{display:block;font-style:normal;font-size:15.5px;color:#745f3d;margin-top:5px}
.leads{display:flex;flex-wrap:wrap;gap:4px 14px;margin-bottom:18px}
.lead{display:flex;align-items:center;gap:10px;width:304px;height:54px;cursor:pointer;border-radius:27px 5px 5px 27px}
.lead b{display:block;font-weight:600;font-size:17.5px;color:#1d4468;line-height:1.12}.lead span{font-size:15px;color:#6a5839;line-height:1.1}
.lead:hover{background:linear-gradient(90deg,#fff6,#fff0)}.lead:hover b{text-decoration:underline;text-underline-offset:3px}
.line-up{display:flex;align-items:flex-start;gap:4px;margin-top:14px}.line-up .to{color:#7a643f;font-size:14.5px;padding-top:21px}
.line-up .step{width:84px;text-align:center;cursor:pointer;line-height:1.1}.line-up .step b{display:block;font-size:20px;font-weight:600;margin-top:5px}
.line-up .step.here{cursor:default}.line-up .step.here b{color:#8a2f22}.line-up .step:not(.here){opacity:.86}.line-up .step:not(.here):hover{opacity:1;filter:brightness(1.12)}
`
/** One link: a picture, a name and what it is */
const Lead=part(import.meta.url,'Lead',({to,relief,open})=>html`<div class="lead" onClick=${()=>open(to.kind,to.name)}>
  <${Sign} kind=${to.kind} name=${to.name} size=50 relief=${relief}/><div><b>${plain(to.name)}</b>${to.note&&html`<span>${to.note}</span>`}</div></div>`)
/** A group of links. Those over max stand behind "and 12 more", which opens a page of its own */
const Leads=({title,list,max,open})=>{
  const over=list.length>max,shown=over?list.slice(0,max-1):list,rest=list.slice(shown.length),relief=asReliefs(list)
  const names=()=>html`${rest.slice(0,14).map(t=>html`<div class="fact"><${Sign} kind=${t.kind} name=${t.name} size=24 relief=${relief}/><span>${plain(t.name)}</span></div>`)}`
  return html`<h2>${title}</h2><div class="leads">${shown.map(to=>html`<${Lead} to=${to} relief=${relief} open=${open}/>`)}
    ${over&&html`<div class="lead" style="padding-left:60px" onClick=${()=>open(null,{title,list})} ...${hover(names,'left')}><b>and ${rest.length} more</b></div>`}</div>`}
/** How many links each group may show, so that the page is full but not too full: [title, links, max] */
const fitting=(groups,said)=>{
  const LETTERS=68,rows=said.reduce((sum,t)=>sum+Math.ceil(t.length/LETTERS)*.5+.1,0)
  let room=Math.max(4,10-Math.ceil(rows))   // rows of links, two in each
  return groups.map(([title,list])=>{
    const take=Math.max(1,Math.min(Math.ceil(list.length/2),Math.floor(room-1)));room-=take+.7
    return room<-1.5?null:[title,list,take*2]}).filter(Boolean)}

/** A unit through the ages, with the strength of each */
const LineUp=part(import.meta.url,'LineUp',({name,open})=>{
  const line=ages(name),relief=asReliefs(line.map(u=>({kind:'unit',name:u.name})));if(line.length<2)return null
  return html`<div style="margin-top:34px"><h2>Through the ages</h2><div class="line-up">${line.map((u,i)=>html`${i>0&&html`<div class="to">▶</div>`}
    <div class=${cx('step',u.name==name&&'here')} onClick=${()=>open('unit',u.name)} ...${hover(u.name)}>
      <div class="mid"><${Sign} kind="unit" name=${u.name} size=60 relief=${relief}/></div><b>${u.rangedStrength||u.strength||'–'}</b></div>`)}</div></div>`})

/** Beside the picture: the numbers, or what an empire and a promotion have instead */
const Facts=({entry:e})=>html`<div class="grow" style="margin-top:2px">
  ${numbers(e).map(([sign,words,v])=>html`<div class="number">${sign?html`<${Good} of=${sign} size=24/>`:html`<span style="width:24px"/>`}<span>${words}</span><b>${v}</b></div>`)}
  ${e.kind=='nation'&&html`<div style="font-size:19px;font-weight:600;margin-top:8px">${e.x.ability}</div>
    ${e.x.cities&&html`<div style="font-size:16.5px;line-height:1.4;margin-top:10px;color:#4f4026">${e.x.cities.slice(0,8).join(', ')}</div>`}`}
  ${e.kind=='promotion'&&html`<div style="font-size:15.5px;color:#745f3d;margin-top:8px">For</div>
    <div style="font-size:18px;line-height:1.35">${(e.x.unitTypes||[]).join(', ')||'Units that have it from the start'}</div>`}</div>`

export const Entry=part(import.meta.url,'Entry',({entry:e,open})=>{
  const{list}=chapter(e.kind),i=list.findIndex(x=>x.name==e.name),before=list[i-1],after=list[i+1]
  const said=effects(e),q=quote(e),groups=fitting(links(e),said),name=plain(e.name)
  return html`<div>
    <div class="page left">
      <div class="kindline">${ONE[e.kind]}${under(e)&&html`<span style="opacity:.8"> · ${under(e)}</span>`}</div>
      <h1 style=${name.length>24?'font-size:35px':''}>${name}</h1>
      <div class="row" style="margin-top:26px;gap:32px;align-items:flex-start"><${LargePicture} kind=${e.kind} name=${e.name}/><${Facts} entry=${e}/></div>
      ${e.kind=='unit'&&html`<${LineUp} name=${e.name} open=${open}/>`}
      ${q&&html`<div class="quote" style="margin-top:34px;max-width:600px">${q[0].replace(/^'(.*)'$/s,'“$1”')}${q[1]&&html`<span>${q[1]}</span>`}</div>`}
    </div>
    <div class="page right">
      ${said.length>0&&html`<h2>${e.kind=='victory'?'How to win':'What it does'}</h2>${said.slice(0,8).map(t=>html`<p class="does">${t}</p>`)}<div style="height:16px"/>`}
      ${groups.map(([title,l,max])=>html`<${Leads} key=${e.name+title} title=${title} list=${l} max=${max} open=${open}/>`)}
      ${!said.length&&!groups.length&&html`<p class="does">Nothing special.</p>`}
    </div>
    <${Corners} before=${before&&plain(before.name)} after=${after&&plain(after.name)} onBefore=${()=>open(e.kind,before.name)} onAfter=${()=>open(e.kind,after.name)}/>
  </div>`})
