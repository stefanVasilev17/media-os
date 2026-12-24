// Trusted pure state machine: frame-derived only, no timers or external state.
const clamp=v=>Math.max(0,Math.min(1,v));
export function architectureState(phase,clock){
 const c=clamp(clock),challengePhase=phase===4||phase===5;
 const challenge=challengePhase&&c<.38;
 const flow=phase===2||phase===3||challengePhase&&c>=.38;
 const progress=challengePhase?clamp((c-.38)/.62):c;
 // During replay, reject after the verifier has checked the old response.
 const outcome=flow&&progress>=.98;
 const failed=phase===5&&outcome,verified=outcome&&!failed;
 const checked=flow&&progress>=.67;
 const segment=Math.min(2,Math.floor(progress*3)),local=clamp(progress*3-segment);
 const tones=[phase===1?'waiting':flow?'active':'quiet',challenge?'active':failed?'failure':checked?'success':flow&&segment>=1?'active':'quiet',failed?'failure':verified?'success':'quiet'];
 const statuses=[phase===1?'SIGNING':challenge?'AWAITING':flow?(phase===5?'OLD RESPONSE':'SIGNED'):'STANDBY',challenge?'CHALLENGE':failed?'MISMATCH':checked?(phase===5?'STALE PROOF':'SIGNATURE VALID'):flow&&segment>=1?'CHECKING':'PUBLIC KEY',failed?'REJECTED':verified?'VERIFIED':'PENDING'];
 if(phase===5&&checked&&!failed){tones[1]='failure';}
 // Final lesson is conceptual, not an assertion that the rejected replay became valid.
 if(phase===6){tones[0]='active';tones[1]='active';tones[2]='quiet';statuses[0]='SIGNED PROOF';statuses[1]='PUBLIC KEY';statuses[2]='AUTHENTICITY';}
 return {challenge,flow,progress,segment,local,failed,verified,checked,tones,statuses};
}
