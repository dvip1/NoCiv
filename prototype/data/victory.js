// The ways to win: on turn 29, and the end of the example game: turn 298, when it is getting close, the vote on turn 311, and both ways it can end.
import {rules,find} from './rules.js'
import {empire,nations} from './game.js'
export const wonders={apollo:'Apollo Program',utopia:'Utopia Project',un:'United Nations'}
export const moment={turn:298,year:'1856 AD',science:1310,culture:214,faith:96,faithPerTurn:71,gold:3912,goldPerTurn:341,happiness:17,horses:4}
export const wordsOf=name=>rules.victories.find(v=>v.name==name)
const all=['america','greece','france','egypt','japan']

/** The five ways. at: how many steps each empire has done. steps: the steps, those that you have done first; done | next (words: what it needs now) | later
 *  leads: who is ahead, null = nobody. say: what stands beside its name when the lane is closed. danger: somebody else is close */
export const ways=[
  {id:'Scientific',name:'Science',mine:true,leads:'america',say:'You lead',goal:'All parts in Washington: the ship leaves',at:{america:3,france:1,egypt:0,greece:0,japan:0},button:['Go to Washington','city/specialists'],
    steps:[['building','Apollo Program','done'],['unit','SS Booster','done'],['unit','SS Booster','done'],['unit','SS Booster','next','6 turns'],['unit','SS Cockpit','later','You can build it'],['unit','SS Stasis Chamber','later','Needs Nanotechnology'],['unit','SS Engine','later','Needs Particle Physics']],names:['Apollo Program','Booster','Booster','Booster','Cockpit','Stasis chamber','Engine']},
  {id:'Domination',name:'Domination',danger:true,leads:'greece',say:'Greece holds 3 of 5 capitals',goal:'One empire holds every capital',at:{greece:3,america:1,france:1,egypt:0,japan:0},button:['Your soldiers','empire/units/late'],
    steps:[['nation','america','done','Yours'],['nation','greece','later','Greece'],['nation','japan','later','Taken by Greece'],['nation','egypt','later','Taken by Greece'],['nation','france','later','France']],names:['Washington','Athens','Kyoto','Thebes','Paris']},
  {id:'Cultural',name:'Culture',leads:'france',say:'France has 4 of 5 branches',goal:'Five branches, then the Utopia Project',at:{france:4,america:2,egypt:2,japan:1,greece:0},button:['Policies','policies/later'],
    steps:[['branch','Tradition','done'],['branch','Liberty','done'],['branch','Rationalism','next','2 policies left'],['branch','Freedom','later','4 policies left'],['branch','Commerce','later','Or another branch'],['building','Utopia Project','later','After 5 branches']],names:['Tradition','Liberty','Rationalism','Freedom','A fifth branch','Utopia Project']},
  {id:'Diplomatic',name:'Diplomacy',leads:null,say:'Nobody is ahead',goal:'Voted leader of the world',at:{america:0,greece:0,france:0,egypt:0,japan:0},button:['Your spies','spies/late'],
    steps:[['building','United Nations','next','Anybody may build it'],['victory','Diplomatic','later','4 of 8 votes']],names:['United Nations','World leader']},
  {id:'Time',name:'Time',leads:'america',say:'On turn 500 the highest score wins',goal:'202 turns from now',at:null,button:['Your wonders','empire/wonders/late']},
]
export const empires=all

/** How many technologies are still missing before this one can be used */
export const away=(name,known=empire.known)=>{const need=new Set(),go=n=>{if(known.includes(n)||need.has(n))return;need.add(n);find(rules.techs,n).requires.forEach(go)};go(name);return need.size}
const far=n=>`${away(n)} technologies away`,open=rules.policies.find(b=>b.name=='Tradition').policies.filter(p=>p.row).length
/** Turn 29: what can be known that early. say: under its name. steps: [kind, name, words, more words, state: done | next | later]
 *  race: what already counts for this way, for you and the four you know. The same moment as data/game.js */
export const early=[
  {id:'Scientific',name:'Science',say:'Send a ship to the stars',button:['Research','research'],race:['Technologies so far',{america:empire.known.length,greece:5,egypt:5,france:4,japan:4}],
    steps:[['tech','Rocketry','Rocketry',far('Rocketry'),'next'],['building','Apollo Program','Apollo Program','Built in one city'],['unit','SS Booster','6 parts of the ship','Brought to Washington'],['victory','Scientific','The ship leaves','You win']]},
  {id:'Cultural',name:'Culture',say:'Finish five policy branches',button:['Policies','policies'],race:['Policies so far',{america:2,france:2,egypt:1,japan:1,greece:1}],
    steps:[['branch','Tradition','Tradition',`1 of ${open} policies`,'next'],['branch','Liberty','4 more branches','You choose which'],['building','Utopia Project','Utopia Project','Built in one city'],['victory','Cultural','Admired by the world','You win']]},
  {id:'Domination',name:'Domination',say:'Hold every capital in the world',button:['Who is at war','empire/politics'],race:['Capitals so far',{america:1,greece:1,egypt:1,france:1,japan:1}],
    steps:[['nation','america','Washington','Yours','done'],...['greece','egypt','france','japan'].map(e=>['nation',e,nations[e].name,{war:'At war with you',friend:'Your friend',neutral:'At peace with you'}[nations[e].mood],e=='greece'?'next':'later']),['other','Question','Anybody else?','You may not know all']]},
  {id:'Diplomatic',name:'Diplomacy',say:'Be voted leader of the world',button:['City-states','diplomacy/citystate'],race:['City-states as allies',{japan:1,america:0,greece:0,egypt:0,france:0}],
    steps:[['tech','Globalization','Globalization',far('Globalization')],['building','United Nations','United Nations','Any empire can build it'],['other','CityState','City-states','They vote for their ally','next'],['victory','Diplomatic','More than half','You win']]},
  {id:'Time',name:'Time',say:`Have the highest score on turn ${empire.turns}`,button:['Statistics','empire/statistics'],race:['Score so far',null],
    steps:[['other','Cities','Cities',`You have ${empire.cities}`,'next'],['tech','Atomic Theory','Technologies',`You have ${empire.known.length}`,'next'],['building','The Pyramids','Wonders','You have none'],['other','Timer',`${empire.turns-empire.turn} turns to go`,'Then the game ends']]},
]

