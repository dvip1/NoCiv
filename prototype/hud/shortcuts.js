// The round buttons for the large screens: left what you decide often, right what you look up.
import {html,part,go} from '../ui/base.js'
import {Board} from '../ui/board.js'
import {Disc} from '../ui/disc.js'
export const left=[['science','sky','Research','research'],['policies','violet','Policies','policies'],['faith','slate','Religion','religion'],['castle','blue','Cities','empire/cities'],['units','grey','Units','empire/units'],['chart','brown','Statistics','empire/statistics'],['bell','blue','News from earlier turns','empire/news']]
export const right=[['politics','blue','Politics','empire/politics'],['trade','blue','Trades','empire/trades'],['wonders','blue','Wonders','empire/wonders'],['resources','blue','Resources','empire/resources'],['more','blue','More','more']]
export const Shortcuts=part(import.meta.url,'Shortcuts',({onMore,more})=>html`<div>
  <${Board} x=-8 y=24 w=416 h=64 screws="br">${left.map(([icon,tone,name,to],i)=>html`<${Disc} icon=${icon} tone=${tone} size=49 x=${39+i*56} y=${35} tip=${name} onClick=${()=>go(to)}/>`)}<//>
  <${Board} x=1322 y=24 w=286 h=62 screws="bl">${right.map(([icon,tone,name,to],i)=>html`<${Disc} icon=${icon} tone=${tone} size=44 x=${43+i*52} y=${34} tip=${to=='more'&&more?null:name} onClick=${()=>to=='more'&&onMore?onMore():go(to)}/>`)}<//></div>`)
