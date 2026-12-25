import React from 'react';
import {Shot04PlanVisual} from '../../../shot04-plan-visual';
import type {shot04State} from './shot04Timing';
const PLAN = {"version":6,"background":"#0B1423","accent":"#76CBDD","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Check signature"},{"title":"Trust Decision","detail":"Fresh proof only"}]};
export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}