/** The vote. city-states vote for their ally, empires say nothing before. needed: votes needed of `votes` (VictoryManager.kt) */
export const vote={turn:311,year:'1882 AD',votes:14,needed:8,again:10,builtBy:'france',
  sure:{america:['Florence','Zurich','Sydney','Belgrade'],france:['Monaco','Singapore'],egypt:['Geneva'],greece:[],japan:[]},free:['Lhasa'],
  mood:{egypt:'friend',france:'neutral',japan:'friend',greece:'war'},
  /** how the empires vote in the end. france has the United Nations, so it counts twice */
  cast:{egypt:'america',japan:'america',greece:'france',france:'greece'}}

/** Both ends. at: where the wreath hangs, points */
export const ends={
  won:{by:'america',way:'Scientific',title:'Victory',words:['You have conquered the mysteries of nature','and led your people on a voyage to a brave new world.'],turn:331,year:'1911 AD',x:1322},
  lost:{by:'greece',way:'Domination',title:'Defeat',words:['Greece has captured every capital.','But your people know that one day you shall return.'],turn:324,year:'1904 AD',x:560,
    /** after Greece took Paris and Washington everything went down. The last two numbers of `story`, turns 325 and 350 */
    tail:{Score:{america:[612,612],greece:[1318,1318],france:[402,402],egypt:[352,352],japan:[288,288]},Technologies:{},Land:{america:[61,61],greece:[288,288],france:[38,38],egypt:[31,31],japan:[27,27]}},
    have:{science:486,culture:102,faith:310,faithPerTurn:38,gold:214,goldPerTurn:-46,happiness:'−9',horses:0}},
}

/** The story: a number for each empire every 25 turns, from turn 0 to turn 350. The line ends on the turn the game ended */
export const story={
  Score:{america:[0,18,44,82,131,196,270,342,431,520,612,726,874,1046,1210],greece:[0,20,52,101,160,224,280,332,380,424,480,590,752,890,1010],france:[0,16,40,78,128,190,262,346,440,532,604,668,724,770,800],egypt:[0,19,47,86,132,184,240,296,352,404,452,486,372,380,390],japan:[0,17,42,76,118,170,224,282,338,384,420,352,300,306,312]},
  Technologies:{america:[1,4,8,13,18,24,31,37,43,50,57,64,71,77,80],greece:[1,4,8,12,17,22,28,33,38,43,48,54,60,65,70],france:[1,4,7,12,18,25,32,39,46,52,58,64,69,73,77],egypt:[1,4,8,13,18,23,29,34,40,45,50,54,57,60,62],japan:[1,4,7,11,16,22,28,34,41,48,54,58,60,62,64]},
  Land:{america:[0,14,30,46,58,70,78,84,90,94,98,104,110,114,118],greece:[0,13,28,44,60,74,84,92,99,108,122,150,178,204,226],france:[0,12,27,42,55,66,74,80,85,88,90,92,92,92,92],egypt:[0,14,29,43,54,63,70,74,77,79,80,78,48,48,48],japan:[0,12,25,38,48,57,63,68,71,73,74,52,40,40,40]},
}
/** The numbers of one kind for the way the game ended */
export const storyOf=(which,end)=>Object.fromEntries(empires.map(e=>{const l=story[which][e],t=end.tail&&end.tail[which][e];return[e,t?[...l.slice(0,13),...t]:l]}))
export const valueAt=(list,turn)=>{const i=Math.min(list.length-2,Math.floor(turn/25)),t=turn/25-i;return Math.round(list[i]+(list[i+1]-list[i])*t)}
/** What the line tells when you point at a sign on it: [turn, kind, name, words, only at this end] */
export const events=[[1,'other','Cities','Washington is founded'],[66,'building','The Pyramids','You finish The Pyramids'],[118,'religion','Christianity','Christianity reaches four empires'],[161,'building','Sistine Chapel','You finish the Sistine Chapel'],[187,'building','Porcelain Tower','You finish the Porcelain Tower'],[251,'building','Cristo Redentor','You finish Cristo Redentor'],[270,'nation','greece','Greece takes Kyoto'],[288,'nation','greece','Greece takes Thebes'],
  [314,'nation','greece','Greece takes Paris','lost'],
  [331,'building','Apollo Program','The ship leaves for the stars','won'],[324,'nation','greece','Greece takes Washington','lost']]
early[4].race[1]=Object.fromEntries(empires.map(e=>[e,valueAt(story.Score[e],empire.turn)]))
