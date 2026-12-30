// What happens on the map: the words and numbers of screens/units.js, screens/turn.js and screens/event.js. Change them here.
import {rules,find} from './rules.js'
import {empire,nations,now,play} from './game.js'
import {world} from './map.js'

// ---- the tiles of the map picture. q and r are column and row, the odd columns lie half a tile lower
const R3=Math.sqrt(3),middle=(q,r)=>[1.5*q,R3*(r+(q%2?.5:0))]
/** From tiles to points on the screen, one for each picture (make/moments.py works them out) */
const views={map:[[85.128538,-9.073122,800.985007],[-.119753,67.664167,318.071314],[-.003658,-.016354,1]],first:[[132.007801,-51.957736,600.255666],[-.77306,72.621737,694.483785],[-.001545,-.066131,1]]}
const project=([x,y],v)=>{const m=views[v],w=m[2][0]*x+m[2][1]*y+1;return[(m[0][0]*x+m[0][1]*y+m[0][2])/w,(m[1][0]*x+m[1][1]*y+m[1][2])/w]}
export const at=([q,r],v='map')=>project(middle(q,r),v)
export const corners=([q,r],v='map')=>{const[x,y]=middle(q,r);return[0,1,2,3,4,5].map(i=>project([x+Math.cos(i*Math.PI/3),y+Math.sin(i*Math.PI/3)],v))}
export const around=([q,r])=>{const o=q%2?0:-1;return[[q,r-1],[q,r+1],[q-1,r+o],[q-1,r+o+1],[q+1,r+o],[q+1,r+o+1]]}
export const same=(a,b)=>a&&b&&a[0]==b[0]&&a[1]==b[1]
const id=t=>t.join()
const land=Object.fromEntries(world.tiles.map(t=>[id([t[4],t[5]]),{kind:t[2],own:t[3]}]))
export const tiles=world.tiles.map(t=>[t[4],t[5]])
const river=[[-1,-2],[-2,-1]].map(id),names={grass:'Grassland',plains:'Plains',forest:'Grassland, forest'}
export const tileAt=t=>{const l=land[id(t)];if(!l)return null;const gives=l.kind=='grass'?{food:2}:{food:1,production:1};if(id(t)=='1,-2')gives.production=2;if(river.includes(id(t)))gives.gold=1;return{name:id(t)=='1,-2'?'Grassland, horses':names[l.kind],gives}}

/** Where a unit can go: forest costs 2, everything else here 1, and with a little movement left it still enters any tile. For each tile: the turn it arrives in, and the way */
export const ways=(from,moves,full=2)=>{const out={[id(from)]:{turn:moves>0?1:2,left:moves>0?moves:full,way:[from]}},open=[from],spent=n=>(n.turn-1)*100-n.left
  while(open.length){open.sort((a,b)=>spent(out[id(a)])-spent(out[id(b)]));const t=open.shift(),n=out[id(t)];for(const k of around(t)){const l=land[id(k)];if(!l)continue;let{turn,left}=n;if(left<=0){turn++;left=full}left=Math.max(0,left-(l.kind=='forest'?2:1));const c={turn,left,way:[...n.way,k]},b=out[id(k)];if(!b||spent(c)<spent(b)){out[id(k)]=c;open.push(k)}}}
  return out}
/** The outline round several tiles, as a path */
export const outline=(list,v='map')=>{const has=new Set(list.map(id));let s=''
  for(const t of list){const c=corners(t,v),[q,r]=t,o=q%2?0:-1,near=[[q+1,r+o+1],[q,r+1],[q-1,r+o+1],[q-1,r+o],[q,r-1],[q+1,r+o]];near.forEach((n,i)=>{if(!has.has(id(n))){const a=c[i],b=c[(i+1)%6];s+=`M${a[0].toFixed(1)} ${a[1].toFixed(1)}L${b[0].toFixed(1)} ${b[1].toFixed(1)}`}})}return s}

// ---- units
/** Everything the panel of a unit needs. orders: the round buttons above it */
export const ours={
  settler:{name:'Settler',picture:'pictures/settler.png',moves:'2 / 2',health:100,orders:[['../moments/found','Found city']]},
  warrior:{name:'Warrior',picture:'pictures/warrior.png',moves:'2 / 2',health:76,orders:[['../moments/fortify','Fortify'],['../moments/explore','Explore'],['sleep','Sleep'],['skip','Skip turn'],['more','More orders']]},
  archer:{name:'Archer',picture:'pictures/archer.png',moves:'2 / 2',health:70,orders:[['../moments/promote','Promote'],['../moments/fortify','Fortify'],['../moments/explore','Explore'],['skip','Skip turn'],['more','More orders']]},
  scout:{name:'Scout',picture:'pictures/scout.png',moves:'2 / 2',health:64,orders:[['../moments/fortify','Fortify'],['../moments/explore','Explore'],['sleep','Sleep'],['skip','Skip turn'],['more','More orders']]},
  worker:{name:'Worker',picture:'pictures/worker.png',moves:'2 / 2',health:100,orders:[['build','Build something here'],['auto','Automate'],['sleep','Sleep'],['skip','Skip turn'],['more','More orders']]},
}
/** The first turn: nothing but a settler and a warrior */
export const first={founded:{science:4,culture:1,goldPerTurn:5},   // what Washington brings at once, as in the city screen
  have:{turn:1,year:'3960 BC',science:0,culture:0,faith:0,faithPerTurn:0,gold:0,goldPerTurn:0,happiness:9,horses:0},settler:[0,-2],warrior:[1,-2],city:'Washington',
  land:[[[0,-2],['food','food','gold']],[[0,-3],['food','food','gold']],[[-1,-3],['food','food','gold']],[[1,-3],['food','food','gold']],[[-1,-2],['food','food','gold']],[[1,-2],['food','food']],[[0,-1],['food','food']]]}

