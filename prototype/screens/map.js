// The map, and what has to be done before the turn can end: something to build, a unit without orders, then the end of the turn.
// What is round the map is put together in hud/map-view.js.
import {html,go} from '../ui/base.js'
import {MapView} from '../hud/map-view.js'
import {UnitPanel} from '../hud/unit-panel.js'
import {play} from '../data/game.js'
import {tileAt} from '../data/moments.js'
const plains=tileAt([1,2])
export default ({state})=>{const step=state=='unit'?'alert':state=='next'||state=='golden'||play.newYork?'next':'build',press={build:()=>go('city/newyork'),alert:()=>go('map/next'),next:()=>go('turn/wait')}[step]
  return html`<${MapView} start=${{options:'shows',more:'more',world:'world'}[state]||null} chosen=${step=='alert'} onUnit=${u=>u.kind=='worker'?go('map/unit'):u.kind=='warrior'?go('units/move'):u.foe&&go('units/attack')}
    turn=${{now:step,golden:state=='golden',onClick:press,waits:step=='build'?[['alert','Worker needs orders',()=>go('map/unit')]]:[]}} above=${step=='alert'&&html`<${UnitPanel}/>`}/>`}
