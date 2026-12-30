// What the overviews and the spies show, at two moments of the same empire. '' is turn 29: it agrees with data/game.js and data/diplomacy.js.
// late is turn 246 (#empire/units/late, trades/late, wonders/late, resources/late and #spies/late): it agrees with `late` in data/game.js and with Washington in data/city.js
import {washington,empire,late} from './game.js'
import {ours} from './moments.js'
export {late}

// ---------------------------------------------------------------- cities, turn 29
/** to: where its board leads. trouble: what is wrong, and the button that helps. New York is the city that "needs something to build" on the map */
export const cities=[
  {...washington,view:'Washington',to:'city',production:7,foodHave:59,foodNeed:63,note:'Your capital'},
  {name:'New York',owner:'america',people:1,strength:8,growsIn:6,grown:.2,builds:null,buildsPicture:null,turns:'',done:0,next:0,foodHave:3,foodNeed:15,view:'New York',to:'city/newyork',note:'Founded on turn 23',
    yields:{food:'+2',production:'2',science:'1',gold:'1',culture:'4',faith:'1'},trouble:['Nothing is being built','Choose production','city/newyork']},
]

// ---------------------------------------------------------------- statistics, turn 29
// The game's own sources (CivInfoStatsForNextTurn.kt). [words, amount, more words when you point at it, where it leads]
export const statistics={
  gold:{have:empire.gold,say:'in the treasury',brings:[['Land',9,'6 in Washington, 3 in New York','empire/cities'],['Palace',3,'Every capital has one','city'],['Japan pays you',3,'For 2 horses, 12 turns left','diplomacy/japan']],
    costs:[['Buildings',2,'A Monument and a Shrine in New York, 1 gold each','empire/cities'],['Units',1,'Three units are free, you have 5. It becomes more later in the game','empire/units']]},
  science:{say:'goes into Bronze Working',brings:[['Citizens',7,'1 for each citizen','empire/cities'],['Palace',3,'Every capital has one','city']],costs:[],free:'Nothing costs science'},
  culture:{have:empire.policy.have,say:`of ${empire.policy.need} for the next policy`,brings:[['Tradition',3,'+3 Culture in your capital','policies'],['Buildings',3,'The Palace 1, a Monument in New York 2','empire/cities'],['Land',5,'3 in Washington, 2 in New York','empire/cities']],costs:[],free:'Nothing costs culture'},
  faith:{have:empire.faith,say:'saved',brings:[['Land',2,'In Washington','city'],['Shrine',1,'In New York','empire/cities']],costs:[],free:'Nothing costs faith'},
  happiness:{brings:[['From the start',9,'As much as on the difficulty Prince'],['Luxuries',8,'Copper and Salt, 4 each','empire/resources'],['Natural wonders',2,'1 for each one you have found, you know 2']],costs:[['Citizens',7,'1 for each citizen','empire/cities'],['Cities',6,'3 for each city','empire/cities']]},
}

