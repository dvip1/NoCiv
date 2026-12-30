// Words and numbers of the screens outside the game: saved games, options, mods. Change them here, the look is in screens/.

// ---- Saved games. The newest first: saves[0] is the one the main menu continues. view: a picture in art/outside/views
export const saves=[
  {name:'New York founded',of:'america',turn:29,year:'2840 BC',when:'Today, 21:14',level:'Prince',speed:'Standard',cities:2,view:'america'},
  {name:'Quiet start',of:'america',turn:27,year:'2920 BC',when:'Today, 21:10',level:'Prince',speed:'Standard',cities:2,view:'america24'},
  {name:'Two rivers',of:'egypt',turn:163,year:'1030 AD',when:'Yesterday, 23:40',level:'King',speed:'Standard',cities:7,view:'egypt'},
  {name:'France, turn 205',of:'france',turn:205,year:'1450 AD',when:'21 December',level:'Prince',speed:'Standard',cities:9,view:'france'},
  {name:'One city only',of:'japan',turn:112,year:'75 BC',when:'12 December',level:'Emperor',speed:'Standard',cities:1,view:'japan'},
  {name:'Almost won',of:'america',turn:312,year:'1884 AD',when:'2 November',level:'Warlord',speed:'Standard',cities:14,view:'modern'},
]
// The game that is being played, and the name it would get
export const playing={name:'America, turn 29',of:'america',turn:29,year:'2840 BC',when:'Now',level:'Prince',speed:'Standard',cities:2,view:'america'}
// The game keeps these by itself
export const autosaves=[[29,'2840 BC','21:13'],[28,'2880 BC','21:11'],[27,'2920 BC','21:09'],[26,'2960 BC','21:06'],[25,'3000 BC','21:04']]
  .map(([turn,year,time])=>({name:'Autosave '+turn,of:'america',turn,year,when:'Today, '+time,level:'Prince',speed:'Standard',cities:2,view:turn==29?'america':'america'+turn,auto:true}))

