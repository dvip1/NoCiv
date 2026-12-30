// Options, game: moving units, cities, workers, saving.
import {html,useState,useEscape} from '../../ui/base.js'
import {Board} from '../../ui/board.js'
import {autosaveTurns} from '../../data/outside.js'
import {Switch,Rail,Choice,Groove,Meaning,Low} from './instruments.js'
import {GameView} from './view.js'

export const ids=['idle','cycle','confirm','single','sites','roads','autosave','hold','near','arrows','circles',
  'production','specialists','bombard','replace','forests','start','upgrade','tutorials','trade','promotions']

const Main=p=>html`
  ${['idle','cycle','confirm'].map((id,i)=>html`<${Switch} id=${id} x=${125+i*216} y=40 w=196 large ...${p}/>`)}
  <${Groove} y=262/>
  ${['single','sites','roads'].map((id,i)=>html`<${Switch} id=${id} x=${125+i*216} y=290 w=196 large ...${p}/>`)}
  <${Groove} y=512/>
  <${Rail} id="autosave" x=56 y=562 w=568 words=${autosaveTurns} ...${p}/>`

const FOUR=[['hold','near','arrows','circles'],['production','specialists','bombard','replace'],['forests','start','upgrade','trade']]
const Rare=p=>html`
  ${FOUR.map((l,k)=>html`${l.map((id,i)=>html`<${Switch} id=${id} x=${93+i*165} y=${28+k*182} ...${p}/>`)}<${Groove} y=${196+k*182}/>`)}
  <${Switch} id="tutorials" x=93 y=576 ...${p}/>
  <${Choice} id="promotions" x=226 y=608 list=${[['all','For all units'],['auto','For automated units'],['off','Off']]} ...${p}/>`

export const Page=p=>{
  const[more,show]=useState(false),setMore=on=>{show(on);p.point(on?'hold':null)}   // what is explained first
  useEscape(more,()=>setMore(false))
  // the picture shows the orders, not what the page "Display" shows
  const now={...p.now,yields:false,worked:false,map3d:true,size:2,text:100}
  return html`<${Board} x=36 y=32 w=684 h=734 screws="tl tr bl br">${more?html`<${Rare} ...${p}/>`:html`<${Main} ...${p}/>`}<//>
    <${GameView} now=${now} at=${p.at} orders/><${Meaning} id=${p.at}/><${Low} p=${p} more=${more} setMore=${setMore}/>`}
