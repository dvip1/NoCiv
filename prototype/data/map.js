// The picture of the map and what lies where on it, from the game's own 3D map (from the earlier prototype, nociv-wireframe/look/fog.py and world.py). x and y are points on the screen.
export const world=await (await fetch('data/world.json')).json()
const near=(l,x,y)=>l.some(p=>p[0]==x&&p[1]==y)
const worked=[[794,195],[929,257],[918,137],[665,136]],river=[[665,136],[540,194]],low=[[671,380],[963,661],[1054,197]]
/** The tiles of your land on the map: what each brings and whether a citizen works there */
export const tiles=world.tiles.map(([x,y,land,own])=>({x,y,own,on:near(worked,x,y),low:near(low,x,y),gives:[...(x==918&&y==137?['food','food','production','production']:land=='grass'?['food','food']:['food','production']),...(near(river,x,y)?['gold']:[])]}))
/** The tiles of the city screen: x, y, food, production, gold. on: a citizen works there */
export const cityTiles=[
  ...[[799,598,2],[619,510,2],[458,432,2,0,1],[797,295,2,0,1],[798,432,2,2],[961,360,1,1]].map(t=>({x:t[0],y:t[1],food:t[2],production:t[3]||0,gold:t[4]||0,on:true})),
  ...[[422,597,2],[600,694,2],[311,361,1,1,1],[263,510,1,1,1],[474,296,2,0,1],[511,182,1,1],[659,131,2],[648,236,2,0,1],[796,181,2,0,1],[946,235,1,1,1]].map(t=>({x:t[0],y:t[1],food:t[2],production:t[3]||0,gold:t[4]||0,on:false}))]
