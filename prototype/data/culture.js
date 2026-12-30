// Policies, religions and great people of the example. Names and effects come from data/rules.json, here is what this empire has of them,
// and at the end `says`: the long sentences of the rules in short words.
import {rules} from './rules.js'
import {empire,late} from './game.js'
import {pictureOf} from '../ui/thing.js'

/** The file of a picture: our own choice from make/culture.py first, then what ui/thing.js knows. kind = policy | belief | person | building … */
const own=await (await fetch('art/culture/list.json')).json()
export const picture=(kind,name)=>name=='Ancestor Worship'?'pictures/shrine.png':(own[kind]||[]).includes(name)?`culture/${kind}/${name}.webp`:pictureOf(kind=='person'?'unit':kind,name).file

// ---------------------------------------------------------------- policies
export const eras=['Ancient','Classical','Medieval','Renaissance','Industrial','Modern','Atomic','Information']
// branches that exclude each other: "Only available before adopting …" in the game's Policies.json
export const closedBy={Piety:['Rationalism'],Rationalism:['Piety'],Freedom:['Autocracy','Order'],Autocracy:['Order','Freedom'],Order:['Autocracy','Freedom']}
const all=(...names)=>names.flatMap(n=>[n,...rules.policies.find(b=>b.name==n).policies.filter(p=>p.row).map(p=>p.name)])
export const policies={
  '':  {era:'Ancient',cities:empire.cities,saved:empire.policy.have,need:empire.policy.need,each:empire.culture,adopted:['Tradition','Aristocracy']},   // screens/policies.js adds what the turns since then brought
  ready:{era:'Ancient',cities:empire.cities,saved:empire.policy.have+3*empire.culture,need:empire.policy.need,each:empire.culture,adopted:['Tradition','Aristocracy'],turn:{turn:32,year:'2720 BC',gold:empire.gold+36,faith:empire.faith+9}},
  later:{era:'Modern',cities:4,saved:96,need:2555,each:late.culture,adopted:[...all('Tradition','Liberty'),'Rationalism','Secularism','Freedom']},
}
/** What the next policy costs (PolicyManager.getPolicyCultureCost). Representation makes further cities count a third less */
export const costOf=(adopted,cities)=>{const c=Math.round((25+(adopted.length*3)**2.01)*(1+.1*(cities-1)*(adopted.includes('Representation')?.67:1)));return c-c%5}

// ---------------------------------------------------------------- religions
// Three can be founded in a game with five empires: 1 and half as many as there are empires
export const pantheon={cost:20,taken:{'Desert Folklore':'egypt','Sacred Waters':'japan'}}   // 10 faith, and 5 more for each empire that already has a pantheon
export const founding={pantheon:'Goddess of Love',signs:{Shinto:'japan'},taken:{'World Church':'japan','Swords into Ploughshares':'japan'},
  have:{turn:74,year:'1040 BC',science:34,culture:16,faith:12,faithPerTurn:5,gold:642,goldPerTurn:17,happiness:5}}
/** holy: null when you have not seen the city yet. where: whose cities follow it */
export const religions=[
  {name:'Christianity',by:'america',enamel:'enamel-blue',holy:'Washington',followers:121,where:[['Your cities',4],['France',6],['Greece',2],['City-states',2]],beliefs:['Goddess of Love','Tithe','Choral Music','Feed the World','Religious Texts']},
  {name:'Shinto',by:'japan',enamel:'enamel-red',holy:'Kyoto',followers:74,where:[['Japan',7],['Greece',1],['City-states',1]],beliefs:['Sacred Waters','World Church','Swords into Ploughshares','Peace Gardens','Itinerant Preachers']},
  {name:'Islam',by:'egypt',enamel:'enamel-green',holy:'Thebes',followers:52,where:[['Egypt',5],['City-states',1]],beliefs:['Desert Folklore','Pilgrimage','Liturgical Drama']},
]
export const without={cities:2,followers:13}
export const prophetAt=500   // 200 and 100 more for each one earned, with two earned: 200 + 100 × 2 × 3 / 2

