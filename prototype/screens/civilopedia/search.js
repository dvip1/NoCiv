// Searching in the Civilopedia: the brass plate the words appear on, and the results. Left the names, right where else it is mentioned.
import {html,css,part,cx} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
import {Nameplate} from '../../ui/board.js'
import {Flat} from '../../ui/thing.js'
import {search,fact,plain,ONE} from './book.js'
import {Sign,asReliefs} from './picture.js'
import {useTurning} from './pages.js'
css`
.seek{display:flex;align-items:center;font-size:18px;line-height:22px;height:38px;cursor:text;text-align:left;white-space:pre}
.seek i{width:2px;height:20px;background:#2b2218;margin-left:2px;animation:seekblink 1.1s steps(2) infinite}@keyframes seekblink{50%{opacity:0}}
.results{display:flex;flex-wrap:wrap;gap:0 16px;align-content:flex-start;margin-top:14px}
.result{display:flex;align-items:center;gap:18px;width:100%;height:99px;cursor:pointer}
.result b{font-weight:600;font-size:22px;line-height:1.1;color:#1d4468}.result:hover b{text-decoration:underline;text-underline-offset:3px}
.result span{font-size:15.5px;color:#745f3d;margin-left:10px}
.result p{margin:4px 0 0;font-size:17.5px;line-height:1.28;display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2;overflow:hidden}.result p mark{background:none;color:#8a2f22;font-weight:600}
.results.few .result{height:147px;gap:26px}.results.few .result b{font-size:27px}.results.few .result span{font-size:17px}.results.few .result p{font-size:19.5px;margin-top:7px}
.results.two .result{width:310px;gap:13px}.results.two .result b{font-size:18.5px;display:block}.results.two .result span{display:none}.results.two .result p{font-size:16px;margin-top:3px}
`
/** The brass plate at the top. words: null while nothing is searched */
export const Seek=part(import.meta.url,'Seek',({words,onClick})=>html`<${Nameplate} class="seek" w=300 style="padding:0"><div class="row" style="width:100%" onClick=${onClick} ...${hover('Search')}>
  <${Flat} kind="other" name="Search" size=19 color="#3a2e1a" style="filter:none;margin-right:9px"/>${words}${words!=null&&html`<i/>`}</div><//>`)

/** A sentence with the words that were looked for in red */
const Marked=({text,words})=>{const i=text.toLowerCase().indexOf(words),end=i+words.length;return i<0?text:html`${text.slice(0,i)}<mark>${text.slice(i,end)}</mark>${text.slice(end)}`}
const Result=part(import.meta.url,'Result',({entry:e,words,relief,size,open})=>html`<div class="result" onClick=${()=>open(e.kind,e.name)}>
  <${Sign} kind=${e.kind} name=${e.name} size=${size} relief=${relief}/>
  <div class="grow"><b>${plain(e.name)}</b><span>${ONE[e.kind]}</span><p>${e.says?html`<${Marked} text=${e.says} words=${words}/>`:fact(e)}</p></div></div>`)

/** How the results are set: one column of large ones, one column, or two columns */
const ROWS=6,FEW=4,setting=n=>n>ROWS?'two':n<=FEW&&'few',SIGN={few:118,two:62}
/** One group of results under its title, in two columns when there are many. all: the whole group, list: what stands here */
const Group=({title,list,all,...p})=>{const set=setting(all.length);return html`<h2>${title}</h2>
  <div class=${cx('results',set)}>${list.map(e=>html`<${Result} key=${e.kind+e.name} entry=${e} relief=${asReliefs(list)} size=${SIGN[set]||78} ...${p}/>`)}</div>`}
/** How the groups are laid out: [[groups on the left page, groups on the right page], …], one for each time the page is turned */
const layOut=found=>{
  const per=ROWS*2,pages=({title,list,all=list})=>Array.from({length:Math.ceil(list.length/per)},(_,i)=>[{title,all,list:list.slice(i*per,i*per+per)}])
  const both=list=>list.flatMap((p,i)=>i%2?[]:[[p,list[i+1]]])
  const[one,two]=found.map(([title,list])=>({title,list})),left=one?pages(one):[]
  if(!two)return both(left)
  // one or two names leave room under them for the first of the others
  const under=one.list.length<3&&two.list.length>per?(one.list.length==1?8:4):0
  if(under)left[0].push({title:two.title,all:two.list,list:two.list.slice(0,under)})
  const right=pages({title:two.title,all:two.list,list:two.list.slice(under)})
  // side by side while there are both, then what is left takes both pages
  const beside=Math.min(left.length,right.length)
  return[...left.slice(0,beside).map((p,i)=>[p,right[i]]),...both(left.slice(beside)),...both(right.slice(beside))]}
/** Everything found: the names on the left page, the others on the right. A group alone takes both */
export const Results=part(import.meta.url,'Results',({words,open})=>{
  const found=search(words),clean=words.trim().toLowerCase(),sheets=layOut(found)
  const{at,wheel,corners}=useTurning(Math.max(1,sheets.length),words)
  if(!found.length)return html`<div class="page left"><h1>${clean?`Nothing about “${words}”`:'What are you looking for?'}</h1></div>`
  return html`<div class="abs" style="inset:0" ...${wheel}>${sheets[at].map((groups,i)=>groups&&html`<div class=${'page '+(i?'right':'left')}>
    ${groups.map((g,k)=>html`${k>0&&html`<div style="height:12px"/>`}<${Group} key=${g.title} ...${g} words=${clean} open=${open}/>`)}</div>`)}${corners}</div>`})
