// What stands in the Civilopedia, without its look: the chapters, and for an entry its numbers, effects and links. All of it from data/rules.json.
// An entry is {kind,name,x}: x is what the game's rules say about it.
import {signed} from '../../ui/base.js'
import {rules} from '../../data/rules.js'

// ---- the chapters
const techOf=name=>rules.techs.find(t=>t.name==name)
const era=x=>{const t=techOf(x.requiredTech||x.techRequired);return t?t.era+' era':'From the start'}
const isWonder=b=>b.wonder||b.national
const policies=rules.policies.flatMap(b=>[{...b,branch:true,in:b.name},...b.policies.map(p=>({...p,in:b.name}))])
const LAND={Land:'Land',Water:'Water',TerrainFeature:'On the land',NaturalWonder:'Natural wonders'}
/** kind, title, the picture of the chapter, its entries, and how they are grouped */
export const CHAPTERS=[
  ['unit','Units',['unit','Swordsman'],rules.units,x=>x.requiredTech?era(x):x.unitType.startsWith('Civilian')?'Great people and faith':'Barbarians'],
  ['building','Buildings',['building','Barracks'],rules.buildings.filter(b=>!isWonder(b)),era],
  ['wonder','Wonders',['building','Temple of Artemis'],rules.buildings.filter(isWonder),x=>x.national?'National wonders':era(x)],
  ['tech','Technologies',['tech','Writing'],rules.techs,x=>x.era+' era'],
  ['policy','Policies',['policy','Representation'],policies,x=>x.in],
  ['belief','Beliefs',['other','Faith'],rules.beliefs,x=>x.type],
  ['terrain','Terrains',['terrain','Mountain'],rules.terrains,x=>LAND[x.type]],
  ['resource','Resources',['resource','Horses'],rules.resources,x=>x.resourceType],
  ['improvement','Improvements',['improvement','Farm'],rules.improvements,x=>x.techRequired?era(x):'Others'],
  ['nation','Nations','outside/views/egypt.jpg',rules.nations,x=>x.name=='Barbarians'?'Barbarians':x.cityState?'City-states, '+x.cityState.toLowerCase():'Empires'],
  ['promotion','Promotions',['unit','Hoplite'],rules.promotions,x=>/\[/.test(x.name)?'Of one unit':/ I+$/.test(x.name)?'In steps':'Single'],
  ['victory','Victories',['other','Wonders'],rules.victories,()=>'Ways to win'],
].map(([kind,title,sign,list,group])=>({kind,title,sign,list,group}))
export const chapter=kind=>CHAPTERS.find(c=>c.kind==kind)
/** The entries of a chapter in their groups: [[group, entries], …] */
export const groupsOf=c=>{const m=new Map();c.list.forEach(x=>{const g=c.group(x);m.has(g)||m.set(g,[]);m.get(g).push({kind:c.kind,name:x.name})});return[...m]}

// ---- finding an entry
const all=CHAPTERS.flatMap(c=>c.list.map(x=>({kind:c.kind,name:x.name,x}))),byName={}
all.forEach(e=>byName[e.kind+'/'+e.name]=e)
/** The entry, or nothing. The rules call wonders and projects buildings */
export const find=(kind,name)=>byName[kind+'/'+name]||(['building','wonder','project'].includes(kind)?byName['building/'+name]||byName['wonder/'+name]:null)
export const ONE={unit:'Unit',building:'Building',wonder:'Wonder',tech:'Technology',policy:'Policy',belief:'Belief',terrain:'Terrain',resource:'Resource',improvement:'Improvement',nation:'Empire',promotion:'Promotion',victory:'Victory'}
/** A name without the brackets of the rules */
export const plain=name=>name.replace(/[\[\]]/g,'').replace(/ Complete$/,', complete')

// ---- what stands on the page of an entry
const isBuilding=kind=>kind=='building'||kind=='wonder'
const GOODS=['food','production','gold','science','culture','faith','happiness']
/** The numbers: [sign, words, number] */
export const numbers=({kind,x})=>{
  const n=[],add=(sign,words,v)=>v&&n.push([sign,words,v]),plus=v=>v&&signed(v)
  if(kind=='unit'){add('','Strength',x.strength);add('','Shooting',x.rangedStrength);add('','Range',x.rangedStrength&&(x.range||2));add('','Moves',x.movement);add('production','Cost',x.cost)}
  if(kind=='tech')add('science','Cost',x.cost)
  if(isBuilding(kind))add('production','Cost',x.cost)
  GOODS.forEach(g=>add(g,g[0].toUpperCase()+g.slice(1),plus(x[g])))
  if(isBuilding(kind)){add('gold','Upkeep each turn',x.maintenance);add('','City strength',plus(x.cityStrength));add('heart','City health',plus(x.cityHealth))}
  if(kind=='terrain'){add('','Moves to enter',x.movementCost);add('','Defence',x.defenceBonus&&signed(Math.round(x.defenceBonus*100))+' %')}
  if(kind=='improvement')add('','Turns to build',x.turnsToBuild)
  return n}

/** Effects that only matter when a map is made: they aren't shown */
const MAPS=/^(Occurs|Generated|Guaranteed|Minor deposits|A Region|Base Terrain|Starts in|Considered|Every \d+ tiles|Must be|Neighbo|[+-]?\d+ to Fertility|Always Fertility|Occurs in)|Map Generation|Region|start locations|major deposit/
export const effects=({kind,x})=>kind=='victory'
  ?x.steps.map(s=>s.replace(/[\[\]]/g,''))
  :(x.effects||[]).filter(e=>!MAPS.test(e)).map(e=>e.replace(/[{}\[\]]/g,'').replace(/ $/,'').replace(/^-/,'−'))

/** The small words beside the kind */
export const under=({kind,x})=>({
  unit:()=>`${x.unitType} unit`,tech:()=>`${x.era} era`,policy:()=>x.branch?`${x.era} era`:x.in,belief:()=>x.type,resource:()=>`${x.resourceType} resource`,
  terrain:()=>LAND[x.type],nation:()=>x.leader||x.cityState&&'City-state',building:()=>x.uniqueTo}[kind]||(()=>null))()
/** [words, who said them], or nothing */
export const quote=({kind,x})=>{
  const q=x.quote||kind=='nation'&&x.hello&&`${x.hello} - ${x.leader||x.name}`||kind=='victory'&&x.title
  if(!q)return null
  const m=q.match(/^(.*) - ([^-]+)$/s);return m?[m[1],m[2]]:[q]}

/** A link to another entry, with a note about what it is */
const to=(kind,name,note)=>{const e=find(kind,name);return e&&{kind:e.kind,name,note}}
const once=list=>{const seen=new Set();return list.filter(e=>e&&!seen.has(e.kind+e.name)&&seen.add(e.kind+e.name))}
/** The links in groups, what it needs and what it leads to: [[title, links], …] */
export const links=({kind,name,x})=>{
  const R=rules,groups=[],add=(title,list)=>{const l=once(list);l.length&&groups.push([title,l])}
  if(kind=='unit'||isBuilding(kind)){
    add('Needs',[to('tech',x.requiredTech,'Technology'),to('resource',x.requiredResource,'Resource'),to('building',x.requiredBuilding,'Building')])
    if(x.uniqueTo)add('Only for',[to('nation',x.uniqueTo),to(kind,x.replaces,'It stands in for this')])}
  if(kind=='unit'){
    const learns=p=>!(p.prerequisites||[]).length&&(p.unitTypes||[]).includes(x.unitType)&&!/\[|Heal Instantly/.test(p.name)
    add('Becomes',[to('unit',x.upgradesTo,'Upgrade')])
    add('Comes with',(x.promotions||[]).map(p=>to('promotion',p)))
    add('Others have instead',R.units.filter(u=>u.replaces==name).map(u=>to('unit',u.name,u.uniqueTo)))
    add('Can learn',R.promotions.filter(learns).map(p=>to('promotion',p.name)))}
  if(isBuilding(kind)){
    add('Leads to',R.buildings.filter(o=>o.requiredBuilding==name&&!o.uniqueTo).map(o=>to('building',o.name)))
    add('Others have instead',R.buildings.filter(o=>o.replaces==name).map(o=>to('building',o.name,o.uniqueTo)))}
  if(kind=='tech'){
    add('Needs',x.requires.map(t=>to('tech',t)))
    add('You can then have',x.unlocks.filter(u=>!u.nation).map(u=>to(u.kind,u.name,ONE[(find(u.kind,u.name)||{}).kind])))
    add('Leads to',R.techs.filter(t=>t.requires.includes(name)).map(t=>to('tech',t.name)))
    add('Only for one empire',x.unlocks.filter(u=>u.nation&&u.nation!='Barbarians').map(u=>to(u.kind,u.name,u.nation)))}
  if(kind=='policy'&&x.branch)add('Its policies',x.policies.map(p=>to('policy',p.name)))
  if(kind=='policy'&&!x.branch){
    add('Needs',x.requires.length?x.requires.map(p=>to('policy',p)):[to('policy',x.in,'The branch')])
    add('Leads to',R.policies.find(p=>p.name==x.in).policies.filter(p=>p.requires.includes(name)).map(p=>to('policy',p.name)))}
  if(kind=='terrain'){
    add('Can be found here',R.resources.filter(r=>(r.terrainsCanBeFoundOn||[]).includes(name)).map(r=>to('resource',r.name,r.resourceType)))
    add('Can be built here',R.improvements.filter(r=>(r.terrainsCanBeBuiltOn||[]).includes(name)).map(r=>to('improvement',r.name)))}
  if(kind=='resource'){
    add('Needs',[to('improvement',x.improvement,'To use it'),to('tech',x.revealedBy,'To see it')])
    add('Used by',R.units.filter(u=>u.requiredResource==name&&!u.uniqueTo).map(u=>to('unit',u.name)))
    add('Found on',(x.terrainsCanBeFoundOn||[]).map(t=>to('terrain',t)))}
  if(kind=='improvement'){
    add('Needs',[to('tech',x.techRequired,'Technology')])
    add('Used for',R.resources.filter(r=>r.improvement==name).map(r=>to('resource',r.name)))
    add('Built on',(x.terrainsCanBeBuiltOn||[]).map(t=>to('terrain',t)))}
  if(kind=='nation')add('Only they have',[...(x.units||[]).map(u=>to('unit',u)),...(x.buildings||[]).map(b=>to('building',b))])
  if(kind=='promotion'){
    add('Needs one of',(x.prerequisites||[]).map(p=>to('promotion',p)))
    add('Leads to',R.promotions.filter(p=>(p.prerequisites||[]).includes(name)).map(p=>to('promotion',p.name)))}
  return groups}

/** A unit through the ages, six at most: what it was before and what it becomes */
export const ages=name=>{
  const unit=n=>rules.units.find(u=>u.name==n),line=[unit(name)]
  const before=u=>rules.units.find(b=>b.upgradesTo==u.name&&!b.uniqueTo&&b.uniqueTo!=name)
  for(let b;(b=before(line[0]))&&!line.includes(b);)line.unshift(b)
  for(let a;(a=unit(line[line.length-1].upgradesTo))&&!line.includes(a);)line.push(a)
  const from=Math.max(0,Math.min(line.findIndex(u=>u.name==name)-2,line.length-6))
  return line.slice(from,from+6)}

// ---- searching
const leads=e=>{const[group]=links(e);return group?`${group[0]}: ${group[1].slice(0,3).map(l=>plain(l.name)).join(', ')}`:ONE[e.kind]}
/** The one thing worth knowing about an entry, for a line in the results */
export const fact=e=>{
  const{kind,x}=e,n=numbers(e),said=effects(e).find(t=>!/^(Cost increases|Only available|Unbuildable|Requires|Consumes|Must)/.test(t)),number=n[0]&&`${n[0][1]} ${n[0][2]}`
  if(kind=='tech'){const new_=x.unlocks.filter(u=>!u.nation).map(u=>u.name);return new_.length?`Brings ${new_.slice(0,3).join(', ')}`:`${x.era} era`}
  if(kind=='unit'&&(x.rangedStrength||x.strength))return x.rangedStrength?`Shooting ${x.rangedStrength}, range ${x.range||2}`:`Strength ${x.strength}, ${x.movement} moves`
  if(kind=='nation')return x.ability||said||under(e)
  if(kind=='resource'||kind=='terrain'||kind=='improvement'){const g=n.filter(([s])=>GOODS.includes(s));return g.length?g.map(([,words,v])=>`${v} ${words}`).join(', '):said||number||leads(e)}
  if(isBuilding(kind))return said||n.slice(1).map(([,words,v])=>`${words} ${v}`)[0]||number||leads(e)
  return said||number||under(e)||leads(e)}

/** What fits the words: [[title, entries], …]. First by name, then those that speak of it: these have says, the sentence it stands in */
export const search=words=>{
  const q=words.trim().toLowerCase();if(!q)return[]
  const starts=all.filter(e=>e.name.toLowerCase().startsWith(q)||plain(e.name).toLowerCase().split(/[ -]/).some(w=>w.startsWith(q)))
  const names=[...starts,...all.filter(e=>!starts.includes(e)&&e.name.toLowerCase().includes(q))]
  const also=q.length<3?[]:all.filter(e=>!names.includes(e)).map(e=>({...e,says:effects(e).find(t=>t.toLowerCase().includes(q))})).filter(e=>e.says)
  return[['Names',names],['Also in',also]].filter(([,l])=>l.length)}
