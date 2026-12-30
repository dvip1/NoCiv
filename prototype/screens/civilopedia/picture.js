// The pictures in the book: the round sign of an entry, and the large one on its page. Calmer in colour than elsewhere, because they lie on paper.
import {html,css,part,art} from '../../ui/base.js'
import {Round} from '../../ui/ring.js'
import {Thing,Flat,pictureOf,reliefOf} from '../../ui/thing.js'
import {find} from './book.js'
css`
.insign{position:relative;flex:none;filter:saturate(.7) brightness(.97)}
.plate{background:center/cover;box-shadow:0 0 0 1.5px #3a2c18,0 0 0 7px #e9ddc2,0 0 0 8.5px #6e5a3a,0 5px 9px 7px #0004;flex:none;filter:saturate(.7) brightness(.97)}
`
const missing=(kind,name)=>pictureOf(kind,name).missing
/** Under which name the picture of an entry is found: some share one */
const pictured=(kind,name)=>{
  const x=(find(kind,name)||{}).x||{}
  if(kind=='policy'&&(x.branch||/ Complete$/.test(name)))return['branch',x.in]
  if(kind=='belief'&&missing(kind,name))return['religion',x.type]
  if(kind=='promotion'){
    const ofUnit=name.match(/^\[(.*)\]/),first=name.replace(/ I+$/,'')
    if(ofUnit)return['unit',ofUnit[1]]
    return['promotion',!missing(kind,name)?name:!missing(kind,first)?first:'Morale']}
  return[kind,name]}
const painted=({kind,name})=>kind=='terrain'||kind!='nation'&&!pictureOf(...pictured(kind,name)).relief
/** One kind of picture in a row: true when one of them has no painting, then all are shown as reliefs */
export const asReliefs=list=>!list.every(painted)

const rgb=c=>`rgb(${c.join(',')})`
/** The banner of an empire as a disc in its own colours */
const Banner=({name,size})=>{const{x}=find('nation',name);return html`<div class="round" style=${`position:relative;width:${size}px;height:${size}px`}>
  <i class="in" style=${`background:radial-gradient(circle at 50% 25%,#fff2,#0003),${rgb(x.outer)}`}/><i class="rim"/>
  <${Flat} kind="nation" name=${x.cityState?'CityState':name} x=${size*.2} y=${size*.2} size=${size*.6} color=${rgb(x.inner)} style="filter:none"/></div>`}

/** The round picture of an entry. relief: the enamel one, even if there is a painting. file: any other picture, twice as wide as high */
export const Sign=part(import.meta.url,'Sign',({kind,name,file,size=46,relief})=>{
  const[k,n]=file?[]:pictured(kind,name),folder=k=='wonder'?'building':k
  const inside=file?html`<${Round} picture=${file} zoom=180 size=${size}/>`
    :k=='nation'?html`<${Banner} name=${n} size=${size}/>`
    :k=='terrain'?html`<${Round} picture=${`outside/land/${n}.webp`} size=${size}/>`
    :relief&&k!='belief'&&!missing(k,n)?html`<div class="thing relief" style=${`position:relative;width:${size}px;height:${size}px;background-image:${art(reliefOf(folder,n))}`}/>`
    :html`<${Thing} kind=${k} name=${n} size=${size}/>`
  return html`<div class="insign" style=${`width:${size}px;height:${size}px`}>${inside}</div>`})

/** The large picture: a painting is glued in as a plate, everything else is a medal */
export const LargePicture=part(import.meta.url,'LargePicture',({kind,name})=>{
  const file=kind=='terrain'?`outside/land/${name}.webp`:kind!='nation'&&!pictureOf(kind,name).relief&&pictureOf(kind,name).file
  return file?html`<div class="plate" style=${`width:200px;height:200px;margin:8px;background-image:${art(file)}`}/>`
    :html`<div style="margin:8px"><${Sign} kind=${kind} name=${name} size=200/></div>`})
