// What the states of the city screen need besides `washington` in data/game.js: what can be built, the queue, land to buy, two young cities, and Washington on turn 246.
import {signed} from '../ui/base.js'
import {washington,empire} from './game.js'
import {cityTiles} from './map.js'
import {rules,find} from './rules.js'
export const sum=(list,g)=>list.reduce((a,x)=>a+(x[g]||0),0)

// ---------------------------------------------------------------- what can be built
/** Only names, pictures and a sentence. Cost, facts and what they need come from data/rules.json, the price in gold is worked out below */
const list=[
  ['Units',[['Settler','settler','Founds a new city. This city does not grow while it is built.'],['Worker','worker','Builds farms, mines and roads.'],['Scout','scout','Rough land does not slow it down.'],['Warrior','warrior','Your first soldiers.'],['Archer','archer','Shoots without being hit back.']]],
  ['Buildings',[['Monument','monument',''],['Granary','granary','Deer, bananas and wheat give 1 more food.'],['Shrine','shrine','']]],
  ['Wonders',[['Temple of Artemis','temple','Archers are built 15% faster.']]],
]
// Two things data/rules.json leaves out. A building without a cost of its own takes that of its technology's column (Techs.json), and some are dearer in gold (hurryCostModifier)
const COLUMN={1:{building:60,wonder:185}},DEARER={Settler:20,Granary:25,Monument:40}
/** What it costs in gold: IConstruction.getBaseGoldCost, then rounded down to tens. Wonders can't be bought */
export const goldFor=(cost,dearer=0)=>Math.floor((30*cost)**.75*(1+dearer/100)/10)*10
const YIELDS=['food','production','gold','science','culture','faith','happiness'],Name=g=>g[0].toUpperCase()+g.slice(1)
const factsOf=(x,unit)=>unit?[['Moves',x.movement],['Strength',x.strength],['Shooting',x.rangedStrength],['Range',x.rangedStrength&&(x.range||2)]].filter(f=>f[1]).map(([k,v])=>[k,''+v])
  :[...YIELDS.filter(g=>x[g]).map(g=>[Name(g),'+'+x[g],g]),...x.effects.map(e=>e.match(/^(\+\d+%) (\w+) in all cities$/)).filter(Boolean).map(m=>[m[2]+' in all your cities',m[1],m[2].toLowerCase()]),...(x.maintenance?[['Each turn','−'+x.maintenance,'gold']]:[])]
const everything=list.map(([title,l])=>[title,l.map(([name,picture,words])=>{const unit=title=='Units',x=find(unit?rules.units:rules.buildings,name),tech=x.requiredTech&&find(rules.techs,x.requiredTech),cost=x.cost||COLUMN[tech.column][x.wonder?'wonder':'building'],people=x.effects.map(e=>e.match(/^Requires at least (\d+) population/)).find(Boolean)
  return{name,picture,words,unit,cost,tech:x.requiredTech,people:people?+people[1]:1,gold:x.wonder?0:goldFor(cost,DEARER[name]),facts:factsOf(x,unit)}})])
export const item=name=>everything.flatMap(g=>g[1]).find(i=>i.name==name)
/** What a city can build: known = technologies, without = names that are built already */
export const canBuild=(without=[],known=empire.known)=>everything.map(([t,l])=>[t,l.filter(i=>(!i.tech||known.includes(i.tech))&&!without.includes(i.name))]).filter(g=>g[1].length)

// ---------------------------------------------------------------- turn 29
/** The tiles at the start. locked: the citizen stays there, whatever the city aims for */
export const tiles29=cityTiles.map((t,i)=>({...t,id:i,locked:t.x==798&&t.y==432}))
/** What the city brings with these tiles. Without tiles it has 2 food, 4 production, 7 gold; a citizen eats 2 food, a free one makes 1 production */
export const city29=(tiles,people=washington.people)=>{const at=tiles.filter(t=>t.on),free=people-at.length,food=2+sum(at,'food')-2*people,production=4+sum(at,'production')+free,gold=7+sum(at,'gold')
  return{...washington,people,free,food,made:production,growsIn:food>0?Math.ceil(4/food):0,foodHave:59,foodNeed:63,yields:{...washington.yields,food:signed(food),production:''+production,gold:''+gold}}}
/** New York, the second city: founded on turn 23, its citizen works one tile. Agrees with data/empire.js. has: what already stands there */
export const newYork={name:'New York',owner:'america',people:1,strength:8,grown:.2,foodHave:3,foodNeed:15,has:['Monument','Shrine'],yields:{food:'+2',production:'2',science:'1',gold:'1',culture:'4',faith:'1'}}
/** Two cities where nothing is built yet. base: what the city itself brings, before its citizens work. known: the technologies */
export const young={
  newyork:{city:newYork,base:{food:2,production:2,gold:0},known:empire.known},
  first:{city:{...washington,people:1,strength:8,grown:0,foodHave:0,foodNeed:15,has:[],yields:{science:'4',culture:'1',faith:'0'}},base:{food:2,production:4,gold:4},known:['Agriculture']},   // the Palace: 3 production, gold and science, 1 culture
}
export const queueMax=10                                       // CityConstructions.queueMaxSize, with what is built now
export const queueExample=['Worker','Granary','Shrine','Warrior'] // what #city/queue starts with
export const nowBuilt={name:'Monument',picture:'monument',have:washington.have,cost:washington.cost}

