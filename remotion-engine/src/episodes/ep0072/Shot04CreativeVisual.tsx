import React from 'react';
import {Shot04PlanVisual} from '../../../shot04-plan-visual';
import type {shot04State} from './shot04Timing';
const PLAN = {"version":2,"background":"#071824","accent":"#5FD8E8","layout":"hero","heading":"HOW A CARD PROVES ITS IDENTITY","flowStyle":"packets","modules":[{"title":"Signed Proof","detail":"RSA signature"},{"title":"Verification","detail":"Public key"},{"title":"Trust Decision","detail":"Signature validity"}]};
export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}){return <Shot04PlanVisual plan={PLAN} frame={frame} s={s}/>;}
