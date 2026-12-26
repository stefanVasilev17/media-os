import React from 'react';
import {Shot04PlanVisual} from '../../../shot04-plan-visual';
import type {shot04State} from './shot04Timing';
const PLAN = {"version":7,"background":"#00102A","accent":"#70F2F6","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"pulse","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]};
export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}