// ---- a fight, as the game works it out (logic/battle/BattleDamage.kt)
const more=l=>1+l.reduce((a,[,v])=>a+v,0)/100
const damage=(ratio,back,luck)=>{const s=ratio<1?1/ratio:ratio;let m=(((s+3)/4)**4+1)/2;if(back?ratio>1:ratio<1)m=1/m;return(24+12*luck)*m}
export const fight=(a,d)=>{const A=a.strength*more(a.adds),D=d.strength*more(d.adds),weak=u=>1-(100-u.health)/300,to=l=>Math.round(damage(A/D,false,l)*weak(a)),back=l=>Math.round(damage(A/D,true,l)*weak(d)),left=(u,f)=>[Math.max(0,u.health-f(1)),Math.max(0,u.health-f(0))]
  const y=left(a,back),t=left(d,to);return{ours:Math.round(A),theirs:Math.round(D),yours:y,them:t,word:t[1]<=0?'You win':t[0]<=0?'You may win':(d.health-(t[0]+t[1])/2)>(a.health-(y[0]+y[1])/2)?'You hit harder':'They hit harder'}}
export const battle={
  warrior:{name:'Warrior',owner:'america',picture:'pictures/warrior.png',strength:find(rules.units,'Warrior').strength,health:76,adds:[],at:[-1,0]},
  archer:{name:'Archer',owner:'greece',picture:'painted/unit/Bowman.webp',strength:find(rules.units,'Archer').strength,health:64,adds:[['Forest',25]],at:[-2,1]},
}
/** A second Greek archer, in your land north-east of Washington: the one of the news and of screens/map.js */
export const intruder=[2,-1]

// ---- a worker. The game offers what is possible, what a cleared forest makes possible, and what one more technology brings; what is further away it leaves out
const I=n=>find(rules.improvements,n),clear=I('Remove Forest').turnsToBuild
export const building={at:[-2,-1],list:[
  {name:'Remove forest',thing:'Remove Forest',turns:clear,change:{food:1,production:-1},words:`Washington gets 30 production from the wood, once.`},
  {name:'Farm',thing:'Farm',turns:clear+I('Farm').turnsToBuild,change:{food:1+I('Farm').food,production:-1},words:`The forest is cleared first, ${clear} turns. Washington gets 30 production from the wood.`},
  {name:'Road',thing:'Road',turns:I('Road').turnsToBuild,change:{gold:-1},needs:I('Road').techRequired,words:'Units move faster on it. It costs 1 gold each turn.'},
]}
// ---- an archer with 10 of 10 experience: everything it can choose now
const P=(name,words,sign)=>({name,sign:sign||`relief/promotion/${name.replace(/ I+$/,'')}.webp`,words,next:rules.promotions.filter(p=>(p.prerequisites||[]).includes(name)&&p.unitTypes.includes('Archery')).map(p=>p.name)})
/** Your archer, where he can learn something */
export const archerHere=()=>({kind:'archer',owner:'america',tile:promotions.at,health:ours.archer.health})
export const promotions={at:[0,1],list:[P('Accuracy I','+15% against open land','moments/accuracy.png'),P('Barrage I','+15% against hills and forest'),P('Cover I','+33% when it is shot at'),P('Heal Instantly','+50 health now, once')]}
// ---- three units together
export const group={units:[['warrior',[-1,0]],['archer',[0,1]],['scout',[-1,1]]],to:[2,1]}