// ---- Options. Every one is a setting of the game: ui/popups/options/*Tab.kt. id: [name on the board, what it does, how it stands at the start]
export const options={
  map3d:['3D map','Shows the world as a landscape with models. When off, it is a flat map made of tiles.',true],
  quality:['Quality','Shadows, water, edges and everything that grows. Choose a lower one if the map does not move smoothly.',2],
  animate:['Animate the map','Moving water, smoke, birds and units that do not stand still.',true],
  fastFights:['Fast fights','Shortens attacks, for long wars.',false],
  yields:['Yields','Shows the food, production and gold of each tile.',false],
  worked:['Citizens','Marks tiles your citizens work on.',false],
  res:['Resources','Shows icons for resources and improvements.',true],
  icons:['Unit icons','Lower it to see more of the map behind the icons of units.',10],
  size:['Size of everything','Larger is easier to read, smaller leaves more room for the map.',2],
  text:['Size of text','Makes only the text larger or smaller.',100],
  window:['Window','Whether the game fills the whole screen or runs in a window.','full'],
  minimap:['Minimap','The small map in the corner. Drag its corner to resize it.',true],
  improvementIcons:['Icons of improvements','Also for those that can be seen as models.',false],
  pixel:['Improvements on the flat map','Draws farms, mines and other improvements. When off, only icons show them.',true],
  continuous:['Continuous rendering','Draws new pictures all the time, even while nothing moves. Smoother, but the graphics card gets warmer.',false],
  alternative:['Alternative rendering','Another way to draw the interface. On some devices it is faster.',false],
  zoomButtons:['Zoom buttons','For playing without a mouse wheel.',false],
  tiles:['Pictures of the flat map','The 3D map and small tile pictures use some of them too.','HexaRealm'],
  figures:['Units on the flat map','Without pictures, units are only shown as icons.','AbsoluteUnits'],

  music:['Music','At 0, no music is played.',50],
  effects:['Effects','Clicks, movement and fights.',50],
  cities:['Cities','What can be heard while looking at a city.',50],
  voices:['Leader voices','What leaders say when you meet them. Needs a mod with voices.',0],
  pause:['Pause between tracks','Seconds of silence after each piece of music.',10],

  idle:['Check for idle units','Units that still need orders are pointed out before the turn can end.',true],
  cycle:['Go to the next unit','Selects the next idle unit as soon as the current one has nothing left to do.',true],
  confirm:['Ask before next turn','Prevents ending a turn by accident.',false],
  single:['Move with a single click','A unit moves at once when you choose a tile it can reach this turn. When off, you confirm the move with a button.',false],
  arrows:['Movement arrows','Arrows show where units have moved and where they are going.',false],
  circles:['Circles for movement','Marks the tiles a unit can reach with circles instead of coloring them.',false],
  sites:['Good places for cities','Marks them while a Settler is selected.',true],
  production:['Cities choose production','Cities choose what to build next when they have nothing left to do.',false],
  roads:['Workers build roads','Automated workers connect your cities. When off, they only build roads you order.',true],
  bombard:['Cities shoot by themselves','At the end of the turn, cities that have not attacked shoot at an enemy in range.',false],
  autosave:['Turns between autosaves','How often the game is saved by itself.',0],
  hold:['Move by holding the mouse','Holding the mouse button on a tile sends the selected unit there.',true],
  near:['Nearest idle unit first','The next unit is the closest one, so the view moves around less.',false],
  tutorials:['Tutorials','Explains things when they come up for the first time, and lists tasks to try.',true],
  specialists:['New cities use specialists','New cities decide by themselves which citizens work as specialists.',true],
  replace:['Workers replace improvements','Automated workers may tear down an improvement to build a better one.',true],
  forests:['Workers keep forests','Keeps forests, jungles and marshes.',false],
  start:['Automated units move first','They move before you do. When off, they move when you end your turn.',true],
  upgrade:['Automated units upgrade','They spend your gold on upgrades.',false],
  trade:['Trade offers by amount','Lists what there is most of first. When off, offers are sorted by name.',true],
  promotions:['Choose promotions','Which units pick their promotions without asking you.','off'],

  edge:['Move the map at the edges','The map moves when the mouse touches the edge of the screen.',false],
  pan:['Speed of the map','How fast keys and the edges of the screen move the map.',6],
  zoom:['How far to zoom out','How much of the world can be seen at once. Far out, large maps need a fast computer.',0],
  long:['Long press','After how many seconds holding counts as a long press.',4],
  double:['Double click','Two clicks within this time are a double click.',25],
}
// How large everything is. The game names the screen instead (Tiny … Huge), so its list runs the other way round
export const sizes=['Tiny','Small','Medium','Large','Larger','Huge']
export const autosaveTurns=[1,2,5,10,20,50,100]

// The keys: [key, short word on the key, what it does]. KeyboardBinding.kt. ^ in front: together with Ctrl
export const keyGroups={
  map:['Map',[['F1','Pedia','Civilopedia'],['F2','Trades','Your empire, trades'],['F3','Units','Your empire, units'],['F4','Politics','Your empire, politics'],['F5','Policies','Policies'],['F6','Research','Technology tree'],['F7','News','News from earlier turns'],['F8','Victory','Victory status'],['F9','Statistics','Your empire, statistics'],['F10','Resources','Your empire, resources'],['F11','Quick save','Quick save'],['F12','Quick load','Quick load'],
    ['W','Up','Move the map up'],['A','Left','Move the map left'],['S','Down','Move the map down'],['D','Right','Move the map right'],['↑','Up','Move the map up'],['←','Left','Move the map left'],['↓','Down','Move the map down'],['→','Right','Move the map right'],['Tab','Menu','Menu'],['N','Next turn','Next turn'],['Space','Next turn','Next turn'],['E','Empire','Your empire'],[',','Back','Previous idle unit'],['.','Next','Next idle unit'],[';','Cycle','Cycle through idle units'],['[','Turn left','Rotate the 3D map left'],[']','Turn right','Rotate the 3D map right'],['\\','North up','3D map: north up'],['Home','Capital','Your capital'],['Esc','Back','Take the choice back, then quit'],
    ['^S','Save','Save game'],['^L','Load','Load game'],['^O','Options','Options'],['^R','Resources','Show resources'],['^Y','Yields','Show yields'],['^U','Interface','Hide the interface'],['^Z','Undo','Undo'],['^N','New game','New game'],['^Q','Quit','Quit'],['^M','Music','Music player'],['^A','AutoPlay','Start AutoPlay']]],
  units:['Units',[['F','Fortify','Fortify, or sleep'],['H','Heal','Fortify until healed'],['Z','Skip','Skip this turn'],['X','Explore','Explore'],['M','Automate','Automate'],['C','City, road','Found a city, or connect a road'],['I','Improve','Construct an improvement'],['R','Repair','Repair'],['P','Pillage','Pillage, or paradrop'],['O','Promote','Promote'],['U','Upgrade','Upgrade'],['K','Transform','Transform'],['T','Set up','Set up a siege weapon'],['Y','Swap','Swap units'],['J','Goal','Show where the unit is going'],['A','Air sweep','Air sweep'],['G','Great deed','What a great person or a missionary can do'],['Del','Disband','Disband the unit'],['PgDn','More','Show more actions'],['PgUp','Back','Back to the first actions']]],
  city:['City',[['←','Before','Previous city'],['→','Next','Next city'],['↑','Earlier','Raise in the queue'],['↓','Later','Lower in the queue'],['Enter','Add','Add to or remove from the queue'],['B','Buy','Buy what is chosen'],['T','Buy land','Buy a tile'],['U','Units','Units it can build'],['L','Buildings','Buildings it can build'],['W','Wonders','Wonders it can build'],['N','National','National wonders it can build'],['I','Projects','International projects'],['S','Yields','What the city brings'],['C','Citizens','Citizens'],['G','People','Great people'],['P','Specialists','Specialists'],['R','Religion','Religion'],['D','Buildings','Buildings it has'],
    ['^F','Food','Aim for food'],['^P','Production','Aim for production'],['^G','Gold','Aim for gold'],['^S','Science','Aim for science'],['^C','Culture','Aim for culture'],['^D','Even','No special aim'],['^A','No growth','Avoid growth'],['^R','Reset','Reset the citizens']]],
}
// Each language with its own name, how much of it is translated, and a few words of the game: made by make/outside.py
export const languages=await (await fetch('art/outside/languages.json')).json()

