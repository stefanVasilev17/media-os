import React from 'react';
import {Shot04PlanVisual} from '../../../shot04-plan-visual';
import type {shot04State} from './shot04Timing';
const PLAN = {"version":3,"background":"#0A1722","accent":"#68E5FF","layout":"hero","heading":"PROOF WITHOUT EXPOSING THE KEY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"Card signs challenge"},{"title":"Verification","detail":"Terminal proves it"},{"title":"Trust Decision","detail":"Fresh response only"}]};
export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}
