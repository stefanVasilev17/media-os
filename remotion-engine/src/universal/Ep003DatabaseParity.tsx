import React from 'react';
import {AbsoluteFill,useCurrentFrame} from 'remotion';
import {Shot07CleanArchitectureWorld} from '../episodes/ep002/Shot07CleanArchitectureWorld';
import {EP003_SHOT04_PREDECESSOR} from '../episodes/ep003/Shot04ReadWriteSplittingV1';
import {SHOT02_NODES} from '../episodes/ep002/Shot02PremiumLayout';
import {Ep003DatabaseSourceAdapter} from './Ep003DatabaseSourceAdapter';

/** Build-only oracle. Calls the exact source-pinned, hook-free world constructor
 * and selects its real database child; never renders or modifies historical video. */
function originalDatabase(frame:number){
 const world=Shot07CleanArchitectureWorld({
  frame:EP003_SHOT04_PREDECESSOR.previousWorldLastFrame+frame,replicaGrowth:0,dbStress:.2,
  cascadeStartFrame:1,criticalPulseStartFrame:0,recoveryLevel:1,showPhone:1,showPools:.25,
  initialPressure:true,showLoginBadge:0,showRetryAttempts:0,flowRetryLevel:.08,
  flowJitterLevel:.76,admissionLevel:.5,breakerLevel:.11,probeLevel:1
 });
 if(!React.isValidElement<{children:React.ReactNode}>(world))throw Error('EP003_REFERENCE_WORLD_INVALID');
 const n=SHOT02_NODES.database;
 const matches=React.Children.toArray(world.props.children).filter(child=>{
  if(!React.isValidElement<{style?:React.CSSProperties}>(child))return false;
  const s=child.props.style;
  return child.type==='div'&&s?.left===n.x-n.width/2&&s?.top===n.y&&s?.width===n.width&&s?.height===n.height;
 });
 if(matches.length!==1)throw Error('EP003_REFERENCE_DATABASE_NOT_UNIQUE');
 return matches[0];
}
export const Ep003DatabaseParity:React.FC<{reference:boolean}>=({reference})=>{
 const frame=useCurrentFrame(),n=SHOT02_NODES.database;
 return <AbsoluteFill style={{background:'#050b18'}}>
  <div style={{position:'absolute',left:(1920-n.width)/2,top:(1080-n.height)/2,width:n.width,height:n.height}}>
   {reference?<div style={{position:'absolute',left:-(n.x-n.width/2),top:-n.y,width:1920,height:1080}}>{originalDatabase(frame)}</div>
     :<Ep003DatabaseSourceAdapter frame={frame} width={n.width} height={n.height}/>}
  </div>
 </AbsoluteFill>;
};