// ---- Mods. All invented. kind: rules | looks | maps | sounds. cover: a picture in art/. mine: installed. update: a newer one exists. words: what it does
export const mods=[
  {name:'Larger Ages',kind:'rules',by:'harbourmaster',size:'48 kB',cover:'outside/views/greece.jpg',date:'14 November',mine:true,update:true,words:'Every era lasts longer, and cities grow more slowly.'},
  {name:'Paper Tiles',kind:'looks',by:'inkpot',size:'3 MB',cover:'maps/world.jpg',at:'38% 45%',zoom:'330%',date:'2 October',mine:true,on:true,words:'Draws the flat map like an old chart.'},
  {name:'Northern Isles',kind:'maps',by:'thirdlantern',size:'620 kB',cover:'outside/views/north.jpg',date:'9 August',mine:true,words:'Four maps with cold coasts and little room.'},
  {name:'Drums and Flutes',kind:'sounds',by:'inkpot',size:'41 MB',cover:'moments/nile.jpg',date:'30 June',mine:true,on:true,words:'Quiet music for the first three eras.'},
  {name:'River Kingdoms',kind:'rules',by:'saltroad',size:'210 kB',cover:'outside/views/egypt.jpg',date:'21 December',words:'Three new empires that live by their rivers.'},
  {name:'Green Coast',kind:'maps',by:'thirdlantern',size:'1 MB',cover:'outside/views/river.jpg',date:'18 December',words:'One large map for eight empires.'},
  {name:'Lined Up',kind:'looks',by:'copperplate',size:'8 MB',cover:'outside/views/soldiers.jpg',date:'3 December',words:'New figures for the units of the ancient era.'},
  {name:'City of Brick',kind:'looks',by:'saltroad',size:'12 MB',cover:'outside/views/modern.jpg',date:'25 November',words:'Other houses for cities from the industrial era on.'},
  {name:'Long Peace',kind:'rules',by:'harbourmaster',size:'35 kB',cover:'outside/views/huts.jpg',date:'11 October',words:'War costs more, and trade brings more.'},
  {name:'Old Desert',kind:'maps',by:'copperplate',size:'880 kB',cover:'outside/views/desert.jpg',date:'5 September',words:'Two maps with few rivers and much iron.'},
]
// what each kind is called, the enamel of its label, and what is said about using it
export const modKinds={rules:['Rules','enamel-blue','You choose it when you start a new game.'],maps:['Maps','enamel-green','You find it when you start a new game.'],looks:['Looks','enamel-violet','Use in every game'],sounds:['Sounds','leather-brown','Use in every game']}
