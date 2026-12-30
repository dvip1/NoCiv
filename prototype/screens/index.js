// Every screen of the prototype: its address, its file and the states worth looking at. #city/buy opens screens/city.js with state="buy".
// also: states that work but needn't be shown in #all, '*' for any.
// A new screen: add a line here and a file in this folder that exports ({state})=>html`…` as default.
export const screens=[
  {id:'map',title:'Map',file:'screens/map.js',group:'On the map',states:{'':'A city needs something to build',unit:'A unit is chosen',next:'Ready to end the turn',golden:'Golden age',options:'What the map shows',more:'More',world:'World map'}},
  {id:'units',title:'Units',file:'screens/units.js',group:'On the map',states:{'':'The first turn: found a city',move:'Moving, before the click',attack:'An enemy is chosen',build:'A worker builds',promote:'A promotion',group:'Several units'}},
  {id:'turn',title:'Turn',file:'screens/turn.js',group:'On the map',states:{'':'News at the start of a turn',wait:'While the others move'}},
  {id:'event',title:'Events',file:'screens/event.js',group:'On the map',states:{'':'A technology is learned',wonder:'A wonder is finished',era:'A new era',captured:'A city is captured',ruins:'Ancient ruins',choice:'A choice'}},
  {id:'city',title:'City',file:'screens/city.js',group:'On the map',states:{'':'What it can build',newyork:'Nothing is built yet',buy:'Buying',queue:'Several things in a row',specialists:'Specialists and buildings',land:'Buying land'},also:['first']},

  {id:'research',title:'Research',file:'screens/research.js',group:'Large screens',states:{'':'Turn 29',path:'The way to a technology far away'}},
  {id:'policies',title:'Policies',file:'screens/policies.js',group:'Large screens',states:{ready:'One can be adopted','':'Turn 29',later:'Later in the game'}},
  {id:'religion',title:'Religion',file:'screens/religion.js',group:'Large screens',states:{'':'Choosing a pantheon',found:'Founding a religion',world:'The religions of the world'}},
  {id:'people',title:'Great people',file:'screens/people.js',group:'Large screens',states:{late:'Who comes next','':'Turn 29',choose:'Choosing one'}},
  {id:'diplomacy',title:'Diplomacy',file:'screens/diplomacy.js',group:'Large screens',states:{egypt:'A friend',greece:'At war',japan:'A neutral neighbour',citystate:'A city-state',war:'Declaring war',nobody:'Nobody met yet'},also:['france','sidon','geneva']},
  {id:'trade',title:'Trade',file:'screens/trade.js',group:'Large screens',states:{'':'Both sides on the table',offer:'Egypt makes an offer'},also:['egypt','japan','france','greece']},
  {id:'empire',title:'Your empire',file:'screens/empire.js',group:'Large screens',states:{cities:'Cities',units:'Units','units/late':'Units, later',statistics:'Statistics',politics:'Politics',trades:'Trades','trades/late':'Trades, later',wonders:'Wonders','wonders/late':'Wonders, later',resources:'Resources','resources/late':'Resources, later',news:'News from earlier turns'}},
  {id:'spies',title:'Spies',file:'screens/spies.js',group:'Large screens',states:{late:'Four spies','':'Before the first spy'}},
  {id:'victory',title:'Victory',file:'screens/victory.js',group:'Large screens',states:{late:'How far everybody is','':'Turn 29',vote:'World leader vote',won:'Won',lost:'Lost'}},

  {id:'title',title:'Main menu',file:'screens/title.js',group:'Outside the game',states:{'':'With a game to continue',first:'The first start'}},
  {id:'menu',title:'Menu in the game',file:'screens/menu.js',group:'Outside the game',states:{'':'Menu'}},
  {id:'newgame',title:'New game',file:'screens/newgame.js',group:'Outside the game',states:{'':'Your empire',world:'The world',rules:'Rules'}},
  {id:'saves',title:'Saved games',file:'screens/saves.js',group:'Outside the game',states:{'':'Load',save:'Save',empty:'Nothing saved yet'}},
  {id:'options',title:'Options',file:'screens/options.js',group:'Outside the game',states:{'':'Display',sound:'Sound',game:'Game',keys:'Keys',language:'Language'}},
  {id:'civilopedia',title:'Civilopedia',file:'screens/civilopedia.js',group:'Outside the game',states:{'':'A unit',tech:'A technology',search:'Searching'},also:['*']},
  {id:'mods',title:'Mods',file:'screens/mods.js',group:'Outside the game',states:{'':'Mods'}},
  {id:'loading',title:'Loading',file:'screens/loading.js',group:'Outside the game',states:{'':'Loading',ready:'The next player at the same computer'}},

  {id:'parts',title:'Parts',file:'screens/parts.js',group:'About',states:{'':'Every part and its file'}},
  {id:'all',title:'All screens',file:'screens/all.js',group:'About',states:{'':'All screens as small pictures'}},
]
