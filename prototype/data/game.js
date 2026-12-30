// The example everybody plays: America on turn 29. Change a number or a word here and it changes on every screen.
// The colour of an empire is here and nowhere else, only its banner is a picture: make/banners.sh.
// Names, prices and effects of technologies, buildings and so on are not here: they come from the game itself, data/rules.json.

export const nations={
  america:{name:'America',leader:'George Washington',colour:'#26367c',ink:'#f0f2f4'},
  japan:  {name:'Japan',  leader:'Oda Nobunaga',colour:'#9c2a26',ink:'#f0f2f4',mood:'neutral'},
  egypt:  {name:'Egypt',  leader:'Ramesses II', colour:'#8a7a1f',ink:'#f0f2f4',mood:'friend'},
  greece: {name:'Greece', leader:'Alexander',   colour:'#4577ad',ink:'#f0f2f4',mood:'war'},
  france: {name:'France', leader:'Napoleon',    colour:'#33449e',ink:'#f0f2f4',mood:'neutral'},
}
export const me='america', met=['japan','egypt','greece','france']

export const empire={
  turn:29,turns:500,year:'2840 BC',
  science:10,culture:11,faith:22,faithPerTurn:3,gold:318,goldPerTurn:12,happiness:6,horses:2,cities:2,
  goldenAge:{saved:102,needed:510,left:7},
  research:{name:'Bronze Working',turns:3,part:.6},
  known:['Agriculture','Pottery','Animal Husbandry','Archery','Mining'],   // technologies
  policy:{turns:3,have:38,need:65},
}

/** What the player has done since turn 29. passed: turns, newYork: what New York builds, research: what comes after Bronze Working. founded, first: the first turn, whether Washington stands and what it builds. Forgotten when the page is loaded again */
export const play={passed:0,newYork:null,research:null,founded:false,first:null}
/** The empire as it is now: `empire`, and what the turns since then have brought */
export const now=()=>{const n=play.passed,r=empire.research,p=empire.policy,have=p.have+n*empire.culture;return n?{...empire,turn:empire.turn+n,year:`${2840-40*n} BC`,gold:empire.gold+n*empire.goldPerTurn,faith:empire.faith+n*empire.faithPerTurn,
  research:play.research||{...r,turns:Math.max(0,r.turns-n),part:Math.min(1,r.part+n*(1-r.part)/r.turns)},policy:{...p,have,turns:Math.max(0,Math.ceil((p.need-have)/empire.culture))}}:empire}

export const washington={
  name:'Washington',capital:true,owner:'america',people:6,strength:13,
  growsIn:4,grown:.72,        // how far the next citizen is
  builds:'Monument',buildsPicture:'monument',turns:4,have:12,cost:40,done:.3,next:.475,
  yields:{food:'+1',production:'7',science:'9',gold:'9',culture:'7',faith:'2'},
  x:801,y:59,                 // where its label is on the map
}

// units on the map: kind, owner, where they stand and how large a tile is there; tile: the same place on the grid (q, r)
export const units=[
  {kind:'warrior',owner:'america',x:671,y:384,size:98,flag:330,tile:[-1,0],health:76},
  {kind:'worker', owner:'america',x:963,y:672,size:102,flag:622,tile:[1,2],chosen:true},
  {kind:'archer', picture:'moments/archer-greek.png',owner:'greece',x:1056,y:205,size:88,flag:152,tile:[2,-1],foe:true},
  {kind:'archer', picture:'moments/archer-greek.png',owner:'greece',x:540,y:450,size:96,flag:395,tile:[-2,1],foe:true,health:64},
]

export const news=[
  {icon:'talk',words:'Egypt wants to trade',to:'trade/offer'},
  {icon:'archer',tone:'red',words:'A Greek archer was seen near Washington',to:'units/attack'},
  {icon:'castle',words:'Washington has grown to 6',to:'city'},
]

// The same empire much later, for screens that are empty on turn 29: <TopBar have=${late}/>
export const late={turn:246,year:'1680 AD',science:934,culture:146,faith:304,faithPerTurn:63,gold:2847,goldPerTurn:288,happiness:14,horses:4}
