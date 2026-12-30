// Shows the screen named in the address: #city/buy opens screens/city.js in its state "buy".
import {html,render,useState,useEffect} from './ui/base.js'
import {Hover} from './ui/hover.js'
import {screens} from './screens/index.js'
import {Edit} from './ui/edit.js'
const read=()=>{const[id,...state]=decodeURIComponent(location.hash.slice(1)).split('/');return{id:id||'map',state:state.join('/')}}
const loaded={}
const App=()=>{const[at,set]=useState(read),[,again]=useState(0)
  useEffect(()=>{const f=()=>set(read());addEventListener('hashchange',f);return()=>removeEventListener('hashchange',f)},[])
  const s=screens.find(s=>s.id==at.id);document.title=(s?s.title:at.id)+' · NoCiv'
  if(s&&!loaded[s.id])import('./'+s.file).then(m=>{loaded[s.id]=m.default;again(n=>n+1)},e=>{console.error(e);loaded[s.id]=()=>html`<pre style="position:absolute;left:60px;top:60px;font:18px monospace;white-space:pre-wrap;width:1400px">${s.file}\n\n${String(e.stack||e)}</pre>`;again(n=>n+1)})
  const known=s&&(Object.keys(s.states).includes(at.state)||(s.also||[]).some(a=>a==at.state||a=='*')),S=known?loaded[s.id]:()=>html`<div class="abs" style="left:60px;top:60px"><div class="title">There is no screen "${at.id}${at.state&&'/'+at.state}"</div><p>See screens/index.js. ${s&&`${s.title} has: ${Object.keys(s.states).map(k=>s.id+(k&&'/'+k)).join(', ')}`}</p></div>`
  return html`${S&&html`<${S} key=${at.id} state=${at.state}/>`}<${Hover}/><${Edit}/>`}
const stage=document.getElementById('stage'),fit=()=>{const k=Math.min(innerWidth/1600,innerHeight/900);stage.classList.toggle('small',k<.88);stage.style.transform=`translate(${(innerWidth-1600*k)/2}px,${(innerHeight-900*k)/2}px) scale(${k})`};addEventListener('resize',fit);fit()
render(html`<${App}/>`,stage)
let was;if(!location.search.includes('still'))setInterval(async()=>{try{const t=await(await fetch('stamp')).text();if(was&&t!==was)location.reload();was=t}catch(e){}},900)
