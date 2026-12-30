// Mods: boxes on two shelves. The upper ones are yours; the lower ones are still on the internet, wrapped in grey, until you download them.
import {html,css,part,cx,go,art,useState,useEffect,useRef,useEscape} from '../ui/base.js'
import {Screen} from '../ui/screen.js'
import {Board,Picture,Nameplate} from '../ui/board.js'
import {Button,Keys} from '../ui/button.js'
import {Lever,Bar} from '../ui/control.js'
import {Thing} from '../ui/thing.js'
import {mods,modKinds} from '../data/outside.js'
css`
.modshelf{position:absolute;left:0;width:1086px;height:44px;background:url(art/outside/shelf.webp) left/1556px 100%;filter:drop-shadow(0 9px 9px #000b)}
.modbox{position:absolute;bottom:0;width:158px;height:206px;cursor:pointer;transition:transform .14s,filter .14s;filter:drop-shadow(5px 5px 6px #000b) brightness(.86)}.modbox:hover{filter:drop-shadow(5px 5px 6px #000b) brightness(1.08)}.modbox.on{transform:translateY(-12px);filter:drop-shadow(6px 14px 10px #000d) brightness(1.1)}
.modbox .front{position:absolute;inset:0 0 0 15px;background-size:cover;background-position:center;box-shadow:inset 0 0 0 1px #0008,inset 1.5px 1.5px 0 #fff4,inset -14px 0 18px -12px #0009}.modbox .spine{position:absolute;left:0;top:0;bottom:0;width:15px;transform-origin:100% 50%;transform:skewY(20deg);filter:brightness(.55);box-shadow:inset 1px 0 0 #fff3}
.modbox .title2{position:absolute;left:15px;right:0;bottom:22px;height:50px;display:flex;align-items:center;justify-content:center;text-align:center;font-weight:600;font-size:17px;line-height:1.05;padding:0 8px;color:#f7eedb;text-shadow:0 1px 2px #000;box-shadow:0 -1.5px 0 #b09a6c,0 1.5px 0 #b09a6c,0 3px 5px #0008}
.modbox.away .front,.modbox.away .spine,.modbox.away .title2{filter:grayscale(.6) brightness(.86)}.modbox.away .spine{filter:grayscale(.7) brightness(.36)}.modbox.away.on .front,.modbox.away.on .title2{filter:grayscale(.35) brightness(.92)}
.modfacts{position:absolute;left:1112px;top:32px;width:420px;height:734px}.modfacts .line{display:flex;justify-content:space-between;height:30px;align-items:center;font-size:16.5px;border-bottom:1px solid #8f816355;text-shadow:0 1px 1px #000}.modfacts .line span{color:var(--on-wood-quiet)}.modfacts .line b{font-weight:500}
`
const HIGH={rules:240,maps:214,looks:232,sounds:192}
/** A mod as a box with a cover. on: chosen. Grey: not downloaded yet */
const ModBox=part(import.meta.url,'ModBox',({mod:m,x,on,onClick})=>html`<div class=${cx('modbox',on&&'on',!m.mine&&'away')} style=${`left:${x}px;height:${HIGH[m.kind]}px`} onClick=${onClick}><div class=${'spine '+modKinds[m.kind][1]}/><div class="front" style=${`background-image:${art(m.cover)};${m.at?`background-position:${m.at};background-size:${m.zoom};`:''}`}/><div class=${'title2 '+modKinds[m.kind][1]}>${m.name}</div>
  ${m.update&&html`<${Thing} kind="other" name="ModUpdate" size=40 x=146 y=12/>`}</div>`)