// ---------------------------------------------------------------- units
// 5 to start with (Prince), 2 for each city, half a one for each citizen: 5 + 4 + 3
export const supply={'':{room:12,from:[['At the start',5],['2 cities',4],['7 citizens',3]]},late:{room:41,from:[['At the start',5],['4 cities',8],['56 citizens',28]]}}
/** kind of shelf, then: unit, picture, where, what it does, health, more = {waits, upgrade: [name, gold or why not]} */
export const army={
  '':[
    ['Soldiers',[
      {name:'Warrior',where:'South of Washington',does:'Guards',health:ours.warrior.health,strength:8,moves:'2 / 2',upgrade:['Swordsman',0,'Needs Iron Working and iron']},
      {name:'Archer',where:'In Washington',does:'Fortified',health:ours.archer.health,strength:7,moves:'2 / 2',upgrade:['Composite Bowman',0,'Needs Construction']}]],
    ['Scouts',[{name:'Scout',where:'In the west',does:'Explores',health:ours.scout.health,strength:5,moves:ours.scout.moves}]],
    ['Workers',[
      {name:'Worker',where:'South of Washington',does:'Needs orders',waits:true,health:100,moves:'2 / 2',to:'map/unit'},
      {name:'Worker',where:'Near New York',does:'Builds a farm, 3 turns',health:100,moves:'2 / 2'}]]],
  late:[
    ['Soldiers',[
      {name:'Artillery',where:'Near Boston',does:'Needs orders',waits:true,health:66,strength:28,moves:'2 / 2'},
      {name:'Infantry',where:'Near Boston',does:'Needs orders',waits:true,health:72,strength:70,moves:'2 / 2'},
      {name:'Infantry',where:'In New York',does:'Fortified',health:100,strength:70,moves:'2 / 2'},
      {name:'Cavalry',where:'In Washington',does:'Asleep',health:100,strength:34,moves:'4 / 4',upgrade:['Landship',0,'Needs 1 oil for each']},
      {name:'Great War Infantry',where:'In Boston',does:'Heals, 3 turns',health:41,strength:50,moves:'2 / 2',upgrade:['Infantry',80]},
      {name:'Great War Infantry',where:'In Philadelphia',does:'Fortified',health:100,strength:50,moves:'2 / 2',upgrade:['Infantry',80]},
      {name:'Cannon',where:'In New York',does:'Asleep',health:100,strength:20,moves:'2 / 2',upgrade:['Artillery',185]},
      {name:'Landship',where:'Near Washington',does:'Goes to Boston, 2 turns',health:100,strength:60,moves:'0 / 4'}]],
    ['Ships and planes',[
      {name:'Destroyer',where:'Off New York',does:'Needs orders',waits:true,health:88,strength:55,moves:'6 / 6'},
      {name:'Triplane',where:'In Washington',does:'Ready to intercept',health:100,strength:35,moves:'1 / 1',upgrade:['Fighter',0,'Needs Radar']},
      {name:'Triplane',where:'In New York',does:'Ready to intercept',health:100,strength:35,moves:'1 / 1',upgrade:['Fighter',0,'Needs Radar']}]],
    ['Workers and great people',[
      {name:'Worker',where:'Near Philadelphia',does:'Builds a railroad, 2 turns',health:100,moves:'2 / 2'},
      {name:'Worker',where:'Near Boston',does:'Automated',health:100,moves:'2 / 2'},
      {name:'Worker',where:'Near New York',does:'Automated',health:100,moves:'2 / 2'},
      {name:'Great Engineer',where:'In Washington',does:'Needs orders',waits:true,health:100,moves:'2 / 2'}]]],
}

// ---------------------------------------------------------------- politics, turn 29. Only what you know: whoever you haven't met is not there
/** Who sits round the ring, you at the bottom and then clockwise. Geneva and Sidon are city-states (data/diplomacy.js) */
export const ring=['america','egypt','geneva','france','greece','sidon','japan']
/** [one, other, kind, since]. kind = war | bad (one has denounced the other) | friend | ally | peace. The same as in data/diplomacy.js */
export const relations=[
  ['america','greece','war','Since turn 17, Greece declared it'],['america','egypt','friend','Declaration of friendship, 21 turns left'],['america','japan','peace'],['america','france','peace'],['america','geneva','peace'],['america','sidon','peace'],
  ['egypt','greece','war','Since turn 24'],['egypt','france','peace'],['egypt','japan','peace'],['france','japan','peace'],['france','greece','bad','France did it on turn 26'],['japan','greece','friend','Since turn 13'],
  ['geneva','greece','war','Greece attacked it on turn 22'],['geneva','egypt','peace'],['geneva','france','peace'],['sidon','japan','ally','Japan is its ally'],['sidon','greece','peace']]
export const kinds={war:['At war','#b9523f'],bad:['Denounced','#c08c48'],friend:['Friends','#86a35e'],ally:['Ally','#86a35e'],peace:['Peace','#c9b283']}

// ---------------------------------------------------------------- trades
/** wait: offers to you and yours to them (sent). run: what is agreed. you: what you give, they: what you get: [kind of picture, name, words]. each: gold each turn from all of them,
    3 of the 12 on turn 29, 7 − 4 + 12 of the 288 on turn 246 */
export const trades={
  '':{each:3,wait:[{with:'egypt',kind:'offer',you:[['resource','Horses','2 Horses'],['money','','150 gold']],they:[['resource','Ivory','Ivory','You have none: +4 happiness']]}],
    run:[{with:'japan',turns:12,of:30,you:[['resource','Horses','2 Horses']],they:[['gold','','3 gold each turn']]}]},
  late:{each:15,wait:[{with:'egypt',kind:'offer',you:[['resource','Marble','Marble']],they:[['resource','Incense','Incense'],['money','','220 gold']]},
      {with:'france',kind:'sent',you:[['money','','150 gold']],they:[['resource','Gems','Gems']]}],
    run:[
      {with:'egypt',turns:19,of:30,you:[['resource','Wine','Wine']],they:[['resource','Silk','Silk'],['gold','','7 gold each turn']]},
      {with:'japan',turns:11,of:30,you:[['resource','Coal','2 Coal'],['gold','','4 gold each turn']],they:[['resource','Oil','2 Oil']]},
      {with:'france',turns:6,of:30,you:[['other','Trade','Open borders'],['resource','Cotton','Cotton']],they:[['other','Trade','Open borders'],['gold','','12 gold each turn']]},]},
}

