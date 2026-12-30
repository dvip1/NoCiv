// New game, first page: choosing your empire. All signs at the left, the banner of the chosen one, and what only this empire can do.
import {html,css,part} from '../../ui/base.js'
import {Banner} from '../../ui/banner.js'
import {rules,find} from '../../data/rules.js'
import {strengths,better} from '../../data/start.js'
import {Sign,empires,empire,short,allPainted,InRow} from './signs.js'
css`
.empires{position:absolute;display:grid;grid-template-columns:repeat(7,101px);grid-auto-rows:133px}
.empires>div{display:flex;flex-direction:column;align-items:center;gap:9px;font-size:15.5px;color:#cfd3c4;text-shadow:0 1px 1px #000;cursor:pointer;white-space:nowrap}
.empires>.on{color:#fff;font-weight:500}
.leader{font-size:20px;color:#cfd3c4;margin-top:9px;text-shadow:0 1px 1px #000}
.strength{font-size:20px;line-height:1.25;margin-top:9px;text-shadow:0 1px 1px #000}
.own{display:flex;gap:18px;align-items:center;height:108px}
.own .better{font-size:16.5px;color:#e2e2d4;text-shadow:0 1px 1px #000}
.hello{position:absolute;font-size:17px;line-height:1.35;color:#a9b5a4;text-shadow:0 1px 1px #000}
`
const Empires=part(import.meta.url,'Empires',({value,onChange})=>html`<div class="empires" style="left:22px;top:28px">
  ${['Random',...empires.map(n=>n.name)].map(n=>html`<div class=${n==value?'on':''} onClick=${()=>onChange(n)}>
    <${Sign} of=${n} size=78 on=${n==value} onClick=${()=>onChange(n)}/>${short(n)}</div>`)}</div>`)

/** Something only this empire can build: what it is, and what it does better than the one it replaces */
const Own=part(import.meta.url,'Own',({kind,name,painted})=>html`<div class="own"><${InRow} painted=${painted} kind=${kind} name=${name} size=90/>
  <div><div class="name" style="font-size:20px">${name}</div><div class="better">${better[name]}</div>
    <div class="small" style="color:#a3ad9e">Instead of the ${find(kind=='unit'?rules.units:rules.buildings,name).replaces}</div></div></div>`)

/** The chosen empire in words: its leader, its ability, its own units and buildings */
const About=part(import.meta.url,'About',({of})=>{
  const n=empire(of),own=[...n.units.map(u=>['unit',u]),...n.buildings.map(u=>['building',u])],painted=allPainted(own)
  return html`<div class="abs" style="left:1168px;top:34px;width:364px">
    <div class="large">${short(n.name)}</div><div class="leader">${n.leader||'Whoever you get'}</div>
    ${n.leader?html`<div class="wire" style="margin:20px 0 17px"/><div class="caps">${n.ability}</div>
        ${(strengths[n.name]||[]).map(s=>html`<div class="strength">${s}</div>`)}
        <div class="wire" style="margin:22px 0 12px"/>
        ${own.map(([kind,name])=>html`<${Own} kind=${kind} name=${name} painted=${painted}/>`)}`
      :html`<div class="says" style="margin-top:24px">You find out on the first turn.</div>`}</div>`})

export const YourEmpire=part(import.meta.url,'YourEmpire',({value,onChange})=>{
  const hello=empire(value).hello
  return html`<div><${Empires} value=${value} onChange=${onChange}/><${Banner} of=${value} x=752 y=14 h=664/><${About} of=${value}/>
    ${hello&&hello.length<118&&html`<div class="hello" style="left:1168px;bottom:128px;width:360px">“${hello}”</div>`}</div>`})
