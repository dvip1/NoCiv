// Words and numbers of the screens before and around the game: main menu, menu in the game, new game, loading.
// Empires, leaders, units and quotes come from the game itself (data/rules.json). Here is only how we say it.
import {nations as known,now} from './game.js'
import {playing} from './outside.js'

export const version='0.1.0'

/** The game to continue: the newest of data/outside.js, as far as it was played in the meantime */
export const lastGame=()=>({...playing,turn:now().turn,year:now().year})

/** What the main menu offers only as words: name, where, what it says when you point at it. null: not part of the prototype */
export const quietly=[['Civilopedia','civilopedia','F1'],['Map editor',null,'Draw a map of your own'],['Options','options','O'],['Mods','mods','D'],['Quit',null]]

/** What the menu in the game leads to: name, where, its relief (art/relief), its keys (KeyboardBinding.kt) */
export const inGame={
  main:[['Save game','saves/save','other/Score','Ctrl S'],['Load game','saves','own/drawer','Ctrl L']],
  look:[['Options','options','other/Options','Ctrl O'],['Civilopedia','civilopedia','building/The Great Library','F1'],['Victory','victory','own/wreath','F8']],
  leave:[['New game','newgame','Ctrl N'],['Main menu','title'],['Quit',null,'Ctrl Q. The game is saved first']],
}

/** Two turns of the same evening at one computer: who comes next */
export const handOver='egypt'
/** Whose quote the loading screen shows: any technology */
export const quoteOf='Masonry'

// --- the empires -------------------------------------------------------------------------------------------------