// ---------------------------------------------------------------- wonders
/** The pictures that are not in art/empire: the Great Library is the one of its event */
export const wonderArt={'The Great Library':'moments/library.jpg'}
/** Turn 29. now: what can be built, and how long it takes. next: what the coming technologies bring, the nearest first (Bronze Working is being learned) */
export const wondersNow={city:'Washington',now:['Temple of Artemis',27],next:['Statue of Zeus','The Great Library','Stonehenge','The Pyramids','Mausoleum of Halicarnassus','The Great Lighthouse','Hanging Gardens','Terracotta Army','The Oracle','Petra','Great Wall','Colossus']}
/** Turn 246. taken: by an empire, or null for somebody you haven't met. The last number is the turn it was finished. All others are still free, or later than your technologies */
export const wonders={
  yours:[['The Great Library','Washington',52],['Stonehenge','Washington',44],['The Pyramids','Washington',66],['Hanging Gardens','Washington',93],['Temple of Artemis','Washington',37],['Sistine Chapel','Washington',161],['Porcelain Tower','New York',187],['Notre Dame','Washington',142]],
  building:[['Cristo Redentor','Washington',5,.72],['Pentagon','Boston',14,.3]],
  taken:[['Statue of Zeus','greece','Athens',41],['Mausoleum of Halicarnassus','greece','Sparta',62],['The Oracle','greece','Athens',81],['Petra','egypt','Thebes',97],['The Great Lighthouse','egypt','Memphis',74],['Colossus','japan','Osaka',88],['Great Wall','japan','Kyoto',103],['Himeji Castle','japan','Kyoto',170],['Forbidden Palace','japan','Kyoto',176],
    ['Eiffel Tower','france','Paris',221],['The Louvre','france','Paris',214],['Leaning Tower of Pisa','france','Lyon',181],['Alhambra','egypt','Thebes',133],['Hagia Sophia',null,null,121],['Terracotta Army',null,null,79],['Chichen Itza',null,null,128],['Angkor Wat',null,null,139],['Taj Mahal',null,null,184],['Kremlin',null,null,201],['Great Mosque of Djenne',null,null,117],['Machu Picchu',null,null,136],['Big Ben',null,null,208],['Brandenburg Gate',null,null,217],['Neuschwanstein',null,null,225]],
  /** still free: [name, turns in your best city, or why not yet] */
  free:[['Statue of Liberty',11],['Sydney Opera House',0,'Needs Ecology, 7 turns away'],['CN Tower',0,'Needs Telecommunications'],['United Nations',0,'Needs Globalization']],
}

// ---------------------------------------------------------------- resources
/** own: from your land. got: from trades. given: traded away. used: [how many, who]. What is left has to agree with the horses in the strip at the top.
    Each kind of luxury makes +4 happiness, no matter how many of it. missing: [name, who has it: an empire or a city-state] */
export const resources={
  '':{strategic:[{name:'Horses',own:4,given:[2,'japan'],used:[]}],luxuries:[{name:'Copper',own:1},{name:'Salt',own:1}],missing:[['Ivory','egypt'],['Silk','japan'],['Wine','geneva']]},
  late:{strategic:[
    {name:'Horses',own:5,used:[[1,'Cavalry']]},{name:'Iron',own:4,used:[]},
    {name:'Coal',own:6,given:[2,'japan'],used:[[3,'Factories']]},{name:'Oil',own:0,got:[2,'japan'],used:[[1,'Landship'],[2,'Triplanes']],trouble:'Units that need oil fight 25% weaker'},
    {name:'Aluminum',own:3,used:[]},{name:'Uranium',own:2,used:[]}],
    luxuries:[
    {name:'Wine',own:3,given:[1,'egypt']},{name:'Furs',own:2},{name:'Cotton',own:3,given:[1,'france']},{name:'Marble',own:2},{name:'Citrus',own:1},{name:'Silver',own:1},{name:'Whales',own:2},{name:'Copper',own:1},{name:'Salt',own:2},{name:'Silk',own:0,got:[1,'egypt']}],
    missing:[['Gems','france'],['Incense','egypt'],['Dyes','japan'],['Spices','greece'],['Sugar'],['Ivory'],['Gold Ore'],['Truffles'],['Crab']]},
}

