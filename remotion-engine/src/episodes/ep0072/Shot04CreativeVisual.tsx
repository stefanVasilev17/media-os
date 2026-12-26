import React from 'react';
import {Shot04PlanVisual} from '../../../shot04-plan-visual';
import type {shot04State} from './shot04Timing';
const PLAN = {"version":8,"background":"#00132F","accent":"#4FEFF2","layout":"balanced","heading":"ONE CHECKER, MANY CARDS","flowStyle":"packets","modules":[{"title":"Card sends proof","detail":"Secret stays in chip"},{"title":"System checks","detail":"Check the signature"},{"title":"Card verified","detail":"Fresh proof only"}],"resultWidth":360};
export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}