/** What each empire does better, in a player's words. The exact rule is in rules.nations[].effects */
export const strengths={
  America:['Your soldiers see one tile farther.','Buying land costs half.'],
  Arabia:['Every trade route brings 1 more gold.','Your oil wells give twice as much.'],
  Austria:['Buy a city-state that has been your ally for 5 turns.'],
  Aztecs:['Every soldier you kill brings culture.'],
  Babylon:['Learn Writing and a Great Scientist appears.','The next ones come 50% faster.'],
  Byzantium:['Your religion has one belief more, of any kind.'],
  Carthage:['Every city at the coast has a harbor for free.','After your first Great General, soldiers cross mountains.'],
  Celts:['Cities next to wild forest bring faith.'],
  China:['Great Generals help twice as much.','They come 50% faster, admirals too.'],
  Denmark:['Soldiers at sea move 1 tile farther and land fast.','Pillaging costs no movement.'],
  Egypt:['Wonders are built 20% faster.'],
  England:['Ships move 2 tiles farther.','One more spy from the Renaissance on.'],
  Ethiopia:['20% stronger against an empire with more cities than you.'],
  France:['Every city brings 2 more culture, until you learn Steam Power.'],
  Germany:['Barbarians you defeat in their camp often join you.','Soldiers on land cost a quarter less each turn.'],
  Greece:['City-states stay your friends twice as long.','Their land is as good as your own.'],
  Inca:['Hills don’t slow you down.','Roads cost half, on hills nothing.'],
  India:['Citizens cause half the unhappiness.','But every city causes twice as much.'],
  Iroquois:['Your own forests and jungles are as good as roads.'],
  Japan:['Wounded soldiers fight as hard as healthy ones.'],
  Korea:['Every specialist brings 2 more science.','Science buildings in your capital speed up research.'],
  Mongolia:['Riders move 1 tile farther.','30% stronger against city-states.'],
  Persia:['Golden ages last 50% longer.','In them your units are faster and stronger.'],
  Polynesia:['Cross the oceans from the first turn on.','10% stronger near a Moai.'],
  Rome:['What Rome already has is built 25% faster in your other cities.'],
  Russia:['Horses, iron and the like bring 1 more production.','Horses, iron and uranium count twice.'],
  Siam:['City-states give half as much again: food, culture and faith.'],
  Songhai:['Three times the gold from barbarian camps and captured cities.','Soldiers fight well from the water.'],
  Spain:['Finding a natural wonder brings gold, 500 if you are the first.','They bring you twice as much.'],
  Sweden:['Friendships bring both sides 10% more great people.','City-states love to get one as a present.'],
  'The Huns':['Every pasture brings 1 more production.','You start with Animal Husbandry.'],
  'The Maya':['From Theology on, a great person for free every 394 years.'],
  'The Netherlands':['Sell your last luxury and keep half its happiness.'],
  'The Ottomans':['Ships cost only a third each turn.','Half of the barbarian ships you defeat join you.'],
}
/** What an empire's own units and buildings do better than the ones they replace */
export const better={
  Minuteman:'Rough land doesn’t slow it down',B17:'Stronger, above all against cities','Camel Archer':'Shoots and rides on',Bazaar:'Doubles the luxuries around the city',Hussar:'Faster, and strong from the side','Coffee House':'25% more great people',
  Jaguar:'At home in forest and jungle','Floating Gardens':'More food from lakes',Bowman:'Stronger','Walls of Babylon':'Twice as solid',Dromon:'Shoots, and sinks other ships',Cataphract:'Stronger but slower',
  Quinquereme:'Stronger','African Forest Elephant':'Frightens the enemies next to it','Pictish Warrior':'Brings faith for every kill','Ceilidh Hall':'3 more happiness','Chu-Ko-Nu':'Shoots twice','Paper Maker':'2 more gold',
  Berserker:'Faster, and attacks from the sea','Norwegian Ski Infantry':'Strong on hills and snow','War Chariot':'Faster, needs no horses','Burial Tomb':'2 more happiness, costs nothing',Longbowman:'Shoots 1 tile farther','Ship of the Line':'Stronger, sees farther',
  'Mehal Sefari':'Strongest near your capital',Stele:'2 faith',Musketeer:'Stronger','Foreign Legion':'20% stronger abroad',Landsknecht:'Costs half',Panzer:'Stronger and faster',Hoplite:'Stronger','Companion Cavalry':'Stronger and faster',
  Slinger:'Slips away from an attack','War Elephant':'Stronger but slower','Mughal Fort':'2 culture, later gold','Mohawk Warrior':'Strong in forest and jungle',Longhouse:'Production from forests',Samurai:'Strong in open land','Zero':'Hunts other fighters',
  'Hwach\'a':'Nearly twice as strong','Turtle Ship':'Much stronger, stays near the coast',Keshik:'Shoots and rides on',Khan:'Faster, and heals the others','Persian Immortal':'Heals faster','Satrap\'s Court':'2 more happiness','Maori Warrior':'Frightens the enemies next to it',
  Ballista:'Stronger',Legion:'Stronger, builds roads',Cossack:'Hunts the wounded',Krepost:'Land grows faster and is cheaper','Naresuan\'s Elephant':'Crushes riders',Wat:'3 culture','Mandekalu Cavalry':'Cheaper','Mud Pyramid Mosque':'2 culture, costs nothing',
  Conquistador:'Founds cities overseas',Tercio:'Stronger, stops riders',Hakkapeliitta:'Takes a Great General along',Carolean:'Heals every turn','Horse Archer':'Stronger','Battering Ram':'Breaks city walls','Sea Beggar':'Robs cities at the coast',
  Janissary:'Strong in attack, heals when it wins',Sipahi:'Faster, pillages on the way',Atlatlist:'Cheaper',Pyramid:'2 science, 1 more faith',
}
/** An empire's colours, calm enough for our wood and brass. Those of the example are the same as everywhere */
export const coloursOf=n=>{const k=Object.values(known).find(k=>k.name==n.name);if(k)return{colour:k.colour,ink:k.ink};const calm=(c,s,lo,hi)=>{const a=Math.max(...c)/255,b=Math.min(...c)/255,l=(a+b)/2,sat=a==b?0:(a-b)/(1-Math.abs(2*l-1)),[r,g,u]=c.map(v=>v/255),h=a==b?0:a==r?((g-u)/(a-b)+6)%6:a==g?(u-r)/(a-b)+2:(r-g)/(a-b)+4;return`hsl(${Math.round(h*60)} ${Math.round(sat*s*100)}% ${Math.round(Math.max(lo,Math.min(hi,l))*100)}%)`};return{colour:calm(n.outer,.68,.13,.66),ink:calm(n.inner,.8,n.inner[0]+n.inner[1]+n.inner[2]<250?.08:.4,.93)}}

// --- the world ---------------------------------------------------------------------------------------------------

/** The kinds of map the game can make (MapType in MapParameters.kt), how much of each is land, and where that land lies:
    a number for every place u, v (−1 … 1). The highest places become land. n(scale, which) is a soft noise around 0 */
