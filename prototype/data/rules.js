// The game's own rules, as make/rules.py took them out of the game. rules.techs, rules.policies, rules.buildings, …  find(rules.units,'Archer')
export const rules=await (await fetch('data/rules.json')).json()
export const find=(list,name)=>list.find(x=>x.name==name)
