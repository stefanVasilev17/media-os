import {describe, expect, it} from 'vitest';
import {releaseEligible} from './AutonomousDevelopmentPage';

describe('production deployment approval controls',()=>{
  const now=Date.parse('2026-12-21T12:00:00Z');
  const commitSha='b'.repeat(40);
  const r={state:'READY',cancelRequested:false,commitSha,expiresAt:'2026-12-21T12:10:00Z'} as Parameters<typeof releaseEligible>[0];
  const d={state:'AWAITING_APPROVAL',commitSha,round:1} as Parameters<typeof releaseEligible>[1];
  it('offers approval for the current exact candidate, including a correction',()=>expect(releaseEligible(r,d,true,now)).toBe(true));
  it('hides approval for prior commits and already approved, dispatching or ambiguous deploys',()=>{
    expect(releaseEligible(r,{...d,commitSha:'a'.repeat(40)},true,now)).toBe(false);
    for(const state of ['APPROVED','DISPATCHING','PENDING','UNCERTAIN','BUILD_FAILED','HEALTHY'])
      expect(releaseEligible(r,{...d,state},true,now)).toBe(false);
  });
  it('hides approval after cancellation, expiry or configuration disable',()=>{
    expect(releaseEligible({...r,cancelRequested:true},d,true,now)).toBe(false);
    expect(releaseEligible(r,d,true,Date.parse(r.expiresAt))).toBe(false);
    expect(releaseEligible(r,d,false,now)).toBe(false);
    expect(releaseEligible({...r,state:'RUNNING'},d,true,now)).toBe(false);
  });
});
