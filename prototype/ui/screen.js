// A large screen: a desk top framed in walnut, with brass at its corners. It covers the map and leaves the black strip at the top.
//   desk = leather | leather-green | leather-violet | leather-red | leather-brown | wood, what lies inside
//   full: without the black strip at the top, for screens outside the game (then don't draw a TopBar)
//   It closes to where the player came from; home = where to when it was opened directly. onClose = something else
//   keys = tabs or choices in the head, at the left. side = something in the head at the right
import {html,css,part,cx,back,useEffect} from './base.js'
import {Close} from './button.js'
css`
.screen{position:absolute;left:0;top:33px;width:1600px;height:867px;z-index:10}
.screen .head:before{content:"";position:absolute;inset:0;background:linear-gradient(#0003,#0000 30%,#0006)}.screen .head>*{z-index:1}.screen.full{top:0;height:900px}
.screen .head{position:absolute;left:0;top:0;right:0;height:56px;display:flex;align-items:center;justify-content:center}
.screen .head .big{font-size:25px;font-weight:500;letter-spacing:.03em;color:var(--on-wood);text-shadow:0 1px 1px #000,0 0 6px #000}
.screen .headleft{position:absolute;left:26px;top:10px;height:38px;display:flex;align-items:center;gap:14px}.screen .headright{position:absolute;right:66px;top:10px;height:38px;display:flex;align-items:center;gap:14px}
.screen .desk{position:absolute;left:3px;right:3px;top:56px;bottom:3px}.screen .desk>.inner{position:absolute;inset:21px;overflow:hidden;box-shadow:inset 0 6px 16px #000b,inset 0 0 60px #0006}
`
export const Screen=part(import.meta.url,'Screen',({title,desk='leather',keys,side,home,full,onClose=()=>back(home),children,class:c})=>{
  useEffect(()=>{const f=e=>e.key=='Escape'&&onClose();addEventListener('keydown',f);return()=>removeEventListener('keydown',f)},[onClose])
  return html`<div class=${cx('screen wood',full&&'full',c)}><div class="head"><div class="headleft">${keys}</div><div class="big">${title}</div><div class="headright">${side}</div><${Close} r=20 y=14 onClick=${onClose}/></div>
  <div class="desk screen-edge"><div class=${'inner '+desk}>${children}</div></div></div>`})
