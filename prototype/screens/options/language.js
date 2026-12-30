// Options, language: every language in its own writing, and a few words of the game in the one you point at.
import {html,css,part,cx,useState} from '../../ui/base.js'
import {Board,Picture,Note} from '../../ui/board.js'
import {Button} from '../../ui/button.js'
import {CityLabel} from '../../ui/city-label.js'
import {washington} from '../../data/game.js'
import {languages} from '../../data/outside.js'
css`
.tongues{display:flex;flex-flow:column wrap;align-content:space-between;padding:26px 14px}
.tongue{display:flex;align-items:center;gap:10px;height:40px;width:216px;padding:0 8px;cursor:pointer;font-size:18.5px;font-weight:500;color:var(--on-wood);text-shadow:0 1px 2px #000;white-space:nowrap;border-width:9px;border-style:solid;border-color:transparent}
.tongue:hover{color:#fff}.tongue.key{color:var(--on-bone);text-shadow:none;font-weight:600}
`
/** Says at the right how much of it is there, when a good part is missing */
const unfinished=l=>Math.round(l.done)<95

const Spoken=part(import.meta.url,'Spoken',({l:{name,words:[next,build,city,,grass,forest,,research]}})=>html`
  <${Picture} src="outside/views/america.jpg" x=744 y=32 w=776 h=437>
    <${CityLabel} city=${{...washington,name:city}} x=402 y=26/>
    <${Note} x=22 y=26 style="padding:5px 12px 6px;font-size:18px;font-weight:500">${research}<//>
    <${Note} x=22 y=360 style="padding:6px 12px 7px;font-size:18px;font-weight:500">${grass}, ${forest}<//>
    <div class="col abs" style="right:22px;bottom:22px;gap:10px;align-items:flex-end"><${Button} style="font-size:18px">${name=='English'?'Choose production':build}<//><${Button} big>${next}<//></div>
  <//>`)

export const Page=()=>{
  const[chosen,setChosen]=useState('English'),[at,point]=useState(null),l=languages.find(l=>l.name==(at||chosen))
  return html`<${Board} class="tongues" x=36 y=32 w=684 h=734>${languages.map(l=>html`
      <div class=${cx('tongue',l.name==chosen&&'key pale')} onClick=${()=>setChosen(l.name)} onMouseEnter=${()=>point(l.name)} onMouseLeave=${()=>point(null)}>${l.own}</div>`)}<//>
    <${Spoken} l=${l}/>
    <div class="meaning" style="left:752px;top:496px;width:740px"><b style="font-size:30px">${l.own}</b>
      <span>${[l.name!=l.own&&l.name,unfinished(l)&&`${Math.round(l.done)} % is translated, the rest is in English.`].filter(Boolean).join('. ')}</span></div>`}