/** The board at the right: everything about the chosen one, and what you can do with it */
const ModFacts=part(import.meta.url,'ModFacts',({mod:m,loading,ask,setAsk,onGet,onRemove,onUse})=>{const[kind,,use]=modKinds[m.kind],uses=m.kind=='looks'||m.kind=='sounds';return html`<${Board} class="modfacts" screws="tl tr bl br"><${Picture} src=${m.cover} at=${m.at||'center'} size=${m.zoom||'cover'} x=18 y=18 w=384 h=286/>
  <${Nameplate} x=40 y=282 w=340 h=48 style="font-size:20px;line-height:32px">${m.name}<//>
  <div class="abs" style="left:18px;top:348px;width:384px;height:372px;padding:14px 22px;box-sizing:border-box"><div style="font-size:18px;line-height:1.32;min-height:48px;text-shadow:0 1px 1px #000">${m.words}</div>
    <div style="margin-top:10px"><div class="line"><span>Changes</span><b>${kind}</b></div><div class="line"><span>Made by</span><b>${m.by}</b></div><div class="line"><span>Size</span><b>${m.size}</b></div><div class="line"><span>From</span><b>${m.date}${m.update?', newer: 28 December':''}</b></div></div>
    <div class="abs" style="left:22px;right:22px;bottom:20px">${loading!=null?html`<div style="margin-bottom:12px;font-weight:500">Downloading, ${Math.round(loading*100)} %</div><${Bar} part=${loading}/>`
      :ask?html`<div style="font-size:17px;font-weight:500;margin-bottom:14px">Remove ${m.name} from this computer?</div><div class="row" style="gap:12px"><${Button} tone="red" onClick=${onRemove}>Remove<//><${Button} tone="dark" onClick=${()=>setAsk(false)}>Keep it<//></div>`
      :!m.mine?html`<div class="small" style="font-size:15.5px;margin-bottom:12px">Comes from the internet, from GitHub.</div><${Button} big w=340 onClick=${onGet}>Download, ${m.size}<//>`
      :html`${uses?html`<div class="row" style="justify-content:space-between;font-weight:500;margin-bottom:18px"><span>${use}</span><${Lever} on=${m.on} onChange=${onUse}/></div>`:html`<div class="small" style="font-size:15.5px;margin-bottom:14px">${use}</div>`}
        <div class="row" style="gap:12px"><${Button} tone="dark" onClick=${()=>setAsk(true)}>Remove<//><span class="grow"/>
          ${m.update?html`<${Button} onClick=${onGet} tip=${`Downloads ${m.size} from the internet`}>Update<//>`:!uses&&html`<${Button} onClick=${()=>go('newgame')}>New game<//>`}</div>`}</div></div><//>`})
const Shelf=({y,name,children})=>html`<div class="abs" style=${`left:36px;top:${y-252}px;width:1050px;height:252px`}>${children}</div><div class="modshelf" style=${`top:${y}px`}><${Nameplate} x=36 y=5 w=230 h=33 style="font-size:16px;line-height:17px">${name}<//></div>`
export default ()=>{const[list,setList]=useState(mods),[name,setName]=useState('Larger Ages'),[kind,setKind]=useState('all'),[loading,setLoading]=useState({}),[ask,setAsk]=useState(false),[link,setLink]=useState(false),timer=useRef([])
  const shown=list.filter(m=>kind=='all'||m.kind==kind),mod=list.find(m=>m.name==name),change=(n,o)=>setList(l=>l.map(m=>m.name==n?{...m,...o}:m)),pick=n=>{setName(n);setAsk(false)}
  useEffect(()=>()=>timer.current.forEach(clearInterval),[])
  const get=n=>{let p=0;const t=setInterval(()=>{p+=.07;if(p>=1){clearInterval(t);setLoading(l=>({...l,[n]:null}));change(n,{mine:true,update:false})}else setLoading(l=>({...l,[n]:p}))},120);timer.current.push(t);setLoading(l=>({...l,[n]:0}))}
  useEscape(ask,()=>setAsk(false))
  const row=l=>{const step=Math.min(174,(1040-158)/Math.max(1,l.length-1));return l.map((m,i)=>html`<${ModBox} key=${m.name} mod=${m} x=${i*step} on=${m.name==name} onClick=${()=>pick(m.name)}/>`)},none=t=>html`<div class="abs" style="left:4px;bottom:26px;font-size:18px;color:var(--on-wood-quiet);text-shadow:0 1px 2px #000">${t}</div>`,mine=shown.filter(m=>m.mine),away=shown.filter(m=>!m.mine)
  return html`<${Screen} title="Mods" desk="wood" full home="menu" keys=${html`<${Keys} options=${[['all','All'],...Object.entries(modKinds).map(([k,v])=>[k,v[0]])]} value=${kind} onChange=${k=>{setKind(k);setAsk(false);const l=list.filter(m=>k=='all'||m.kind==k);if(!l.includes(mod))setName((l.find(m=>m.mine)||l[0]).name)}}/>`} side=${html`<${Button} tone="dark" tip="Downloads a mod from the address you have copied" onClick=${()=>setLink(!link)}>${link?'There is no address to paste':'From a copied link'}<//>`}>
    <div class="abs" style="inset:0;background:linear-gradient(#0008,#0000 10%,#0002 40%,#0009 48%,#0003 58%,#0002 88%,#0009)"/>
    <${Shelf} y=322 name="Yours">${mine.length?row(mine):none('None of these yet')}<//><${Shelf} y=692 name="On the internet">${away.length?row(away):none('You have all of these')}<//>
    <${ModFacts} mod=${mod} loading=${loading[name]} ask=${ask} setAsk=${setAsk} onGet=${()=>get(name)} onRemove=${()=>{change(name,{mine:false,update:false,on:false});setAsk(false)}} onUse=${v=>change(name,{on:v})}/><//>`}
