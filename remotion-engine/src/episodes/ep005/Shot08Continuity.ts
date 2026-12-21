import {shot07State,validateShot07,EP005_SHOT07_COMPOSITION} from './Shot07State.ts';
import type {Shot07Props} from './Shot07State.ts';
import {SOURCE_SHA} from './Shot03State.ts';

export const SHOT08_PREDECESSOR=Object.freeze({
 renderId:'c53ac399-d60b-4a1c-aa2e-429c06fd6688',
 sourceCommit:'ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1',
 composition:EP005_SHOT07_COMPOSITION,
 frames:1730,lastFrame:1729,bytes:6405303,width:1920,height:1080,fps:30
});

export type Shot08ContinuityInput={
 previousRenderId:string;previousSourceCommit:string;previousFrameCount:number;
 previousLastEncodedFrame:number;previousVideoSha256:string;
 previousLastFrameDataUri:string;previousProps:Shot07Props;
};

export function lockedShot07End(p:Shot08ContinuityInput){
 const l=SHOT08_PREDECESSOR,prior=p.previousProps;
 if(p.previousRenderId!==l.renderId||p.previousSourceCommit!==l.sourceCommit||
 p.previousFrameCount!==l.frames||p.previousLastEncodedFrame!==l.lastFrame||
 !/^[a-f0-9]{64}$/.test(p.previousVideoSha256)||
 !/^data:image\/png;base64,[A-Za-z0-9+/]+={0,2}$/.test(p.previousLastFrameDataUri)||
 !prior||prior.durationInFrames!==l.frames||prior.expectedSourceCommit!==l.sourceCommit||
 prior.sourceSha256!==SOURCE_SHA||prior.previewOnly!==false||prior.directorCpuApproved!==true||
 !prior.voiceTakeId)throw Error('SHOT08_EXACT_DIRECTOR_LOCKED_SHOT07_V2_REQUIRED');
 validateShot07(prior,false);
 const s=shot07State(l.lastFrame,prior);
 if(!s.allVerified||s.verified!==200||s.remaining!==0||s.trace!==1||s.traceTravel!==1||
 !s.replayOnly||s.outage||s.deniedBytes!==0)throw Error('SHOT08_LOCKED_FINAL_WORLD_REQUIRED');
 return s;
}

export function inheritedFrameImage(frame:number,p:Shot08ContinuityInput){
 if(!Number.isInteger(frame)||frame<0)throw Error('SHOT08_INVALID_FRAME');
 return frame===0?p.previousLastFrameDataUri:null;
}