// ---------------------------------------------------------------- news: the log, newest first. to: where a click goes
export const log=[
  {turn:29,year:'2840 BC',events:[
    {kind:'unit',name:'Archer',words:'A Greek archer was seen near Washington',more:'North-east, two tiles from the city',to:'units/attack',who:'greece'},
    {kind:'nation',name:'egypt',words:'Egypt wants to trade',more:'It offers Ivory for gold and horses',to:'trade/offer'},
    {kind:'other',name:'Citizens',words:'Washington has grown to 6',more:'The next citizen comes in 4 turns',to:'city'}]},
  {turn:28,year:'2880 BC',events:[{kind:'tech',name:'Mining',words:'You have learned Mining',to:'research'},{kind:'building',name:'Shrine',words:'You bought a Shrine in New York',to:'city/newyork'}]},
  {turn:26,year:'2960 BC',events:[{kind:'nation',name:'france',words:'France has denounced Greece',to:'empire/politics'}]},
  {turn:24,year:'3040 BC',events:[{kind:'nation',name:'egypt',words:'Egypt has declared war on Greece',to:'empire/politics'},{kind:'unit',name:'Scout',words:'Barbarians have hurt your Scout',more:`It still has only ${ours.scout.health} health`,to:'map'}]},
  {turn:23,year:'3080 BC',events:[{kind:'unit',name:'Settler',words:'You have founded New York',to:'city/newyork'}]},
  {turn:22,year:'3120 BC',events:[{kind:'nation',name:'greece',words:'Greece has attacked Geneva',more:'Geneva asks you for help',to:'diplomacy/citystate'}]},
  {turn:20,year:'3200 BC',events:[{kind:'nation',name:'egypt',words:'You and Egypt are friends now',to:'diplomacy/egypt'}]},
  {turn:17,year:'3320 BC',events:[{kind:'nation',name:'greece',words:'Greece has declared war on you',to:'diplomacy/greece'},{kind:'tech',name:'Archery',words:'You have learned Archery',to:'research'}]},
  {turn:13,year:'3480 BC',events:[{kind:'nation',name:'japan',words:'Japan and Greece are friends now',to:'empire/politics'}]},
  {turn:11,year:'3560 BC',events:[{kind:'nation',name:'japan',words:'Japan pays you 3 gold each turn',more:'For 2 horses, 30 turns',to:'diplomacy/japan'},{kind:'tech',name:'Animal Husbandry',words:'You have learned Animal Husbandry',to:'research'}]},
  {turn:9,year:'3640 BC',events:[{kind:'nation',name:'japan',words:'You have met Japan',to:'diplomacy/japan'}]},
  {turn:6,year:'3760 BC',events:[{kind:'nation',name:'egypt',words:'You have met Egypt',to:'diplomacy/egypt'}]},
  {turn:0,year:'4000 BC',events:[{kind:'unit',name:'Settler',words:'You have founded Washington',more:'Your capital',to:'city'}]},
]

// ---------------------------------------------------------------- spies, turn 246. Names from the game's Nations.json. In place: 1 turn on the way, 3 turns to make contacts, then it works
export const spies=[
  {name:'Eliza',rank:1,at:null,does:'Waits for you'},
  {name:'Felix',rank:3,at:'Kyoto',does:'Steals a technology',turns:5,part:.44},
  {name:'Virginia',rank:2,at:'Florence',does:'Rigs the election',turns:3,part:.8},
  {name:'Edward',rank:1,at:'Washington',does:'Catches foreign spies'}]
/** owner: an empire, or a kind of city-state. techs: what they know and you could learn now. each: turns for one technology */
export const targets=[
  ['Steal technologies',[
    {name:'Paris',owner:'france',techs:['Ecology','Rocketry','Radar'],each:9},{name:'Kyoto',owner:'japan',techs:['Rocketry','Combined Arms'],each:9},{name:'Athens',owner:'greece',techs:['Radar'],each:14},{name:'Thebes',owner:'egypt',techs:[],each:0}]],
  ['Win a city-state',[
    {name:'Florence',owner:'Cultured',election:3},{name:'Geneva',owner:'Religious',election:3,ally:'egypt',coup:31}]],
  ['Guard your cities',[
    {name:'Washington',owner:'america',say:'Most science, so most in danger'},{name:'New York',owner:'america'},{name:'Boston',owner:'america'},{name:'Philadelphia',owner:'america'}]],
]
export const before={when:'Your first spy comes when any empire reaches the Renaissance.',can:[['tech','Education','Steals technologies'],['citystate','Cultured','Wins city-states'],['building','Constabulary','Catches foreign spies']]}
