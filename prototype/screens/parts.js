// Every part on one page, with the file it comes from. Look here before making a new one.
import {html,css,go,useState} from '../ui/base.js'
import {Scroll,Lever,Slider,Bar} from '../ui/control.js'
import {Board,Well,Note,Nameplate,Heading,Picture} from '../ui/board.js'
import {Button,Close,Keys} from '../ui/button.js'
import {Disc,Symbol,Good,Amount,Nation} from '../ui/disc.js'
import {Round,Ring} from '../ui/ring.js'
import {Row} from '../ui/row.js'
import {Thing,Flat} from '../ui/thing.js'
import {Banner} from '../ui/banner.js'
import {Medal,Sign} from '../ui/medal.js'
import {ChoiceBar} from '../ui/choice.js'
import {CityLabel} from '../ui/city-label.js'
import {Badge} from '../ui/unit.js'
import {Yields} from '../hud/scene.js'
import {washington,nations} from '../data/game.js'
css`.parts{position:absolute;inset:0;background:url(art/pieces/sheet-leather-green.jpg) 0 0/380px 308px}
.parts .grid{display:grid;grid-template-columns:repeat(3,1fr);gap:26px 34px;padding:22px 30px 60px;align-items:start}.parts .cell>.what{display:flex;gap:10px;align-items:baseline;margin-bottom:10px}.parts .cell>.what b{font-size:18px;font-weight:500}.parts .cell>.what span{font:14px monospace;color:#c5cfb9}.parts .cell p{margin:8px 0 0;font-size:14.5px;color:#cfd6c6;line-height:1.35}
.parts .show{display:flex;flex-wrap:wrap;gap:14px;align-items:center;position:relative}`
const Cell=({name,file,say,children})=>html`<div class="cell"><div class="what"><b>${name}</b><span>${file}</span></div><div class="show">${children}</div>${say&&html`<p>${say}</p>`}</div>`
const Live=()=>{const[tab,setTab]=useState('b'),[on,setOn]=useState(true),[v,setV]=useState(60),[s,setS]=useState(3);return html`
  <${Cell} name="Keys" file="ui/button.js" say="Tabs and choices. The chosen key is pale, as everything that is on."><${Keys} value=${tab} onChange=${setTab} options=${[['a','Units'],['b','Buildings'],['c','Wonders']]}/><//>
  <${Cell} name="Lever, Slider, Bar" file="ui/control.js" say="For the options. Never a tick box, never an input field."><${Lever} on=${on} onChange=${setOn}/><${Lever} on=${!on} onChange=${v=>setOn(!v)}/><${Slider} w=220 value=${v} onChange=${setV}/><${Slider} w=220 steps=${['a','b','c','d','e','f']} value=${s} onChange=${setS}/><${Bar} w=160 part=${v/100} tone="green"/><${Bar} w=160 part=.4 tone="amber"/><//>`}