// ---------------------------------------------------------------- land to buy, turn 29
// 50 gold for the distance, 5 more for every tile the city has claimed (CityExpansionManager.kt): all of these are 3 tiles away
export const land={gold:318,price:160,more:5,culture:{have:142,need:177,each:7}}
/** Free tiles next to the border. q, r: their place on the grid. next: culture will bring this one */
export const freeTiles=[
  {id:'deer',q:3,r:-1,name:'Forest with deer',food:2,production:1,next:true},
  {id:'se',q:3,r:0,name:'Forest',food:1,production:1},
  {id:'ne',q:3,r:-2,name:'Grassland',food:2},
  {id:'north',q:-1,r:-2,name:'Forest',food:1,production:1},
  {id:'north2',q:1,r:-3,name:'Grassland',food:2},
  {id:'river',q:-3,r:2,name:'Grassland, river',food:2,gold:1},
  {id:'west',q:-3,r:1,name:'Grassland',food:2},
  {id:'hill',q:3,r:-3,name:'Hill',production:2},
  {id:'plains',q:2,r:1,name:'Plains',food:1,production:1},
  {id:'south',q:1,r:2,name:'Plains',food:1,production:1},
]
/** From the grid to the picture art/maps/city.jpg, a perspective fitted to the tiles we know */
const H=[108.413379,-40.5695465,634.344737,-.83422948,59.7209341,361.474847,-.000573072863,-.0514845438]
const spot=(X,Y)=>{const w=H[6]*X+H[7]*Y+1;return[(H[0]*X+H[1]*Y+H[2])/w,(H[3]*X+H[4]*Y+H[5])/w]}
export const middle=({q,r})=>spot(1.5*q,Math.sqrt(3)*(r+q/2))
export const corners=({q,r})=>[0,1,2,3,4,5].map(k=>spot(1.5*q+Math.cos(Math.PI/3*k),Math.sqrt(3)*(r+q/2)+Math.sin(Math.PI/3*k)))