// ---------------------------------------------------------------- great people
// The first four share one number: 100 points for the first of them, and twice as many after each. Three were born, so 800 on turn 246.
export const born=3,needed=800
/** What each can do, with the relief that shows it: [kind, name, words, what it brings] */
const does={
  'Great Scientist':[['improvement','Academy','Builds an Academy','+10 Science on one tile'],['tech','Scientific Theory','Hurries research','As much science as your last 8 turns']],
  'Great Engineer':[['improvement','Manufactory','Builds a Manufactory','+5 Production on one tile'],['building','Workshop','Speeds up a building or wonder','+300 Production, and 30 for each citizen']],
  'Great Merchant':[['improvement','Customs house','Builds a Customs house','+5 Gold on one tile'],['building','Market','Trades with a city-state','+600 Gold and 30 influence']],
  'Great Artist':[['improvement','Landmark','Builds a Landmark','+6 Culture on one tile'],['other','Star','Starts a golden age','For 8 turns']],
  'Great General':[['improvement','Citadel','Builds a Citadel','Takes the land around it and hurts enemies beside it'],['branch','Honor','Leads your soldiers','+15% strength within 2 tiles']],
  'Great Admiral':[['unit','Trireme','Leads your ships','+15% strength within 2 tiles'],['tech','Sailing','Sails to another city','Up to 25 tiles away, on the coast']],
  'Great Prophet':[['improvement','Holy site','Builds a Holy site','+6 Faith on one tile'],['religion','Religion','Founds or spreads your religion','Spreads it 4 times, and removes the others']],
}
const person=(name,tone,more)=>({name,tone,does:does[name],...more})
/** Turn 246. have, each turn, and from = the cities it comes from. A specialist brings 3, a wonder 1 or 2 (rules.json), and the bonus of the city comes on top:
 *  25% from Freedom everywhere, in New York 50% more from its Garden and its National Epic. Specialists as in data/city.js, wonders as in data/empire.js */
export const people=[
  person('Great Scientist','blue',{have:690,each:40,from:[['New York',19,'3 scientists and the Porcelain Tower'],['Washington',13,'3 scientists and The Great Library'],['Boston',8,'2 scientists']]}),
  person('Great Engineer','amber',{have:412,each:16,from:[['Washington',8,'1 engineer, Stonehenge, The Pyramids and the Temple of Artemis'],['Philadelphia',8,'2 engineers']]}),
  person('Great Merchant','gold',{have:245,each:16,from:[['New York',11,'2 merchants'],['Washington',5,'1 merchant and Notre Dame']]}),
  person('Great Artist','violet',{have:356,each:13,from:[['New York',5,'1 artist'],['Washington',4,'The Hanging Gardens and the Sistine Chapel'],['Boston',4,'1 artist']]}),
  person('Great General','red',{have:78,need:200,how:'Points when your soldiers fight'}),
  person('Great Admiral','red',{have:0,need:200,how:'Points when your ships fight'}),
  person('Great Prophet','pale',{have:late.faith,need:prophetAt,each:late.faithPerTurn,faith:true,how:'Comes when you have enough faith'}),
]
/** Turn 29: neither city has a specialist or a wonder, so only faith fills. first = what brings one: [kind, name, what it brings, when] */
const liberty=['branch','Liberty','A free one of your choice','When all of Liberty is adopted']
export const early=[
  person('Great Scientist','blue',{have:0,need:100,first:[['building','The Great Library','+1 point each turn','Needs Writing'],['building','University','+3 for each scientist in it','Needs Education'],liberty]}),
  person('Great Engineer','amber',{have:0,need:100,first:[['building','Temple of Artemis','+1 point each turn','Washington can build it now, in 27 turns'],['building','Workshop','+3 for the engineer in it','Needs Metal Casting'],liberty]}),
  person('Great Merchant','gold',{have:0,need:100,first:[['building','Mausoleum of Halicarnassus','+1 point each turn','Needs Masonry'],['building','Market','+3 for the merchant in it','Needs Currency'],liberty]}),
  person('Great Artist','violet',{have:0,need:100,first:[['building','Hanging Gardens','+1 point each turn','Needs Mathematics'],['building','Amphitheater','+3 for the artist in it','Needs Drama and Poetry'],liberty]}),
  person('Great General','red',{have:0,need:200,first:[['unit','Warrior','Points for every fight on land','Not against barbarians'],['policy','Warrior Code','A free one','A policy of Honor']]}),
  person('Great Admiral','red',{have:0,need:200,first:[['unit','Trireme','Points for every fight at sea','Needs Sailing'],['policy','Naval Tradition','A free one','A policy of Commerce']]}),
  person('Great Prophet','pale',{have:empire.faith,need:200,each:empire.faithPerTurn,faith:true,first:[['building','Shrine','+1 Faith each turn','New York has one, Washington can build it'],['building','Stonehenge','+5 Faith each turn','Needs Calendar'],['religion','Pantheon','A belief can bring more','You can choose one now, for 20 faith']]}),
]
export const free={why:'Liberty is complete',city:'Washington'}

