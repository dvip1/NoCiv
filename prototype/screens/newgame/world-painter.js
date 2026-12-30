// Paints the small worlds of a new game, tile by tile, from the kinds of map in data/start.js: an example of what such a map looks like.
import {html,part,useEffect,useRef} from '../../ui/base.js'

// --- noise that is the same every time
const table=Float32Array.from({length:65536},(_,i)=>{const s=Math.sin(i*127.1+311.7)*43758.5453;return s-Math.floor(s)})
const random=(i,j)=>table[(i&255)|((j&255)<<8)]
const noise=(x,y)=>{
  const i=Math.floor(x),j=Math.floor(y),a=x-i,b=y-j,u=a*a*(3-2*a),v=b*b*(3-2*b)
  return (random(i,j)*(1-u)+random(i+1,j)*u)*(1-v)+(random(i,j+1)*(1-u)+random(i+1,j+1)*u)*v}
const soft=(x,y,n=4)=>{let s=0,a=.5;for(let o=0;o<n;o++){s+=a*noise(x+o*17.3,y+o*9.1);x*=2.03;y*=2.03;a*=.5}return s/(1-.5**n)}

const S3=Math.sqrt(3),NEXT=[[1,0],[-1,0],[0,1],[0,-1],[1,-1],[-1,1]]
const GROUND={ocean:[32,58,78],coast:[66,106,112],ice:[196,208,212],grass:[92,112,54],plains:[146,130,82],desert:[186,160,110],tundra:[126,120,98],snow:[214,218,220]}
const UNKNOWN=[70,76,80],THICKET=[70,90,44]
const MOUNTAINS=[.004,.03,.07,.11,.17],HILLS=[.03,.10,.20,.30,.42]   // how much of the land, from flat to rugged

/** Which ground lies where. Returns a function: the tile at q, r. R: tiles from the middle to the edge */
const makeWorld=({kind,radius:R,sea=2,age=2,warmth=2,seed=1,plain})=>{
  const inside=(q,r)=>Math.abs(q)<=R&&Math.abs(r)<=R&&Math.abs(q+r)<=R,N=2*R+1,id=(q,r)=>(q+R)*N+r+R,unknown=kind.name=='Random'
  const at=new Array(N*N),tiles=[],tile=(q,r)=>inside(q,r)?at[id(q,r)]:null
  const n=(u,v,scale,which)=>(soft(u*scale+which*13.7+seed*31.3+90,v*scale+which*7.9+seed*17.1+90)-.5)*2.6
  for(let q=-R;q<=R;q++)for(let r=-R;r<=R;r++)if(inside(q,r)){
    const u=q/R,v=(r+q/2)/R,score=kind.at(u,v,(scale,which)=>n(u,v,scale,which))-.5*Math.max(0,Math.hypot(u,v)-.92)
    tiles.push(at[id(q,r)]={u,v,q,r,score})}
  // the value that this part of the list is above
  const above=(list,key,part)=>{const l=list.map(t=>t[key]).sort((a,b)=>b-a);return l[Math.min(l.length-1,Math.floor(l.length*part))]??1e9}
  const water=above(tiles,'score',Math.max(.08,Math.min(.95,kind.land-(sea-2)*.10)))
  for(const t of tiles){const {u,v}=t
    t.land=!unknown&&t.score>water
    t.rough=1-Math.abs(n(u,v,2.6,30))+.35*n(u,v,7,31)
    t.wet=n(u,v,3.4,32)
    t.warm=1.06-1.25*Math.abs(v)**1.25+.16*n(u,v,3,33)+kind.warm+(warmth-2)*.2}
  const land=tiles.filter(t=>t.land),peak=above(land,'rough',MOUNTAINS[age]),hill=above(land,'rough',HILLS[age]),frozen=(kind.warm?-.1:-.3)+(warmth<2?.12:0)
  for(const t of tiles){
    const near=NEXT.some(([a,b])=>tile(t.q+a,t.r+b)?.land)
    t.ground=!t.land?(t.warm<frozen?'ice':near?'coast':'ocean'):t.warm<.02?'snow':t.warm<.2?'tundra':t.warm>.62&&t.wet<-.24?'desert':t.wet<-.02?'plains':'grass'
    t.high=!t.land?0:t.rough>=peak?2:t.rough>=hill?1:0
    t.wood=t.land&&t.high<2&&t.ground!='desert'&&t.ground!='snow'&&n(t.u,t.v,4,34)+t.wet*.4>.24
    t.rgb=unknown?UNKNOWN:GROUND[t.ground]
    if(plain){t.high=t.high==2?1:0;if(t.wood)t.rgb=THICKET;t.wood=false}}
  return tile}

/** The tile under a point, in tiles from the middle */
const hexAt=(x,y)=>{
  const fq=x/1.5,fr=y/S3-fq/2,z=Math.round(-fq-fr);let q=Math.round(fq),r=Math.round(fr)
  const dq=Math.abs(q-fq),dr=Math.abs(r-fr),dz=Math.abs(z+fq+fr)
  if(dq>dr&&dq>dz)q=-r-z;else if(dr>dz)r=-q-z
  return [q,r]}