// ---------------------------------------------------------------- turn 246
/** What a specialist brings, and the great person he helps (Specialists.json) */
export const kinds={Scientist:{gives:{science:3},great:'Great Scientist'},Merchant:{gives:{gold:3},great:'Great Merchant'},Engineer:{gives:{production:2},great:'Great Engineer'},Artist:{gives:{culture:2},great:'Great Artist'}}
/** What stands in the city: gives, keep = gold each turn, sell = a tenth of its cost, more = what isn't a plain number, places = specialists */
export const standing=[
  ['Places for specialists',[
    {name:'University',more:['science','+33%'],keep:2,sell:16,places:'Scientist',n:2},
    {name:'Public School',gives:{science:10},keep:3,sell:30,places:'Scientist',n:1},
    {name:'Market',gives:{gold:2},more:['gold','+25%'],sell:10,places:'Merchant',n:1},
    {name:'Bank',gives:{gold:2},more:['gold','+25%'],sell:20,places:'Merchant',n:1},
    {name:'Workshop',gives:{production:2},more:['production','+10%'],keep:2,sell:12,places:'Engineer',n:1},
    {name:'Factory',gives:{production:4},more:['production','+10%'],keep:3,sell:36,places:'Engineer',n:2},
    {name:'Windmill',gives:{production:2},more:['production','+10%'],keep:2,sell:25,places:'Engineer',n:1},
    {name:'Amphitheater',gives:{culture:3},keep:2,sell:10,places:'Artist',n:1},
    {name:'Opera House',gives:{culture:4},keep:2,sell:20,places:'Artist',n:1}]],
  ['Buildings',[
    {name:'Library',gives:{science:7},keep:1,sell:7},
    {name:'Hydro Plant',gives:{production:5},keep:3,sell:36},
    {name:'Granary',gives:{food:2},keep:1,sell:6},
    {name:'Monument',gives:{culture:2},keep:1,sell:4},
    {name:'Shrine',gives:{faith:1},keep:1,sell:4},
    {name:'Temple',gives:{faith:2},keep:2,sell:10},
    {name:'Colosseum',gives:{happiness:2},keep:1,sell:10},
    {name:'Theatre',gives:{happiness:3},keep:2,sell:20},
    {name:'Aqueduct',words:'40% of the food stays when the city grows',keep:1,sell:10}]],
  ['Wonders',[
    {name:'Palace',gives:{production:3,gold:3,science:3,culture:1}},
    {name:'National College',gives:{science:3,culture:1},more:['science','+50%']},
    {name:'Ironworks',gives:{production:8,culture:1}},
    {name:'Temple of Artemis',gives:{culture:1},more:['food','+10%']},
    {name:'Stonehenge',gives:{faith:5}},
    {name:'The Great Library',gives:{science:3,culture:1}},
    {name:'The Pyramids',gives:{culture:1},words:'Workers are 25% faster'},
    {name:'Hanging Gardens',gives:{food:6,culture:1}},
    {name:'Sistine Chapel',gives:{culture:1},more:['culture','+25%']},
    {name:'Notre Dame',gives:{faith:4},words:'10 more happiness'}]],
]
/** The same land with farms, a pasture and lumber mills. on: where the citizens are at the start */
const better=t=>t.x==798&&t.y==432?{food:3,production:3}:t.production?{food:1,production:3}:{food:4,production:0}
const busy=[[798,432],[458,432],[797,295],[474,296],[961,360],[946,235],[511,182],[311,361],[263,510]]
export const tiles246=cityTiles.map((t,i)=>({...t,...better(t),id:i,on:busy.some(b=>b[0]==t.x&&b[1]==t.y),locked:false}))
export const atWork246={Scientist:3,Merchant:1,Engineer:1,Artist:0}
/** What the city brings on turn 246, from its tiles, its buildings and its specialists */
export const city246=(tiles,work,sold=[])=>{const people=14,at=tiles.filter(t=>t.on),has=standing.flatMap(g=>g[1]).filter(b=>!sold.includes(b.name)),workers=Object.values(work).reduce((a,b)=>a+b),free=people-at.length-workers
  const part=(good)=>1+has.filter(b=>b.more&&b.more[0]==good).reduce((a,b)=>a+parseInt(b.more[1])/100,0),built=good=>has.reduce((a,b)=>a+((b.gives||{})[good]||0),0),by=(kind,good)=>work[kind]*kinds[kind].gives[good]
  const food=Math.floor((2+built('food')+sum(at,'food'))*part('food'))-2*people,production=Math.floor((1+built('production')+sum(at,'production')+by('Engineer','production')+free)*(part('production')+.25)),science=Math.floor((people+built('science')+by('Scientist','science'))*part('science'))
  const gold=Math.floor((18+built('gold')+sum(at,'gold')+by('Merchant','gold'))*part('gold'))-has.reduce((a,b)=>a+(b.keep||0),0)   // 18: roads to the other cities. A quarter more production: the railroad
  return{...washington,people,free,workers,onLand:at.length,food,made:production,strength:46,foodHave:140,foodNeed:165,growsIn:food>0?Math.ceil(25/food):0,grown:140/165,yields:{food:signed(food),production:''+production,science:''+science,gold:''+gold,culture:''+Math.floor((built('culture')+by('Artist','culture'))*part('culture')),faith:''+built('faith')}}}
export const now246={name:'Cristo Redentor',picture:'../city/cristo-redentor.png',have:905,cost:1250}
/** CityFocus.kt: what the city looks for when it sends its citizens to work itself. weight: how much more that counts */
export const aims=[['default','The city decides',{}],['food','Food',{food:3.05}],['production','Production',{production:3.05}],['science','Science',{science:3.05}],['gold','Gold',{gold:3.05}],['culture','Culture',{culture:3.05}],['faith','Faith',{faith:3.05}]]
/** Sends all citizens to work again, the way the game does it: the best places first, but nobody may starve */
export const arrange=(tiles,sold,weight)=>{const slots=standing[0][1].filter(b=>!sold.includes(b.name)).flatMap(b=>Array(b.n).fill(b.places)),worth=g=>Object.entries(g).reduce((a,[k,v])=>a+v*(weight[k]||(k=='food'?1.1:1)),0)
  const all=[...tiles.map(t=>({t,food:t.food,w:worth({food:t.food,production:t.production,gold:t.gold})+(t.locked?99:0)})),...slots.map(k=>({k,food:0,w:worth(kinds[k].gives)}))].sort((a,b)=>b.w-a.w),take=all.slice(0,14),rest=all.slice(14)
  while((sum(take,'food')+10)*1.1<28){const bad=take.reduce((a,x)=>x.food<a.food||(x.food==a.food&&x.w<a.w)?x:a),good=rest.filter(x=>x.food>bad.food).sort((a,b)=>b.food-a.food)[0];if(!good)break;take.splice(take.indexOf(bad),1,good);rest.splice(rest.indexOf(good),1,bad)}
  const work={Scientist:0,Merchant:0,Engineer:0,Artist:0};take.forEach(x=>x.k&&work[x.k]++);return{tiles:tiles.map(t=>({...t,on:take.some(x=>x.t==t)})),work}}
