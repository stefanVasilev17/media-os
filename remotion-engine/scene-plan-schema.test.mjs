import {test} from 'node:test';
import assert from 'node:assert/strict';
import {validatePlan,parsePlanSource,syntheticPlan,PLAN_PREFIX,PLAN_SUFFIX} from './scene-plan-schema.mjs';
test('exact scene data round trips and arbitrary source is not executable',()=>{
 const p=syntheticPlan(),s=PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX;
 assert.deepEqual(parsePlanSource(s),p);
 assert.throws(()=>parsePlanSource(s+';process.exit(0)'));
 assert.throws(()=>parsePlanSource(PLAN_PREFIX+'(()=>({}))()'+PLAN_SUFFIX));
 assert.throws(()=>parsePlanSource('import fs from "node:fs";'+s));
});
test('bounds and allowlists reject invalid model data',()=>{
 for(const bad of [p=>p.script='evil',p=>p.assets[0].id='https://invalid',p=>p.assets[0].scale=999,p=>p.links[0].to=0,p=>p.labels[0].x=1900,p=>p.labels[0].text='\0',p=>p.assets[0].rotation=[0,0,0,0]]){
   const p=syntheticPlan();bad(p);assert.throws(()=>validatePlan(p));
 }
});
