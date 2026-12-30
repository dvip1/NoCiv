// The picture of anything in the game: <${Thing} kind="tech" name="Bronze Working" size=60/>
//   kinds: tech policy branch belief building unit promotion resource improvement religion citystate victory nation other
//   It takes, in this order: our own picture (OWN below), a painted one from 0 A.D., the game's icon as an enamel relief.
//   All of them are listed in data/pictures.json, made by make/icons.py. Another picture for one thing: add it to OWN.
import {html,css,part,place,cx} from './base.js'
import {hover} from './hover.js'
import {Round} from './ring.js'
const list=await (await fetch('data/pictures.json')).json()
export const OWN={building:{Monument:'monument',Granary:'granary',Shrine:'shrine','Temple of Artemis':'temple'},unit:{Settler:'settler',Worker:'worker',Scout:'scout',Warrior:'warrior',Archer:'archer'}}
/** Reliefs we drew ourselves (make/own_signs.py), art/relief/own/ */
export const OWN_RELIEF={unit:{B17:'b17',Zero:'zero'},victory:{Victory:'wreath'},other:{'Saved games':'drawer'}}
/** The relief of a thing, also when there is a painted picture of it: for rows where every picture is a relief */
export const reliefOf=(kind,name)=>`relief/${OWN_RELIEF[kind]&&OWN_RELIEF[kind][name]?'own/'+OWN_RELIEF[kind][name]:kind+'/'+name}.webp`
/** The file, and whether it is a relief with a rim of its own */
export const pictureOf=(kind,name)=>{const own=OWN[kind]&&OWN[kind][name];if(own)return{file:`pictures/${own}.png`};const drawn=OWN_RELIEF[kind]&&OWN_RELIEF[kind][name];if(drawn)return{file:`relief/own/${drawn}.webp`,relief:true};if(kind=='wonder')kind='building'
  if((list.painted[kind]||[]).includes(name))return{file:`painted/${kind}/${name}.webp`};if((list.relief[kind]||[]).includes(name))return{file:`relief/${kind}/${name}.webp`,relief:true};return{file:`relief/other/Question.webp`,relief:true,missing:true}}
/** A flat sign of the same thing: only for what something unlocks or who it belongs to */
export const flatOf=(kind,name)=>`flat/${kind=='wonder'||kind=='project'?'building':kind}/${name}.webp`
css`.thing.relief{border-radius:50%;background-size:100% 100%;box-shadow:0 0 0 1px #05070a,0 3px 7px #000b;flex:none}.thing.relief.off{filter:grayscale(.85) brightness(.55)}
.flatsign{flex:none;-webkit-mask:var(--m) center/contain no-repeat;mask:var(--m) center/contain no-repeat;filter:drop-shadow(0 1px 1px #000)}`
export const Thing=part(import.meta.url,'Thing',({kind,name,size=50,off,tip,card,side,onClick,style='',...p})=>{const q=pictureOf(kind,name);if(!q.relief)return html`<${Round} picture=${q.file} size=${size} off=${off} tip=${card||tip} onClick=${onClick} style=${style} ...${p}/>`
  return html`<div class=${cx('thing relief',off&&'off')} style=${place({...p,x:p.x!=null?p.x-size/2:null,y:p.y!=null?p.y-size/2:null,w:size,h:size})+`background-image:url("art/${q.file}");`+(onClick?'cursor:pointer;':'')+style} onClick=${onClick} ...${hover(card||tip,side)}/>`})
export const Flat=part(import.meta.url,'Flat',({kind,name,size=22,color='#c8d4dc',tip,style='',...p})=>html`<div class="flatsign" style=${place({...p,w:size,h:size})+`--m:url("art/${flatOf(kind,name)}");background:${color};`+style} ...${hover(tip)}/>`)
