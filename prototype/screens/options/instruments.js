// What the pages of the options are made of. Every one gets id (a name in options, data/outside.js) and ...p from screens/options.js.
//   Switch  a bat lever with its name        Rail    a knob on a rail          Choice  a few words, one of them pale
//   Sign    a round disc, on or off          Dial    a brass knob to turn      Groove  a brass line between two groups
//   Meaning the name and the meaning of what you point at                      Low     the buttons at the bottom right
import {html,css,part,cx,useRef} from '../../ui/base.js'
import {Button,Keys} from '../../ui/button.js'
import {Slider} from '../../ui/control.js'
import {Disc} from '../../ui/disc.js'
import {options} from '../../data/outside.js'
css`
.options .label{font-size:16.5px;font-weight:500;line-height:1.15;color:var(--on-wood-quiet);text-shadow:0 1px 2px #000,0 0 5px #000}
.options .label.on{color:var(--on-wood)}
.options .control{position:absolute}
.options .value{font-size:16.5px;font-weight:500;color:var(--on-wood);text-shadow:0 1px 2px #000}
.options .switch{position:absolute;text-align:center;cursor:pointer}
.options .switch:hover .bat{filter:brightness(1.14) drop-shadow(0 4px 4px #000a)}
.options .bat{width:69px;height:99px;margin:0 auto 5px;background:center/100% 100%;filter:drop-shadow(0 4px 4px #000a)}
.options .large .bat{width:98px;height:141px}.options .large .label{font-size:19px}
.options .stops{position:absolute;left:0;right:0;top:32px;height:18px}
.options .stops span{position:absolute;transform:translateX(-50%);font-size:14.5px;color:var(--on-wood-quiet);text-shadow:0 1px 2px #000;white-space:nowrap}
.options .stops .on{color:var(--on-wood);font-weight:600}
.groove{position:absolute;left:30px;right:30px;height:3px;border-radius:2px;background:linear-gradient(#6d5733,#c2a66f 45%,#5c4828);box-shadow:0 1px 1px #000a,0 -1px 1px #0009}
.meaning{position:absolute;text-shadow:0 1px 2px #000,0 0 6px #000;color:var(--on-wood)}
.meaning b{display:block;font-size:25px;font-weight:500}.meaning span{display:block;font-size:18px;line-height:1.38;margin-top:6px;color:var(--on-wood-quiet)}
.knobdial{position:absolute;cursor:pointer;background:url(art/outside/dial.webp) center/100% 100%;border-radius:50%;filter:drop-shadow(0 5px 7px #000b)}
.knobdial .turn{position:absolute;inset:0}
.knobdial .body{position:absolute;inset:25%;background:url(art/outside/knob.webp) center/100% 100%;filter:drop-shadow(0 7px 7px #000c)}
.knobdial:hover .body{filter:brightness(1.15) drop-shadow(0 7px 7px #000c)}
.knobdial .mark{position:absolute;left:50%;top:27.5%;width:5px;height:12%;margin-left:-2.5px;border-radius:2px;background:#f0e6cf;box-shadow:0 0 0 1px #2a2010}
.knobdial .lit{position:absolute;inset:18.5%;border-radius:50%;-webkit-mask:radial-gradient(circle closest-side,#0000 88%,#000 89%);mask:radial-gradient(circle closest-side,#0000 88%,#000 89%)}
`
const name=id=>options[id][0]
/** Pointing at it says what it does */
const about=(id,p)=>({onMouseEnter:()=>p.point(id)})
/** Calls move while the mouse is held, and done when it is let go */
const pull=(move,done)=>{
  const up=()=>{removeEventListener('mousemove',move);removeEventListener('mouseup',up);done&&done()}
  addEventListener('mousemove',move);addEventListener('mouseup',up)}

/** A bat lever with its name under it: up and pale is on. x: its middle */
export const Switch=part(import.meta.url,'Switch',({id,x,y,w=158,large,...p})=>html`
  <div class=${cx('switch',large&&'large')} style=${`left:${x-w/2}px;top:${y}px;width:${w}px`} ...${about(id,p)} onClick=${()=>p.set(id,!p.now[id])}>
    <div class="bat" style=${`background-image:url(art/outside/toggle-${p.now[id]?'on':'off'}.webp)`}/>
    <div class=${cx('label',p.now[id]&&'on')}>${name(id)}</div>
  </div>`)