/** The nearest treetop: how far away it is (1 = as far as trees stand apart), and in which direction. size: of a tree, in tiles */
const nearestTree=(x,y,size)=>{
  const gx=Math.floor((x+9e3)/size),gy=Math.floor((y+9e3)/size);let best=9,sx,sy
  for(let i=-1;i<2;i++)for(let j=-1;j<2;j++){
    const ox=(gx+i+.5+.7*(random(gx+i,gy+j)-.5))*size-9e3,oy=(gy+j+.5+.7*(random(gy+j,gx+i)-.5))*size-9e3,far=Math.hypot(x-ox,y-oy)/size
    if(far<best){best=far;sx=x-ox;sy=y-oy}}
  return [best,sx,sy]}

/** Paints a world of hexagon tiles, lit from the upper left like the relief on the desk of the main menu. k: points of the picture for each point of the screen */
export const paintWorld=(canvas,world,w,h,k=1.5)=>{
  const R=world.radius,W=canvas.width=w*k,H=canvas.height=h*k,deep=Math.max(3,h*.018)*k
  const s=Math.min(W/(3*R+2),(H-deep-2)/(S3*(2*R+1))),cx=W/2,cy=(H-deep)/2,TREE=.5,tileAt=makeWorld(world)
  const picture=new ImageData(W|0,H|0),d=picture.data,across=picture.width
  for(let py=0;py<picture.height;py++)for(let px=0;px<across;px++){
    const x=(px-cx)/s,y=(py-cy)/s,[q,r]=hexAt(x,y),t=tileAt(q,r);if(!t)continue
    const lx=x-1.5*q,ly=y-S3*(r+q/2),slope=lx+ly                                                              // from the middle of the tile
    const e=Math.max(Math.abs(ly),Math.abs(ly*.5+lx*.866),Math.abs(ly*.5-lx*.866))/.866                       // 0 in its middle, 1 at its edge
    let light=.9+.24*(noise(px*.5/k+3,py*.5/k)-.5)+.25*(soft(x*.7+5,y*.7,2)-.5),[a,b,c]=t.rgb
    if(t.high){
      const m=t.high==2,f=m?1.5:.9,fall=Math.max(0,1-e*e*.9),z1=soft(x*f+50,y*f+50,3),z2=soft(x*f+50.16,y*f+50.16,3)
      light+=(z1-z2)*(m?3.9:2.6)*fall-slope*(m?.42:.26)*(e<.9?1:.4)
      if(m)[a,b,c]=z1*fall>.50?[214,214,214]:[122,114,104]
      else{a=a*.9+12;b=b*.88+12;c=c*.9+10}}
    if(t.wood&&e<.93){
      const [far,sx,sy]=nearestTree(x,y,TREE)
      if(far<.56){[a,b,c]=t.warm<.34?[46,72,50]:[64,86,36];light=1.05-(sx+sy)*1.5/TREE}else light*=.7}
    if(e>.90){const dark=(e-.90)*10;light*=1-.42*dark;light-=slope*.10*(1-dark)}
    else if(e>.80)light-=slope*.07
    const i=(py*across+px)*4;d[i]=a*light;d[i+1]=b*light;d[i+2]=c*light;d[i+3]=255}
  const top=document.createElement('canvas');top.width=W;top.height=H;top.getContext('2d').putImageData(picture,0,0)
  // the same picture, moved down step by step and coloured brown, is the wooden edge under it
  const g=canvas.getContext('2d'),wood=g.createLinearGradient(0,0,W,0);wood.addColorStop(0,'#5a3c25');wood.addColorStop(1,'#2a1a0f')
  g.clearRect(0,0,W,H);for(let i=deep|0;i>0;i--)g.drawImage(top,0,i)
  g.globalCompositeOperation='source-in';g.fillStyle=wood;g.fillRect(0,0,W,H)
  g.globalCompositeOperation='source-over';g.drawImage(top,0,0)
  if(world.kind.name=='Random')document.fonts.load('500 40px Jost').then(()=>{
    g.font=`500 ${H*.5}px Jost`;g.textAlign='center';g.textBaseline='middle';g.shadowColor='#000a';g.shadowBlur=H*.02;g.shadowOffsetY=H*.008
    g.fillStyle='#e6e0d0';g.fillText('?',W/2,H*.51)})}

/** A painted world: kind, radius, sea, age, warmth, seed as in data/start.js. plain: without trees and mountains, for small pictures */
export const World=part(import.meta.url,'World',({w,h,k,style='',...o})=>{
  const canvas=useRef()
  useEffect(()=>paintWorld(canvas.current,o,w,h,k),[o.kind,o.radius,o.sea,o.age,o.warmth,o.seed,o.plain,w,h])
  return html`<canvas ref=${canvas} style=${`display:block;width:${w}px;height:${h}px;`+style}/>`})
