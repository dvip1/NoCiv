// Who thinks what of America on turn 29, and what could be traded. Colours and names of the empires are in data/game.js,
// what the leaders say, except when they offer a trade, is in the game's rules (data/rules.json).
// opinion: how they feel, by the game's own words (DiplomaticModifiers in DiplomacyManager.kt) with their number
// between: what is agreed or going on between you: [picture, title, second line]. A picture ['own','treaty'] is art/diplomacy/treaty.webp
export const relations={
  egypt:{friendship:21,capitalSeen:true,opinion:[[35,'We have signed a public declaration of friendship'],[-14,'You refused to stop settling cities near us'],[9,'We appreciate your gifts'],[8,'Years of peace have strengthened our relations'],[5,'Our mutual military struggle brings us closer together']],
    between:[[['own','treaty'],'Declaration of friendship','21 turns left'],[['nation','greece'],'At war with Greece','Fights on your side']],asks:'Generous Egypt makes you this offer.'},
  greece:{war:true,capitalSeen:true,opinion:[[-34,'You have publicly denounced us!'],[-5,'You have declared friendship with our enemies!']],
    between:[[['own','sword'],'War for 12 turns','Greece declared it'],[['nation','egypt'],'Egypt','Fights on your side'],[['nation','geneva'],'Geneva','Was attacked by Greece']],asks:'My friend, does this seem reasonable to you?'},
  japan:{opinion:[[7,'Years of peace have strengthened our relations'],[-3,'You have denounced our allies']],
    trade:'3 gold each turn for your 2 horses',ally:'sidon',between:[[['own','horseshoe'],'You give 2 horses','For 3 gold each turn, 12 turns left']],asks:'I would be grateful if you agreed on the following proposal.'},
  france:{opinion:[[12,'We appreciate your gifts'],[5,'Years of peace have strengthened our relations'],[3,'You have denounced our enemies']],between:[],asks:'France offers you this exceptional proposition.'},
}
// from how many points on they count as what (relationshipIgnoreAfraid)
export const levels=[[-80,'Unforgivable'],[-40,'Enemy'],[-15,'Competitor'],[15,'Neutral'],[40,'Favorable'],[80,'Friend'],[999,'Ally']]
export const demands=[['Please don’t settle new cities near us.','No new cities near you'],['Please don’t spread your religion to us.','No missionaries'],['Stop spying on us.','No spies']]

// City-states. The sign is that of their kind (type: Religious, Militaristic, Maritime, Mercantile, Cultured), colour is its colour, the ground is dark for all of them
export const cityStates={
  geneva:{name:'Geneva',type:'Religious',personality:'Friendly',colour:'#86a6f0',influence:22,falls:1,ally:null,has:['Wine'],friend:['faith','+3 each turn'],allied:['faith','+6 each turn'],
    quest:{title:'War against Greece',words:'Defeat 3 of its military units and Geneva will be immensely grateful.',done:1,of:3,who:'greece'}},
  sidon:{name:'Sidon',type:'Militaristic',personality:'Neutral',colour:'#cf6fdb',influence:4,falls:1,ally:'japan',allyInfluence:65,has:['Iron'],friend:[null,'A unit every 20 turns'],allied:[null,'A unit every 17 turns']},
}
export const friendAt=30,allyAt=60
export const gifts=[[250,25],[500,50],[1000,100]]   // gold, influence on turn 29 (influenceGainedByGift)
export const tribute={gold:70,costs:15,willing:-50}

// What could be traded. kind: gold | turn (gold each turn) | luxury | strategic | war | peace | treaty. have: how many there are to give
// worth is what the prototype reckons with for "Suggest a fair deal". The game never shows it, and neither does the screen
const horses={kind:'strategic',name:'Horses',have:2,worth:50}
// Gold and horses of America are those of the strip at the top (data/game.js), whatever stands here
export const goods={
  america:[{kind:'gold',name:'Gold',have:318,worth:1},{kind:'turn',name:'Gold each turn',have:12,worth:24},horses,
    {kind:'luxury',name:'Copper',have:1,worth:250},{kind:'luxury',name:'Salt',have:1,worth:250}],
  egypt:[{kind:'gold',name:'Gold',have:146,worth:1},{kind:'turn',name:'Gold each turn',have:9,worth:24},{kind:'luxury',name:'Ivory',have:1,worth:250,news:'You have none: +4 happiness'}],
  japan:[{kind:'gold',name:'Gold',have:90,worth:1},{kind:'turn',name:'Gold each turn',have:5,worth:24},{kind:'luxury',name:'Silk',have:1,worth:250,news:'You have none: +4 happiness'}],
  france:[{kind:'gold',name:'Gold',have:205,worth:1},{kind:'turn',name:'Gold each turn',have:7,worth:24}],
  greece:[{kind:'gold',name:'Gold',have:60,worth:1},{kind:'turn',name:'Gold each turn',have:4,worth:24}],
}
export const lasts=30   // turns, everything that isn't given at once
// what lies on the scales at the beginning: name and amount
export const table={
  '':{who:'egypt',ours:{Gold:100,Horses:1},theirs:{Ivory:1}},
  offer:{who:'egypt',ours:{Gold:150,Horses:2},theirs:{Ivory:1}},
}