/** A round disc with its name under it, for what the map shows. x: its middle */
export const Sign=part(import.meta.url,'Sign',({id,x,y,...p})=>html`
  <div class="switch" style=${`left:${x-55}px;top:${y}px;width:110px`} ...${about(id,p)} onClick=${()=>p.set(id,!p.now[id])}>
    <${Disc} icon=${'show-'+id} tone=${p.now[id]?'on':'off'} size=72 style="margin:0 auto 9px;cursor:pointer"/>
    <div class=${cx('label',p.now[id]&&'on')}>${name(id)}</div>
  </div>`)

/** A brass knob on a rail, with its name over it. words: what stands under the stops. say: how the value is written */
export const Rail=part(import.meta.url,'Rail',({id,x,y,w,words,min,max,say,...p})=>html`
  <div class="control" style=${`left:${x}px;top:${y}px;width:${w}px`} ...${about(id,p)}>
    <div class="row"><span class="label on grow">${name(id)}</span>${say&&html`<span class="value">${say(p.now[id])}</span>`}</div>
    <div style="position:relative;margin-top:7px">
      <${Slider} value=${p.now[id]} steps=${words} min=${min} max=${max} onChange=${v=>p.set(id,v)}/>
      ${words&&html`<div class="stops">${words.map((t,i)=>html`<span class=${cx(i==p.now[id]&&'on')} style=${`left:${i/(words.length-1)*100}%`}>${t}</span>`)}</div>`}
    </div>
  </div>`)

/** One of a few words. list = [[value,'Words'],…] */
export const Choice=part(import.meta.url,'Choice',({id,x,y,list,...p})=>html`
  <div class="control" style=${`left:${x}px;top:${y}px`} ...${about(id,p)}>
    <div class="label on" style="margin-bottom:9px">${name(id)}</div>
    <${Keys} options=${list} value=${p.now[id]} onChange=${v=>p.set(id,v)}/>
  </div>`)

/** A dial with a brass knob: pull it round, or turn the wheel over it. x, y: its middle. off: it does nothing. heard: when it is let go */
export const Dial=part(import.meta.url,'Dial',({id,x,y,size,off,heard,...p})=>{
  const e=useRef(),v=off?0:p.now[id]
  const turn=m=>{
    const b=e.current.getBoundingClientRect(),angle=Math.atan2(m.clientX-b.left-b.width/2,-(m.clientY-b.top-b.height/2))*180/Math.PI
    p.set(id,Math.round(Math.max(-135,Math.min(135,angle))/2.7+50))}
  const down=m=>{if(!off){turn(m);pull(turn,()=>heard&&heard(id))}}
  const wheel=w=>!off&&p.set(id,Math.max(0,Math.min(100,v-Math.sign(w.deltaY)*5)))
  return html`<div style=${`position:absolute;left:${x-size/2}px;top:${y-size/2}px;width:${size}px`} ...${about(id,p)}>
    <div ref=${e} class="knobdial" style=${`width:${size}px;height:${size}px;${off?'filter:brightness(.55) saturate(.5)':''}`} onMouseDown=${down} onWheel=${wheel}>
      <div class="lit" style=${`background:conic-gradient(from -135deg,#3f9fd6,#8fd3fa ${v*2.7}deg,#05080c ${v*2.7}deg 270deg,#0000 0)`}/>
      <div class="body"/><div class="turn" style=${`transform:rotate(${v*2.7-135}deg)`}><div class="mark"/></div>
    </div>
    <div class=${cx('label',!off&&'on')} style=${`position:absolute;top:${size+4}px;left:-20px;right:-20px;text-align:center;font-size:${size>240?21:18}px`}>${name(id)}</div>
  </div>`})

export const Groove=part(import.meta.url,'Groove',({y})=>html`<div class="groove" style=${`top:${y}px`}/>`)

/** Straight on the wood under the picture: the name and the meaning of what you point at */
export const Meaning=part(import.meta.url,'Meaning',({id,y=496})=>html`
  <div class="meaning" style=${`left:752px;top:${y}px;width:740px`}><b>${name(id)}</b><span>${options[id][1]}</span></div>`)

/** The buttons at the bottom right: Reset for the open page, and the rarer options */
export const Low=part(import.meta.url,'Low',({p,more,setMore})=>html`
  <div class="row abs" style="right:36px;top:730px;gap:12px">
    <${Button} tone="dark" why=${!p.changed&&'Nothing here has been changed'} onClick=${p.reset}>Reset<//>
    ${setMore&&html`<${Button} tone="dark" onClick=${()=>setMore(!more)}>${more?'The main ones':'More'}<//>`}
  </div>`)
