import {test} from 'node:test';
import assert from 'node:assert/strict';
import {architectureState} from './choreography.mjs';
test('every sampled phase has consistent verifier and decision states',()=>{
 for(let phase=0;phase<=6;phase++)for(let i=0;i<=100;i++){
  const a=architectureState(phase,i/100);
  if(a.statuses[2]==='VERIFIED')assert.equal(a.statuses[1],'SIGNATURE VALID');
  if(a.statuses[2]==='REJECTED')assert.equal(a.statuses[1],'MISMATCH');
  if(phase===5)assert.equal(a.verified,false);
  if(a.challenge)assert.equal(a.flow,false);
 }
});
test('fresh challenge precedes proof and replay never becomes accepted',()=>{
 assert.equal(architectureState(4,.2).challenge,true);assert.equal(architectureState(4,1).verified,true);
 assert.equal(architectureState(5,1).failed,true);assert.equal(architectureState(6,1).statuses[2],'AUTHENTICITY');
});
