// Saved games: framed views standing on shelves, the chosen one large. What the game saved by itself lies in the drawer.
// states: '' load, 'save' a brass plate to engrave a name on, 'empty' nothing saved yet
import {html,css,part,cx,go,art,useState,useEffect,useEscape} from '../ui/base.js'
import {hover} from '../ui/hover.js'
import {Screen} from '../ui/screen.js'
import {Board,Picture,Nameplate} from '../ui/board.js'
import {load} from './loading.js'
import {Button} from '../ui/button.js'
import {Disc,Nation} from '../ui/disc.js'
import {saves,autosaves,playing} from '../data/outside.js'
import {nations} from '../data/game.js'
css`
.shelf{position:absolute;left:0;width:1556px;height:44px;background:url(art/outside/shelf.webp) center/100% 100%;filter:drop-shadow(0 9px 9px #000b)}
.wall{position:absolute;inset:0;background:linear-gradient(#0007,#0000 12%,#0003 60%,#0008 61%,#0004 72%,#0006)}
.standing{filter:drop-shadow(0 6px 8px #000b) drop-shadow(0 0 14px #0006)}
.savedview{position:absolute;bottom:0;cursor:pointer;transition:filter .12s,transform .12s;filter:drop-shadow(0 5px 6px #000b) brightness(.82)}.savedview:hover{filter:drop-shadow(0 5px 6px #000b) brightness(1.08)}.savedview.on{filter:drop-shadow(0 8px 9px #000d) brightness(1.1);transform:translateY(-10px)}
.shelfplate{position:absolute;top:5px;height:33px;font-size:15.5px;line-height:15px;white-space:nowrap;border-width:8px 16px;letter-spacing:.03em}.shelfplate>.nail{width:8px;height:8px;margin-top:-4px;transform:translateX(9px)}.shelfplate>.nail+.nail{transform:translateX(-9px)}
.engraved{font-size:27px;letter-spacing:.05em;height:74px;border-width:8px 40px;border-image-width:19px 41px;display:flex;align-items:center;justify-content:center;cursor:text;outline:none;white-space:pre}
.engraved i{display:inline-block;width:2.5px;height:30px;margin-left:3px;background:#2b2218;animation:blink 1.1s steps(2) infinite}@keyframes blink{50%{opacity:0}}
.about{position:absolute;color:var(--on-wood);text-shadow:0 1px 2px #000,0 0 6px #000}.about .more{color:var(--on-wood-quiet)}
.drawer{position:absolute;width:236px;height:76px;background:url(art/outside/drawer.webp) center/100% 100%;cursor:pointer;transition:transform .16s,filter .16s}.drawer:hover{filter:brightness(1.18)}.drawer.open{transform:translateY(7px) scale(1.035);filter:brightness(1.12) drop-shadow(0 12px 10px #000d)}
.drawer b{position:absolute;left:0;right:0;top:16px;text-align:center;color:var(--on-bone);font-weight:600;letter-spacing:.05em}
.morelist .line{height:38px;display:flex;align-items:center;padding:0 14px;cursor:pointer;font-weight:500;text-shadow:0 1px 1px #000}.morelist .line:hover{color:#fff;background:#ffffff18}
`
const [LW,LH,LX,LY]=[832,468,44,44]   // the large view
/** The large view in its frame. Without a saved game it is an empty frame. */
const LargeView=part(import.meta.url,'LargeView',({save})=>html`<div class="standing" style=${`position:absolute;left:${LX}px;top:${LY}px`}>${save?html`<${Picture} src=${`outside/views/${save.view}.jpg`} w=${LW} h=${LH}/>`
  :html`<${Picture} src="pieces/sheet-leather-brown.jpg" size="380px 308px" w=${LW} h=${LH} style="box-shadow:inset 0 0 90px #000"/>`}</div>`)
/** Whose game it is and how far it got, on the wood beside the view */
const About=part(import.meta.url,'About',({save})=>html`<div class="about" style="left:924px;top:172px;width:588px"><${Nation} of=${save.of} size=112 x=56 y=56/>
  <div class="abs" style="left:138px;top:8px;font-size:34px;font-weight:500">Turn ${save.turn}</div><div class="abs" style="left:138px;top:53px;font-size:19px">${save.year}, ${save.cities} ${save.cities==1?'city':'cities'}</div><div class="abs more" style="left:138px;top:81px;font-size:16.5px">${save.level}, ${save.speed} speed</div>
  <div class="abs more" style="right:0;top:18px;font-size:16.5px">${save.when}</div></div>`)
/** The brass plate the name is engraved on. write: it can be changed by typing */
const NamePlate=part(import.meta.url,'NamePlate',({name,write})=>html`<${Nameplate} class="engraved" x=924 y=52 w=588>${name}${write&&html`<i/>`}<//>`)
/** One older game on the lower shelf, with its plate on the edge of the shelf */
const SavedView=part(import.meta.url,'SavedView',({save,i,on,small,onClick})=>{const h=[106,100,108,98,104,101][i%6],w=Math.round(h*16/9);return html`<div class=${cx('savedview',on&&'on')} style=${`left:${(196-w)/2}px`} onClick=${onClick} ...${hover(`${save.when}, ${save.year}`)}>
  <${Picture} src=${`outside/views/${save.view}.jpg`} w=${w} h=${h}/><${Nation} of=${save.of} size=34 x=${w-14} y=${h-12}/></div>`})