// ---------------------------------------------------------------- the rules in short words
/** What the rules say, and how a player says it. A yield with + or − in front ("+1 Culture") is shown as its sign. '' = not shown, another line says it already.
 *  What isn't in the list is shown as the rules have it. Names of buildings and units keep their capital letter. */
export const says={
  // policies
  '+3 Culture in capital':'+3 Culture in your capital',
  '-25% Culture cost of natural border growth in all cities':'Borders grow for 25% less culture',
  '+15% Production when constructing All wonders in all cities':'+15% Production for wonders',
  '+1 Happiness per 10 population in non-Puppeted cities':'+1 Happiness for every 10 citizens of a city',
  'Provides the cheapest Culture building in your first 4 cities for free':'A free culture building in your first 4 cities',
  'Units in cities cost no Maintenance':'Units inside cities cost no gold',
  '+50% Strength for cities with a garrison when attacking':'Cities with a soldier inside shoot 50% harder',
  '+10% growth in capital':'Your capital grows 10% faster',
  '+2 Food in capital':'+2 Food in your capital',
  '+1 Gold, +1 Happiness per 2 population in capital':'+1 Gold and +1 Happiness for every 2 citizens of your capital',
  '+15% growth in all cities':'All cities grow 15% faster',
  'Provides a Aqueduct in your first 4 cities for free':'A free Aqueduct in your first 4 cities',
  '+1 Culture in all cities':'+1 Culture in every city',
  '+1 Production in all cities':'+1 Production in every city',
  '+5% Production when constructing All buildings in all cities':'+5% Production for buildings',
  'Can build all improvements at a +25% rate':'Workers are 25% faster',
  'Free Worker appears':'A free Worker',
  '+50% Production when constructing Settler units in capital':'+50% Production for Settlers in your capital',
  'Free Settler appears':'A free Settler',
  'Each city founded increases culture cost of policies 33% less than normal':'New cities raise the price of policies a third less',
  'Empire enters golden age':'A golden age begins',
  '+1 Happiness in all cities connected to capital':'+1 Happiness in cities with a road to the capital',
  '-5% Unhappiness from Population in all non-occupied cities':'Citizens cause 5% less unhappiness',
  'Free Great Person':'A free great person of your choice',
  '+33% Strength vs Barbarian units':'+33% strength against barbarians',
  "Earn 100% of killed Barbarian unit's Strength as Culture":'Culture for every barbarian you kill',
  'Notified of new Barbarian encampments':'You hear of every new barbarian camp',
  '+15% Production when constructing Melee units in all cities':'+15% Production for melee units',
  'Free Great General appears':'A free Great General',
  '+15% Strength for Melee units when adjacent to a Melee unit':'+15% strength for melee units side by side',
  '+50% XP gained from combat for Military units':'50% more experience from fighting',
  '+1 Happiness, +2 Culture in all cities with a garrison':'+1 Happiness and +2 Culture in cities with a soldier inside',
  '-33% Gold cost of upgrading for Military units':'Upgrades cost a third less gold',
  "Earn 10% of killed Military unit's Cost as Gold":'Gold for every enemy you kill, 10% of its price',
  '+100% Production when constructing Shrine buildings in all cities':'Shrines and Temples are built twice as fast',
  '+100% Production when constructing Temple buildings in all cities':'',
  '50% of excess happiness converted to Culture':'Half of your happiness also counts as culture',
  '+10% Gold from every Temple':'+10% Gold in cities with a Temple',
  '+33% Culture in all cities with a world wonder':'+33% Culture in cities with a wonder',
  '-10% Culture cost of adopting new Policies':'Policies cost 10% less culture',
  'Faith cost of purchasing items in cities -20%':'What you buy with faith costs 20% less',
  '+3 Gold, +3 Culture from every Holy site':'+3 Gold and +3 Culture from every Holy site',
  '-25% City-State Influence degradation':'Influence with city-states fades 25% slower',
  'Gifts of Gold to City-States generate 25% more Influence':'Gold gifts bring 25% more influence',
  'Resting point for Influence with City-States is increased by 20':'Influence with city-states stops falling 20 points sooner',
  'Allied City-States provide Science equal to 25% of what they produce for themselves':'Allied city-states share a quarter of their science',
  '+100% resources gifted by City-States':'City-states give twice the resources',
  '+50% Happiness from luxury resources gifted by City-States':'Their luxuries bring 50% more happiness',
  'Allied City-States will occasionally gift Great People':'Allied city-states sometimes send a great person',
  'Influence of all other civilizations with all city-states degrades 33% faster':'All others lose influence with city-states 33% faster',
  '+25% Gold in capital':'+25% Gold in your capital',
  '+1 Movement for {Military} {Water} units':'Warships move and see 1 tile further',
  '+1 Sight for {Military} {Water} units':'',
  'Free Great Admiral appears':'A free Great Admiral',
  '+2 Movement for Great Admiral units':'Great Admirals move 2 tiles further',
  '-33% maintenance on road & railroads':'Roads and railroads cost a third less',
  '+3 Production in all coastal cities':'+3 Production in cities on the coast',
  'Gold cost of purchasing items in cities -25%':'What you buy in cities costs 25% less gold',
  '+2 Happiness from each type of luxury resource':'+2 Happiness for each kind of luxury',
  '+100% Gold from Great Merchant trade missions':'Great Merchants earn twice as much from trade',
  '+15% Science while the empire is happy':'+15% Science while your people are happy',
  '+2 Science from every specialist in all cities':'+2 Science from every specialist',
  '+17% Science from every University':'+17% Science in cities with a University',
  '+1 Gold from all Science buildings':'+1 Gold from every science building',
  'Science gained from research agreements +50%':'50% more science from research agreements',
  '2 Free Technologies':'2 free technologies',
  '+25% Great Person generation in all cities':'Great people come 25% faster',
  '+33% Strength for cities when defending':'Cities defend themselves 33% better',
  '-50% Food consumption by Specialists in all cities':'Specialists eat half as much',
  '8 units cost no maintenance':'8 units cost no gold',
  '-50% Unhappiness from Specialists in all cities':'Specialists cause half the unhappiness',
  '+100% Yield from every Great Improvement':'What great people build brings twice as much',
  '+50% Golden Age length':'Golden ages last 50% longer',
  '-33% maintenance costs for All units':'Units cost a third less each turn',
  'Upon capturing a city, receive 10 times its Culture production as Culture immediately':'A captured city brings 10 turns of its culture at once',
  '+25% Strength for Wounded units':'+25% strength for wounded units',
  'Gold cost of purchasing All units -33%':'Buying units costs a third less gold',
  '+100% Strategic resource production':'Twice as many horses, iron and other strategic resources',
  '+2 Movement for Great General units':'Great Generals move 2 tiles further',
  '+100% Production when constructing Courthouse buildings in all cities':'Courthouses are built twice as fast',
  '-25% enemy spy effectiveness in all cities':'Enemy spies are 25% less successful',
  '+25% Production when constructing Military units in all cities':'+25% Production for soldiers',
  'New Military units start with 15 XP in all cities':'New soldiers start with 15 experience',
  '+25% Strength when attacking for Military units for 50 turns':'+25% strength when attacking, for 50 turns',
  '+1 Happiness in all cities':'+1 Happiness in every city',
  'Militaristic City-States grant units 2 times as fast when you are at war with a common nation':'Militaristic city-states send units twice as fast in a war you share',
  '+25% Science from every Factory':'+25% Science in cities with a Factory',
  '+100% Production when constructing Factory buildings in all cities':'Factories are built twice as fast',
  '+15% Strength for All units when fighting in Friendly Land tiles':'+15% strength on friendly land',
  '-15% maintenance cost for all buildings in all cities':'Buildings cost 15% less each turn',
  '+2 Production in all cities':'+2 Production in every city',
  '+2 Food, +2 Production, +2 Science, +2 Gold, +2 Culture in all cities':'+2 Food, +2 Production, +2 Science, +2 Gold and +2 Culture in every city',
  ...Object.fromEntries(['Merchant','Scientist','Artist','General','Engineer'].map(p=>[`May buy Great ${p} units for 1000 Faith in all cities in which the majority religion is a major religion at an increasing price (500) starting from the Industrial era`,`Great ${p}s can be bought with faith from the Industrial era on`])),
  // beliefs
  '+1 Faith from Tundra tiles without Forest in this city':'+1 Faith from every Tundra without forest',
  'All Units adjacent to this city heal +30 HP per turn when healing':'Units beside your cities heal 30 more each turn',
  '+10% growth in this city':'Cities grow 10% faster',
  '+1 Production in cities following this religion in cities with at least 3 Population':'+1 Production in cities with 3 citizens or more',
  "Earn 50% of Military unit's Strength as Faith when killed within 4 tiles of a city following this religion":'Faith for every enemy killed near your cities',
  '+1 Culture, +1 Faith from every Wine':'+1 Culture and +1 Faith from every Wine and Incense',
  '+1 Culture, +1 Faith from every Incense':'',
  '+1 Happiness in cities following this religion in cities with at least 6 Population':'+1 Happiness in cities with 6 citizens or more',
  '+30% Strength for cities when attacking':'Cities shoot 30% harder',
  '+2 Science from each Trade Route':'+2 Science for each trade route',
  '+15% Production when constructing Ancient era wonders in cities following this religion':'+15% Production for Ancient and Classical wonders',
  '+15% Production when constructing Classical era wonders in cities following this religion':'',
  '+1 Culture, +1 Faith from every Gold Ore':'+1 Culture and +1 Faith from every Gold Ore and Silver',
  '+1 Culture, +1 Faith from every Silver':'',
  '-15% Culture cost of natural border growth in cities following this religion':'Borders grow for 15% less culture',
  '+1 Happiness in cities on River tiles':'+1 Happiness in cities on a river',
  '+1 Happiness from every Shrine in cities with at least 3 Followers of this Religion':'+1 Happiness from every Shrine, with 3 followers in the city',
  'May buy Cathedral buildings with Faith in cities following this religion':'Cathedrals can be bought with faith',
  '+2 Culture from every Temple in cities with at least 5 Followers of this Religion':'+2 Culture from every Temple, with 5 followers in the city',
  '+2 Production in cities following this religion in cities with at least 1 Specialists':'+2 Production in cities with a specialist',
  'May buy {pre-Industrial era} {Military} {Land} units with Faith for 2 times their normal Production cost in in cities following this religion cities':'Soldiers can be bought with faith until the Industrial era',
  '+1 Faith from every Amphitheater in cities with at least 3 Followers of this Religion':'+1 Faith from every Amphitheater, with 3 followers in the city',
  'May buy Monastery buildings for 150 Faith in cities following this religion':'Monasteries can be bought for 150 faith',
  'May buy Mosque buildings with Faith in cities following this religion':'Mosques can be bought with faith',
  'May buy Pagoda buildings with Faith in cities following this religion':'Pagodas can be bought with faith',
  '+2 Happiness from every Temple in cities with at least 5 Followers of this Religion':'+2 Happiness from every Temple, with 5 followers in the city',
  '+1% Production from every follower, up to 15%':'+1% Production for each follower in the city, up to 15%',
  '+15% growth in this city when not at war':'Cities grow 15% faster in peace',
  '+1 Happiness for each global city following this religion':'+1 Happiness for each city that follows it',
  '+2 Gold for each global city following this religion':'+2 Gold for each city that follows it',
  '+100 Gold when a city adopts this religion for the first time (modified by game speed)':'+100 Gold when a city follows it for the first time',
  'When spreading religion to a city, gain 10 times the amount of followers of other religions as Science':'Science when you spread it where people believe something else',
  'Resting point for Influence with City-States following this religion +15':'Influence with city-states that follow it stops falling 15 points sooner',
  '+1 Happiness from every 5 global followers in non-enemy foreign cities':'+1 Happiness for every 5 followers in foreign cities, except enemies',
  '+2 Faith for each global city following this religion':'+2 Faith for each city that follows it',
  '+1 Gold from every 4 global followers in all cities':'+1 Gold for every 4 followers',
  '+1 Culture from every 5 global followers in foreign cities':'+1 Culture for every 5 followers in foreign cities',
  '+20% Strength for All units when fighting in Friendly Land tiles':'+20% strength on friendly land',
  'Faith cost of purchasing Missionary units -30%':'Missionaries and Inquisitors cost 30% less faith',
  'Faith cost of purchasing Inquisitor units -30%':'',
  'Religion naturally spreads to cities +3 tiles away':'It spreads 3 tiles further by itself',
  '+20% Strength for All units when fighting in Enemy Land tiles':'+20% strength on enemy land',
  '+25% Spread Religion Strength for Great Prophet units':'Great Prophets convert 25% more people',
  '-25% Faith cost of generating Great Prophet equivalents':'Great Prophets cost 25% less faith',
  '+25% Spread Religion Strength for Missionary units':'Missionaries convert 25% more people',
  '+34% Natural religion spread in all cities':'It spreads 34% faster by itself',
  '+34% Natural religion spread in all cities after discovering Printing Press':'34% more with the Printing Press',
  '+100% Natural religion spread in City-State cities':'It spreads twice as fast to city-states',
  'Gain 50 Faith upon expending a Great Person unit (modified by game speed)':'50 faith whenever a great person is used up',
}
/** The same thing with the words of the list, ready for effectsOf in ui/choice.js */
export const inWords=t=>({...t,effects:t.effects.map(e=>(says[e]??e).replace('Get the leader title of','You are called')).filter(Boolean)})