// ---- the news at the start of a turn, the most important first. at: where it happened, to: the screen it leads to, tone: red
const left=()=>{const r=now().research;return{what:r.name,more:r.turns<1?'Learned, choose the next':r.turns==1?'Learned next turn':`${r.turns} turns left`,thing:['tech',r.name],to:r.turns<1?'event':'research'}}
const builds=()=>{const b=play.newYork&&(play.newYork.name||play.newYork);return typeof b=='string'?[{what:'New York is building',more:`${/^[AEIOU]/.test(b)?'An':'A'} ${b}`,thing:[/Settler|Worker|Scout|Warrior|Archer/.test(b)?'unit':'building',b],to:'city/newyork'}]:[]}
const NEWS=[
  ()=>[
    {what:'Warrior attacked',more:'Greek archer, 24 health lost',thing:['unit','Warrior'],tone:'red',at:[[-1,0]]},
    {what:'Egypt wants to trade',more:'Before the turn ends',nation:'egypt',to:'trade/offer'},
    {what:'Washington grew to 6',more:'And 2 new tiles',city:'america',at:[[1,-1],[-2,-1]]},
    {what:'2 barbarian camps seen',more:'South of Washington',thing:['improvement','Barbarian encampment'],at:[[3,2],[-2,2]]},
    left()],
  ()=>[
    {what:'Promote your archer',more:'Choose what it learns',thing:['unit','Archer'],to:'units/promote'},
    {what:'New land',more:'New York, 1 tile',city:'america',to:'city/newyork'},
    ...builds()],
  ()=>[
    {what:'Washington attacked',more:'By a Greek archer',city:'america',tone:'red',at:[[0,-2]]},
    left(),
    {what:'Next policy',more:'You can choose it next turn',thing:['other','Culture'],to:'policies'}],
  ()=>[{what:'Choose a policy',more:'You have enough culture',thing:['other','Culture'],to:'policies/ready'},left()],
]
/** The news of this turn: 29, 30, 31, 32, and after that only what you research */
export const newsOf=()=>(NEWS[play.passed]||(()=>[left()]))()
/** What the turn button asks for, once the news are read */
export const review=()=>play.passed?{now:'alert',say:'Unit needs orders',to:play.passed==1?'units/promote':'map/unit'}:{now:'alert',say:'Trade request',to:'trade/offer'}
export const camps=[[3,2],[-2,2]]
/** While the others move, in their order. You see only the names of those you have met */
export const others=['japan','egypt','greece','france',null]

// ---- the few moments that stop the player: a painting, a name, words, what it brings, and what to do now
const quote=q=>{const m=q.match(/^'(.*)'\s*-\s*(.*)$/s);return m?[m[1],m[2]]:[q,'']}
const tech=n=>find(rules.techs,n),later=t=>({turn:29+t,year:`${2840-40*t} BC`,gold:318+12*t,faith:22+3*t})
const T=n=>({name:n,turns:Math.ceil(tech(n).cost/empire.science),gives:tech(n).unlocks.filter(u=>!u.nation).map(u=>[u.kind,u.name])})
export const events={
  '':{have:later(3),kind:'You have learned',name:'Bronze Working',art:'moments/bronze.jpg',quote:quote(tech('Bronze Working').quote),
    brings:[['unit','Spearman','Strength 11'],['building','Barracks','15 experience for new units'],['building','Statue of Zeus','Wonder'],['improvement','Remove Jungle','Workers can do it now']].map(b=>[`relief/${b[0]}/${b[1]}.webp`,b[1],b[2]]),next:['Writing','Calendar','The Wheel','Masonry'].map(T)},
  wonder:{have:{turn:52,year:'1920 BC',science:16,culture:14,faith:86,gold:411,goldPerTurn:14},kind:'Washington has built',name:'The Great Library',art:'moments/library.jpg',quote:quote(find(rules.buildings,'The Great Library').quote),
    brings:[['painted/other/Science.webp','A technology','Free, you choose it'],['painted/building/Library.webp','A library','Free, in Washington'],['painted/other/Culture.webp','+1 culture','And +3 science']],button:['Choose a technology','research']},
  era:{have:{turn:58,year:'1680 BC',science:21,culture:15,faith:104,gold:187,goldPerTurn:15},kind:'America enters',name:'The Classical Era',art:'moments/classical.jpg',
    brings:[['relief/branch/Piety.webp','Piety','A new policy branch'],['moments/town.png','Your cities','They get a new look']],button:['Continue','map']},
  captured:{have:{turn:71,year:'1160 BC',science:28,culture:17,faith:143,gold:350,goldPerTurn:11,happiness:4},kind:'You have captured',name:'Sparta',art:'moments/captured.jpg',facts:'3 of its 6 citizens are left. They resist for 3 turns. You found 94 gold.',
    choices:[{name:'Puppet',file:'moments/puppet.png',words:'It decides itself what it builds. You can annex it later.',tip:'Technologies and policies don’t cost more'},
      {name:'Annex',file:'moments/annex.png',words:'You decide. It is twice as unhappy until it has a courthouse.',tip:'Technologies and policies cost more, as with every city of your own'},
      {name:'Raze',file:'moments/raze.png',words:'It burns down, one citizen each turn, until nothing is left.',bad:true}]},
  ruins:{have:{},kind:'Your warrior found',name:'Ancient Ruins',art:'moments/ruins.jpg',facts:'Cultural artifacts of a people nobody remembers.',
    brings:[['painted/other/Culture.webp','+20 culture','Next policy in 1 turn, not 3']],button:['Continue','map']},
  choice:{have:{},kind:'Freed from barbarians',name:'An Egyptian Settler',art:'moments/nile.jpg',facts:'The settler belonged to Egypt. They will be grateful if you return it.',
    choices:[{name:"Return it to Egypt",nation:'egypt',words:'It goes home to Thebes. Egypt likes you more: +20.'},
      {name:'Keep it',nation:'america',words:'It works for you from now on, as a worker.'}]},
}