export default()=>html`<div class="parts"><${Scroll} x=0 y=0 w=1592 h=900><div class="grid">
  <${Cell} name="Board" file="ui/board.js" say="Walnut with a brass edge: the ground of every panel. Screws where a corner is empty."><${Board} w=300 h=90 screws="tl tr bl br"/><//>
  <${Cell} name="Well" file="ui/board.js" say="Let into a board. Leather for information, enamel for what matters, bone for what is on.">${['leather','leather-green','leather-violet','leather-red','leather-brown','enamel-blue','enamel-violet','enamel-red','enamel-green','bone'].map(k=>html`<${Well} kind=${k} w=84 h=50 tip=${k}/>`)}<//>
  <${Cell} name="Note, Nameplate, Heading" file="ui/board.js"><${Note} h=34>Washington has grown to 6<//><${Nameplate} w=220 h=44><div class="mid" style="height:28px">THE GREAT LIBRARY</div><//><${Heading} open=${true} w=260>Buildings<//><//>
  <${Cell} name="Picture" file="ui/board.js" say="For paintings and views."><${Picture} src="maps/city.jpg" w=260 h=130/><//>
  <${Cell} name="Button" file="ui/button.js" say="Blue is normal, dark is the second choice, red is for what can't be undone. What can't be pressed says why when you point at it."><${Button}>Trade<//><${Button} icon="gold">Buy<//><${Button} tone="dark">Not now<//><${Button} tone="red">Declare war<//><${Button} tone="green">Accept<//><${Button} why="Not enough gold: you have 318, it costs 500">Buy<//><${Button} big>Start the game<//><${Close}/><//>
  <${Live}/>
  <${Cell} name="Disc" file="ui/disc.js" say="Round with a relief: something to press. Pale is on or at work, dark is off or free.">${['science-sky','policies-violet','faith-slate','castle-blue','units-grey','chart-brown','bell-blue','politics-blue','archer-red','build-steel','alert-blue','more-blue'].map(d=>html`<${Disc} icon=${d.split('-')[0]} tone=${d.split('-')[1]} size=48 tip=${d}/>`)}${['yields','worked','res','impr','moves'].flatMap(k=>[html`<${Disc} icon=${'show-'+k} tone="on" size=36/>`,html`<${Disc} icon=${'show-'+k} tone="off" size=36/>`])}<//>
  <${Cell} name="Good, Amount" file="ui/disc.js" say="What a city brings. The same sign everywhere.">${['food','production','gold','science','culture','faith','happiness','horses','heart','sun'].map(g=>html`<${Good} of=${g} size=30 tip=${g}/>`)}<${Amount} of="gold">318<//><${Amount} of="culture">+11<//><//>
  <${Cell} name="Nation" file="ui/disc.js" say="Whose it is: flat, in the empire's colours.">${Object.keys(nations).map((n,i)=>html`<${Nation} of=${n} mood=${[null,'friend','neutral','war','friend'][i]} tip=${nations[n].name}/>`)}<//>
  <${Cell} name="Thing" file="ui/thing.js" say="A picture for anything in the game, painted where there is one, otherwise the game's icon as a relief.">${[['tech','Bronze Working'],['tech','Writing'],['tech','Radio'],['building','Monument'],['building','Library'],['wonder','Big Ben'],['unit','Archer'],['unit','Tank'],['policy','Legalism'],['branch','Tradition'],['promotion','Medic'],['resource','Horses'],['resource','Wine'],['improvement','Farm'],['religion','Buddhism'],['citystate','Maritime'],['belief','Pilgrimage'],['victory','Cultural']].map(([k,n])=>html`<${Thing} kind=${k} name=${n} size=52 tip=${k+': '+n}/>`)}<//>
  <${Cell} name="Flat, Symbol" file="ui/thing.js, ui/disc.js" say="Signs in one colour. Only for what something unlocks.">${[['unit','Spearman'],['building','Barracks'],['wonder','Statue of Zeus'],['improvement','Farm'],['resource','Iron']].map(([k,n])=>html`<${Flat} kind=${k} name=${n} size=30 tip=${n}/>`)}<${Symbol} icon="steps" size=30/><//>
  <${Cell} name="Ring, Round" file="ui/ring.js" say="A picture, and the same with a channel that fills."><${Ring} picture="pictures/monument.png" size=96 part=.3 tone="amber"/><${Ring} picture="pictures/worker.png" size=96 part=1 tone="green"/><${Ring} picture="discs/policies-violet.png" zoom=122 size=80 part=.6 tone="violet"/><${Round} picture="pictures/archer.png" size=60/><${Round} picture="pictures/archer.png" size=60 off/><//>
  <${Cell} name="Row" file="ui/row.js" say="A line in a list. Grey when it can't be chosen, with the reason in its card."><div style="width:300px"><${Row} picture="pictures/granary.png" name="Granary" second="9 turns"/><${Row} picture="pictures/shrine.png" name="Shrine" second="6 turns" on/><${Row} picture="pictures/temple.png" name="Temple of Artemis" second="Can only be built" off last/></div><//>
  <${Cell} name="City label" file="ui/city-label.js" say="Citizens, growth, capital, name, what it builds, and its strength on top."><div style="width:240px;height:60px;position:relative"><${CityLabel} city=${washington} x=120 y=26/></div><//>
  <${Cell} name="Badge, Yields" file="ui/unit.js, hud/scene.js" say="Round is yours, five corners is an enemy."><div style="width:240px;height:60px;position:relative"><${Badge} kind="warrior" owner="america" x=20 y=22/><${Badge} kind="archer" owner="greece" foe x=70 y=22 health=55/><${Yields} x=170 y=12 gives=${['food','food','production','gold']}/></div><//>
  <${Cell} name="Banner" file="ui/banner.js" say="Stands for an empire where others show a face."><${Banner} of="egypt" h=250/><${Banner} of="japan" h=250/><${Banner} of="geneva" h=250/><//>
  <${Cell} name="Medal" file="ui/medal.js" say="A thing to pick up from a tray. The second one was picked up, only its hollow is left."><div style="position:relative;width:480px;height:190px"><${Medal} x=0 y=0 w=220 size=90 name="Shinto" lines=${['+1 Faith from every Shrine']} onPick=${()=>{}}><${Sign} name="Shinto" size=90/><//><${Medal} x=230 y=0 w=220 size=90 name="Buddhism" held onPick=${()=>{}}/></div><//>
  <${Cell} name="Choice bar" file="ui/choice.js" say="For what can't be undone: you hold it first, and nothing happens before the button."><div style="position:relative;width:480px;height:90px"><${ChoiceBar} x=0 y=0 w=480 h=84 empty="One can be adopted" button="Adopt" why="Choose a policy first"/></div><//>
  </div><//></div>`
