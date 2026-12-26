import {test} from 'node:test';
import assert from 'node:assert/strict';
import {validatePlan,parsePlanSource,syntheticPlan,syntheticArchitecturePlan,syntheticPremiumArchitecturePlan,syntheticHighFidelityArchitecturePlan,syntheticCinematicArchitecturePlan,syntheticLuxuryArchitecturePlan,syntheticReferenceArchitecturePlan,syntheticSimpleProofPlan,PLAN_PREFIX,PLAN_SUFFIX} from './scene-plan-schema.mjs';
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

test('native architectural plan round trips and rejects invalid geometry or extra keys',()=>{
 const p=syntheticArchitecturePlan();assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX),p);
 for(const mutate of [p=>p.layout='freeform',p=>p.modules.pop(),p=>p.modules[0].title='x'.repeat(22),p=>p.flowStyle='script',p=>p.modules[0].geometry='svg']){const q=syntheticArchitecturePlan();mutate(q);assert.throws(()=>validatePlan(q));}
});

test('v3 native premium plan and v2 history remain valid',()=>{const p=syntheticPremiumArchitecturePlan();assert.equal(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX).version,3);assert.equal(validatePlan(syntheticArchitecturePlan()).version,2);assert.throws(()=>validatePlan({...p,assetUrl:'https://invalid'}));});

test('v4 high-fidelity plan keeps historical versions and rejects arbitrary properties',()=>{const p=syntheticHighFidelityArchitecturePlan();assert.equal(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX).version,4);for(const q of [syntheticPlan(),syntheticArchitecturePlan(),syntheticPremiumArchitecturePlan()])assert.equal(validatePlan(q).version,q.version);assert.throws(()=>validatePlan({...p,shader:'untrusted'}));});

test('v5 cinematic plan round trips, v1-v4 history retained, effects are trusted code only',()=>{const p=syntheticCinematicArchitecturePlan();assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX),p);for(const q of [syntheticPlan(),syntheticArchitecturePlan(),syntheticPremiumArchitecturePlan(),syntheticHighFidelityArchitecturePlan()])assert.equal(validatePlan(q).version,q.version);for(const q of [{...p,shader:'untrusted'},{...p,bloom:999},{...p,version:7},{...p,background:'url(https://invalid)'}])assert.throws(()=>validatePlan(q));});

test('v6 luxury plan remains data-only and v1-v5 remain readable',()=>{const p=syntheticLuxuryArchitecturePlan();assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX),p);for(const q of [syntheticPlan(),syntheticArchitecturePlan(),syntheticPremiumArchitecturePlan(),syntheticHighFidelityArchitecturePlan(),syntheticCinematicArchitecturePlan()])assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(q)+PLAN_SUFFIX),q);for(const q of [{...p,shader:'untrusted'},{...p,bloom:5},{...p,logoUrl:'https://invalid'},{...p,version:7}])assert.throws(()=>validatePlan(q));});

test('V7 is exactly the Director reference, preserves V6, and does not permit arbitrary SVG or geometry',()=>{
 const p=syntheticReferenceArchitecturePlan();assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX),p);
 assert.equal(validatePlan(syntheticLuxuryArchitecturePlan()).version,6);
 for(const q of [{...p,accent:'#FFFFFF'},{...p,heading:'Different heading'},{...p,svg:'<svg/>'},{...p,layout:'balanced'},{...p,modules:[{...p.modules[0],detail:'Changed'},...p.modules.slice(1)]}])assert.throws(()=>validatePlan(q));
});

test('V8 fixed many-card reference preserves V6 and V7 and rejects drift',()=>{
 const p=syntheticSimpleProofPlan();assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(p)+PLAN_SUFFIX),p);
 for(const q of [syntheticLuxuryArchitecturePlan(),syntheticReferenceArchitecturePlan()])assert.deepEqual(validatePlan(q),q);
 for(const q of [{...p,accent:'#FFFFFF'},{...p,heading:'Different heading'},{...p,svg:'<svg/>'},{...p,modules:[{...p.modules[0],detail:'Changed'},...p.modules.slice(1)]}])assert.throws(()=>validatePlan(q));
});

test('V8 targeted result width is bounded, all other reference fields remain fixed',()=>{
 const p=syntheticSimpleProofPlan();
 for(const resultWidth of [340,360,400]){
  const q={...p,resultWidth};assert.deepEqual(parsePlanSource(PLAN_PREFIX+JSON.stringify(q)+PLAN_SUFFIX),q);
  const {resultWidth:ignored,...rest}=q;assert.deepEqual(rest,p);
 }
 for(const resultWidth of [339,401,360.5,"360",null,undefined])assert.throws(()=>validatePlan({...p,resultWidth}));
 assert.throws(()=>validatePlan({...p,resultWidth:360,accent:'#FFFFFF'}));
 assert.throws(()=>validatePlan({...p,resultWidth:360,svg:'<svg/>'}));
 assert.throws(()=>validatePlan({...syntheticReferenceArchitecturePlan(),resultWidth:360}));
 assert.deepEqual(validatePlan(p),p);
});
