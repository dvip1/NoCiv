// A thing always as a carved relief, for rows in which some things have a painting and others don't: one kind of picture in a row
import {html,part} from '../../ui/base.js'
import {hover} from '../../ui/hover.js'
export const Relief=part(import.meta.url,'Relief',({kind,name,size=50,x,y,off,tip})=>html`<div class=${'thing relief'+(off?' off':'')} style=${`${x!=null?`position:absolute;left:${x-size/2}px;top:${y-size/2}px;`:''}width:${size}px;height:${size}px;background-image:url("art/relief/${kind}/${name}.webp")`} ...${hover(tip)}/>`)