const far=(u,v,x,y)=>Math.hypot(u-x,v-y)
export const kinds=[
  ['Random',0,()=>0,'One of the others. You find out when you play.'],
  ['Pangaea',.42,(u,v,n)=>.55*n(1.5,1)+.30*n(4.2,18)-far(u*.92,v*1.06,0,0),'One large land for everybody. You meet early, and fight early.'],
  ['Small Continents',.36,(u,v,n)=>n(2.3,2)-.35*far(u,v,0,0)**4,'Several lands, some shared, some your own.'],
  ['Perlin',.50,(u,v,n)=>n(3.2,3),'Land and water as chance wants it.'],
  ['Fractal',.42,(u,v,n)=>-Math.abs(n(1.6,4))*2+.35*n(6,5),'Long, winding lands with many straits.'],
  ['Continent and Islands',.36,(u,v,n)=>Math.max(.75-far(u,v,-.36,0)*1.35+.35*n(2,6),n(5.5,7)*.9-.28+(u>.2?.18:-.4)),'A large land in the west, islands in the east.'],
  ['Archipelago',.27,(u,v,n)=>n(5.2,8),'Many small islands. Ships decide everything.'],
  ['Two Continents',.42,(u,v,n)=>.45*n(2,9)-Math.min(far(u*1.25,v*.7,-.6,0),far(u*1.25,v*.7,.6,0)),'Half of the others live across the ocean.'],
  ['Three Continents',.38,(u,v,n)=>.35*n(2.2,10)-Math.min(far(u,v,-.5,-.36),far(u,v,.5,-.36),far(u,v,0,.55)),'Three lands, and an ocean between them.'],
  ['Inner Sea',.62,(u,v,n)=>far(u,v,0,0)+.4*n(2,11),'All live around one sea.'],
  ['Lakes',.78,(u,v,n)=>n(3.6,12),'Land everywhere, with lakes in it.'],
  ['Four Corners',.44,(u,v,n)=>Math.min(Math.abs(u+.10*n(2,13)),Math.abs(v*1.1+.10*n(2,14)))+.12*n(3,15),'Four lands, one in each corner.'],
  ['Spiral',.42,(u,v,n)=>Math.cos(Math.atan2(v,u)-far(u,v,0,0)*8.5)+.5*n(2.6,16)-(far(u,v,0,0)<.1?-1:0),'One long land that winds around itself.'],
  ['Boreal',.70,(u,v,n)=>n(2.6,17),'Cold forests and snow, little farmland.',-.34],
].map(([name,land,at,says,warm=0])=>({name,land,at,says,warm}))
/** Name, tiles from the middle to the edge, and how many players it is made for */
export const sizes=[['Tiny',10],['Small',15],['Medium',20],['Large',30],['Huge',40]]
export const sea=['Dry','Low','Normal','High','Flooded'],age=['Flat','Gentle','Normal','Hilly','Rugged'],warmth=['Icy','Cold','Mild','Warm','Hot']
export const riches=['Sparse','Default','Abundant']

// --- the rules ---------------------------------------------------------------------------------------------------

/** What each level means (Difficulties.json) */
export const levels={
  Settler:'You learn the game. Everything costs you half, the others are slow.',
  Chieftain:'Good for a first game. You build a third cheaper.',
  Warlord:'You still have a small advantage.',
  Prince:'Fair: nobody gets anything extra.',
  King:'The others build 15% cheaper and start with one more soldier.',
  Emperor:'The others build 20% cheaper and start with a scout as well.',
  Immortal:'The others build a third cheaper and start with a worker.',
  Deity:'The others build at half the price and start with two cities.',
}
/** The turns to the present day, and what else changes (Speeds.json) */
export const speeds={Quick:[330,'Everything takes a third less.'],Standard:[500,'As the game is meant.'],Epic:[750,'Everything takes half as long again.'],Marathon:[1500,'Everything takes three times as long.']}
/** Who starts with what (Eras.json): settlers, workers, soldiers */
export const starts={Ancient:[1,0,1,'Warrior'],Classical:[1,0,2,'Spearman'],Medieval:[2,1,3,'Spearman'],Renaissance:[2,1,3,'Pikeman'],Industrial:[3,2,5,'Musketman'],Modern:[3,2,5,'Rifleman'],Atomic:[3,2,5,'Infantry'],Information:[3,3,5,'Marine'],Future:[3,3,5,'Marine']}
export const victories={Scientific:'Fly to the stars',Cultural:'Finish five policy branches and the Utopia Project',Domination:'Take every capital',Diplomatic:'Be elected leader of the world',Time:'Have the most points at the end'}
export const barbarians=[['none','None'],['normal','Normal'],['raging','Raging']]
export const barbariansSay={none:'Nobody waits in the dark.',normal:'Camps in empty land send raiders.',raging:'Many camps, and they come often.'}

/** What is set when the screen opens (GameParameters.kt, MapParameters.kt) */
export const preset={nation:'America',kind:'Pangaea',size:2,sea:2,age:2,warmth:2,seed:4,ruins:true,wonders:true,wrap:false,riches:1,
  level:3,speed:'Standard',era:0,players:[{who:'computer'},{who:'computer'},{who:'computer'}],states:6,wins:{Scientific:true,Cultural:true,Domination:true,Diplomatic:true,Time:true},barbarians:'normal'}
