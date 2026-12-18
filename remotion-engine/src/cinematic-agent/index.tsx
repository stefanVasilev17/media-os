import React,{useMemo} from 'react';
import {Composition,registerRoot} from 'remotion';
import {AnimatedArchitecture} from '../cinematic-motion/Scene';
import {readReviewScene,type ReviewPlan} from './contract';

type Props={plan:ReviewPlan|null};
const ReviewComposition=({plan}:Props)=>{
 const spec=useMemo(()=>readReviewScene(plan!),[plan]);
 return <AnimatedArchitecture spec={spec}/>;
};
const Root=()=> <Composition id="AT-Deterministic-Review" component={ReviewComposition}
 defaultProps={{plan:null} as Props} durationInFrames={2} fps={30} width={960} height={540}
 calculateMetadata={({props})=>({durationInFrames:readReviewScene(props.plan!).durationInFrames})}/>;
registerRoot(Root);
