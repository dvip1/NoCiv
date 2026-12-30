// Options, display: how the map and the interface look.
import {html,useState,useEscape} from '../../ui/base.js'
import {Board} from '../../ui/board.js'
import {sizes} from '../../data/outside.js'
import {Switch,Sign,Rail,Choice,Groove,Meaning,Low} from './instruments.js'
import {GameView} from './view.js'

/** The options of this page: Reset takes back these. The first one is explained when nothing is pointed at */
export const ids=['map3d','animate','quality','size','text','window','yields','worked','res','icons',
  'fastFights','minimap','improvementIcons','zoomButtons','continuous','alternative','pixel','tiles','figures']

const Main=p=>html`
  <${Switch} id="map3d" x=112 y=36 large ...${p}/><${Switch} id="animate" x=284 y=36 large ...${p}/>
  <${Rail} id="quality" x=404 y=78 w=220 words=${['Low','Medium','High','Ultra']} ...${p}/>
  <${Groove} y=246/>
  <${Rail} id="size" x=56 y=284 w=568 words=${sizes} ...${p}/>
  <${Rail} id="text" x=56 y=420 w=568 min=70 max=150 say=${v=>v+' %'} ...${p}/>
  <${Groove} y=534/>
  <${Choice} id="window" x=56 y=586 list=${[['full','Fullscreen'],['window','Windowed'],['borderless','Borderless']]} ...${p}/>`

const Rare=p=>html`
  <${Sign} id="yields" x=88 y=38 ...${p}/><${Sign} id="worked" x=206 y=38 ...${p}/><${Sign} id="res" x=324 y=38 ...${p}/>
  <${Rail} id="icons" x=420 y=52 w=204 min=0 max=10 say=${v=>v*10+' %'} ...${p}/>
  <${Groove} y=178/>
  ${['fastFights','minimap','improvementIcons','zoomButtons'].map((id,i)=>html`<${Switch} id=${id} x=${93+i*165} y=202 ...${p}/>`)}
  <${Groove} y=372/>
  ${['continuous','alternative','pixel'].map((id,i)=>html`<${Switch} id=${id} x=${125+i*216} y=394 w=190 ...${p}/>`)}
  <${Groove} y=564/>
  <${Choice} id="tiles" x=48 y=600 list=${['HexaRealm','FantasyHex','Minimal'].map(n=>[n,n])} ...${p}/>
  <${Choice} id="figures" x=410 y=600 list=${[['AbsoluteUnits','AbsoluteUnits'],['none','None']]} ...${p}/>`

export const Page=p=>{
  const[more,show]=useState(false),setMore=on=>{show(on);p.point(on?'yields':null)}   // what is explained first
  useEscape(more,()=>setMore(false))
  return html`<${Board} x=36 y=32 w=684 h=734 screws="tl tr bl br">${more?html`<${Rare} ...${p}/>`:html`<${Main} ...${p}/>`}<//>
    <${GameView} now=${p.now} at=${p.at}/><${Meaning} id=${p.at}/><${Low} p=${p} more=${more} setMore=${setMore}/>`}