/** What the game saved by itself: opened, it lies on the shelf instead of your own */
const Drawer=part(import.meta.url,'Drawer',({open,onClick})=>html`<div class=${cx('drawer',open&&'open')} style="left:1284px;top:636px" onClick=${onClick} ...${hover(open?'Your own saves':'The game saves by itself every turn')}><b>${open?'Your saves':'Autosaves'}</b></div>`)
const MORE={load:['Load from another folder','Load copied data','Copy this saved game'],save:['Save to another folder','Copy this game']}
/** The rare ways: other folders and copying */
const More=part(import.meta.url,'More',({list,onDone})=>html`<${Board} class="morelist" x=924 y=${412-list.length*38} w=264 h=${list.length*38+18} z=5 style="padding:9px 0">${list.map(t=>html`<div class="line" onClick=${()=>onDone(t)}>${t}</div>`)}<//>`)
/** Asks once before something is gone */
const Ask=part(import.meta.url,'Ask',({words,yes,no,onYes,onNo})=>html`<div class="about" style="left:924px;top:340px;width:588px"><div style="font-size:19px;font-weight:500">${words}</div><div class="row" style="gap:12px;margin-top:22px"><${Button} tone="red" big onClick=${onYes}>${yes}<//><${Button} tone="dark" big onClick=${onNo}>${no}<//></div></div>`)
const Empty=()=>html`<${LargeView}/><${NamePlate} name=" "/><div class="about" style="left:924px;top:182px;width:588px;font-size:24px;font-weight:500">No saved games yet<div class="more" style="font-size:17px;font-weight:400;margin-top:10px">Save a game and it appears here.</div></div>
  <div class="row abs" style="right:44px;top:424px;gap:12px"><${Button} big onClick=${()=>go('newgame')}>New game<//></div><div class="shelf" style="top:510px"/><div class="shelf" style="top:728px"/>`
export default ({state})=>{
  const saving=state=='save',[mine,setMine]=useState(saves),[auto,setAuto]=useState(false),[chosen,setChosen]=useState(saving?null:saves[0]),[name,setName]=useState(playing.name),[ask,setAsk]=useState(null),[more,setMore]=useState(false),[said,say]=useState('')
  useEffect(()=>{setChosen(state=='save'?null:saves[0]);setName(state=='save'?playing.name:'');setAsk(null);setMore(false);setAuto(false);say('')},[state])
  const list=auto?autosaves:mine,show=saving?playing:chosen||mine[0],over=mine.find(s=>s.name==name)
  // the plate is engraved by typing anywhere
  useEffect(()=>{if(!saving||ask)return;const f=e=>{if(e.ctrlKey||e.metaKey||e.key=='Escape')return;e.stopImmediatePropagation();if(e.key=='Enter')return save();const n=e.key=='Backspace'?name.slice(0,-1):e.key.length==1&&name.length<28?name+e.key:name;if(n!=name){setName(n);setChosen(null)}};addEventListener('keydown',f,true);return()=>removeEventListener('keydown',f,true)})
  useEscape(more||ask,()=>{setMore(false);setAsk(null)})
  const PITCH=204,save=()=>{if(!name.trim())return;over?setAsk('over'):go('map')}
  if(state=='empty')return html`<${Screen} title="Saved games" desk="wood" full home="menu"><div class="wall"/><${Empty}/><//>`
  const pick=s=>{setChosen(s);setAsk(null);if(saving)setName(s.name)}
  return html`<${Screen} title=${saving?'Save game':'Load game'} desk="wood" full home="menu"><div class="wall"/>
    <${LargeView} save=${show}/><div class="shelf" style="top:510px"/><${NamePlate} name=${saving?name:show.name} write=${saving&&!ask}/><${About} save=${show}/>
    ${ask=='over'?html`<${Ask} words=${`Replace the game from ${over.when.replace('Today','today').replace('Yesterday','yesterday')}?`} yes="Replace" no="Keep it" onYes=${()=>go('map')} onNo=${()=>setAsk(null)}/>`
    :ask=='delete'?html`<${Ask} words=${`Delete “${show.name}”? It can't be brought back.`} yes="Delete" no="Keep it" onYes=${()=>{const l=mine.filter(s=>s!=show);setMine(l);setChosen(l[0]);setAsk(null)}} onNo=${()=>setAsk(null)}/>`
    :html`<div class="row abs" style="left:924px;top:424px;width:588px;gap:12px"><${Disc} icon="more" tone="steel" size=42 tip=${saving?'Save to another folder, copy':'Another folder, copy'} onClick=${()=>setMore(!more)}/>
        ${!saving&&!show.auto&&html`<${Button} tone="dark" onClick=${()=>setAsk('delete')}>Delete<//>`}<span class="grow"/>
        ${saving?html`<${Button} big why=${!name.trim()&&'It needs a name first'} onClick=${save}>${over?'Save over it':'Save game'}<//>`:html`<${Button} big onClick=${()=>load({turn:show.turn,saved:nations[show.of].name,to:'map'})}>Load game<//>`}</div>
      ${said&&html`<div class="about more" style="left:924px;top:360px">${said}</div>`}`}
    <div class="abs" style="left:36px;top:578px;width:1240px;height:150px">${list.slice(0,6).map((s,i)=>html`<div class="abs" style=${`left:${i*PITCH}px;bottom:0;width:200px;height:140px`} key=${s.name}><${SavedView} save=${s} i=${i} on=${s==chosen} onClick=${()=>pick(s)}/></div>`)}</div>
    <div class="shelf" style="top:728px"><div class="abs" style="left:36px;top:0;width:1240px">${list.slice(0,6).map((s,i)=>html`<${Nameplate} class="shelfplate" x=${i*PITCH+8} w=180>${s.name}<//>`)}</div></div>
    ${!saving&&html`<${Drawer} open=${auto} onClick=${()=>{setAuto(!auto);setChosen(auto?mine[0]:autosaves[0])}}/>`}${more&&html`<${More} list=${MORE[saving?'save':'load']} onDone=${t=>{setMore(false);say(t.startsWith('Copy')?'Copied.':'')}}/>`}<//>`}
